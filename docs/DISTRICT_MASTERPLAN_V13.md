# NEON DISTRICT — V13 / territorial residue economy

V12 masterplan remains authoritative for boundaries, population, services and the collective eastern relay. This revision changes the material origins of the 18 regional T1 markers and the stock affected by local crime. No new profession, no new real-player save migration, no public opening. Coordinates are Minecraft X/Z, at Y65 unless stated otherwise.

## Territorial material sources implemented

All 18 T1 surface deposits start with four units each (72 total), cap six per node. Recovery still uses existing tool, rank, quality, quantity and continuous-work rules. A depleted node stays empty even when its classification cooldown ends. The six T2 import nodes remain separate and use V12 physical manifests. Historical onboarding nodes are unchanged.

| Area | Coordinates CH | Coordinates EL | Origin of recoverable material |
|---|---|---|---|
| Calderas | -346/102, -350/90, -346/90 | — | Low-grade demolition consignments purchased by commerce, delivered abstractly; Tess provides market access. |
| Sumidero | -282/358, -282/346 | -218/358 | Purchased demolition residue; Vico explains extraction, Inez certifies finite capital frames. The nocturnal CH cache shares -282/358 stock. |
| Escorias | 38/410 | — | Purchased sorting residue; Fenn explains T2 manifests separately. |
| Puerto Seco | — | 486/26, 422/38, 422/26 | Purchased discarded electronics; local theft withdraws from 486/26. Ciro/Nara retain T2 freight roles. |
| Cordón Corporativo | — | 294/-166, 358/-166 | Purchased decommissioned electronics, not free advanced corporate technology. |
| Fundición Este | 358/282, 294/282 | 358/294, 350/282 | Successful manufacture: one CH per two kits, one EL per four kits. Least stocked corresponding node first. |
| Reservorio | 38/-154 | 38/-166 | Successful pump repair: one CH, every fourth repair one EL. |

The first five areas receive paid external demolition consignments at active-day rollover, 2 cr/CH and 4 cr/EL, at most 24 cr and eight units/day, rotating across nodes, one unit per eligible node per day, only below four units. Commercial reserve 240 cr; T1 procurement precedes T2 (which retains its own reserve 200 cr and cap 120 cr). This is an explicitly abstract outside purchase, not physical trucks or a new transport contract. Fundición/Reservorio do not receive these purchases: they have their own material source and may run dry. Industrial offcuts arise only after consuming inputs in completed work. Surplus above cap is lost. No transfer of T2/T3 into these nodes.

The new ledger is persisted along with source remainders and cooldowns. Visual depleted state is reconciled only in loaded chunks. Resource guide and atlas show source and local stock. A stolen unit is still marked as stolen and does not grant extraction XP; Calderas food cache continues to draw from the shared food network until regional stalls are implemented.

## Geography and patrol

Sumidero guard's regular route moves from north-south central spine to west lateral street (-300,352) → (-292,352). The imported materials receiver remains (-288,340), approach (-288,341). Regular patrol anchors are 15+ Manhattan blocks away; the guard can still react to wanted players. Generator now checks the complete nine-cell patrol segment and checks that exactly the 18 T1 markers match Java registry, disjoint from T2. This is not a measurement of live NPC pathfinding or collisions.

## Playable loops and next territorial changes

Do not clone historical services into each parcel. Regional loops must have a material balance, an actor, a destination, a physically navigable itinerary and a consequence. No narrative unlocks implemented in V13.

| Location and actor | Existing functionality | Next exact feature (design; not implemented) |
|---|---|---|
| Fundición, Bram (352,300); Rhea (354,288) | Manufacture, wholesale inputs and local retail | Dispatch kits from the actual six-slot output stock. Reserve one kit for pump emergencies; transport lot of 1–2 to a specific recipient; no payout until custody is settled. First recipients: Niko at pump, Iris at clinic for equipment maintenance. Contracts appear only on unmet demand and funded local budget. |
| Reservorio, Niko | Repair and water wear | Add regional cistern inventories and an emergency request per destination. First endpoint Los Bloques; second Puerto canteen. Reserve potable units at source, deduct stock when picked up, preserve sealed cargo on return/timeout. Use existing logistics profession, not a new water-carrier profession. |
| Sumidero, Vico and Inez | Recovery, theft, capital frames | Separate licensed demolition yard from public T1 access. Move the existing Chatarrero fence only when S02 affiliation, storage, buyback, NPC attendance and territorial rules can be moved together; no duplicated market inventory. |
| Cordón, Noa | T2 recovery and capital | Permit-based inspection of actual retired technology, diagnostic task before extraction, revocable access. Advanced extraction remains T3 only in established restricted zones until an independent supply and security loop exists. |
| Calderas, Tess and Ivo | Trade, shared rations and nocturnal demand | Two stalls supplied by actual local food deliveries. Start with purchased rations, later a cook at one stall consuming local raw stock. Food cache then withdraws local rations instead of shared inventory. Keep the core food safety net. |
| Patio de Ventilación, Tania | Eight homes, vertical circulation | Repair requests for a recorded broken fixture (not arbitrary daily quests). Use a kit and funded payment, repair updates visual state. No rental penalty for unrelated production shortages. |
| Bajo Puente, Iris and Mina | Clinic C01, housing | Separate consumables warehouse from the shared implants catalog, orders funded by clinic balance. Existing consent controls remain mandatory. |
| Patio de Aduana, Ciro/Militech | Physical approach and manifests | Only after reliable deliveries, add bonded warehouse and inspected vs pending release stock. No teleportation or crossing the exterior border. |
| Paso oriental, Mara and specialist players | 24 finite packages, four physical work sections | After collective completion, expose a persistent district chapter, not per-account replay. Combine deliveries to regional water/kit recipients, actual resident needs and independent contributors. New frontier remains closed without built land. |

Do not promise vehicles, trains, new buildings or new characters as implemented. Keep old and new residential areas connected by public streets, restrict only cargo yards or facilities with a material reason; ensure an alternate public route. Use actual route distance for compensation, then compare wage per minute with competing contracts. No arbitrary material escalation without simulations.

## Required validation

- Generator: 180 sectors, exactly 18 T1 and six T2 registered nodes, walkability, patrol separation, all V12 detour assertions.
- Native GameTests: finite stock, source-linked restock, active cooldown, save/load, theft depletion and exact marker partition; preserve all pre-existing tests.
- Dedicated server: fresh installation, activate, harvest T1 with two clients, reload after depletion and after procurement; observe real patrol path, import reception, source generation and crime stock; measure cash and materials over at least ten active days. No alpha admission before checks.
- Financial calibration: track ordinary recovery income, T1/T2 availability, purchase spend, transport wage per active minute, time spent walking. Adjust cap and cadence if scarcity blocks starter jobs or creates a dominant farm. Current 2/4 cr purchase cost and stock limits are initial balancing parameters, not certified production economics.
