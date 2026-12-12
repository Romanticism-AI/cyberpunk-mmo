# ND vanilla laboratory — 0.1
Isolated technical fixture, not a second district, migration or public release. Paper 1.21.1 / Java 21. No paid plugins, no external textures, no mod client. The diagnostic models are deliberately simple and do not replace approved production art. No canonical economy, balance, world or NeoForge source is changed.

## Build / offline tests
From this directory:
```
python -m unittest -v test_pack.py
python build_pack.py target/nd-vanilla-pack.zip
javac -d target/rules src/main/java/dev/cyberspace/lab/LabRules.java src/test/java/dev/cyberspace/lab/LabRulesTest.java
java -cp target/rules dev.cyberspace.lab.LabRulesTest
mvn -B -ntp clean package
python build_pack.py target/nd-vanilla-pack.zip
```
Paper API is the official 1.21.1 snapshot coordinate; a resolved timestamp/build and server SHA256 must be recorded before reproducible runtime certification. Do not expose this fixture to the public or reuse a production world.

## Disposable manual test
Use an independently obtained official Paper 1.21.1 server with JDK 21; record jar version/hash. Review and accept Minecraft's EULA yourself. Use a separate server folder, authenticated online-mode=true, whitelist, level-name=nd_vanilla_lab, superflat terrain, no other plugins and an accessible flat spawn. Copy target/nd-vanilla-lab-0.1.0.jar into plugins. First boot is disabled by default; stop, edit plugins/NDVanillaLab/config.yml to enable and set the pack URL and exact printed SHA1. Serve the pack on a trusted accessible HTTP(S) endpoint; do not expose a local filesystem or server directory. For localhost-only testing, serve a directory containing only the pack. Leave server.properties resource-pack empty (plugin sends one identified mandatory pack). Restart. Join with unmodified Java 1.21.1, accept pack, and use /ndlab setup as an operator on the loaded spawn chunk. Return to survival for testing. No production files are used. Setup validates ground; no block placement. Four stations share one chunk, fixtures are nonpersistent, setup is explicit after restart/chunk loss.
1. Walk to the condensate model, right-click once; verify one unique item, second click no reward.
2. Taro: right-click, open private inventory quote; left-click center. One condensate becomes one implant. Expired/stale quotes, forged/plain paper, another account's paper and repeated clicks must fail.
3. Clinic: install the implant (consumes one). This is a saved stage flag only, no production attribute effect. Return to Taro, collect pulse tool if inventory space exists.
4. Aim at animated stationary construct, right-click with pulse. Only server-selected visible target takes fixture damage, no PvP, no regular loot. Defeating it yields one account-owned core; later attempts cannot reward again. Creature respawns after a short interval. Inspect first-person and GUI art.
5. Second authenticated player completes independently; try other account's item, full inventory, spam, wall occlusion, inventory movement, drop, reconnect/restart and missing/declined pack. Confirm persistence of each account's item and stage. Re-run setup after restart and verify exactly one set of fixtures.
6. Record logs and video/screenshots privately; test native client frame timing, entity counts and tick costs before any scaling. Do not assume client pack acknowledgement proves rendering fidelity.

Limits: No verified runtime, player movement AI, final animations, real economy, real cyberware attributes, production catalog port, crash-atomic database or load benchmark yet. Fixture geometry is deliberately one chunk; vendor/clinic use villagers, creature uses a stationary invisible slime + a bobbing display, not full skeletal animation. A per-player monotonic PDC stage prevents ordinary replays, not malicious admin/file tampering; no cross-server support. This prototype is not a deployable MMO. The official alpha remains NeoForge until an evidence-based platform decision.

References: https://jd.papermc.io/paper/1.21.1/org/bukkit/entity/Player.html ; https://jd.papermc.io/paper/1.21.1/org/bukkit/entity/Display.html ; https://jd.papermc.io/paper/1.21.1/org/bukkit/inventory/meta/ItemMeta.html ; https://docs.papermc.io/paper/dev/project-setup/ .
