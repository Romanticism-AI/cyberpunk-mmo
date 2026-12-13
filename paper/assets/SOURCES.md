# External model acquisition — Paper
No mod dependency is required for licensed art; never import upstream executable code. Prefer final external assets to diagnostic cuboids. All candidates are pending asset-level inspection and client rendering.
| Source | Use | License / state |
|---|---|---|
| https://quaternius.com/packs/cyberpunkgamekit.html | NPCs, props, urban details | CC0; mesh-to-cuboid conversion needed |
| https://quaternius.com/packs/scifiessentialskit.html | Robots, industrial props, screens | CC0; mesh-to-cuboid conversion needed |
| https://blockbenchworkshop.com/es/model/sevensstar1707/rat | Rat with 10 animations | CC BY 4.0, sevensstar1707; download endpoint was inaccessible; conversion and attribution required |
| https://github.com/Geegaz-Datapacks/GGUNZ | Vanilla item art | Resource pack CC BY 4.0; inspect specific asset and version, do not import datapack gameplay |
| https://github.com/vectorwing/FarmersDelight | Existing food/tool icon sources | MIT; pinned in assets/public-food-artwork.json, retain full original copyright/license |
| https://github.com/TheScepticBlock/pointblank_cyberpunk_pack | Cyberpunk 2077 weapons | REJECT: All Rights Reserved, no permission |
Do not convert arbitrary mesh as if Minecraft Java supported it directly. Block/item JSON has cuboid and rotation constraints. Bedrock skeletal animations require server-controlled display bones. No asset is marked shipped until exact bytes, source revision/hash, attribution, license, and visual QA exist.

## First native external models
The pinned Farmer's Delight cutting board and cooking pot Java cuboid model JSON, five corresponding textures, and MIT license are imported by paper/build_pack.py. Exact revision/blob hashes in food-models.json; no upstream code, no raw model assets checked into the public repository, no pack publishing. Adaptation retains cuboids and UVs, rewrites namespace, removes editor metadata/cullface, and uses paper IDs 720001/720002 in Ivo's native menus. Client rendering is not yet verified; this is not rat or cyberpunk arsenal art.
