# NEON DISTRICT · V7 Metropolitan district (implementation branch)

The V6 256×224 ring remains the arrival neighborhood. V7 bounds X -448..575, Z -256..511, area 786432; 180 independently installable 64×64 or 64×32 cells, 729088 new ground cells, 3072 total chunks. The area is not equivalent to certified walkable area. No permanent force-loading.

Design anchors: Watson's differentiated residential/industrial/port sectors; Zaun's lower industrial levels; Wynncraft's historically documented 4000×5500 world and 1291-block Ragni–Detlas separation; Hypixel Dwarven Mines' professional destinations. Default walk 4.317 blocks/s. These support district scale, not a claim of Watson or Zaun's exact size. Sources:
- https://www.guinnessworldrecords.com/world-records/481452-largest-mmorpg-built-in-minecraft
- https://wynncraft.wiki.gg/wiki/Points_of_Interest
- https://cyberpunk.fandom.com/wiki/Watson_(2077)
- https://universe.leagueoflegends.com/en_US/region/zaun/
- https://hypixelskyblock.minecraft.wiki/w/Dwarven_Mines
- https://minecraft.wiki/w/Walking

## Sector contract
| Sector | Center X,Z | Purpose / later dependency |
|---|---|---|
| Reservorio | 32,-160 | water distribution, existing scheduled delivery |
| Los Bloques | -160,-32 | residential architecture, future housing assignments |
| Mercado de las Calderas | -352,96 | food delivery and trade, future player orders |
| Sumidero | -288,352 | recovery, lower chambers, ecology expansion |
| Vertedero de Escorias | 32,416 | scrap recovery and sorting |
| Fundicion Este | 352,288 | scheduled parts delivery, future industrial repairs |
| Puerto Seco | 480,32 | components, future cargo manifests |
| Cordon Corporativo | 288,-160 | components, later restricted service facilities |
| Bajo Puente | -288,-160 | public shelter architecture, future clinic branch |

Keep existing professions and T1 standard resource provenance; do not invent new items or independent money sources. New nodes use the same recovery classes. 24 recovery nodes clustered along productive corridors: 12 scrap and 12 electronics; 18 T1 and 6 T2 (advanced deposits at Sumidero, Escorias, Puerto Seco and Cordón Corporativo), with existing rank/tool rules. No T3 outside the gated territories. Relocated V7 event terminals share the existing ledger and ordinary personal quota; legacy terminals are not alternate payouts. Each type can accept at most three distinct accounts per active world day, and only while real stock capacity, demand and budget remain. Per-type count and participants persist; V6 remains limited to one global settlement. V7 launch requires closed fresh alpha and explicit operator activation. Native map and runtime are not yet certified.

## Install / qualification
Generate from repository root: python world/district_01/metro.py --check and python world/district_01/metro.py. Add the generated ZIP beside V6 map pack in a fresh flat world. Build V6 and bind alpha first; no survival players. Run /district metro_prepare first (persistent survival admission lock), then /function cyberspace_metro:prepare once. For each tile in metro_layout.json, load the tile's 16 (or 8) chunks and keep the core marker chunk loaded during construction, invoke /function cyberspace_metro:tXX_YY, check the scoreboard flag, remove temporary tickets before the next batch. Preflight checks the entire authored volume for air. Never invoke build/check/connect internals or use an existing inhabited save. After all tiles, load the inner gates and core marker, invoke /function cyberspace_metro:finish. Load the sites, event terminal/node chunks and outer gates temporarily; run /district metro_activate in Overworld before opening alpha; remove all installation-only tickets. A failed tile must be investigated; no auto repair or demolition.

Automated disposable dedicated installation: pass --metro-pack build/world/district-01-metro-v7.zip to tools/dedicated_alpha_smoke.py after preparing the existing local test server. The installer verifies each tile's marker and scoreboard, loads only the necessary chunks, verifies activation and restart, then removes tickets. It has not yet been executed against the full V7 map. Never use this harness on an inhabited server.

Static check tests tile coverage, uniqueness, landmarks, generated structure, fill command sizes and rasterized Y64–66 connected surface, including all sites, node approaches, internal connections and outer control approaches. It does not run Minecraft. Before merging: verify pack in dedicated server, benchmark per-tile commands and block updates, walk all four connectors, verify ladder paths and perimeter, check actual node extraction, event settlement, protection, login/restart and no permanent tickets. No gameplay certification or artistic finality.

## MMO system after spatial implementation
- Daily simulated demand windows retain existing ledger-backed stock, budget and per-account quota; future multi-step jobs must transfer real materials between local stocks. Time windows must remain visible and reasonably reachable; measure traversal before rebalancing.
- Route design: local jobs 80–200 blocks; cross-sector jobs 250–650; major expeditions 650–1200; no teleport economy. Add transit only after real route trials, with cost and physical stops.
- Collective story remains three professions and distinct accounts. Future metro milestones: restore water network, repair industrial power, reopen cargo terminal, then negotiated external crossing. Each must require shared contributions and change actual services. Never create fake contribution accounts or make the newcomer depend on an empty server.
- Future specializations (not implemented): maintenance technician as branch of mechanic; sanitation as branch of recovery; logistics dispatcher as branch of delivery. Do not add separate professions until demand and population justify it.
- Outer gates: physical retaining walls and closed bars; existing authority penalty for unauthorized crossing. Real staffed patrols outside the core, extra NPC routines, independent rental/clinic services, district-specific stocks, new narrative stages and authored art are follow-up, not implemented.
- Target playtest: 1/3/10/30 concurrent users; no claimed server capacity. Observe actual empty time, distance, scarcity, latency, chunk load and profession earnings. Do not set permanent chunk loads or artificially spawn resources to hide imbalance.
