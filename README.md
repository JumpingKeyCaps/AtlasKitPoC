# Atlas Kit (PoC)

[![Status](https://img.shields.io/badge/status-PoC-orange)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-DrawScope-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Sprite Sheet](https://img.shields.io/badge/tag-sprite%20sheet-E91E63)](#)
[![JSON Manifest](https://img.shields.io/badge/format-atlas.json-6D4C41)](#)
[![2D Pipeline](https://img.shields.io/badge/pipeline-2D%20assets-5E35B1)](#)
[![Graphics](https://img.shields.io/badge/graphics-2D%20sprites-E91E63)](#)

An Android Proof of Concept (Kotlin / Jetpack Compose) combined with a Python asset preparation tool, designed to validate a complete **sprite sheets → extraction/cleanup → texture atlas → real-time rendering** pipeline.

The repository includes both the asset preparation tooling (in a dedicated Python package) and the Android integration, keeping the workflow reproducible while reducing the need for repetitive manual operations in a graphics editor.

---

| Primary study Atlas render | Live Atlas render #1 | Live Atlas render #2 | Live Atlas render #3 |
|:---:|:---:|:---:|:---:|
| ![P1](app/demo/try1.gif) | ![P2](app/demo/try2.gif) | ![P3](app/demo/try3.gif) | ![P4](app/demo/try4.gif) |

---

## Approach and Context

Working with multi-expression source images (e.g. generated or illustrated portrait sheets on solid-color or chroma-key backgrounds) quickly introduces two production challenges:

1. **Cleanup and extraction**: solid backgrounds, especially saturated green, can leave color spill and fringes around anti-aliased edges. Manual extraction also becomes increasingly cumbersome when dealing with multiple characters or animation states.
2. **Graphics overhead**: loading and binding 16 or 32 separate textures increases texture management overhead, can fragment GPU memory usage, and complicates resource sharing between components (UI, dialogues, shaders).

The approach adopted here is to **centralize offline asset preparation** (extraction, edge color correction, *trim*, edge *bleed*, constrained packing), delivering only a lightweight pair of resources to the Android application: **`atlas.png` + `atlas.json`**.

---

## Benefits of the Atlas Approach

* **Fewer texture switches**: a single resident texture for a batch of expressions or sprites, providing better conditions for batching and fast transitions.
* **Filtering artifact prevention**: padding and edge extension (*bleed*) help prevent neighboring pixel leakage during texture sampling (`DrawScope`, `Canvas`, `RuntimeShader` / AGSL).
* **Renderer / source decoupling**: Android code no longer depends on the original sprite sheet geometry (fixed grid or otherwise), relying exclusively on coordinates defined in the JSON manifest.
* **Pipeline scalability**: the Python tool is designed to evolve towards variable-sized assets and flexible source layouts, with potential support for multi-sheet batches while maintaining a stable output contract.

---

## Planned Repository Structure

```text
AtlasKitPoC/
├── app/
│   ├── PythonPackerTool/          # Python package (extraction, despill, packing, manifest)
│   │   ├── atlas_packer.py
│   │   ├── pack_trim.bat
│   │   └── pack_notrim.bat
│   │
│   └── src/main/
│       ├── assets/
│       │   ├── atlas.png
│       │   └── atlas.json
│       └── java/com/lebaillyapp/atlaskitpoc/
│           ├── model/
│           │   ├── AtlasFrame.kt
│           │   └── AtlasManifest.kt
│           ├── loader/
│           │   └── AtlasLoader.kt
│           ├── renderer/
│           │   └── AtlasRenderer.kt
│           ├── ui/
│           │   ├── stage/
│           │   │   └── AtlasStage.kt
│           │   ├── screen/
│           │   │   └── AtlasInspectorScreen.kt
│           │   └── theme/
│           └── MainActivity.kt
├── .gitignore
└── README.md
```

---

## Python Pipeline (`PythonPackerTool/`)

<p align="center">
  <img src="app/demo/atlasdeco.png" alt="Atlas preparation pipeline" width="800" />
</p>

### What the Tool Does

* Reads PNG source sheets with configurable extraction parameters (designed to support variable grids and dimensions).
* Removes edge-connected key-color backgrounds (preserving enclosed and internal regions) and reduces chromatic spill along sprite edges.
* Trims bounding boxes to their useful content, applies edge *bleed* within the padding area, and performs constrained packing (targeting a controlled atlas width, e.g. `2048 px`, suitable for mobile hardware).
* Generates:
  * `atlas.png` (with alpha transparency preserved)
  * `atlas.json` (global dimensions + per-frame rectangles)
  * Optional inspection previews.

### Usage

1. Place PNG source files in the input location or drag and drop them onto `pack_notrim.bat` or `pack_trim.bat` (or invoke `atlas_packer.py` through the CLI).
2. Check the generated output in `out/` (`atlas.png`, `atlas.json`, and optional inspection sheets). The `out/` directory is automatically created if it does not exist.
3. Copy `atlas.png` and `atlas.json` into `app/src/main/assets/`.

---

<p align="center">
  <img src="app/demo/grany_preview.png" alt="Atlas rendering preview" width="800" />
</p>

## Manifest Format (`atlas.json`)

```json
{
  "width": 2048,
  "height": 764,
  "frames": {
    "sprite_00": {
      "index": 0,
      "x": 324,
      "y": 0,
      "w": 317,
      "h": 252
    }
  }
}
```

* `width` / `height`: atlas texture dimensions.
* `frames.<name>`: source rectangle (`x`, `y`, `w`, `h`) and reference `index` used for addressing frames on the Kotlin/Compose side.

---

## Android Integration (PoC)

* **Loading**: decodes `atlas.png` into an `ImageBitmap` (preserving alpha transparency) and parses `atlas.json` from `assets/`.
* **Rendering**: targets individual frames through `DrawScope.drawImage` (`srcOffset`, `srcSize`, `dstOffset`, `dstSize`), with configurable `FilterQuality`.

---

## Considerations / TODO

* **Variable grids and dimensions**: adapt detection and extraction to support non-uniform sprite sheets and mixed formats.
* **Edge quality**: test actual rendering against dark backgrounds, at different zoom levels, and with post-processing / shaders (bloom, premultiplied alpha).

---
