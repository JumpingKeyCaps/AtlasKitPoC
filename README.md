# Atlas Kit (PoC)

[![Status](https://img.shields.io/badge/status-PoC-orange)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-DrawScope-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Sprite Sheet](https://img.shields.io/badge/tag-sprite%20sheet-E91E63)](#)
[![JSON Manifest](https://img.shields.io/badge/format-atlas.json-6D4C41)](#)
[![2D Pipeline](https://img.shields.io/badge/pipeline-2D%20assets-5E35B1)](#)
[![Graphics](https://img.shields.io/badge/graphisme-2D%20sprites-E91E63)](#)


Proof of Concept Android (Kotlin / Jetpack Compose) et outil Python de préparation d'assets pour valider un pipeline complet de **sprite sheets -> découpe/nettoyage -> texture atlas -> rendu temps réel**.

Le dépôt regroupe à la fois la partie outillage (dans un dossier/package Python dédié à la racine ou au module) et la partie intégration Android, afin de garder un workflow reproductible sans aller-retour manuel lourd dans un éditeur graphique.

---




| Primary study Atlas render | Live Atlas render #1 | Live Atlas render #2 | Live Atlas render #3 |
|:---:|:---:|:---:|:---:|
| ![P1](app/demo/try1.gif) | ![P2](app/demo/try2.gif) | ![P3](app/demo/try3.gif) | ![P4](app/demo/try4.gif) |


---




## Démarche et contexte

Partir d'images sources multi-expressions (ex. planches de portraits générées ou illustrées sur fond uni/chroma-key) pose vite deux problèmes en production :

1. **Nettoyage et découpe** : les fonds pleins (notamment le vert saturé) laissent du *spill* / des liserés sur les contours anti-aliasés, et les découpes à la main deviennent vite ingérables dès qu'on empile plusieurs personnages ou états.
2. **Coût graphique** : charger et binder 16 ou 32 textures séparées multiplie les appels de dessin, fragmente la mémoire GPU et complique le partage entre composants (UI, dialogues, shaders).

L'approche retenue ici consiste à **centraliser la préparation hors-ligne** (découpe, neutralisation des franges, *trim*, *bleed* en bordure, packing contraint) pour ne livrer à l'application Android qu'un couple léger : **`atlas.png` + `atlas.json`**.

---

## Intérêt de l'approche par atlas

* **Moins de texture swaps / draw calls** : une seule texture résidente en mémoire pour un lot d'expressions ou de sprites, plus saine pour le *batching* et les transitions rapides.
* **Prévention des artefacts de filtrage** : le *padding* et l'extension des bords (*bleed*) limitent les fuites de pixels voisins lors du *sampling* (`DrawScope`, `Canvas`, `RuntimeShader` / AGSL).
* **Découplage moteur / source** : le code Android ne dépend plus de la géométrie brute de la planche d'origine (grille fixe ou non), uniquement des coordonnées déclarées dans le manifeste JSON.
* **Évolutivité du pipeline** : l'outil Python est pensé pour évoluer vers des grilles ou sources de **taille / disposition variables** (et à terme des lots multi-planches), tout en gardant un contrat de sortie stable.

---

## Structure prévue du dépôt

```text
AtlasKitPoC/
├── app/
│   ├── PythonPackerTool/          # Package Python (découpe, despell, packing, manifeste)
│   │   ├── atlas_packer.py
│   │   ├── pack_trim.bat
│   │   └── pack_notrim.bat
│   │  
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

## Pipeline Python (PythonPackerTool/`)

<p align="center">
 <img src="app/demo/atlasdeco.png" alt="source screenshot" width="800" />
</p>

### Ce que fait l'outil

* Lecture de planches sources (PNG) avec découpage paramétrable (conçu pour évoluer vers des grilles / dimensions variables).
* Suppression du fond clé connecté aux bords (pour préserver les zones fermées/internes) et réduction du *spill* chromatique sur la frange.
* *Trim* des bounding boxes utiles, *bleed* dans la marge et packing borné (objectif de largeur maîtrisée, ex. `2048 px`, compatible matériel mobile).
* Génération de :
  * `atlas.png` (alpha conservé)
  * `atlas.json` (dimensions globales + rectangles par frame)
  * aperçus de contrôle si activés

### Utilisation

1. Placer le(s) PNG source(s) ou glisser-déposer sur `pack_notrim.bat` ou `pack_trim.bat` (ou invoquer `atlas_packer.py` en CLI).
2. Vérifier les sorties générées dans `out/` (`atlas.png`, `atlas.json`, éventuelles planches de contrôle, le dossier `out/` sera auto-gen si il n'existe pas!).
3. Copier `atlas.png` et `atlas.json` dans `app/src/main/assets/`.

---


<p align="center">
 <img src="app/demo/grany_preview.png" alt="source screenshot" width="800" />
</p>



## Format du manifeste (`atlas.json`)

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

* `width` / `height` : dimensions de la texture atlas.
* `frames.<nom>` : rectangle source (`x`, `y`, `w`, `h`) et `index` de référence pour l'adressage côté Kotlin/Compose.

---

## Intégration Android (PoC)

* **Chargement** : décodage d'`atlas.png` en `ImageBitmap` (alpha conservé) et parsing d'`atlas.json` depuis `assets/`.
* **Rendu** : ciblage d'une frame via `DrawScope.drawImage` (`srcOffset`, `srcSize`, `dstOffset`, `dstSize`) avec choix du `FilterQuality`.

---

## Points de vigilance / TODO

* **Grilles & tailles variables** : adapter la détection/découpe pour accepter des planches non uniformes ou des formats mixtes.
* **Tenue des bords** : tester le rendu réel sur fond sombre, en zoom et avec post-traitement / shaders (bloom, alpha prémultiplié).



---
