# Vanilla-client feasibility (Minecraft Java 1.21.1)

Status: design investigation, not a platform migration or a second game branch. Retain the current NeoForge alpha and its acceptance gates until an end-to-end vanilla-client prototype proves the necessary presentation and interactions.

## Evidence and platform choice

Wynncraft confirms custom server plugins and no required client mods: https://wynncraft.com/community/faq . Its modeling team describes Blockbench and proprietary armor-stand assemblies: https://wynncraft.wiki.gg/wiki/Content_Team . SaoWorld confirms its required resource pack and vanilla client: https://saoworld.net/en/wiki/guides/start . Its private implementation is not established by this evidence. Hypixel documents an official SkyBlock pack and backend vanilla Paper items: https://hypixel.net/threads/june-24-skyblock-resource-pack-loadouts-and-healing-revamp-changes.6107861/ .

Paper 1.21.1 ItemMeta supports integer CustomModelData and persistent identity: https://jd.papermc.io/paper/1.21.1/org/bukkit/inventory/meta/ItemMeta.html . Native display entities support transforms and interpolation: https://docs.papermc.io/paper/dev/display-entities/ . The pack is downloaded by the vanilla client from the server's configured URL and hash: https://docs.papermc.io/adventure/resource-pack/ . It cannot execute arbitrary client code. Do not assume modern item_model, dialogue or custom equipment APIs are available on 1.21.1.

## Portability inventory

- Retain deterministic Java domain rules, professions, XP curves, resource yield, cyberware rules, combat policy, world coordinates, narrative, economy invariants and tests. The current manifest enumerates ten Java suites. This is not a claim that all gameplay is engine-independent.
- Adapt NeoForge events, registry-backed items/entities, SavedData/NBT, custom network messages, screens, menus, pathfinding and GameTests. Keep one logical catalog, authoritative ledger and canonical identity. Never grant economic value based on item name or visual model.
- Use vanilla carriers with persistent namespaced logical IDs and integer CustomModelData, explicit stack policy and server-validated item use/crafting/trading. Use an allocated, collision-free model-ID registry and original or explicitly licensed assets.
- NPC and fauna: server-controlled living entity with model displays/armor stands, bounded animation updates, hitbox and lifecycle. Profile entity counts, tracking bandwidth, chunk unload/reload, collision and loot attribution.
- District Link and clinic/cyberware: inventory GUIs, glyph fonts, boss bars and action bars. Revalidate session token, ownership, stock, range, capacity and price on every mutation. No arbitrary keybinds, custom screen rendering or equivalent TaCZ client rig/reload/ADS guarantees.
- Arsenal: server-owned Power/Tech/Smart rules can be preserved; TaCZ is not a drop-in Paper plugin. Evaluate fictional gameplay with original/licensed static models and vanilla inputs before any replacement. Do not silently downgrade the current approved weapon presentation.
- Map: vanilla block geometry is portable in principle; registry-dependent content and live entities are not automatically compatible. FramedBlocks shapes need substitutes. Use disposable fresh saves, never open the canonical modded world in Paper. No real-player save migration currently required; preserve all existing tests.

## Prototype gate before platform decision

One small technical fixture, not another district: one vendor with private quote, one recoverable resource with a unique item ID, one animated mob with hitbox and loot, one cyberware interface, and one server-authoritative fictional weapon action. Compare equivalent outcomes to the current NeoForge baseline. Join with an unmodified 1.21.1 client, accept the pack, exercise two independently authenticated accounts, reconnect/restart, reject wrong/absent pack, duplicate interactions, inventory abuse and invalid provenance. Verify no duplicate loot, no duplicate entities, no registry dependency and no changes to the canonical save. Measure p50/p95 tick duration, display count, bandwidth and client frame times across increasing population; report hardware and scenario, not a promised concurrency limit. Require stable 20 TPS under the chosen load target, and assess art/controls separately. No paid plugins or third-party asset redistribution without approval.

Only after that evidence compare the user experience and engineering cost, then choose one official runtime. Until then maintain main and existing alpha acceptance criteria; do not introduce a second economy or permanent alternative branch.
