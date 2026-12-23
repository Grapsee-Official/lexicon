# Lexora Guild art

## Character reference

[Iris at Dispatches](heron-hall/iris.png) is the approved visual reference for character illustrations. Keep the expressive faces, clear hand poses, warm directional light and sense of a working place. Give each person a distinctive face, build, voice, temperament and occupation. Iris’s copper hair, freckles and red cloak belong to her. The PNG is a raster master.

The proposed roster covers 100 adults across 20 guilds, five people per guild, with both men and women in the cast. Count Iris once. The current Android world includes Heron Hall and the Pilots’ Guild. At Heron Hall, Nell keeps the register and Iris handles dispatches. Check [Alderwick](../native/android/app/src/main/java/com/lexicon/world/Alderwick.kt) for existing names, places and dialogue before adding characters. The [traveller portraits](../native/android/app/src/main/java/com/lexicon/world/Portrait.kt) are player choices and are counted separately.

## Editable scenes

[Heron Hall](heron-hall/hall.svg) uses an 800 × 960 floor plan. The [staff sheet](heron-hall/clerks.svg) has four poses per row. The Android renderer adds writing motion and the traveller. Keep desk positions and walkable ground aligned.

The [Heron Reach chart](heron-reach/chart.svg) follows Azgaar feature 4 and route 466 between Alderwick and Thorn Ferry. To edit the survey, decompress [HeronReach.map.gz](heron-reach/HeronReach.map.gz) and load the resulting .map file in Azgaar Fantasy Map Generator 1.159.0. The seed is 46391207. The chart generator reads the bundled full JSON export.

Run these commands from the repository root with Node.js, rsvg-convert and ImageMagick installed. Both scripts overwrite the generated SVGs and Android assets. Save manual edits separately before rebuilding.

```sh
node scripts/heron-hall.mjs
node scripts/heron-reach.mjs
```
