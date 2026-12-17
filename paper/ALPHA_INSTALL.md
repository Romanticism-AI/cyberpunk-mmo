# NEON DISTRICT | closed alpha candidate
This package is a compiled candidate, not a public release. It does not contain a Paper server, a Minecraft save, credentials, or a hosted resource pack.

## Installation (fresh isolated world only)
1. Verify the SHA-256 digests in manifest.json. Use Java 21 and an authentic Paper 1.21.1 server. Review and accept the Minecraft EULA yourself before launching the server.
2. Configure online-mode=true, white-list=true, level-name=nd_paper and a new flat/void world with empty space throughout the construction volume. Do not reuse an existing or modded world. Use a local/private network until live QA passes.
3. Put district-01-paper.zip in nd_paper/datapacks before construction. Load the map's required chunks, in the Overworld. The authored bounds span X -64..191 and Z 0..223. Inspect the fresh volume before running anything. The four entry functions fail closed on their authored preflight checks.
4. From console, in order: function cyberspace_map:build, function cyberspace_map:housing_build, function cyberspace_map:frontier_build, function cyberspace_map:urban_build. Check each result and verify markers and physical paths before moving on. Do not bypass a failed preflight.
5. Place the plugin jar in plugins. Start once to create its disabled configuration; stop cleanly. Host nd-paper-pack.zip at a trusted private HTTPS URL. In plugins/NeonDistrict/config.yml set world to nd_paper, pack-url to the actual URL, pack-sha1 to the exact contents of nd-paper-pack.sha1 and enabled to true. Start again.
6. With all 224 required chunks loaded, run district audit from an authorized console. Require ND_PAPER_PHYSICAL_AUDIT_PASS, then district bind and ND_PAPER_BIND_PASS. The runtime graph is a conservative snapshot check, not native pathfinding or client certification. Re-audit after any edit or restart. Do not bypass failed checks.
7. Keep the server whitelisted. Use test accounts, not real player progression, until live acceptance is complete.

## Automated local headless smoke test (alternative to steps 2–6)
Run the bundled script with Python 3, Java 21, an authentic local Paper 1.21.1 jar and your own already accepted EULA file:

```text
python smoke_server.py --paper /path/to/paper.jar --eula /path/to/eula.txt --work ./nd-smoke-new
```

The work directory must not exist. It builds all four layers on an isolated loopback, authenticated and whitelisted server, reboots with the pack and plugin configured, checks the served pack hash, disabled and pre-audit states, rejection of early binding, physical audit and bind, then restarts and repeats the audit/bind checks, saves logs and a smoke-report.json only on success. No server download or EULA acceptance is performed by the script. It removes its force-load tickets after successful checks and stops the server. This is not a multiplayer or graphical acceptance test. For the real test instance use the installation instructions and appropriate private pack hosting; the temporary loopback pack host stops with the script.

## Live acceptance
- Two unmodified 1.21.1 clients: resource pack acceptance, decline/reload, connection and reconnect; all 211 model IDs render (including 93 resident poses); projected hotbar equipment cannot transfer or survive logout, death, pack failure or world change. Confirm rat and mutant overlays track native hitboxes, unload and cleanup; bat remains native for animation.
- Traverse the district, public stairs/corridors and faction gates. Confirm housing trespass enforcement, marker interactions, actual NPC pathing and absence of trapped NPCs.
- Progress independent professions; test shared scarcity, simultaneous claims, orders, cancellation, disconnect, death, restarts and escrow conservation. Check the collective campaign and gated T3 resources.
- Observe unclaimed faction incidents and reinforcements; confirm finite ammunition/reloads, no actions from incapacitated NPCs, no reward for observers, one economic settlement and durable recovery at home. Service NPCs remain protected.
- Test equipment/talent/cyberware inputs, native combat, Trauma Team recovery, housing rent and transfers. Record screenshots, server log and failing reproduction steps. Do not claim a live pass on the basis of compilation.

- Inspect all 31 NPC identities, idle/walk poses, labels, service interaction hitboxes and equipment during faction incidents. Verify native fallback and no orphaned displays after unloading.

- After collective pact, test industrial cooperation with two separate accounts: original lot at Drenaje Sur, assembly at Taro, both ordinary quotas, stock cap and wage escrow across restart. No second payout or kit from repeated clicks.

- Select several public waypoints with /district route, verify compass directions on surface and U01 ladder hints; confirm /district untrack and logout clear the bar. Guidance is not a collision-free path.

- Observe Rook collect the municipal lot at Drenaje Sur and deliver at the workshop. Confirm existing market-kit custody takes precedence, restart while carrying preserves the lot, and assembly is unavailable until actual delivery plus preparation.

- Verify recovery marker props and availability labels on both T1 and advanced nodes: reservation, depletion, wall-clock cooldown and stock replenishment. Model/label must never allow extraction through a wall or change eligibility.

- Install/remove exterior implants with two clients; inspect skin/armor alignment, owner first-person view, cleanup on logout/world change, swimming/gliding exclusions. Internal implants only have menu art and pulse feedback. No skin replacement.

- Test optional advanced extraction precision prompts on the same deposit; repeated clicks must never increase quantity or bypass reservation. Confirm missed prompts still yield normal quality and moving away cancels.

- During precision extraction activate WORK_BURST; verify existing hits remain and no second reservation is created. Test early clicks consume their opportunity and successful hits never worsen quality.

- As a mechanic, reserve a kit order, wait until ready, complete three optional diagnostic choices at Taro, reopen after reconnect, then settle once. Wrong answers cannot be retried and cancelled jobs cannot award bonus XP. Standard kit count and payment unchanged.

- Inspect exact material composition on both weapon completion menus, including original vs retail and grade. Change a lot before final settlement and confirm stale confirmation is rejected; reopen and verify correct debit.

- Compare economy vs premium weapon plans for qualified mechanic: actual lot grades, displayed finish, unchanged tier, effort savings, restart and consensual sale. A changed input plan must reject stale confirmation. Legacy weapons remain standard.

- Test manual weapon lots in both catalogs, choose grade and provenance for both material families, reject under-tier/over-limit selections and stale holdings, confirm exact debit and finish. Leaving the draft never consumes inputs.

- Verify qualified weapon fabrication shows and grants professional XP, reduced on repeated chassis; commission by NPC, preview, sale and cancellation grant none. Check real-day caps and held weapon quality label.

- At Nela and Mara, test sanitation claim, empty-hand collection at both existing bins, physical fill, cancellation/reassignment, restart, source limits and funded wages. No duplicate scrap or incident cargo.

- After pact and real filter demand, use three qualified accounts to supply original substrate at Aduana, collect/inspect at Las Agujas (sneak click water terminal), deliver and install at U02. Verify persistent custody, expiry/reassignment, real wages and finite charges, physical depot approach, and no free water.

- Confirm territorial agent warning, dodge via distance/cover, reload, recovery and owner-only damage with two clients. Verify new faction silhouettes and weapons follow hitboxes, patrols disarm after incident, no orphan displays on unload. Observe Trauma grace protection.

- New map: check Blue Line Water Office (50/26; seal via sneak click; archive/control/maintenance floors), Foundry Dispatch (85/159; Rook pickup 84/160) and Night Kitchen (-12/73). Old street terminals only select navigation. Confirm regular/priority contracts and both cooperative projects use the new locations; inspect the actual furnishings and ladder in two clients.

- After pact and authorization, enter extended Q03 Blackwater Works. Verify colony, sediment gallery, offset corridor and scrubber chamber, mutant population cap and actual attacks. Two distinct accounts must kill two unique slots in each habitat; trained R3 chemist consumes serum at control, receives one funded wage and cleared slots stop regenerating for 6000 ticks. Test stale page, restart, expiry and no second settlement. Use fresh map for extension.

- Verify route navigation around corners, between Blue Line floors and through authorized Blackwater; leave route and check reroute. Unauthorized destinations hidden and paths avoid restricted housing/faction cells. Check fallback is clearly approximate when snapshot route unavailable. Measure server tick and route latency with multiple users.

- Observe Edda, Kellan, Juno and Oren walk from staff accommodation to work before each shift; confirm normal deliveries reject absent staff, emergency and reserved priority dropoffs remain available. Rook must wait for dispatcher. Check actual four new outfits and Blue Line live records.

- Compare material sprites in full bag, stash, market, manual crafting and recovery pages. Verify each family, tier bars, grade dots and retail tag match the exact ledger key/lore; unavailable offers remain barriers and carriers never become spendable items.

- BW-03: activate at scrubber after four qualified kills. Two admitted players in chamber, 120 VIT initial. Damage stops at 80 and 40; opposite valves with distinct accounts in 12s; stale/expired windows and restart tested. Dodge sweep/spore circles, then chemist seals as before. Confirm no native drops and no duplicate wage. Inspect three boss states in client.

- Blackwater budget: 42 cr reserved at opening, 18 to sealing chemist, 24 total to actual combat/paired-valve contributors (including offline) at successful seal. On expiry, all unpaid funds refund. Verify balance conservation and stale control menus; no unlimited loot.

- /district journal: verify actual XP/level/rank, UTC quota and soft professional threshold, active reserved work deadlines and legal routes. No menu action should settle an order remotely.

## Optional GitHub-hosted headless acceptance

The manual **ND Paper headless acceptance** workflow builds the selected main revision and boots an isolated Paper 1.21.1 server three times. Review https://www.minecraft.net/eula yourself; dispatch only if you accept it, checking the explicit acceptance input and supplying a stable Paper 1.21.1 build number. The workflow uses the official PaperMC Fill v3 downloads service (https://docs.papermc.io/misc/downloads-service/), verifies the exact requested build and SHA-256, and does not substitute newer Minecraft versions or experimental builds. A rejected or unavailable build fails closed. No EULA acceptance is inferred from compilation or normal CI.

The workflow never opens a public game port, disables RCON and query, uses online mode and an empty whitelist, and publishes diagnostic logs plus build identity and smoke report only. The generated world and downloaded server are not uploaded. Successful headless acceptance demonstrates server boot, datapack construction, physical audit and bind on that exact revision, not player combat, client art, gameplay balance or release approval. Inspect the report's source commit and require a separate client playtest.

- Relay Commons: visit exchange 106/65/38, cabin 120/65/40, tower roof 95/80/54, board 106/65/54. Verify three street links and ladder access. Mechanic R2 supplies 1 CH+1 EL, logistics R2 completes both tests in sequence; confirm 30/10 cr from market budget, ordinary quota, expiration and live read-only telemetry/lights. No remote payment.

- District Atlas (journal): visit each landmark for 2 seconds, verify subtitle, one-time XP and lore. Test same x/z on wrong floor, obstruction, interruption, repeated visit and unauthorized Q03. Discoveries persist, no credits or profession XP granted.

- Open district-atlas.html offline in a browser. Inspect the roof view, Y65 street, upper floors, Y58 sewers and Y50 Blackwater. Select a location to jump to its floor, toggle audited reachable cells, and inspect material/coordinates under the pointer. The file is generated from the actual authored map commands and hashed in manifest.json; it does not show client textures, live NPCs or prove collision shape/territorial permission.

- Test normal substrate supply while cooperative shipment is in transit. Install delivered medium before old charges run out; verify a single standby grade, unchanged active charges, paid chemist only once, no further medium purchases until the queued cartridge activates on the actual final filtration.

- Open collective campaign guide from District Link. Verify registered sites/careers and actionable physical routes; return the relay lot to Nela before delivery and test stale token/3-minute expiry. No progression without three distinct careers.

- Observe Rook travelling Foundry → Taro and all four venue workers at opening/closing. Surface movement uses audited short native paths, never teleportation. Confirm blocked/unloaded paths wait and actual final arrival is required for transfer. Measure server performance with multiple residents in view; upper-floor AI remains a separate playtest.

- Q03 mutant test: approach a mutant, observe 2-second bite circle, step outside it or behind cover; verify no instant native contact damage, no hit outside gallery, and no hit during Trauma grace. Confirm health/corpse state persists and actual kills still advance containment. Values are provisional.

- Two players damage one mutant or bat, with one landing only the final hit. Confirm corpse priority follows highest damage, combat XP requires at least 25%, total nominal pool remains 16/4, and repeated/restarted entities do not duplicate XP. Collection still requires the correct profession tool where applicable.

- Compare west Mordedores and east Portaesporas in Q03. Spores warn at the initial target position for 3 seconds, radius 1.8, damage 3, recovery 4 seconds; cover or relocation avoids impact. Confirm separate models and no added population/loot.

- Open resident journal → Registro de fauna. Verify five entries and counter increments only on successful rat hunt, qualifying bat/mutant contribution or sealed BW-03 operation. Confirm reload persistence and restricted Q03 navigation. Reading creates no rewards.

- Admission safety: binding sets the vanilla spawn to the audited public core (48,65,96). New non-admin arrivals are rejected while unbound; current non-admin sessions are disconnected when binding is invalidated. Check normal first join, audit during a session, interrupted extraction and reconnect after successful rebind. The headless restart test verifies that a previous audit cannot authorize a fresh process; player behavior still needs clients.

- First-session test: fresh ledger begins at 06:00; /district start guides the resident to Mara, original T1 scrap, return, backpack and permanent career confirmation. Fill all nine initial slots before claiming the backpack; claim must still succeed. With market stock plus cargo reservation at capacity, excess welcome donations go to civic repairs, not inventory or money. Test cancellation of career preview and reconnection, and verify services still require their physical NPC. No automatic welcome completion.

- Test full bag disposal at either public bin, empty hand + sneak right click. Verify cancel, one unit and stack (max 64), original/retail isolation, changing quantity before confirmation, moving away, full inventory slot relief, and no payment or cleanup progress. Normal click remains sanitation work. Completing last paid cleanup unit must clear claimant and permit a later source without manual cancellation. Restart and test legacy completed claim cleanup.

- Verify authorized and denied residents at S03/Q03 boundaries, private apartment threshold and inside after lease expiry. Attempt a menu settlement and a block interaction before the periodic security return; neither may commit in unauthorized space. Verify return still succeeds, authorized resident can interact with assigned stash, and clinical/equipment offers are revoked on forced private/territorial return. These timing checks require clients.

- Multiplayer survival validation: compare hunger and thirst for stationary and sprinting accounts over 60 seconds; disconnect and consume a drink between batch commits, restart, and verify no lost/duplicated needs time on normal shutdown. Measure tick latency with actual concurrent players and record disk latency; ledger batching is not a TPS certification.

- Admission acceptance: with a real whitelisted non-admin account, verify denied entry while disabled, misconfigured or unbound, no movement until required resource pack succeeds, rejection on failure or decline, and a 120s timeout. Admin access for repair must not bypass ledger gameplay requirements. After audit/bind verify exact public spawn (radius zero) on new account and after restart. Dedicated server only; never install on an unrelated shared Minecraft server.

- Two authenticated residents at Nela: /district tradeoffer <player> scrap 3 18; buyer opens /district trade and explicitly accepts. Check total credits and material conserved; repeat for retail and graded keys. Verify decline, revoke, stale lot, capacity, absent seller, expired offer, disconnect/restart and no NPC stock/XP effect. Third resident must not be able to accept. Market remains available after NPC closes.

- Repeat peer commerce using only GUI: Nela → Comercio entre residentes → Crear oferta → buyer → material → quantity/total price → Enviar oferta → buyer accepts. Change holdings before sending, leave range during draft, try minimum/maximum controls, cancel and confirm no assets are reserved before acceptance.

- /district missions: verify active custody appears first, available offers match local service, closed shifts and missing inputs are shown, and clicking routes without granting or reserving work. Complete the seven-career fresh-world integration with real residents and no admin grants during client acceptance.

- Clinical UI: choose a neural or advanced implant in C01, select a qualified present clinician and authorize exact price; clinician must explicitly click treatment. Verify self-treatment, stale quote, missing operator, expired consent and revocation do not settle. Confirm basic NPC surgery and removal remain possible.

### Optional automatic real-server acceptance (repository owner)
Only enable this after reading and accepting https://www.minecraft.net/eula for these isolated CI server runs. In the public repository, open Settings → Secrets and variables → Actions → Variables. Set `ND_HEADLESS_ACCEPT_EULA` to the literal `true` and `ND_HEADLESS_PAPER_BUILD` to the exact stable Paper 1.21.1 build ID from the official Paper downloads API. Remove the acceptance variable to disable future automatic runs. No secret or personal Minecraft account is needed for this zero-client headless test. Every successful main-branch Paper QA run then triggers the isolated test for the exact tested SHA, not whatever revision happens to be newest. Private repositories are skipped to preserve the zero-cost constraint. The existing manual workflow still requires explicit acceptance and a build ID. Evidence includes server build/hash and real startup/map/audit/restart logs, not the server binary or world.

Headless revocation acceptance now removes and restores a single marker in the disposable test world, verifies a denied bind, toggles the isolated whitelist to invalidate the previous audit, and requires a fresh audit before binding. Runtime logs are checked for asynchronous plugin errors and ledger shutdown failures, not only success messages. Never perform these destructive checks on a production world. Offline harness tests validate the error detector without starting Minecraft.

Session transition acceptance: change dimension or gamemode while a material, equipment or clinical offer is pending; all must revoke, close the old menu and flush needs. Non-admin native food/XP use stays blocked in any gamemode, and non-admitted residents in the district cannot take environmental damage before admission/return. MockBukkit checks projection PDC ownership, swap prevention, preservation of occupied slots, invalid copied carriers and removal on admission loss. No live client proof yet.

Work board expansion: verify pizza custody, clinical training, industrial supply/assembly, water shipment stage destinations, and Relay Commons switch/antenna/active network. Blackwater points to Mara until access is authorized. Read-only board tests verify no ledger writes and exact custody routing; local presence and settlement checks remain mandatory.

Survival provisioning: potable canteen units now yield a reusable empty bottle when inventory space permits. Emergency relief consumes only needed available components (food or water or both), shares the existing daily limit and does not generate finished supplies. Full-pack drinking remains possible, discarding the container if it cannot fit. Hydration regression simulates three residents over three active days with real salvage sales and paid filtration; it is not a general food balance or multiplayer certification. Existing prices, draw quota, health penalties and import caps are unchanged.

Personal food: a resident can now eat one clean beet of a selected grade from the bag (slots 37–39) for +2 hunger, including outside merchant hours. It consumes the actual lot, resets only the food timer, gives no money or XP and never touches merchant stock. Cultivation remains restricted by existing inputs and plots. This is an additional route, not a certification of food capacity.

Kitchen shortage mode: one normal batch per 6000 active ticks; after a normal ration batch, claimed cooks may reserve up to two additional batches in that same half-shift when rations <= 8. Every completed batch consumes two actual protein, a reserved 4-credit wage and one ordinary quota; 600 active ticks between completions and next reservation. Pizza retains the shared normal slot; no extra production after a pizza-only slot. Tests cover hunted protein, reserve/cancel, restart, cooldown, cap and quota. Threshold and cap provisional for load testing.

The Night Kitchen (La Fosa) extends basic food, water and existing relief to 18–23 district time while its operator is physically staffed. It draws from the existing district-wide municipal pantry and cash, not a second independent stock; no premium dishes. During shortage (<=8 rations), a claimed Cook may produce up to three ordinary batches in this final half-shift, with the same inputs, cooldown, wage, quota and single reservation. Jobs expire at 23:00. The work board sends night custody to La Fosa; the daytime counter cannot finish a night job. Validate physical access, staffing and stock continuity in live Paper. The shared pantry is an existing abstraction; separate building inventories and delivery logistics are not implemented by this change.

Juno Sable now processes received rat supplies during the staffed night shift through the existing bounded butchery/sanitation line. No free protein, no parallel second processing line, no premium processing at night. The journal follows active night custody to La Fosa. Integration test exercises the next night's actual hunted input, urban procurement, processing and ordinary cooking settlement.

### Local night pantry and sealed transport
The Night Kitchen now has independent rations, potable water, raw carcasses, processed meat and protein, initially empty; existing central stock is not duplicated or migrated. Juno's local hunted inputs feed the local kitchen only. Logistics residents collect a sealed lot 12–18 from Ivo, at most 4 surplus rations (central reserve 8) and 2 surplus waters (central reserve 2), and deliver 18–23 to Juno for 6 cr and an ordinary quota. One funded shipment per district day; release/expiry returns custody to the dispatch queue, not player inventory. No teleport settlement. A shared municipal budget remains, and physical route/staff acceptance is pending. Existing stock fixtures for night tests now explicitly target the local pantry. Thresholds and wage provisional.

Night transport appears in the work board and active custody in the journal. While holding the sealed lot, ordinary delivery, kitchen, procurement and mechanic eligibility cannot open a competing ordinary reservation. Expiry and death preserve goods and funded wage in the dispatch queue. Route and staffed handoff remain real-server checks.

### Civilian emergency delivery
Lio can leave his recovery inspection route to collect surplus from Ivo late in the afternoon (pre-position from tick 15600; pickup from 16800, only if a player has not claimed a lot). New fallback lots contain at most two rations and one water, leaving eight and two at the central pantry; a previously funded queued lot can instead be delivered intact. Same 6-credit escrow pays civilian service, no resident receives credits or XP. NPC must physically arrive at both staffed counters, follows existing walk graph and does not force-load chunks; expiry at 23:00 requeues goods. After restart a loaded carrying actor starts from collection point, not destination. Verify path and timings in live Paper; no guarantee of offscreen delivery. Players retain exclusive early dispatch and larger ordinary lots.

### Civilian kitchen continuity
At the end of Ivo's (16800 onward) or Juno's (22000 onward) staffed shift, at most one civilian fallback batch per site/day may be prepared when local rations <=4, no player job is reserved and the shared batch cap/cooldown allows it. It escrows 2 local protein and 4 municipal credits, completes after 100 active ticks at the staffed counter, returns inputs/wage on expiry, and gives no player credit or XP. Incoming sealed rations reserve local storage capacity before arrival. Existing players can still use normal batches and early shortage batches. This improves minimum service but does not guarantee food for an arbitrary population.
