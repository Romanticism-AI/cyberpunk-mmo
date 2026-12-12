# Canonical Paper replacement
Decision: one target, not a dual-runtime product. No NeoForge/TaCZ/FramedBlocks dependency for the eventual client. Keep the historic code and tests as specifications until all acceptance checks have equivalents. No old player data to migrate; new disposable map only. Do not report full parity before evidence.
| Area | Paper migration status |
|---|---|
| Java pure rules | staged directly from existing manifest, no duplicate XP curves |
| Map | source datapack reused, four constructors, original layout and boundaries; no native runtime certification yet |
| Residents | atomic single-file authoritative snapshot and UUID isolation; not full ledger parity |
| Recovery | T1 scrap interaction at six authored raw-iron positions, component markers verified but extraction disabled until migrated, shared persistent cooldown, original yield formula; virtual nine-unit cap is temporary, not nine inventory slots |
| Mara | first favor only, consumes two CH into finite market, original 55 XP rule; full welcome sequence, backpack and quota not implemented |
| District Link | private directory, balance, level and progress via native inventory; incomplete |
| Cyberware | original catalog visible; purchase, installation and attribute effects not yet migrated |
| Jobs / seven careers | preserve historical rules, no new profession selection until full offer implementation |
| Economy / logistics / food / agriculture | pending full port of reservations, conservation, provenance and stocks |
| Housing / factions / security / campaign | pending |
| Fauna / autonomous NPCs / arsenal | pending native models, AI, combat authority and behavior |
| Visuals | external source candidates; no final external model integrated yet |
| QA | existing pure suites, new persistence tests, Paper compilation, then actual server + two authenticated vanilla clients |
The virtual resource inventory is a transitional implementation choice to avoid an uncoordinated Bukkit inventory + ledger write. Replace with the canonical slot/backpack system before alpha certification. Temporary 90 s node cooldown and cap 100 are migration placeholders and require alignment to canonical ecology/balance; no public playtest until parity. Disable all new runtime by default; no production package exported.


## Increment 0.3: civil cycle
- Implemented timed reserved surface CH/EL T1 recovery at nine existing markers, distinct cooldowns (90/180 seconds), standard quality only, pure canonical yield and separate practice/profession XP. Recovery duration 4/6 seconds is a temporary UI tuning; cooldown is wall-clock until loaded-node tick semantics are ported. No T2/T3/precision/tools yet.
- Mara NEW → ACTIVE → READY → CLAIMED, one favor of two original CH, no credits, ordinary quota consumed, backpack entitlement one per UUID. Virtual inventory counts stacks of 64 in 9 or 18 logical slots, not physical Bukkit items or separate equipped bag. Only Recolector and Comerciante currently selectable; other five displayed but disabled pending their real loops.
- Nela finite initial cash 400, stock 6 CH/3 EL, caps 30/15, canonical bids 6/18, provisional retail markup 155%. Native quote GUI validates ownership, exact current state, expiry and location. Distinct original/retail lots; trade never grants character or profession XP. Commercial orders consume real stock and daily quota, globally once per material per active day. Active-day clock persists at 1200-tick intervals; night exports actually remove stock and add bounded treasury revenue. The clock is flushed before export/procurement to avoid replay after restart. Legacy migration stores are initialized once; no real accounts to migrate.
- New regression covers two UUIDs, quotas, replay, balance/stock transfers, provenance, clock and restart. Paper integration/client still pending. No new external art approved or integrated in this increment.

## Increment 0.4: tool gate and physical service route
- Taro workshop sign W01 at 37,66,107 is a separate destination. Virtual wrench uses canonical 2 CH/80 uses, one slot, one CH repair up to 40 uses; explicit bag equip. Surface CH/EL durations restored to 140/180 ticks, wrench reduces 10%; EL requires equipped usable wrench, wear committed with extraction. Quality remains standard; no native item model yet.
- Logistics career enabled. Cargo reserves real Nela stock and workshop budget, persists owner/stage/deadline/serial, requires pickup at market and delivery at W01, 20+5n wage and 6n material cost; cancellation/expiry returns escrow, no extra ordinary quota. Delivery can complete Mara introduction. This is virtual custody (not physical inventory item), and workshop processing/consumption is not ported, so finite demand can be exhausted. Distinct real-day quota and active clock. No public release.
- Standard retail prices restored to 10 CH / 28 EL; original sales grant trader XP, resales do not. Commercial procurement grants character XP. New logistics regression covers ownership, replay, escrow, restart and expiry. No new external models shipped.

## Increment 0.5: finite workshop production
- Mechanic is the fourth enabled career. One shared daily work order; reserve two CH, one EL and 14 credits, commit one kit and 65 nominal XP after 80 active ticks, with expiry/cancellation refund, ownership, no duplicate ordinary assignment. Trial allowed before the welcome claim, as in the historical design. One-kit orders only; R3 multi-kit contracts and talent bonuses remain absent.
- Taro buys one original component at 18 credits only when EL stock is below two (temporary direct procurement, not a full NPC logistics route). One kit per district day moves to Nela at 32 credits into a separate workshop service fund; this transfer is abstract, not a physical NPC trip. Night exports preserve stock floors, prioritize kits then EL/CH within the 120-credit external cap, and replenish the workshop operational budget by up to 120 toward 600, accounting for escrow. Export marker is written even for an empty night, eliminating repeated disk flushes. No market retail kit use yet.
- Industry is still finite and incomplete; no NPC autonomous production or repair-kit gameplay, workshop work orders require an actual resident. New pure regression covers exclusive order, material/cash conservation, delay, restart, settlement and profession XP. Live Paper server and vanilla-client tests remain required.
