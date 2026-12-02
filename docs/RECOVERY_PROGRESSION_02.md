# District recovery progression — alpha 2 tiers, target 3

## Contract
Node access tier, tool power, professional rank and item grade are separate. Keep registry IDs (including `electronics`) and saved inventory compatible; player-facing name is Componentes. Organic progression is rat dung → nutrient substrate; scrap and components retain the same item identity across access tiers. Water, crops, meat, and firmware have their existing separate loops. Do not invent ore deposits or make vanilla mining necessary. Grade is rolled separately from access for scrap and components; higher nodes do not guarantee selected quality. Organic outputs use the existing agriculture settlement.

| Family | Tier | Source | Rank / tool power | Base time | Output | Availability |
|---|---|---|---|---|---|---|
| Organic | 1 | Rat habitat waste | 1 / 0 | 120 ticks | Rat dung | Existing U01 ecological stock |
| Organic | 2 | Organic recycler | 2 / 2 | 220 ticks | Nutrient substrate | Existing U01/U02 stock |
| Organic | 3 | Industrial biowaste treatment | 3 / 3 | proposed 360 ticks | Nutrient substrate | Future authored fixture |
| Scrap | 1 | Discarded street metal | 1 / 0 | 140 ticks | Scrap | Existing surface nodes |
| Scrap | 2 | Compact sewer waste | 2 / 2 | 220 ticks | Scrap | Existing finite U01 stock |
| Scrap | 3 | Decommissioned mechanical assembly | 3 / 3 | proposed 380 ticks | Scrap | Future authored fixture |
| Components | 1 | Discarded electrical devices | 1 / 1 | 180 ticks | Components | Existing surface node |
| Components | 2 | Broken equipment in U01 | 2 / 2 | 260 ticks | Components | Existing finite U01 stock |
| Components | 3 | Decommissioned industrial controllers | 3 / 3 | proposed 440 ticks | Components | Future authored fixture |

T3 installation proposal: reuse the district's existing economic actors, not new arbitrary ores. Organic processing converts actual offcuts, scrap uses maintenance dismantling contracts, components come from condemned industrial control assemblies. Each source must have a real stocked input and a unique physical marker, a depletion state and an authorized access condition if needed. No automatic map edits, free regeneration of scarce T3 sources, or mandatory faction allegiance. T3 tool already exists; it accelerates earlier tiers. No claim that T3 fixtures are implemented.

Tools: 10%, 20%, 30% baseline duration reduction by power 1/2/3. Existing talent/cyberware modifiers scale with the longer deposit duration. Final floor half the base for mapped player nodes, including precision and acceleration. Reserve at most 600 ticks; do not reduce the shared reservation scope. Mapped NPCs use the same base node cadence with their own cyberware modifiers; legacy test layout unchanged. At 20 TPS base times are 6–13 seconds. Costs and yields unchanged pending economic playtest.

## Militech
Six persistent identity slots M01–M06 (previously two); preserve old slot IDs on load. Two original patrol routes, four additional anchors by central axis, fixer, market and workshop. Additional slots resolve to loaded walkable cells away from validated service stations. Do not force chunks, spawn in walls, create teleport reinforcements or authorize damage. Stagger patrols; maintain individual warnings and protection. Actual four extra routes and six simultaneous spawned entities require client/world verification. If an anchor cannot resolve, its slot remains inactive.

## Assets
The three recovery tool PNGs in this branch match the Git blob identifiers in META-INF/third-party/RECOVERY-ASSETS-NOTICE.txt: wrench 49d94cf0ec2f0512847b0f9f1c9e25fe7069877a, hammer 67c469decb44ae14abd19622a96148a05c670323, drill a4005ffb820ca78955b2fb4277fcde9b4245a224. They are external, unmodified Modern Industrialization assets, CC0 per upstream README. Rat dung has a separate PFMC source recorded. This is provenance verification, not an aesthetic approval or 3D model review.

## Acceptance
GameTest assertions added to existing sewer ecology test for access, scaled time floor, quality independence and guard-save migration. Remote CI and physical world verification must be checked on the exact resulting commit. Next physical map pass: confirm six patrols and route separation; test two players competing for the same long extraction, tool switching and logout, and actual yield per minute versus prices. T3 remains a map/content target.
