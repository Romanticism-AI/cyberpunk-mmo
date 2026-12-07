# V16 — Metropolitan civilian routines

V15 added six metropolitan identities (28 total). V16 adds ten more, for 38 registered metropolitan identities (37 before gallery reopening), separate from the historic core, faction NPCs and Militech. These are not simultaneous spawn counts. The 64-identity design target in V15 remains provisional, pending server profiling and real-client playtest.

## New cohort

| Identity | District | Activity / social stop / rest X,Z |
|---|---|---|
| Jano | Los Bloques | -160,-16 / -163,-19 / -160,-8 |
| Nuri | Los Bloques | -164,-16 / -157,-18 / -164,-8 |
| Mael | Ventilación | -96,-78 / -93,-80 / -96,-74 |
| Eloísa | Bajo Puente | -288,-140 / -291,-143 / -288,-144 |
| Bastián | Calderas | -352,80 / -354,79 / -352,76 |
| Silas | Sumidero | -288,368 / -291,368 / -288,372 |
| Runa | Escorias | 32,432 / 29,431 / 32,436 |
| Vera Sol | Cordón | 288,-176 / 285,-176 / 288,-180 |
| Dima | Fundición | 352,276 / 349,274 / 352,272 |
| Tadeo | Puerto | 480,16 / 477,16 / 480,12 |

All at Y65. Each has staggered leave, social visit and return times, unique persistent UUID under the existing NPC ledger, local physical movement, dialogue explaining the district's services, and three validated stops. They do not claim rent-controlled player apartments, sell or produce items, generate wages, or consume meals that have not been modeled. Rest stops are public/local standing areas, not private bedrooms. No anonymous respawn crowds or forced chunk tickets.

Routine state comes from the same active-time clock as the economy, not client time. Navigation is native; no teleport between stops. Spawning only near a real player with loaded valid stations. When a destination is unloaded, work stops instead of claiming arrival. Existing vendors keep their work hours and existing meal logic.

## Acceptance criteria

- Static generator: each activity, social and rest cell belongs to reachable public space; all thirty new cells distinct; previous route and gate checks unchanged.
- Native test: all ten routines bind to exactly one identity, transition at specified times and repeat daily; start times are staggered.
- Dedicated multiplayer test remains required: confirm arrival at the stop, collision, despawn/chunk persistence, NPC count and MSPT with multiple players. Do not infer visual density from registry size.
- Next physical and social improvements: worker rest shelters and non-player residences separate from player rent; actual local meals and shifts for additional workers; Calderas food distribution; further microzone progression. No additional automatic economic output until inputs and consumption are conserved.
