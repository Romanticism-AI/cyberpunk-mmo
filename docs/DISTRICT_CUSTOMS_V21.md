# V21 — Depósito bajo custodia
Base V20: 120 required native Minecraft tests and 76 Python tests passed. The district remains 1024×768 blocks.

## New space and local history
A bonded warehouse north of the existing Aduana yard, on tile t15_04. Gray concrete shell X517..537 Z5..25, copper roof, inspection windows, cargo racks, external staging shelter and containers, clear public arterial at X544. The outer wall remains closed. Desk (527,65,28), internal store (527,65,15). A 15-block iron shutter X526..528 Z25 Y65..69 opens after collective rehabilitation. Belén coordinates outside, Darío handles shipments after opening, Nahir works in the public yard. Militech patrols the exterior from 527,29 to 535,29. 51 metropolitan identities, separate from existing factions and guards.

## Collective mission: Mercancía retenida
Complete an existing DOCK T2 freight to Nara, proving the route is active. A distinct mechanic R2 consumes two actual repair kits and works 25 seconds with Belén. Public budget pays 145 cr, keeping the 160 cr industrial reserve. The warehouse is then permanently open; no outside exit or personal reward replay.

## Continuing legal freight
Only the DOCK regional route changes: funded unclaimed consignments are held at the new depot, with no duplicated inventory. A trader without negative Militech reputation or an active security flag reviews one existing lot; 14 cr paid from merchant treasury above its 200 cr reserve, ordinary quota, 3 reputation points within the existing daily cap. The release is persisted and can only be earned once per consignment. The courier now collects from Darío, delivers to Nara, and delivery clears the inspection record. Returning/expiring cargo preserves the audit. A pre-existing in-transit DOCK load remains deliverable. Other routes remain unchanged. If no eligible trader or funds exist, only the DOCK route waits; other regional sources remain accessible. District Link offers and notices use actual stock.

## Night conflict
A deliberate /district metro customs raid at the internal station during phase 3 can remove one real unit from an unclaimed lot of at least three units. The remaining consignment stays deliverable (minimum two). One raid per port/day and account/day shares the existing Puerto cache quota; no extra reward/XP, no free material. Goods are marked stolen, conventional trade rejects them, existing Chatarreros fence may accept them. Refund exactly two unused courier credits to merchant budget; purchase cost of stolen unit is lost. Witness checks against actual guards and existing security penalties remain. Normal click at night does not commit theft; explicit action required.

## Validation and tradeoffs
Geometry checks closure, opening, worker/patrol endpoints and street distance; native tests execute actual tile and check outer wall. Ledger tests cover audit, negative standing, cargo conservation, theft and shared quota, reloading. A duplicate NPC personal name (Mael) from earlier releases is resolved by renaming the substation supervisor Arel while retaining his existing stable key and identity. Added name uniqueness test. All prices, constraints and route design are provisional until live multiplayer and visual verification. Do not claim a new smuggling faction or new playable outside zone.
