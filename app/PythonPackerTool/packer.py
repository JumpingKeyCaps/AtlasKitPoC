from __future__ import annotations

import argparse
import json
from dataclasses import dataclass
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import binary_dilation, distance_transform_edt, label


@dataclass
class KeyingConfig:
    tol: float = 95.0
    spill_ratio: float = 1.08
    fringe_iters: int = 8
    spill_diff: float = 12.0
    halo_min_rgb: float = 140.0
    neutral_bias: float = 4.0


@dataclass
class PackConfig:
    cols: int = 4
    rows: int = 4
    pad: int = 4
    max_w: int = 2048
    pot: bool = False
    trim: bool = True
    preview: bool = True
    prefix: str = ""
    out_dir: Path | None = None


def next_pow2(n: int) -> int:
    v = 1
    while v < n:
        v <<= 1
    return v


def remove_green_bg(cell_rgba: np.ndarray, cfg: KeyingConfig) -> np.ndarray:
    out = cell_rgba.astype(np.float32, copy=True)
    r, g, b = out[:, :, 0], out[:, :, 1], out[:, :, 2]

    # 1) Fond vert connecté aux bords de la cellule
    dist = np.sqrt(r * r + (g - 255.0) ** 2 + b * b)
    is_green = (dist <= cfg.tol) | ((g > r + 45.0) & (g > b + 45.0))

    lbl, _ = label(is_green)
    edge_labels = np.unique(
        np.concatenate([lbl[0, :], lbl[-1, :], lbl[:, 0], lbl[:, -1]])
    )
    edge_labels = edge_labels[edge_labels != 0]
    bg_mask = np.isin(lbl, edge_labels) if edge_labels.size else np.zeros_like(is_green, dtype=bool)

    # 2) Frange + spill vert résiduel
    fringe = binary_dilation(bg_mask, iterations=cfg.fringe_iters) & (~bg_mask)
    rb_avg = 0.5 * (r + b)
    rb_max = np.maximum(r, b)

    green_cast = (g > rb_max * cfg.spill_ratio) & ((g - rb_max) > cfg.spill_diff)
    target = fringe | green_cast

    neutral_g = np.minimum(g, rb_avg + cfg.neutral_bias)
    out[:, :, 1] = np.where(target, neutral_g, g)

    halo = green_cast & (np.minimum(r, b) > cfg.halo_min_rgb)
    lum = 0.299 * r + 0.587 * out[:, :, 1] + 0.114 * b
    out[:, :, 0] = np.where(halo, np.maximum(r, lum), out[:, :, 0])
    out[:, :, 1] = np.where(halo, np.maximum(out[:, :, 1], lum), out[:, :, 1])
    out[:, :, 2] = np.where(halo, np.maximum(b, lum), out[:, :, 2])

    # 3) Alpha final
    out[:, :, 3] = np.where(bg_mask, 0.0, 255.0)
    return np.clip(out, 0, 255).astype(np.uint8)


def bleed_tile(crop: np.ndarray, pad: int) -> np.ndarray:
    h, w = crop.shape[:2]
    if pad <= 0:
        return crop
    tile = np.zeros((h + pad * 2, w + pad * 2, 4), dtype=np.uint8)
    tile[pad : pad + h, pad : pad + w] = crop

    opaque = tile[:, :, 3] > 0
    if not opaque.any():
        return tile

    dilated = binary_dilation(opaque, iterations=pad)
    border = dilated & (~opaque)
    if border.any():
        _, nearest = distance_transform_edt(~opaque, return_indices=True)
        tile[border, :3] = tile[nearest[0][border], nearest[1][border], :3]
    return tile


def shelf_pack(sprites: list[dict], max_w: int, pad: int) -> tuple[list[tuple[dict, int, int]], int, int]:
    x = y = row_h = 0
    placed: list[tuple[dict, int, int]] = []
    max_sprite_w = max((s["w"] for s in sprites), default=1)
    atlas_w = max(max_w, max_sprite_w + pad * 2)

    for sp in sorted(sprites, key=lambda s: (-s["h"], -s["w"])):
        if x > 0 and x + sp["w"] + pad > atlas_w:
            x = 0
            y += row_h + pad
            row_h = 0
        placed.append((sp, x, y))
        x += sp["w"] + pad
        row_h = max(row_h, sp["h"])

    atlas_h = max(1, y + row_h + pad)
    return placed, atlas_w, atlas_h


def run(
    image_paths: list[Path],
    pack_cfg: PackConfig,
    key_cfg: KeyingConfig,
) -> None:
    files = [p for p in image_paths if p.exists() and p.suffix.lower() == ".png"]
    if not files:
        raise SystemExit("Aucun PNG valide fourni.")

    base_dir = Path(__file__).resolve().parent
    out_dir = pack_cfg.out_dir or (base_dir / "out")
    out_dir.mkdir(parents=True, exist_ok=True)

    sprites: list[dict] = []
    global_idx = 0

    for sheet in files:
        arr = np.array(Image.open(sheet).convert("RGBA"))
        sh, sw = arr.shape[:2]
        cw, ch = sw // pack_cfg.cols, sh // pack_cfg.rows

        preview = Image.fromarray(arr.copy(), "RGBA") if pack_cfg.preview else None
        draw = ImageDraw.Draw(preview) if preview is not None else None

        for r in range(pack_cfg.rows):
            for c in range(pack_cfg.cols):
                x0, y0 = c * cw, r * ch
                x1 = sw if c == pack_cfg.cols - 1 else (c + 1) * cw
                y1 = sh if r == pack_cfg.rows - 1 else (r + 1) * ch

                clean = remove_green_bg(arr[y0:y1, x0:x1], key_cfg)
                if pack_cfg.trim:
                    bbox = Image.fromarray(clean, "RGBA").getbbox()
                    crop = clean[bbox[1] : bbox[3], bbox[0] : bbox[2]].copy() if bbox else None
                else:
                    crop = clean if (clean[:, :, 3] > 0).any() else None

                if crop is not None:
                    stem = pack_cfg.prefix or sheet.stem
                    sprites.append({
                        "name": f"{stem}_{global_idx:02d}",
                        "index": global_idx,
                        "crop": crop,
                        "w": int(crop.shape[1]),
                        "h": int(crop.shape[0]),
                    })

                if draw is not None:
                    draw.rectangle([x0, y0, x1, y1], outline=(255, 255, 0, 255), width=3)
                    draw.text((x0 + 10, y0 + 10), f"{global_idx:02d}", fill=(255, 255, 0, 255))
                global_idx += 1

        if preview is not None:
            preview.save(out_dir / f"{sheet.stem}_preview.png")

    placed, atlas_w, atlas_h = shelf_pack(sprites, pack_cfg.max_w, pack_cfg.pad)
    if pack_cfg.pot:
        atlas_w = next_pow2(atlas_w)
        atlas_h = next_pow2(atlas_h)

    atlas = Image.new("RGBA", (atlas_w, atlas_h), (0, 0, 0, 0))
    frames_sorted: dict[str, dict] = {}

    for sp, px, py in sorted(placed, key=lambda item: item[0]["index"]):
        tile = Image.fromarray(bleed_tile(sp["crop"], pad=pack_cfg.pad), "RGBA")
        tx, ty = max(0, px - pack_cfg.pad), max(0, py - pack_cfg.pad)
        part = tile.crop((0, 0, min(tile.width, atlas_w - tx), min(tile.height, atlas_h - ty)))
        atlas.paste(part, (tx, ty), part)
        frames_sorted[sp["name"]] = {
            "index": sp["index"],
            "x": px,
            "y": py,
            "w": sp["w"],
            "h": sp["h"],
        }

    manifest = {
        "width": atlas_w,
        "height": atlas_h,
        "grid": {"cols": pack_cfg.cols, "rows": pack_cfg.rows, "trimmed": pack_cfg.trim},
        "frames": frames_sorted,
    }
    atlas.save(out_dir / "atlas.png")
    (out_dir / "atlas.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"[OK] {len(sprites)} sprites ({atlas_w}x{atlas_h}) -> {out_dir.resolve()}")


def parse_args() -> argparse.Namespace:
    p = argparse.ArgumentParser(description="Chroma-key + pack sprite sheets into an Android Atlas.")
    p.add_argument("images", nargs="*", type=Path, help="Input PNG sprite sheets.")
    p.add_argument("--config", type=Path, help="Optional JSON config file.")
    p.add_argument("--cols", type=int, default=4)
    p.add_argument("--rows", type=int, default=4)
    p.add_argument("--pad", type=int, default=4)
    p.add_argument("--max-w", type=int, default=2048)
    p.add_argument("--pot", action="store_true", help="Round atlas dimensions to power-of-two.")
    p.add_argument("--no-trim", action="store_true", help="Keep full cell bounds to stabilize framing.")
    p.add_argument("--no-preview", action="store_true")
    p.add_argument("--prefix", type=str, default="")
    p.add_argument("--out", type=Path, default=None)
    p.add_argument("--tol", type=float, default=95.0)
    p.add_argument("--spill-ratio", type=float, default=1.08)
    p.add_argument("--fringe-iters", type=int, default=8)
    return p.parse_args()


def main() -> None:
    args = parse_args()
    cfg_data = json.loads(args.config.read_text(encoding="utf-8")) if args.config else {}

    images = list(args.images) or [Path(p) for p in cfg_data.get("images", [])]
    if not images:
        default_img = Path(__file__).with_name("kiera_4x4.png")
        if default_img.exists():
            images = [default_img]
        else:
            raise SystemExit("Glisse au moins un PNG ou passe --config.")

    pack_cfg = PackConfig(
        cols=cfg_data.get("cols", args.cols),
        rows=cfg_data.get("rows", args.rows),
        pad=cfg_data.get("pad", args.pad),
        max_w=cfg_data.get("max_w", args.max_w),
        pot=cfg_data.get("pot", args.pot),
        trim=not (args.no_trim or cfg_data.get("no_trim", False)),
        preview=not (args.no_preview or cfg_data.get("no_preview", False)),
        prefix=cfg_data.get("prefix", args.prefix),
        out_dir=Path(cfg_data["out"]) if "out" in cfg_data else args.out,
    )
    key_cfg = KeyingConfig(
        tol=cfg_data.get("tol", args.tol),
        spill_ratio=cfg_data.get("spill_ratio", args.spill_ratio),
        fringe_iters=cfg_data.get("fringe_iters", args.fringe_iters),
    )
    run(images, pack_cfg, key_cfg)


if __name__ == "__main__":
    main()