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

Blackwater Works expands Q03 from a micro-colony to two connected containment galleries beneath the eastern road. The existing eight mutant slots are redistributed (no extra population); cell encoding remains compatible. After pact and authorization, district-wide operation once per active day: actual deaths in each habitat (two unique slots each), at least two distinct contributors, accredited R3 chemist seals control with one T2 serum. 18 credits from chemical treasury, one ordinary quota, actual bottle return and 5 active minutes of suppressed regeneration for cleared slots. First counted kill per participant grants one merit and bounded faction standing. No duplicate native loot, no additional instance or invented boss. New map and live traversal/combat QA required.

Public route navigation now searches the last successful physical map snapshot, respects current faction/housing access, tracks the actual cell path and recalculates on deviation. Only one bounded asynchronous route search at once; no chunk loads, no teleport. Restricted destinations omitted; when no certified route is available, label explicitly shows approximate bearing. Geometry remains a conservative cell model, not native collision or live route certification.

Operational venue staff: Edda Vale (water 06–10), Kellan Moss (industrial 12–17), Juno Sable (food 18–23), Oren Pike (customs 06–18). Each has authored accommodation, work position, preparation and closing schedules, protected native actor and three original outfit poses. Regular deliveries require staffed counters, emergency water and reserved priority contracts retain unattended deposit; customs purchase/pickup and Rook pickup require relevant staff. Blue Line upper-floor lecterns display live campaign, supply and filter records. 31 residents, 147 model IDs; static connectivity and domain schedules checked, actual pathfinding/client visuals pending.

Original material sprite set: all 64 virtual inventory/stash keys have stable custom model IDs 727001–727064, individually authored family silhouettes and grade/tier/retail corner indicators. Applied in the bag, full inventory, stash, material draft, basic/advanced markets and recovery catalog. Transparent 32×32 PNGs generated reproducibly from editable 16px drawing code. No item authority or economic change. Pack 211 model IDs; actual Minecraft GUI visual review pending.

BW-03 final encounter: shared stationary scrubber organism, 120 VIT, two threshold shields at 80/40 VIT, two different accounts must operate opposite valves within 12 active seconds. At least two admitted non-grace residents in the chamber to damage; actual kill quotas gate activation and neutralization gates serum settlement. Fixed warning circles alternate spore and sweep, faster after second shield, cover and leaving area avoid impact; ledger health and valve state survive unload. Three original boss visual states. No native drops or extra payout; original funded seal reward remains. 214 model IDs. Balance provisional, live test required.

BW-03 now escrows 42 credits from chemical funds at operation start (18 seal wage, 24 shared combat pool). Actual effective damage and both operators of each successful valve pair contribute points; proportional largest-remainder split is atomic with the final serum settlement, including offline contributors. No repeated payout or reserve on insufficient funds. Expiry refunds the full unpaid escrow, and other chemical revenue checks preserve refund headroom. Rewards provisional pending multiplayer economy telemetry.

Blackwater combat progression: effective damage recorded by logical weapon family, one daily mastery award to the dominant family only if it dealt >=20 VIT, at successful seal. Non-sealing participants gain up to 100 nominal T3 practice XP under existing daily cap. No XP/mastery from shield hits, failed valve windows or expired operation. The separate intervention reputation for restricted blueprints remains unchanged.

Resident journal (/district journal or District Link book): canonical XP-to-next-level/rank, UTC quotas and full-rate thresholds, tier milestones, campaign and territorial permission explanations, active cargo/kit/fabrication/emergency/kitchen/chemical jobs, cooperative project progress and family mastery. Public route links use audited path policy; no remote settlement or artificial quest rewards. Existing long-term XP curve unchanged until live balance data.

Clinical progression correction: real basic stock supply now pays 36 cr (2 original CH + 1 original EL, NPC bid opportunity 30 cr; 6 cr margin) from available clinic cash and gives 40 nominal professional XP. Neural/advanced supply grants 60/90 nominal XP by tier, only with actual stock/material transfer. Neural cooperative operators require N6/R2 or N12/R3, paid surgery grants tier-correct 64/80 nominal XP plus specialization; advanced remains R4 accredited. Logistics lots >=4 now grant professional T2 XP as already used for character XP. No change to original global XP curve or stock caps. Values provisional; clinical demand and cash must be tested with players.

Relay Commons: new municipal telecom sector x86..127 z31..63, with exchange hall, independent switch cabin, multi-floor antenna tower and sheltered public dispatch board. Mechanic R2 supplies original CH+EL (30 cr); Logistics R2 tests cabin and roof in order (10 cr, same courier), before one active-day deadline. Both consume ordinary quota on paid completion; power lasts two active days, lights and actual read-only market/service data respond. No remote transactions or generated loot. Requires Network campaign stage. Four physical terminals and routes audited. Live architectural and visual review pending.

Relay test A now holds a 90 active-second courier lease, capped by the project deadline. Expired leases can be reclaimed by another eligible courier without consuming new parts or paying a second salary. The original courier token and stale pages cannot finish B after reassignment. Powered dispatch board links to actual public service routes, still read-only.

District Atlas: 12 physically audited points of interest, visible continuous presence for 40 active ticks (2 s), same-floor radius 2, admission and territorial authorization. One-time tier-adjusted character XP (12–25 nominal), no money, materials, profession XP or repeated discovery farming. Permanent records persist through reconnect, while observation resets on interruption. Atlas via journal reveals context and public destination navigation.

Offline construction atlas: prepare.py exports target/district-atlas.html from the same four-layer resolved block array and audited reachability graph. Eight views (roof, street, four upper floors, sewer, deep), actual material and coordinates, pan/zoom, destination search and optional walkability overlay. The package manifest hashes the atlas and validates source revision, row widths and layers. This is an inspection tool, not a Minecraft texture render or client proof.

Cooperative biofilter maintenance no longer requires waiting for an empty active cartridge. One purchased and physically delivered T3 medium may be installed as a standby cartridge; active charges are preserved and the next actual filtration that exhausts them activates the standby atomically. Normal media purchases and new projects cannot add another standby. Existing normal supply remains available before cooperative installation, and no charges are created without paid material. Persistent grade and funded wages survive restart.

Collective campaign guide in District Link now reports the actual stage-specific actions available to each career, professional work proof, already contributed career/site and physical destination. The single calibration shipment can be returned at Nela without losing parts; custody expires after three active minutes and retains the original distinct-career requirement. No automatic progression or simulated player.

Surface resident routes now use the successful physical geometry snapshot to find bounded, public, same-floor paths and feed the native navigator short segments, preserving corners. One asynchronous search at a time, per-role cache, no forced chunk load, no teleport or economic completion at intermediate waypoints. Direct native navigation remains the fallback when no graph route exists. Upper-floor routines retain native navigation. Actual pathing and tick performance require live QA.

Map binding also audits a separate public street component: each surface resident home/work and physical custody endpoint must be accessible at Y65 without entering S03 or relying on ladders and upper-floor detours. The original multilevel player audit remains separate.

Blackwater wildlife combat: mutant native goals are removed; managed movement pursues visible authorized residents within a seven-block home tether, same floor and original gallery. Two-second fixed-area bite warning, 2.2-block radius, four nominal damage, three-second recovery. Native attacks are rejected, only the explicit managed impact can hurt an eligible resident. Leaving the circle/cover avoids damage; displacement or interrupted ticks cancel the warning. Durable population, health and corpse rules unchanged. Values provisional pending multiplayer playtest.

Fauna hunting now records effective damage per persistent animal generation. On actual death a fixed nominal practice pool (4 bat / 16 mutant) is allocated by health share only to participants dealing at least 25%, subject to the existing daily cap and tier attenuation. Corpse priority goes to highest effective damage, not last hit, for the original 20 seconds. No added material or credit rewards, and extraction profession XP remains separate. Group transaction includes death, corpse and practice; restart/overkill/duplicate tests. Blackwater kill proof still requires actual qualified kills.

Q03 now contains two complementary mutant phenotypes, not extra population: four western Mordedores with a 2-second orange melee warning and four eastern Portaesporas with a 3-second green fixed target-area spore cloud, trigger range 5, radius 1.8, 3 nominal damage, 4-second recovery. Spores stop at cover, remain at the original warned location, and cannot leave their habitat. Original spore-sac geometry distinguishes the variant. Both share original population and corpse ledger, 215 model IDs. Balance and art need client playtest.

Field guide in resident journal: five public fauna/encounter records with original models, habitat, nominal vitality, attack and recovery details. Persistent encounter counters are committed in the actual rat kill, qualifying bat/mutant damage settlement, or successful BW-03 seal, without extra XP, credits or loot. Routes obey territory policy. Counts capped at 10,000; pre-existing kills are not fabricated.

First-session onboarding: /district start (or District Link, First Steps) shows the actual welcome stage and physical route. New ledgers start at 06:00; existing worlds retain their clock. Careers require explicit local confirmation; full initial bag can claim its extension; surplus welcome scrap at a saturated market is consumed in municipal repairs without payout or stock duplication. Client UX remains to be tested.

Physical disposal: sneak-right-click either existing public waste bin with empty hand. Select an exact original/retail material and explicitly confirm one or up to 64 units. The transaction is an irreversible sink with no currency, XP, extra waste, or contract progress. Completed sanitation contracts now immediately release the claim in the same final wage transaction; legacy paid claims clear on monitor. Tests cover restart, stale confirmation, account isolation, and no economic reward. Client interaction remains pending.

Authorization parity: live interaction admission, block target visibility and navigation use the same position policy for private housing and territorial access. A resident temporarily outside authorized space cannot mutate the ledger while waiting for physical security return; recovery still operates via base admission. Forced private/territorial returns revoke transient equipment and clinical offers. Domain checks cover exact border coordinates, all 16 housing entrances and room targets, separate permissions and nonfinite coordinates. Live return and interaction timing remain pending.

Ledger scaling: positive account fields are indexed at load and updated only after successful durable commits; periodic needs writes are grouped by up to 400 residents, preserving all hunger/thirst formulas. Individual consumption and logout still flush their own outstanding time before settlement. Tests exercise 100 accounts, group/pair/timed writes, failed atomic replacement, restart and invalid ledger detection. Full snapshot fsync remains synchronous; live TPS measurement pending.

Dedicated admission now fails closed even if initialization is disabled or rejects configuration. Non-admin login requires an active audited world and whitelist. Mandatory pack pending state permits looking but not movement, times out after 120 seconds, and rejects failed/declined/discarded packs. The audited spawn uses radius zero. Admins can repair the dedicated world; their normal gameplay still requires the same ledger/pack admission. Real client login remains untested.

Direct resident material commerce: after claiming the welcome backpack, meet at Nela's public market counter (even outside NPC shift). /district tradeoffer <player> <material_id> <quantity> <total_price>; /district trade opens exact-price/lot acceptance and decline; /district traderevoke cancels outgoing. The full inventory shows canonical IDs. One outgoing offer per seller, eight incoming per buyer, 60 active seconds. No XP, fee, NPC stock effect, money creation or automatic reservation. Exact origin/retail/grade and both balances, inventory capacity and presence checked at settlement. Offers disappear on restart, death, leaving the market or maintenance. Live multiplayer UI pending.

The resident market additionally supports complete menu-only offer creation: nearby buyer selector, exact carried-lot selection, quantity and total price adjustment, and reviewed quote submission. Commands remain optional. No offer from a stale preview; sending does not reserve assets.

District work board: /district missions and District Link show live cargo, kit, kitchen, chemistry, procurement, urban turn, shortage, sanitation and campaign opportunities. Active custody first, then ledger-ready offers, then preparation and closed shifts. Read-only; all physical service checks and settlements remain unchanged. Fresh-district integration exercises all seven careers from empty disk via domain operations, not fixture grants. No client certification.

Neural T2/T3 and advanced implant installation requires a distinct qualified resident, matching the displayed clinical policy. Basic NPC surgery and paid removal remain available. Advanced/neural menu selects a physically present qualified operator, revalidates the exact price/stock/profile, and sends clickable explicit treatment/revoke actions; no new payment path. Regression rejects NPC neural bypass and stale consent. Client verification remains pending.

API integration checks: Maven runs MockBukkit 4.0.0 (Paper API 1.21.1) and JUnit, separately from the offline domain suites. Tests load the real plugin in a mock server, dispatch actual Bukkit event objects and verify construction admission, upstream whitelist rejection, admin repair access, and district-scoped physical protection. The CI rejects skipped API tests. This is not a real Minecraft server or client; isolated headless acceptance remains separate.

Survival balance / takeaway service: hunger now accrues one additional second per sprint second (thirst still two). One standard ration restores 4 hunger, relief and vegetables remain 2, pizza 7, fresh plate 10. A sealed takeaway ration costs 6 cr from actual central/night stock, consumes one carried resource slot, and is eaten from the bag for the same 4 hunger. Direct purchase stops at two carried portions and leaves the last two local servings for walk-in meals. It uses the existing staffed service and normal trade/stash rules, no additional XP or stock. All values provisional for multiplayer balancing.

Demand response: U02 starts with 32 raw water draws per active day. At 20 actual draws, 06–23, a mechanic can install one replacement at the existing biofilter control using two original scrap and one original component; the utility account pays 40 cr and the job uses an ordinary quota. The auxiliary intake adds 24 stagnant-water draws until local midnight; filtration, bottle and monetary costs remain. No auto-scaling to online count. Staffed day/night kitchens also expose an independent prep bench: a cook can convert two personal rat bodies and 2 cr sanitation/heat fee into two sealed carried portions, with 600 active ticks between batches per site. No public stock used, no wage or XP, no quota; actual peer trade and inventory space determine commercial throughput. Direct takeaway reserve/cap remains. The bench is represented by the existing service interaction, not a newly modeled physical machine.

Pressure regression: 6 and 12 residents with identical initial purchasing-power fixtures over three active days (same real UTC quota). Six with original staffing and twelve with added mechanic/cooks/hunters can maintain needs through actual settlements; twelve with only baseline capacity run out. After paid ordinary jobs are exhausted or the utility can only cover materials, the same auxiliary repair reimburses original NPC bid value only (2 CH + 1 EL), without XP, profession progression, campaign proof or a job count. This avoids a mandatory water collapse merely from active-day rollover. The total intake and material demand remain globally bounded. Physical travel, player income sustainability and client visuals are not certified by these tests.

New-resident stability: Mara's two-original-CH favor fills the market's civic buffer only up to twelve units; all remaining donations become public repairs, not sale inventory. U02 can rework one original metal offcut into a reusable empty container when a claimed resident carries no bottle or water, allowing the reuse loop without depending on scarce seed kits. Every four successfully treated bottles generate one sealed filtration residue batch (twelve total buffered/carrying); U02 pays 8 cr once per resident per active day to move an actual batch to the existing municipal refuse container (33,65,102). Reserve protects 60 cr for maintenance, up to three carriers, 30 active seconds minimum travel and five active minutes custody. Pickup escrows the wage; expiry/death/return releases the material and exact budget. No ordinary quota, XP, free resources or new currency. The existing municipal container is reused as disposal point, physical traversal and art remain acceptance tasks.

Surplus commerce: if Nela holds at least 22 CH, one claimed logistics worker can take exactly eight existing units in sealed custody (06–15:36), then travel to the staffed customs depot at Aduana Este. On actual handoff, the external buyer pays the normal eight-unit bid into the market and a separate 12 cr freight wage; no XP or ordinary quota. A 45 active second minimum transit and closing/expiry limit apply. Stock remains reserved against market capacity until delivery, and return/death/expiry restores the same lot without payment. This relieves saturation through an actual bounded shipment, not a larger automatic daily currency grant.

- **Private blended rations:** Ivo and the Night Kitchen also accept two original rat bodies and two beets of the same grade (lowest available grade first), plus 2 cr in actual bench fees, for four player-owned packed rations. The basic two-body recipe remains available. Both recipes share the same 30-second bench cooldown. No municipal stock, XP, ordinary quota, or wage enters the exchange; player trades use the existing material exchange. Rates are provisional until multiplayer balance testing.

- **Utility cash circulation:** disposal pays 8 cr normally or 12 cr when the live utility account holds at least 120 cr. Every accepted wage remains locked in escrow, including older 8-cr custody records. No price cut, extra resource generation, or additional disposal entitlement. The zero-grant four-day baseline on `c80a99b` improved food misses 119 → 2, water misses 148 → 61, residents ending below 4 cr 5 → 2; the next diagnostic distinguishes water affordability and exhaustion of available draws (overlapping counters).

- **Demand-driven pump parts:** once 16 water draws are observed, a recovery worker or trader may sell 2 original scrap and 1 original electronic component directly to U02 for 30 cr. The utility account reserves another 10 cr for the mechanic, one sealed kit at a time. At 20 draws, the mechanic installs the public kit (rather than paying personally); 24 additional raw-water draws become available, not purified water. Quotas and XP still apply only to ordinary jobs. The funded kit survives restarts and cannot be resold or refunded. A personal-material repair remains available as a fallback.

- **Liquidity fallback:** a resident with insufficient credits may exchange one original scrap (normal bid 6 cr) and one raw-water bottle at U02 for one filtered bottle, at most twice per active district day. The metal is consumed in maintenance, the regular filter cycle/residue still occurs, and no credits or XP are granted. Cash remains the less expensive option; raw water and pump capacity remain finite.

### Earned-resident resilience checkpoint

The controlled four-active-day scenario uses 12 accounts starting with zero wallet credits, staggered actual onboarding, shared recovery cooldowns, real trades, public contracts, private kitchens and cultivation. It does not certify human play, pathfinding, combat time, simultaneous client load or larger population balance. In this fixture the observed change from `bd5b983` to `58e0943` is:

| Metric | Initial diagnostic | Revised |
|---|---:|---:|
| Unmet food attempts | 119 | 0 |
| Unmet water attempts | 148 | 0 |
| Lowest observed hunger / thirst (of 20) | 0 / 0 | 13 / 13 |
| Residents ending below 4 cr | 5 | 0 |
| Pump repairs | 3 | 4 |
| Final resident cash | 218 | 313 |
| Actual private rations produced | 52 | 76 |

Revised: 4 freight invoices, 3 publicly procured pump kits, 6 material-for-filter exchanges, 11 blended batches, 328 cr actual utility disposal wages, 304 cr remaining utility cash. The regression now enforces no unsuccessful food/water attempts, floor of 12 on both needs, four pump services, and no resident below 4 cr under this exact scenario. Rates and playability remain provisional pending a live multiplayer alpha.

Evidence: [initial diagnostic CI](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50203002197), [revised CI](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50205649832).


### Pressure checkpoint — 24 earned residents

A second scenario doubles the preceding occupation cohort, not the number of public resource sites: six scrap points, three electronic points, ten rat habitats and two public plots remain shared. The four-active-day run starts with empty accounts, staggered authentic onboarding, and no balance fixture grants. Its pressure metrics count failed service attempts (not deaths or unique residents), and need floors are on the domain's 0–20 scale.

- Pump: up to four demand-funded auxiliary cycles per active day (32+4×24 raw draws). After the first, a new kit requires both observed consumption by at least 14 distinct claimed residents and incremental actual draw thresholds; each consumes two original CH and one EL. One kit escrow at a time. No online-count scaling or free purified water.
- Shared competition: simultaneous 24-account races for the last viable draw, market space, rat generation, public kit supply and pump repair, exactly one success per contested case, with persisted state checked.
- Ration commerce: cooks and traders may supply two real packed portions for 10 cr from an actual pantry budget at low stock; a cash-poor resident may exchange a genuine CH for an existing meal, at most twice per active day shared across sites. No new portions or XP.
- Freight: a second distinct courier may export another existing eight-unit lot only if CH stock recovers to at least 26; separate external payment, existing expiry/custody.
- Filtration: an accredited chemist can staff the existing U02 service for five active minutes, up to twelve genuine paid filters, one remunerated shift per active day. Each qualifying payment shares 1 cr with the physically present operator when reserves permit, no self-payment or barter commission.
- Night distribution: the sealed municipal shipment pays its existing 6 cr even when the ordinary progression quota is exhausted; no additional XP, job count, merit or profession credit. Concurrent incompatible custody is rejected, and the lot and wage remain bounded by the normal municipal stock and escrow.

| Four-active-day metric | Initial 24-account pressure | Revised observed |
|---|---:|---:|
| Unmet food attempts | 553 | 2 |
| Unmet water attempts | 1189 | 7 |
| Lowest hunger / thirst (of 20) | 0 / 0 | 12 / 11 |
| Funded or personal pump services | 4 | 15 |
| Freight invoices | — | 8 |
| Residents ending below 4 cr | 2* | 7 |
| Private food portions | 104 | 226 |
| Private/public food purchased into pantry (portions) | — | 44 |
| Filter operator commissions | — | 184 cr |

*The initial wallets cannot be compared as a success metric: most needs failed because the pump had no available draws, so many residents could not spend on drinking. Revised resident liquidity still remains uneven (7/24 under 4 cr); this is an outstanding balance and occupational-income issue, not certification of 24-player readiness. These service and economic tests are not a load test with actual clients, do not measure travel/latency, and do not supersede live closed-alpha acceptance. The tested cohort is deterministic. The established 12-resident zero-miss regression remains unchanged.

Evidence: [initial pressure CI](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50207619342), [latest observed scenario output](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50210375993) (scenario passed; a separate board custody fixture required correction in the following commit).


### Occupational liquidity and upper-bound probe

The second actual saturated-market shipment carries a separately accepted external freight fee of **18 cr** (first shipment remains 12 cr). Its accepted rate is persisted in custody; legacy lots without that field retain 12 cr. The same eight genuine CH, one in-flight lot, distinct courier, maximum two daily invoices, minimum transit, staffed delivery and expiry/return protection apply. Returned lots do not pay, and quoted wage cannot be changed by the player. No salary is granted just for profession or presence.

Final four-active-day domain observations on `d9afcbf4`:

| Metric | 12 established | 24 pressure | 36 ceiling diagnostic |
|---|---:|---:|---:|
| Unmet food attempts | 0 | 2 | 422 |
| Unmet water attempts | 0 | 7 | 317 |
| No available raw draw (subset) | 0 | 5 | 301 |
| Lowest hunger / thirst (of 20) | 13 / 13 | 12 / 11 | 0 / 0 |
| Residents below 4 cr | 0 | 6 | 3* |
| Actual pump services | 4 | 15 | 16 |
| Actual freight invoices | 4 | 8 | 8 |
| Freight wages | 48 | 120 | 120 |
| Filter operator wages | n/a | 184 | 266 |

*The 36-resident wallet distribution is distorted by unsuccessful purchase attempts; a lower count below 4 cr is not improvement when survival fails. Four active days with 36 residents used the same sites and recipes, not scaled resources. The run remains a diagnostic, enforcing resource conservation rather than any survival pass. The 24-resident regression enforces at most 10 food and 20 water failures, at most 10 unavailable draws, need floors of 10, two invoices per day, at least 12 pump services, active food commerce and filtration wage circulation, and at most 8 low wallets.

24-resident occupational ending wallets:

| Career | Residents | Credits before second freight premium | Credits after | Below 4 cr after |
|---|---:|---:|---:|---:|
| Recovery | 6 | 656 | 668 | 0 |
| Logistics | 2 | 2 | 14 | 1 |
| Trader | 2 | 4 | 4 | 1 |
| Cook | 8 | 52 | 56 | 4 |
| Mechanic | 2 | 80 | 80 | 0 |
| Chemist | 4 | 45 | 51 | 0 |

This cohort contains six careers, not the clinical specialty; it is not a comprehensive seven-career employment certification. The large share held by recovery workers and low cash among cooks/traders still requires work on actual demand and occupational throughput. For 36, 370 food failures were no-stock and 301 water failures were no-draw; new capacity should have explicit world locations, resource flow, labor and travel rather than arbitrary higher capacity or grants. Client travel, visual verification, performance and adversarial real-player behavior remain separate acceptance tasks.

Evidence: [36 diagnostic before wage tuning](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50303608839), [final 89-suite QA and packaged candidate](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50303896961). Artifact `nd-paper-closed-alpha-d9afcbf43f983e378f50dc5d0777c1594faa1787`.


### South industrial runoff catchment

The western Drenaje Sur shed now contains a physically separate raw-water capture basin, public draw terminal (20,65,199) and approach (20,65,200). The source only opens service orders after 26 distinct claimed cistern customers and 28 actual primary draws that active day. Traders or recovery workers sell two genuine CH for the normal bid (12 cr); the utility account reserves 8 cr for a different mechanic and keeps at least 40 cr for primary repairs. After the screen preparation delay (600 active ticks), the mechanic clears one bounded 32-draw batch at the basin, at most three batches per day; subsequent screen preparation requires no more than sixteen draws left and installation requires at most twelve. Raw bottles still require U02 treatment. No additional XP or ordinary job quota, no grant on account count, no transfer of unearned primary draws. A sealed screen persists across restarts/day boundaries until installed under demand; there is no double settlement.

New worlds get the structure from the urban geometry layer. For existing built worlds, back up the region, reload the updated datapack, then as administrator run `/function cyberspace_map:south_intake_retrofit` once while construction is offline. It refuses any unexpected block in its 82-cell footprint/approach; it never replaces occupied blocks. Rerun the physical audit and bind before accepting players. The offline geometry audit checks the migration guards against the original layer and requires the new terminal and public approach. This is source/geometry validation, not a real-client construction acceptance.

The existing 24-account regression is preserved; the larger diagnostic can purchase and clear real screens, use the second source when the main source is exhausted, and separately report batches/draws. The source is not a claim of 36-player readiness.


### La Fosa food cooperative

An existing enclosed building north of The Night Kitchen is now a small cooperative: two surface growbeds at (-9,65,53) and (-7,65,53), and a separate staffed-by-players prep counter at (-10,65,59), open 06–18. The west entrance's three obstructing decorative slab cells are cleared; shell and adjacent streets stay intact. The growbeds permit claimed cooks/chemists, consume the same actual seed and filtered water, retain owner/serial and abandonment rules, and use ordinary public yield (not the secure U02 bonus). Their enclosed surface location has no sewer-rat raid loop. Crops are native displays driven by the ledger.

A cook may produce two packed rations from two original rat bodies + 2 cr or four from two bodies + two same-grade beets + 2 cr. The station has independent shared sanitation cooldown of 600 ticks, site-bound quotes, no wage/XP/quota and no public stock. Outputs must actually be carried, traded or delivered to the existing public pantries; the food and seed economy is unchanged. The larger pressure scenario uses otherwise idle existing rat slots and extra beds only once genuine stock failures are observed, never increasing colony size. The 24-account regression remains a separately enforced existing-service scenario.

For existing compatible worlds, back up the region, install/reload the datapack and run `/function cyberspace_map:fosa_cooperative_retrofit` once while offline. The guarded function refuses changed stations or doorway and modifies only its documented small footprint; new builds apply the same authored commands. Rerun physical audit and bind. Both public approaches and the complete write guards are checked in the offline geometry model.


### Cooperative freight

At La Fosa's cooperative prep counter, Ivo publishes an emergency purchase only when central pantry stock is at most four and the existing food treasury can retain 30 cr. A claimed cook consigns four actual packed rations for 17 cr; another 6 cr is escrowed for a claimed logistics worker who collects the sealed lot and physically reaches staffed Ivo after at least 600 active ticks, before 18:00. Total purchase cost 23 cr is below four direct takeaways (24 cr), and above the ordinary walk-in value (20 cr) to fund emergency transport. A cook can instead travel and sell portions directly. One global dispatch per active day, one custody at a time, no extra food, XP or progression quota. Returns/expiry/death requeue the same goods and escrow, without repaying the producer. Pending shipments across restart are preserved. Ordinary jobs, competing transport, utility waste and sanitation reservations reject incompatible dispatch custody. The larger scenario conserves actual carried food, pantry food and sealed cooperative stock together.

The 36-resident observed progression before this last delivery feature: 422/317 food/water failed attempts at the old ceiling, 412/35 after the southern basin, 96/35 after the La Fosa cooperative (44 additional packed portions, 30 extra crop units, 69 actual southern draws). Need minima improved from 0/0 to 9/6. The 24-account suite remained at 2/7 failed attempts with 12/11 floors. These are domain diagnostics, not live client tests.
Evidence: [south intake QA](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50307430100), [cooperative QA](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50308619422).


### Reservoir conservation across active days

Unused paid/cleared runoff remains physically stored across midnight and restart. The south ledger now records the actual stock, capped at 96 bottles, plus independent daily capture batches and withdrawals. Procurement begins at 16 or fewer held draws; installation waits for 12 or fewer and continuing observed primary demand. At most three 32-unit capture batches per active day, still consuming each screen and reserved labor. The existing legacy counters migrate only their undrawn balance (batches × 32 − withdrawals), never the original capacity anew. The simulation asserts exact day-by-day stock conservation across restarts, and the dedicated suite exercises advance procurement, service gating, exhaustion, stale-day rejection and rollover.


### Shared infrastructure pressure checkpoint — 36 earned residents

All numbers below are measured in the same controlled four-active-day domain scenario with staggered zero-credit onboarding and genuine transactions. Failed attempts are repeated service attempts, not unique players. The original 24-account baseline remains separately enforced, including the absence of demand-triggered catchment/cooperative production in that fixture.

| Metric | Original 36 | After catchment, cooperative, dispatch and stored runoff | Existing 24 |
|---|---:|---:|---:|
| Unmet food attempts | 422 | 100 | 2 |
| Unmet water attempts | 317 | 22 | 7 |
| Food failures counted with no stock | 370 | 36 | 0 |
| Water failures counted with no available draw | 301 | 4 | 5 |
| Lowest hunger / thirst (of 20) | 0 / 0 | 9 / 6 | 12 / 11 |
| Actual southern raw draws / capture batches | 0 / 0 | 78 / 3 | 0 / 0 |
| Cooperative portions / crop units | 0 / 0 | 50 / 30 | 0 / 0 |
| Cooperative deliveries / wages | 0 / 0 | 2 / 12 cr | 0 / 0 |
| Residents ending below 4 cr | 3* | 9 | 6 |

*Original 36 low-wallet count is distorted by unavailable food/water preventing spending. Current balances remain inequitable: recovery 509 cr over nine residents, logistics 4 cr over three, trading 9 cr over three, cooks 103 cr over twelve, mechanics 92 cr over three, chemists 70 cr over six. All three logistics workers finish below 4 cr. Relief of physical scarcity is not resolution of sustainable employment. Next balance work must address real affordable supplies and revenue from actual freight/commerce, rather than unconditional salaries or subsidized stock.

The 36-account regression now guards the measured improvement (at most 130 food failures, 50 water failures, no-stock and no-draw limits of 60 and 15, need floors of 7 and 5, real use of the new sites and settled dispatch, and conserved stock). The 24-account regression checks that the additional sites were not operated in its specific scenario. The 12-account established regression remains at 0/0 failures and need floors of 13/13. These limits are deliberately not claims of acceptable balance or simultaneous client performance, and they are not a substitute for physical map application, binding and live multiplayer verification.

Evidence: [original ceiling](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50303896961), [dispatch](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50309600832), [stored runoff and full build](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50310091370).

### Market-to-U02 hydraulic freight

Nela can commission an actual municipal pump kit using two CH and one EL already acquired by the market; no personal provenance conversion or free parts. At least 18 CH and five EL must be present, at least 26 distinct claimed primary-source customers must have drawn today or yesterday, and current actual withdrawals must reach eight before the next normal parts threshold (minimum eight), and the utility fund must retain 60 cr. The 54 cr contract consists of 30 cr ordinary material value to the market, 5 cr for a claimed trader's brokerage, 9 cr reserved for a claimed logistics worker, and the existing 10 cr mechanic escrow. At most two orders per active day, one order per broker/day and one paid delivery per courier/day. One sealed kit at a time; it is permanently purchased and never becomes a player's inventory. Returns, death, expiry or restart preserve the paid kit/escrow at Nela without paying again. Collection at the staffed market (06–17:24); physical handoff at U02 after at least 600 active ticks, before expiry and 23:00. Handoff moves the remaining mechanic escrow into the real public kit; installation is the existing pump cycle, not new extra capacity.

Direct salvage procurement and personal pump repairs remain available while the lot is in transit. If another public kit was purchased in the meantime, delivery waits for that kit to be consumed; the sealed lot can be returned and re-collected. No salary, progression, XP, quota reset or new currency. The work board and navigation expose the real order/custody. Rates and demand threshold are provisional until live balancing; the 24-resident pressure cohort must not commission this route.

The first implementation's 36-resident domain run did not trigger the new route: immediate direct purchases won the race. Preparation now starts earlier based on a persisted, verified previous-day demand signal; current consumption is still required, older demand expires after one day and the direct survival fallback remains available.

The revised hydraulic route was exercised in the 36-resident fixture: three market lots delivered (15 cr brokerage, 27 cr courier wages) replaced three of the 14 direct purchases. Logistics ending balances rose from 4 to 15 cr over three residents; trader balances from 9 to 12 cr; low-wallet residents from 9 to 7. Food misses 100 → 101, water remained 22, both need floors remained 9/6, all eight external freight invoices and 16 pump repairs retained. The 24-resident fixture remained identical and did not activate the route. This is a redistribution improvement, not an occupational sustainability or player-count guarantee. [93-suite validation](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50313222575).

### Overnight merchant ration locker

A two-column vending terminal at (36,65,74) beside the market operates 23–06, with public approach (37,65,74). A claimed cook or trader physically loads two owned, packed rations during 06–18, up to one lot per owner and per active day, eight portions total. No municipal pantry transfer, no free restocking. Trader-owned goods are immediately ready; cook-owned consignments require a distinct trader's review at the machine before becoming sellable, with one review per trader per active day and one pending brokered lot per trader. The broker never needs to advance money.

A buyer pays 6 cr, matching a staffed takeaway. For a cook-owned lot, 5 goes to the cook and 1 to the reviewing trader, even when both are offline. For a merchant-owned lot, 5 goes to the merchant and 1 to the food treasury for maintenance. No subsidy: proceeds come solely from the real customer's wallet. Purchases may not use the buyer's own consignment or their own reviewed lot. The same two-held-portion cap as normal takeaways and inventory capacity apply. During daytime an owner may reclaim remaining goods without payment or duplicate restock; unreviewed consignments remain owned, and review, sequence, stock and outstanding commission entitlement survive restart. Atomic multi-account settlement protects the last item and each wallet; no XP, job quota or unconditional wage. The initial wholesale-only fixture created unsold stock in the smaller cohort and no consignments in the larger cohort; the role-based review model removes the capital barrier, and the pressure scenario now attempts commercial loading only after at least four measured off-hour failures.

For existing worlds, back up the region and, while offline, reload the datapack and run `/function cyberspace_map:night_locker_retrofit` once. The function requires unchanged empty machine cells, the public frontage and its original floor, and refuses modified geometry. Rerun the physical audit and bind. New maps include the same six-block structure. The offline graph checks the exposed terminal and connected public frontage; no real-client visual acceptance is implied.


Observed after the no-advance change: four actual sales from four reviewed two-portion lots; 20 cr to cook owners and 4 cr to brokers, four unsold portions retained. The 36-resident scenario improved food failures 101 → 95 (closed-hour failures 65 → 59), water stayed at 22, and ending low wallets decreased from seven to four. All 12 cooks ended at or above four credits; logistics has two low wallets and trade has one. The 24-resident scenario stayed at 2/7 misses and did not stock the machine. [94-suite validation and closed-alpha candidate](https://github.com/Romanticism-AI/cyberpunk-mmo/actions/runs/50314739524).

### Municipal sealed receipt before opening

Existing Night Kitchen barrel (-10,65,73) is the secure municipal receipt point, with public approach (-11,65,73). The existing pickup window 12–18, six-credit wage, one daily actual sealed shipment and 18–23 staffed meal sales remain unchanged. After 900 active ticks a courier may hand off the lot into the closed storeroom from 12–23. The ordinary quota and existing reward semantics remain; no additional stock or wage. Older in-flight ledger lots without a ready timestamp retain their original 18:00 delivery window. NPC emergency fallback is unchanged. The night counter click range now actually includes its previously displayed blended prep, merchant supply and barter controls (slots 36–38), rather than silently ignoring them.

The alternate earliest-possible receipt schedule is run as an independent 36-account diagnostic, rather than replacing the previously verified economic cohort. The first early scheduling probe improved total/closed-hour food misses to 93/55, but regressed the lowest hunger to 6 and produced zero cooperative deliveries. An attempted priority reordering did not restore the hunger floor and was discarded. The established readiness regression still requires hunger ≥7, thirst ≥5 and real cooperative delivery under the original scheduling choice; the new early-receipt diagnostic separately requires real early deliveries and exact conservation, and explicitly reports its needs and liquidity as unresolved balance findings. Both receipt options are available to players in the runtime; no claim that the early option alone improves survival.
