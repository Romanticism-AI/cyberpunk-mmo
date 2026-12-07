# V17 — Cámara de Clasificación / Sumidero
Base V16: 111 required Minecraft tests and 76 Python tests passed. No live player data. V17 retains the external limits and historic public routes.

## Geography and lore
The western salvage district used to separate metals and electronics before transport to Fundición. After the collapse of the isolation and crushing equipment, the sorting hall was sealed. Uma works in the public yard, Vesta supervises the restoration, and Nadir appears inside only when the hall is commissioned. It is a distinct building, not a menu pretending to be a zone.

Tile t01_09 (-384..-321, 320..383). Hall X -378..-354, Z 326..348. Public sheltered yard, stationary storage modules, roof Y70, exhaust stack, internal equipment banks, green inspection glass and exposed industrial copper; central road X -352 and Z352 remain open. Single steel shutter at X -368..-366, Z348, Y65..69, full shell and roof. Exterior desk (-367,65,351); interior bench (-367,65,334). No secret access from surrounding streets, no arbitrary level restriction to the public yard. Geometry validator verifies initial closure and actual post-opening access. Runtime removes only 15 shutter blocks, never forces chunks.

## Mission: El metal que queda
Four distinct accounts with permanent professions; a single district-wide quest, no per-player replay.
1. Recolector R2 physically inspects with Vesta. No payout for clicking.
2. Logistics completes a real T2 SUMP manifest from Ciro, through the west scale, to Sumidero. Existing cargo and wage remain unchanged; no double reward.
3. Trader sells 4 original STANDARD CH T2 + 2 original STANDARD EL T2 to public project, 160 cr (4×22 + 2×36). Reject stolen, retail, lower-tier or wrong grade; consumption is atomic.
4. Mechanic R2 installs two real repair kits over 400 ticks (20 s at 20 TPS) at Vesta's staffed desk. Receives 145 cr (equivalent 110 cr kit retail + 35 cr labor). The completed public state opens the shutter. No extra kit production. Both public disbursements require 160 cr industrial reserve after existing reservations. Base industrial investment 305 cr plus existing regional manifest. No automatic cash grant to unlock it.

## After opening: work, not a loot chest
Nadir offers continuous processing at the staffed bench to recovery specialists N6/R2 with T2 precision hammer. 300 ticks, 6 durability per batch, 4 cr fee paid into existing industry budget, daily ordinary job quota and shared machine cap of three batches per active day. Interruptions or changed tool, position, shift, inputs or funds cancel without settlement. The player keeps processed physical items. No reward credits; the value is salvage quality and access to crafting materials.

| Input | Output | Purpose |
|---|---|---|
| 3 contaminated T2 CH | 2 standard T2 CH | recover unusable low-grade scrap |
| 3 contaminated T2 EL | 2 standard T2 EL | clean material for industry |
| 2 standard T2 CH | 1 selected T2 CH | compact higher grade for applicable recipes |
| 2 standard T2 EL | 1 selected T2 EL | selected electronics for advanced tools |
No tier escalation, no reverse recipe, no processing resold or stolen items. Selected conversion sacrifices total sale value; intended for crafting, not income. Decontamination recovers value from poor stock, after fee and wear. Future analysis should test actual contaminated-metal availability; the alpha should not add fictitious ore or lower resource rarity simply to feed the bench.

NPCs: Vesta desk -366/351 rest -363/351, Uma yard -373/356 rest -369/356, Nadir bench -366/334 rest -363/334 (after opening). Total 41 metropolitan identities. Geometry and profession/treasury tests added, native opening test executes the actual generated tile. Player movement, interaction timing and throughput still need real multiplayer playtest.

District Link publishes the current story stage and eligible treatment opportunities; /district metro sorting status|inspect|materials|install|clean_ch|clean_el|select_ch|select_el. Shift click at exterior desk chooses current stage. Internal mode is explicit to prevent unwanted material consumption. Public atlas and directory expose live stage, not fictional services.
