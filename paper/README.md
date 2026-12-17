# NEON DISTRICT Paper migration
Canonical target, incomplete implementation. Java 21 and Maven. Prepare shared domain sources without copying NeoForge API classes:
```sh
python prepare.py
mvn -B -ntp package
```
Map: target/district-01-paper.zip uses original vanilla constructors (no modded registry). Create fresh authenticated, whitelisted Paper 1.21.1 world named nd_paper, with void/flat below build height. Never reuse a modded save. Install datapack, load all required chunks within the preflight bounds, run the four guarded functions in order as an administrator in the Overworld: cyberspace_map:build, housing_build, frontier_build, urban_build. Verify physical geometry and no overwritten blocks. Stage the plugin, configure enabled and mandatory resource pack URL/hash, restart, /district bind. Bind checks selected landmarks and markers only, not full geometry equivalence. The existing lab pack is not production art; no public server until the real pack and feature parity are ready. Commands /district link and /cyberware open native private menus. No mod installation. Current runtime uses a virtual recovery inventory and partial MMO services; do not open this build to real players.

Civil cycle update: /district bag lists the authoritative virtual inventory. Services use a 06–18 active district clock (one game day = 24,000 active ticks), and Mara/Nela require physical presence at lodestone/copper markers. Recolector, Comerciante, Repartidor, Mecánico and Cocinero are enabled; the other two are gated. No physical custom item stack transfer, full survival or public play yet.

Taro W01 is at 37,66,107; his sign opens repair, transport delivery, component supply and mechanic work orders. The market is 42,65,75. Cargo and workshop orders are exclusive ordinary jobs with persistent escrow. No full production parity or public playtest yet.

Ivo's hay-block counter at 54,65,75 serves food/water, aid and cooking orders. /cyberware is read-only; C01 smithing table at 40,65,84 offers supported passive implants when stock exists. Admin may fabricate test stock from workshop materials. Resource quantities remain virtual. Live client validation required.

U01 ladder 90,65,121 binds fauna; bodies can be sold to Ivo, dynamic dung gathered with empty hand. U02 cauldron/filter/lab and two exposed composter plots are bound to utilities; buy a basic kit from Ivo, draw/filter water, use bag to drink, or plant and harvest beets. Alquimista is now enabled, Matasanos still gated. No public release.

All seven careers now have an initial implementation. Matasanos: complete two clinic practices, donate supported implants, treat a second present resident with /cyberware consent <doctor> <part> and /cyberware treat <patient> <token>. /cyberware revoke invalidates authorization. /cyberware scan uses installed eye_scrap. No live-client certification.

Vera's provisional reception is the lodestone at 30,65,60. Bind with all 16 authored unit chunks loaded to enumerate housing. Rent or renew at reception during work hours; use assigned barrel to open private 27-slot stash. No native items stored in barrels. Expired leases preserve account custody. No actual client validation.

Build the actual Paper resource pack with `python build_pack.py` from paper/. This downloads pinned MIT model/texture data only, checks every Git blob hash, and produces target/nd-paper-pack.zip plus target/nd-paper-pack.sha1. Use the matching SHA1 and privately hosted pack URL when enabling the test server. No automatic public distribution. Ivo's rat sale and kitchen job menus use the two imported 3D models; real client render QA still required.

Resident actors spawn only near admitted players and use native pathfinding; talk to Mara, Nela, Ivo, Taro, Vera or C01 in person. Service markers require staff present too. Rook transports one reserved workshop kit in the afternoon. Vera now serves at 15,65,81. Models remain native villagers; no visual or live route certification.

Urban terminal events at 50,65,16 (water), 50,65,184 (industry), -28,65,96 (food) use existing budgets and stock. Bind additionally checks original four perimeter gates; survival resident return and Militech infraction record enabled. Link shows available turns and standing. No complete faction or guard combat yet.

Four Militech checkpoint attendants are now included in the native roster (18 identities total). They are noncombat placeholders, stationed at the original gate controls. Physical restrictions remain in force. No custom character models yet.

Faction exchanges: Bronce at S02, Selene at Q01, Militech at four controls. Independent affinity and single affiliation; affiliation requires N8 and 60 reputation. Shared Folio 17 campaign: three distinct careers report at Nela/Taro/U02, register real services at Mara, relay 2 CH+1 EL through Nela/Taro/filter, then vote at Mara. S03/Q03 require completed pact and +30 respective reputation. Frontier markers must exist at bind. T3 and merit alternative not implemented yet.

Street equipment: visit Taro to commission one of three T1 models or fabricate virtual kinetic charges. `/district gear` to equip; `/district reload`, `/district fire` (initial POWER hunting in U01 only) and `/district effort`. Melee uses ordinary attack on managed rats while main hand is empty. All state persistent; no physical weapons, final external models or PvP yet. Q01 sells fictional effort cells produced from finite stock.

Advanced extraction: `/district recovery` shows tools and stock. Taro's advanced bench fabricates/repairs precision hammer, hydraulic shears, circuit extractor and sealed substrate corer. T2 U01 (72,58,112 / 88,58,112), T3 S03/Q03 require original levels/ranks and allied access. Stock is finite and replenished by actual industrial residue; Q03 substrate finite pending mutant ecology. No advanced commercial exchange yet.

U01 now supports native bats and collectable guano/carcasses; Q03 has hostile silverfish placeholders for mutant rats, authorized territory only. Use Taro's advanced bench to craft scoop (N6/R2) or sampler (N15/R3). Physical collection takes time and killer priority expires after 20 seconds. Models and live client QA pending.

Biological commerce: Ivo buys bat bodies/meat and processes premium skewers; Q01 purchases rare mutant samples with bounded research exports. U02 lab uses guano and graded condensed substrate for T2/T3 nutrient batches; exposed beet plots accept advanced serum or raw guano. Mature abandoned plots become public after one active district day. No custom mutant model or live route certification.

Nela offers separate T2 and T3 graded trade pages; purchased material remains retail but is valid for advanced industrial recipes. U02 buys graded filter medium only after collective calibration and actual demand. Housing stash supports all resource pages.

Mara now offers conditional emergency supply dispatches after a sustained critical deficit. One independent extraordinary job/real UTC day, delivery at corresponding urban terminal, one merit per actual settlement; N15 + 12 merits after collective pact allows frontier entry without faction alliance. Demand may disappear before delivery; cancel/expiry costs no quota. No combat contract system yet.

Taro's technology catalogue offers seven additional T2/T3 models with actual job-count gates and advanced material requirements. `/district fire` starts TECH charge then resolves on a second activation; SMART requires hands + cyberdeck, sustained visible target lock and RAM. Native hunting only; no player/civilian damage, no phase panels. Clinical neural parts require a qualified ripperdoc and real materials/treasury.

Mara's intervention board publishes finite faction disputes after the collective pact. N6 and known faction +12, no conflicting allegiance, one shared extraordinary quota. Combat against designated agent only in indicated street sector; rewards and rival standing persist. Husk is a provisional visual. No PvP or attacks on service NPCs.

Specialized mechanics unlock faction blueprints through real interventions and family familiarity. All 13 original logical chassis available subject to level, profession and blueprint. At Taro use `/district gearoffer <buyer> <id> <price>`, buyer `/district gearaccept <seller> <token>`, or `/district gearrevoke`. Model must be unloaded/desequipped; both players present. The gear menu unloads ammo and shows IDs. Final models and real-client testing pending.

Territorial hostility and active opposing intervention now override merit permits. Mara offers actual restitution (12 cr + 2 original CH + 1 original EL, +6 capped goodwill) for hostile residents, without XP or history reset. Authored incident station cells checked at package time and server bind.

`/district talents` opens five attributes and 28 effective talents with separate point budgets. SMART now requires Enlace inteligente plus cyberdeck and hands; `/district signal` and `/district reboot` spend RAM with proper unlocked prerequisites. Only implemented effects are selectable; no respec yet.

Clinic now supports all 12 original clinical parts. Advanced treatment requires a second accredited R4 ripperdoc with clinical precision, patient consent, actual stock and original profession/faction eligibility. Replacement is atomic. `/cyberware pulse <id>` activates installed advanced ability in valid context and uses shared persistent cooldown and hunger. Clinical professional perks available at C01.

All seven career trees now have separate rank-earned points. `/district profession` or the career card in District Link opens the tree. Chemical batches use actual double inputs/wages, trader lots require rank 4, cook precision prepares existing fresh stock for pay. Flour/pizza and fortified grain effects remain pending.

U02 uses all four original plots and the mill: exposed or protected cultivation, grain/beet seeds, serum and physical rat raids on mature exposed crops. Mill preserves grade; Ivo purchases flour and trained cooks prepare pizza with actual protein and flour. Protected plots require trained R2 chemist. No visual crop models yet.

C02 Trauma Team terminal at 53/84: 24-hour evacuation, optional 30 cr/3-active-day one-rescue coverage, bounded debt, injury care, actual medical stock, no hunger/thirst reset. Death releases outstanding orders and restores reserved goods; pending arrival persists across restart. Native health and respawn must be playtested.

Taro's firmware bench offers serviceable chassis tier upgrades and six permanent technology modules, requiring mechanics, actual graded input, familiarity and level. Modules and quality transfer with the item via consensual sale; no duplicated metadata.

Civic garden 59/78 supplies emergency meals through Ada's physical Nela→garden→Ivo route. Four civilian lunch visits consume actual rations. All five plots show native display growth, while the ledger remains authoritative. Live pathing/display tests pending.

Current status (3.3): `prepare.py` runs an authored-cell connectivity audit covering surface, ladders, all 27 resident home/work pairs, housing and critical waypoints. Faction patrols travel on native paths; after half of an unclaimed incident, two present patrols may resolve the shipment after a witnessed standoff, with actual stock and budget effects. No NPC tactical combat simulation or live verification. Earlier notes are historical; latest increments supersede them.

Increment 3.4: autonomous territorial engagement uses all six non-service faction actors, two waves of reinforcements per side and 100+600 continuously observed ticks. Actual arrivals and line of sight contribute to escort/interception pressure; ties favor escort. Settlement changes actual stock and budget once, with no resident reward. Interrupted/unclaimed encounters can expire without settlement. Swing animations are provisional; native damage and tactical AI are not implemented. All twelve stations are checked at bind and geometry audit. Live multiplayer/client QA pending.

Increment 3.5: original stylized cuboid art for all 13 logical equipment chassis and 7 recovery tools (including the basic wrench); all displayed in relevant catalogue and equipment menus, with unavailable status retained. 22 total custom-model IDs including the two previously imported MIT food-service props. Reproducible pack build cross-checks Java identifiers and domain enums. No physical held items, armor, entity skins or client render certification. Replace the test pack with the newly generated ZIP and SHA1 together.

Increment 3.6: successful Paper QA now assembles a hash-verified closed-alpha candidate and uploads the plugin, authored map, pack, SHA1, SHA256 manifest and installation/acceptance instructions as one GitHub Actions artifact (14-day retention). Plugin stays disabled by default; no server, hosting or live validation is implied.

Increment 3.7: the server projects equipped weapon, basic wrench and advanced tool into hotbar slots 1–3 only when empty or already a tagged projection. Models support first and third person. Clic derecho al aire/F activates ranged gear, sneak reloads; empty-hand and command fallback retained. Tagged carriers do not prove ownership or grant native damage, are blocked from inventory transfer/drop/crafting, and are purged on lifecycle changes. Actual client rendering, interaction and exploit QA remain mandatory.

Increment 3.8: six original fauna/resource models (living rat, mutant, dung, guano, bat corpse, mutant corpse). Invisible native rabbit/silverfish retain movement, hitboxes and ledger combat, while nonpersistent ItemDisplays follow at two-tick intervals. Native bat visuals preserved for flying animation. Model movement, orientation and hitbox alignment require live client validation. Pack now has 28 IDs; install ZIP and SHA1 together.

Increment 3.9: territorial incidents now simulate individual NPC vitality, finite magazines/reserves, reload intervals, pairwise LOS and simultaneous hits. Present actors display registered faction equipment and hit feedback; incapacitated actors cease attacks. After settlement their injuries persist for 2400 active ticks and they return home. No vanilla damage, loot, or player rewards; no tactical cover or real NPC-vs-player combat. Live scene QA pending.

Increment 4.0: all 27 residents have original role-specific humanoid models, idle and two stepping poses (81 additional model IDs). Native villagers remain the movement/interaction authority; transient body and label displays track them at two-tick intervals and clean up on despawn. This is stylized pose swapping, not skeletal animation. Pack now has 109 IDs. Actual orientation, scale, name labels, held NPC equipment and performance require client QA.

Increment 4.1: recurring post-pact industrial cooperation. At Drenaje Sur's existing terminal (12–17), a collector/trader sells 2 original CH + 1 original EL for 30 cr; workshop budget also reserves 14 cr assembly wages. After 120 active ticks a separate R2 mechanic can assemble the sealed lot at Taro during his shift, creating one real workshop kit. Each participant uses one ordinary quota; one project completion per district day, one contribution per real day, only when demand/capacity/funding support it. Paid materials and escrow persist if no mechanic arrives. No new currency or free kit.

Increment 4.2: District Link navigation menu (/district route) offers 21 public landmarks, private session-only boss bar with cardinal bearing, distance in a straight line and explicit U01 floor transition hints. /district untrack clears it. No teleportation, quest automation or collision-free path claim; gated T3 zones remain undisclosed by this menu.

Increment 4.3: the cooperative lot is now transported by Rook, using the actual Drenaje Sur→workshop route. Existing ordinary kit deliveries take precedence; the civic lot remains sealed while awaiting pickup. The two transit stages are persisted; after witnessed delivery, 120 active ticks prepare the lot for assembly. No instant remote assembly. Native paths and offscreen behavior require client QA.

Increment 4.4: eight original recovery props for T1–T3 scrap/electronics, T3 substrate and depleted tray; public read-only status displays for nine T1 and five advanced deposits near admitted residents. Original marker and authoritative extraction checks unchanged. Wall-clock cooldown shown in seconds, advanced pool quantity shown; no claim that depleted industrial stock regenerates automatically. 117 model IDs. Live visibility and clearance QA pending.

Increment 4.5: twelve original implant models in clinic/profile; seven exterior parts project temporary third-person attachments only when another admitted resident is nearby. Internal cyberware stays internal, with successful pulse color feedback. No armor or inventory slot replacement, no extra gameplay stats. 129 pack IDs. Position/animation, armor overlap and performance need real-client QA; owner cannot see own exterior overlays even in third-person.

Advanced recovery: optional three timed precision inputs on the same deposit, using existing reserved work and tool validation. Timing can shift the quality roll up to 18 points, never quantity, eligibility or stock. Missed inputs retain baseline yield. T3 windows narrower. Live latency/UX testing required.

Precision correction: preserve timing state through WORK_BURST, reduce (not increase) the grade roll by 6 per hit because lower rolls are better. Early/late input consumes the nearest announced opportunity; feedback every two ticks. No change to baseline on misses.

Mechanic diagnostics: optional three-stage inspection after a real reserved assembly order is ready, using randomized-by-order mechanical/electrical/final diagnostic choices. Each stage is persisted and cannot be retried; up to 24 additional professional XP only on successful settlement, still subject to professional caps. Standard kit count, wage and material escrow unchanged. Cancellation discards pending inspection. No graded kit or real-world repair guidance.

Weapon assembly confirmation: both workshop catalogs display the exact currently selected input lots, including original/retail and advanced material grades, and the agreed fee before completion. The ledger refuses a stale consumption quote; reopening refreshes it. Current canonical material selection is automatic, not manual lot selection.

Weapon finish: a permanent independent Standard/Selected/Superior grade, calculated from actual consumed T2/T3 lots and mechanic rank (R3/R5). Optional premium plan replaces already selected advanced units with higher grade of the same family/tier; both previews retain exact lot confirmation. Selected/Superior save 1/2 effort per action, minimum 5; no damage/tier inflation. Non-mechanic commissions and legacy items standard. Finish persists on exchange and tuning.

Manual weapon lot selector: mechanics can edit both material families unit by unit, including original/retail T1 and T2/T3 grades. Draft stays in the current menu, no reservations until settlement. Exact required totals, minimum advanced/selected counts, holdings and capacity checked on final confirmation. Economy and premium shortcuts remain. No change to tier requirements.

Qualified self-fabrication now earns professional XP at actual successful weapon settlement (30 × base tier + 8 × finish bonus + existing specialization). First craft per chassis full nominal, subsequent half; canonical daily soft cap, tier attenuation and maximum still apply. Commissioning by NPC does not earn it, no ordinary job or currency reward. Genuine self-fabrication can prove the mechanic career in the collective campaign. Held weapon projection shows its finish.

Restored physical sanitation jobs at the existing market and municipal bins: bounded daily market waste, resolved faction incident source, market treasury funds exact escrow, exclusive recovery claim, per-unit paid cleanup, partial cancellation/reassignment and persistent remaining units. Rank 1/3; one market scrap salvage per source. No incident cargo duplication. /district missions and existing NPC menus; live composter/render tests pending.

Sanitation correction: standard scrap is a base material, not an extra inventory key; its salvage uses the same slot capacity calculation and atomic ledger update.

Post-pact water maintenance cooperation: original T3 substrate purchased at a furnished Aduana Este depot (139,65,128), R2 logistics takes exclusive custody, inspects the seal at Las Agujas water terminal (sneak-interact), delivers at U02, R3 accredited chemist installs finite filter charges. Existing utility budget funds material price and 8/10 wages, ordinary quotas for paid stages; two-active-day custody expiry returns sealed lot. Direct U02 media remains available, so a delivered project waits for existing charges to expire. No free water. New world build required for depot marker.

Territorial opponent replaces unrestricted native husk attack goals with scripted faction encounter phases: visible warning, melee reach or pulse range, recovery and finite per-magazine reload. Only actual reserved claimant is eligible, line of sight and distance checked again on strike, Trauma grace respected. Native actor health remains ledger-backed; tactical state resets on unload, no fresh health/reward. Two original faction agent silhouettes, six poses, and separate weapon projections for agents and patrols. Pack 135 model IDs. Visual alignment and combat timings remain live QA items.

Closed-alpha physical gate: whitelist required at startup and while bound. With all 224 district chunks loaded, admin /district audit captures immutable snapshots and asynchronously computes conservative connected floor/ladder graph, 30,000 surface cells, resident home/work points, all 16 housing entrances and public destinations. Then /district bind requires a successful snapshot and strict marker, housing and role checks. Admin block placement/break invalidates the audit. No pathfinding/client certification; re-audit after any console edit and restart. No permanent chunk tickets.

Urban interiors retrofit: Blue Line Water Office (50,65,26) with public archive/control/maintenance levels, Foundry Dispatch (85,65,159) with sorting bays and Rook pickup (84,65,160), The Night Kitchen (-12,65,73) with intake, prep and seating. Existing service, priority and cooperation rules operate at the new physical locations; former street markers only guide players. Static and runtime graph check each approach and Blue Line upper floors. New map required; no duplicate service payouts.
