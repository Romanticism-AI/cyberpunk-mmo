# NEON DISTRICT — V15: microzones and living population

## Baseline and design rule

V14 passed 108 required native tests and 76 Python tests; the Foundry/Pump route is 712 blocks. V15 changes one formerly generic parcel, does not expand the 1024 × 768 boundary, and retains the V14 economy and historic starter loops. No real-player save migration or public launch.

Distinguish three access types: public streets require no level; restricted facilities depend on personal access rules; restored infrastructure is a permanent world state. A player's arrival never resets the world. Do not gate ordinary residential routes behind missions.

## Implemented microzone: Galería de Regulación

Coordinates: tile 64..127 / -192..-129, sealed enclosure X70..88, Z-181..-169, floor Y64 and roof Y69, shutter X78..80, Y65..68, Z-169. No invisible collision. Public diagnosis terminal (79,65,-166); internal reserve terminal (79,65,-177). Public work shelter and tank assembly on eastern parcel. No public road is removed.

Lore: an isolated pressure regulation reserve was closed after failure of hydraulic supply. Lázaro needs a certified inspection, Bram must provide a replacement to Niko, and an independent mechanic must restore the actual pump.

| Stage | Actor | Action | Outcome |
|---|---|---|---|
| Diagnosis | Lázaro and recovery specialist | Visit staffed exterior terminal during shift and inspect. No payment or fictional material reward. | Persistent survey. |
| Supply | Bram, logistics specialist, Niko | Complete the existing funded pump-kit shipment after survey. Kit withdrawn from Foundry. | Persistent delivery witness. |
| Commission | Niko and mechanic R2 | Actual degraded pump repair using its local delivered kit. | Persistent opening; twelve shutter blocks removed when loaded, roof remains. |
| Operation | Niko, logistics specialist, Elena | Pick up two potable waters at pump, deliver to reserve. | Local stock 0–4, no extra water creation. |
| Retail | Elena | Buy one bottle for 7 cr, after opening, during staffed shift. | One local unit consumed; proceeds return to food treasury. |

Three distinct specialized accounts are required; no additional numeric character level for entry. Existing pump repair with a personal kit is still available and does not advance the restoration. If a kit had already arrived before the survey, the next qualifying delivery is required. Opening is irreversible; the water reserve starts empty. There is no new T3 farm.

Reserve replenishment: 2 bottles per manifest, only when central stock >=8 (leaves at least six), local stock <=2, budget after reservations covers 20 cr wage and 160 cr reserve. The wage is debited once at procurement; one logical custody, expiry two active days; returned or expired shipments remain prepared at the pump. Settlement requires physical presence at staffed Elena terminal. Food treasury receives retail revenue; the industrial budget pays the distribution service as public subsidy. No duplicate central inventory. No offline convoy.

District Link shows shared stage and active logistics objective. Commands: /district metro gallery status|inspect|pickup|deliver|return|buy. At the survey terminal crouch-click inspects; at Niko crouch-click picks up eligible reserve shipment or settles pump kit, otherwise existing repair; at Elena crouch-click delivers or buys. Physical terminal validation occurs at closed installation, opening reconciles loaded blocks only.

## Six additional persistent metropolitan NPC identities

| NPC | Role | Station X/Z | Rest X/Z |
|---|---|---|---|
| Lázaro | Inspector and first stage | 80/-166 | 84/-166 |
| Elena | Water reserve operator; appears only after reopening | 80/-177 | 84/-177 |
| Rita | Pipe worker, explains infrastructure | 95/-158 | 95/-152 |
| Gael | Resident, describes local scarcity | 99/-158 | 99/-152 |
| Simón | Calderas porter, explains trade movement | -354/96 | -358/96 |
| Yara | Dock worker, explains manifest depletion | 476/104 | 476/108 |

28 named metropolitan staff/resident identities (27 before gallery opening) plus historical residents, faction NPCs and Militech patrols. Each new NPC uses existing persisted UUID, loaded chunk and proximity spawning, scheduled work/rest endpoints. Four are contextual NPCs, not vendors or simulated producers. They do not consume rations or have private homes assigned in this revision. Existing named worker meal behavior remains. No claim that all 28 are loaded simultaneously.

## Population direction for the definitive alpha (design targets, not implemented)

Avoid one vendor per building and hundreds of always-ticking entities. Target 64 named metropolitan civilian/worker identities after additional service loops; keep existing historic and faction actors outside that count. Initial role distribution proposal:
- Los Bloques and Ventilación: 14, including tenants, repair workers and resident services.
- Calderas and Patios de Turno: 10, including cooks, vendors, porters, visitors.
- Bajo Puente and Pasaje del Humo: 7, including clinic staff and displaced residents.
- Sumidero and Escorias: 9, including sorters, dismantlers and local supervisors.
- Fundición and Hornos: 7, including workshop workers, loaders, food vendors.
- Puerto and Aduana: 8, including stevedores, clerks and shift supervisors.
- Cordón and Reservorio: 9, including electrical/hydraulic maintenance and civilian staff.

These are not a cap or a verified performance target. Add cohorts only with coherent geometry, arrival/rest destinations, dialogue and meaningful behavior; measure loaded entity count and server tick performance with multiple clients. Avoid giving decorative NPCs fictitious resource output or identical contracts. Further density can use scheduled workers and visitors rather than anonymous respawns, after testing.

## Further unlockable microzones (design, not implemented)

1. **Cámara de Clasificación / Sumidero.** A sealed salvage enclosure with failed machinery. Vico issues inspection; Inez verifies a finite structural frame; delivery of appropriate repair components and installation by mechanic opens the worksite. Reward: access to local T2 sorting jobs backed by imported stock, not renewable advanced ore. Public salvage remains accessible.
2. **Almacén bajo custodia / Aduana.** A bonded warehouse where Ciro certifies real manifests; the community completes independent deliveries and Militech authorizes the interior. Unlocks inspected storage and bounded contracts, never exterior travel. Unauthorized actors may use an alternative faction route only if a genuine clandestine stock system is implemented.
3. **Sala de descontaminación / Bajo Puente.** A clinic annex with inactive sanitation equipment. Iris requests medical and chemical supply, a mechanical repair and qualified clinical certification. Unlocks treatment consumables backed by actual local stock and patient consent; no free cyberware.
4. **Galería eléctrica / Cordón.** Noa certifies retired equipment; controlled recovery and a technical repair unlock a licensed diagnostic service. Requires defined energy accounting and existing T2/T3 provenance; do not grant advanced gear automatically.
5. **Pasaje de servicio / Patios de Turno.** A formerly inaccessible maintenance passage opens after recorded housing repairs; gives a useful pedestrian shortcut without obstructing the main route or invalidating cargo checks.

Order: certify V15, measure active economy and population, implement Calderas food distribution next, then sorting/clinic microzones. Use the same durable world state pattern without copying the water logic.

## Tests and limitations

Static graph checks the room is inaccessible before opening, reachable after shutter removal, public staff approaches and interior NPC positions, plus all historic routes. Native geometry test executes the authored tile and checks physical closure/opening and NPC endpoints. Ledger test verifies three professions plus a separate distributor, stock, wage, persistence and no double settlement. Requires CI and dedicated multi-client route, NPC and throughput testing. V15 has not been merged or opened to real players.
