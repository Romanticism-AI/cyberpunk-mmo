# Third-party food artwork

Attribution and licenses are shipped inside the mod in META-INF/third-party/. assets/public-food-artwork.json pins the exact repository commit, file and Git blob SHA. Gradle retrieves PNGs only, verifies binary hashes and dimensions, and embeds them in the jar. Source files are cached; no upstream executable code or mod dependency is added. Offline builds require an already populated cache.

- Farmer's Delight (MIT): knife, meat, skewers, two grains and recolored liquid artwork.
- Rats (LGPL-3.0-only): unmodified raw rat item artwork only. LGPL and GPL notices retained.
- The Mana World (Micksha, MIT per asset): flour.

Rejected: Create's assets are explicitly all rights reserved despite the code's MIT license; Rat Mod credits a third-party NovaSkin texture whose license was not established. Existing native SewerRatRenderer remains provisional; foreign model/UV/animation data must be reviewed together before replacing it.

The connector cannot retrieve binary PNGs; pinned build-time retrieval avoids fabricated bytes. CI must show ND_ARTWORK lines and generated assets in the jar before approval.
