# V12 · Regional supply, not renewable advanced ore

V11 validated baseline: 101 required tests. No real world migration required. T2 imports no longer refill nodes at midnight. Nela's treasury buys lots and funds all courier wages at procurement; capped 120 cr and 12 units per active day, leaving 200 cr at purchase. Four route slots, one manifest each, two to six units per lot, bounded by missing destination stock. Ciro receives the purchased manifests at Puerto Seco (- warehouse adjacent to the capital depot at 480,104). Nara accepts local parts at (480,48). Import remains an explicit off-map transaction, not a simulated convoy crossing the alpha border.

| Destination | Node family | Inspection | Receiver | Wage |
|---|---|---|---|---|
| Sumidero | CH T2 node 2 | west -160,168 | -288,340 | 36 + 2/u |
| Escorias | CH T2 nodes 0,1 | east 416,232 | 32,424 | 28 + 2/u |
| Cordón | EL T2 nodes 3,4 | east | 352,-100 | 30 + 2/u |
| Puerto | EL T2 node 5 | direct local | 480,48 | 12 + 2/u |

A specialist logistics player collects at staffed Ciro terminal, checks scale if applicable, delivers in working hours with normal job quota and receives the previously reserved wage. The same lot enters the specific extraction node stocks. No item stack duplication; cargo tracked in ledger, existing movement restrictions apply. Return/timeout releases same funded manifest without paying twice. Persistent stock, escrow and custody checked. Players may gather initial stock until depleted. No automatic replacement if no courier or treasury; trade, ordinary T1 jobs and local survival remain. This is a deliberate dependency, must test low population and cash flow. No additional material from a decorative node or from the public project. Delivery terminal right click consults; crouch-click checks/receives; command /district metro supply <destination> selects a lot.

Future: move kitchen/production physically, regional consumable stock, territorial criminal economy, urban architecture. These are not implemented by this change.