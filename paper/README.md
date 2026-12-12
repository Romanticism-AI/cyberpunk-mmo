# NEON DISTRICT Paper migration
Canonical target, incomplete implementation. Java 21 and Maven. Prepare shared domain sources without copying NeoForge API classes:
```sh
python prepare.py
mvn -B -ntp package
```
Map: target/district-01-paper.zip uses original vanilla constructors (no modded registry). Create fresh authenticated, whitelisted Paper 1.21.1 world named nd_paper, with void/flat below build height. Never reuse a modded save. Install datapack, load all required chunks within the preflight bounds, run the four guarded functions in order as an administrator in the Overworld: cyberspace_map:build, housing_build, frontier_build, urban_build. Verify physical geometry and no overwritten blocks. Stage the plugin, configure enabled and mandatory resource pack URL/hash, restart, /district bind. Bind checks selected landmarks and markers only, not full geometry equivalence. The existing lab pack is not production art; no public server until the real pack and feature parity are ready. Commands /district link and /cyberware open native private menus. No mod installation. Current runtime uses a virtual recovery inventory and incomplete first favor; do not open this build to real players.
