# V12 · Regional supply, not renewable advanced ore

V11 validated baseline: 101 required tests. No real world migration required. T2 imports no longer refill nodes at midnight. Nela's treasury buys lots and funds all courier wages at procurement; capped 120 cr and 12 units per active day, leaving 200 cr at purchase. Four route slots, one manifest each, two to six units per lot, bounded by missing destination stock. Ciro receives the purchased manifests at Puerto Seco (- warehouse adjacent to the capital depot at 480,104). Nara accepts local parts at (480,48). Import remains an explicit off-map transaction, not a simulated convoy crossing the alpha border.

| Destination | Node family | Inspection | Receiver | Wage |
|---|---|---|---|---|
| Sumidero | CH T2 node 2 | west -160,168 | -288,340 | 36 + 2/u |
| Escorias | CH T2 nodes 0,1 | east 416,232 | 32,424 | 28 + 2/u |
| Cordón | EL T2 nodes 3,4 | east | 352,-100 | 30 + 2/u |
| Puerto | EL T2 node 5 | direct local | 480,48 | 12 + 2/u |

A specialist logistics player collects at staffed Ciro terminal, checks scale if applicable, delivers in working hours with normal job quota and receives the previously reserved wage. The same lot enters the specific extraction node stocks. No item stack duplication; cargo tracked in ledger, existing movement restrictions apply. Return/timeout releases same funded manifest without paying twice. Persistent stock, escrow and custody checked. Players may gather initial stock until depleted. No automatic replacement if no courier or treasury; trade, ordinary T1 jobs and local survival remain. This is a deliberate dependency, must test low population and cash flow. No additional material from a decorative node or from the public project. Delivery terminal right click consults; crouch-click checks/receives; command /district metro supply <destination> selects a lot.

## Fundición Este: independent production
Regional scrap deliveries no longer replenish Taro. Both flete routes transfer actual CH to a separate local warehouse (16 CH, target 12, 8 EL, 6 kits). The public industrial shift at Rhea's terminal delivers 2 CH + 1 EL from original player inventory to that warehouse. Core jobs, worker supply and production retain their own original ledger. Reserved incoming cargo counts against the correct destination.
Bram at (352,300) offers mechanic-specialist jobs using this stock, 1 kit per order (2 at rank 3), 18 cr each from existing industrial budget, 240 ticks of continuous base work per kit. Reservation consumes wages once; expiry/cancellation refunds. Each kit consumes 2 CH + 1 EL and enters only the foundry output stock. Retail costs 55 cr credited to industrial budget, no invented external income. No instant transfer to Nela or other market. Physical covered bench, NPC, tracking and controls. No automatic production or demand without inputs.
Future: regional food production, physical kit distribution, territorial criminal economy, architectural depth. These are not implemented by this change.