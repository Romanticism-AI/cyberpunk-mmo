# Resource ecology V4 — 2026-12-02

Supersedes V3 extraction quantities, fixed guano deposits, damage restrictions and public B01 farming. Experimental branch only.

## Recovery yield
Server roll, independently of quality; one successful extraction consumes actual available stock. Organics always yield 1. Scrap T1–T3 1–3; components T1/T2 1–3, T3 1–2. Rank beyond tier, tool power and precision increase expected yield. Baseline probabilities (minimum rank/tool, no precision), standard grade:
| Material | P(1)/P(2)/P(3) | Mean | Unit NPC bid | Gross per extraction |
|---|---|---:|---:|---:|
| Scrap T1 | 58/37/5 | 1.47 | 6 | 8.82 |
| Scrap T2 | 58/36/6 | 1.48 | 22 | 32.56 |
| Scrap T3 | 69/27/4 | 1.35 | 44 | 59.40 |
| Components T1 | 69/28/3 | 1.34 | 18 | 24.12 |
| Components T2 | 77/20/3 | 1.26 | 36 | 45.36 |
| Components T3 | 85/15/0 | 1.15 | 76 | 87.40 |

These are arithmetic expectations, not observed player income. Actual stock, merchant demand, tool wear, travel and quality affect revenue. U01 and S03 consume conserved reserves; surface NPCs retain their original fixed batches; frontier NPCs use single-unit batches.

## Living ecology
U01: 10 normal rats and 6 bats maximum. Every living individual has its own timer: rat 70–120 s, bat 90–150 s. Physical low-profile piles appear on safe loaded ground within horizontal radius 2 of the animal, not fixed dispensers. Zone caps 10 dung and 6 guano; each pile yields one, expires after 300 active seconds. Rat production consumes one actual organic waste unit; meals replenish waste. Bats represent a wider external ecosystem. Legacy stock is transferred to physical piles; no fixed new supply. Bat death opens an independent 40 s vacancy timer, global spawn spacing 10 s, conditional on safe loaded roost. Rat/mutant existing minimum delays 60/90 s. Deep condensed substrate remains a block, max reserve 3, 180 s per unit, at least two living mutants and 5 organic units, consumes 3.

## Hunting versus recovery
No level-based invulnerability on authorized player attacks. Normal rat drops one body; bat and mutant leave recoverable physical remains, 180 s expiry; qualified killer has 20 s priority. Bat recovery N6 + butcher knife, mutant N15 + territorial permission + sealed sampler. Unqualified killer can kill but cannot recover higher-tier samples or earn their recovery XP; a qualified player may recover them. No new poaching punishment. Environmental/non-player damage restrictions remain. Mutant HP 28/armor 3.

T3 tools made at Taro (N15/R3): hydraulic shear 4 scrap+2 components, 220 uses; circuit extractor 3+3, 140; sealed substrate corer 3+2, 120; sealed biological sampler 2+2, 80. Existing drill ID preserved for shear. Separate exact tool checks. Placeholder models/textures.

## Food and fertilizers
B01 becomes industrial emergency fallback, not public player farm. Legacy pending public batch honored, no new public batches. Ivo can start at most one industrial batch per active game day, during work hours, if rations <=8, protein <=2, no unprocessed rat stock, 2 substrate units, 4 cr and potable water reserve >2 when U02 active. Consumes 2 substrate, 4 cr, 1 water if U02; 180 active seconds produces 4 base protein portions. Legacy items still accepted. Ordinary rat meat processing uses sanitation/energy (1 cr), not manure; bat pantry separate. Pizza uses two protein portions and flour (if agriculture enabled); serum uses filtered water and T1 dung rather than protein. Ivo buys T1 dung; Nela trades advanced fertilizers as separate tier/grade lots (caps 4 T2, 2 T3; combined special stock cap 24). Standard bid 20/40, resale 31/62. One special lot export per active day within shared 120 cr cap, if funds remain after ordinary exports. Fertilizer explicitly selected in hand: T1 quality improvement, T2 +2 yield and 15% shorter growth, T3 +4 and 30% shorter growth; yield cap 10 and growth floor 50%. Crop profitability remains to be measured.

## Validation
Local Java 21 compiled and ran ResourceEconomyTest (289820 assertions) and ResourceAccessTest (1003): both passed. Nine source blobs checked against commit d01a767. Includes exhaustive quantity/rank/tool/stock bounds, staggered vacancy timers, fauna caps and fertilizer growth floors. Added/updated NeoForge GameTests, including physical pile creation/extraction in map geometry. Full NeoForge compile, client rendering and multiplayer validation are NOT certified; previous CI failed, logs unavailable, and newer runs not yet verified. Further balance decisions must use measured play sessions.

## V4.1 — Physical recovery and industrial tool balance (2026-12-02)

Supersedes the V4 bat pickup and T3 recipes above. A whole bat carcass is recoverable with an empty hand or an ordinary held item, independent of level; only butchery remains N6/Cook R2 and requires a knife. The killer has a 20 s priority window even at level 1. Mutation sampling retains its N15, territory and sealed tool requirements. Basic carcass XP is 2 (tier 1) below N6; qualified recovery remains 5. Bats retain native flight and may flee upward/away from nearby authorized hunters when an air cell is available, without artificial melee immunity. Physical corpses still expire and can be lost if no safe landing exists.

Guano remains tier 2 and one unit per dynamic pile. Manual collection is accessible from N1/R1 with an empty hand, takes 18 s, gives contaminated grade, and awards basic recovery XP. The N6/R2 scoop improves duration and yields at least standard grade. Contaminated fertilizer has effective nutrient tier at most 1: no advanced yield or growth acceleration. It can be used at basic level with potable water. Nela's existing grade-aware pricing discounts contaminated T2 guano to 10 cr; standard is 20 cr. Her role is independent merchant, with limited stock for resale to growers and abstract external agricultural distributors. Local NPC-specific fertilizer consumption is not yet simulated. Ivo's T1 purchase remains a separate industrial emergency input. Hygiene/energy are operational expenses in the existing food treasury, not player meters.

T3 recipes (scrap + electronics): hydraulic shear 20+10; circuit extractor 12+14; sealed corer 16+10; sealed sampler 10+9. At standard T1 sale values their material opportunity costs are 300/324/276/222 credits. Actual acquisition cost depends on market and grade. These are provisional economic targets, not live playtest results. Added pure and GameTest assertions; NeoForge runtime verification pending.

Maintenance now consumes approximately one fifth of the manufacturing materials per repair of up to half durability (rounded up per material); T1/T2 maintenance unchanged. The Taro menu reads the authoritative recipe and repair cost. Nela's trade rows explain the finite resale stock. On 2026-12-02 the two independent Java 21 suites at commit dc16fae passed 1,123 and 289,840 assertions respectively; all nine local source copies matched their Git blob SHA-1. The new fauna integration marker is mandatory in both NeoForge CI profiles. No complete NeoForge build or headless server result is claimed for this revision.

## V4.2 — Local demand, cultivation and trade (2026-12-02)

- Ada may procure one clean T2 fertilizer lot from Nela only when rations <=4, protein <=2, empty civic plot/cargo/stock, unused daily planting quota, seeds available and drinking stock >1. The retail price must be <=36 cr (standard 31 cr) and the kitchen must retain 30 cr. Nela receives the real payment; the lot is removed from commercial stock. Ada carries a persistent nutrient reservation to the garden, spends it only at planting, harvests 4 rather than 2 beets after 204 rather than 240 active seconds, and physically delivers them to Ivo. Night exports reserve one useful lot in such a shortage. Contaminated fertilizer is never bought for civic use. Legacy player-owned civic plots can be harvested by their original owner; new player plantings and theft are blocked.
- Clean beetroot from U02 has a local buyer: Ivo buys three clean units at 4/5/6 cr per unit (standard/selected/premium), up to two combined fresh raw portions and finished meals, only with >=12 rations and at least 30 cr left after settlement. Exact inventory selection excludes contaminated items; a mixed clean lot is priced per item. With agriculture enabled, paid external fresh imports fill only a completely empty fresh pantry, leaving local supply room. NPC can prepare one fresh meal if rations >=16 and there are two portions, or during late work hours after player opportunity. Player kitchen contracts remain authoritative and exclusive. Meal retail stays 27 cr. Premium max input 18 + player wage 5 leaves 4 cr nominal margin before other operating costs. Ordinary wheat still feeds the mill/flour/pizza chain. Prices are provisional, not tested player profit.
- Fixed Ivo's readiness predicate so bat-only production can execute. Removed unrelated substrate requirement on NPC pizza. Fixed the manual-guano XP classification when a scoop breaks on the final use. Mismatched legacy fertilizer tier cannot silently transform into another material on sale. Added actual market fixture check to Ada's route and a route regression.
- CI scripts now compile and execute independent economy, access, resource, civic and produce policy suites. Added mandatory headless integration markers for civic procurement and local fresh food in both profiles. New physical/inventory GameTests are authored but not yet executed in NeoForge. Historical CI run 46928773952 failed and exposed no logs (BlobNotFound); no recent push workflow was available via the connector at review time.

### Independent validation evidence

Java 21 local verification at commit 2efb434: all 14 source copies (nine policy classes and five test classes) matched their repository Git blob SHA-1. Compiled together with javac --release 21, executed each main separately. 348,055 assertions passed. See evidence/resource-economy-v42.txt. This is policy arithmetic and deterministic rule validation, not NeoForge compilation, navigation or multiplayer evidence. No new push workflow run was returned by GitHub. Historical regression suites still include some old rank assumptions (e.g. 60 XP vs current rank-2 threshold of 600), which need targeted fixture migration when headless testing becomes available. Do not lower live progression to satisfy an obsolete fixture.

## V4.3 — Industrial demand and specialized materials (2026-12-02)

### U02 industrial demand

- The existing purification station accepts clean T3 condensed substrate only on-site, through the selected inventory slot. Twelve paid ordinary treatments establish demand. Purchase requires an exhausted medium and a real utility treasury with at least 8 cr remaining. No automatic restocking, player meter or raw water creation.
- Standard/selected/premium material pays 40/48/56 cr and activates 16/20/24 treatments at 3 cr instead of the normal 4 cr. The cycle recovers at least the purchase cost through treatment fees; actual demand and liquidity determine timing. Every successful discounted treatment uses one charge and one raw water item, and records the actual fee. Failed operations spend neither.
- Both demand and charges persist. Old saves default to zero and must establish actual use. U02's own payment receipt is recorded; Nela remains a separate finite reseller. The UI exposes actual state, prices and treasury.

### Advanced tools

All T3 fabrication inputs must be clean. Existing total quantities remain unchanged. The minimum advanced share is included within the totals, not added:

| Tool | CH T2+ | EL T2+ | Extra grade rule | Minimum opportunity cost |
|---|---:|---:|---|---:|
| DRILL | 4 | 3 | Standard+ | 418 |
| CIRCUIT | 2 | 5 | One advanced EL selected+ | 453 |
| CORER | 3 | 3 | Standard+ | 378 |
| SAMPLER | 2 | 3 | Standard+ | 308 |

Cost calculated from standard tier 1 and tier 2 sell values plus the minimum required selected EL; no additional fee is charged. T3 can substitute T2, but is not required. Industrial maintenance includes one advanced unit of each material family within existing repair totals. Selection is deterministic, most restrictive first, lowest tier/grade first. Server copies the usable inventory, validates full material allocation and output capacity before committing. Taro's menu shares the authoritative plan. Starter recipes are unchanged.

### U02 concentration

Clean T2 guano yields 4/5/6 doses with one treated water bottle; T3 condensed substrate yields 8/10/12 doses with two treated water bottles. Empty bottles supply the remaining containers. Grade affects batch output; each dose retains its tier and standard grade. Neutral chemistry accreditation, character N6/R2 or N15/R3 required. The selected slot is authoritative. Contaminated raw fertilizer remains eligible only for existing basic direct use, not industrial batches.

One enriched dose gives existing T2/T3 crop effects: +2/+4 crop yield, 15%/30% shorter base growth (subject to existing floor and max yield), quality boost. Public plots can accept a serum dose; protected plots consume their required serum and do not spend redundant additional fertilizer. Bottle returns are conserved. Hold the intended nutrient; crouch to select beetroot when both seed types are available. Raw direct use remains an option but its high opportunity cost is usually better justified by concentration.

At standard input opportunity value (4 cr purification), a T2/T3 dose costs 6 cr vs 7 cr for basic serum, excluding reusable containers, travel and labor. Purchased retail ingredients can cost more. Crop sale demand, lot sizes, pests, time and water costs still constrain realized profitability. These numbers are not playtest evidence.

### Verification

- Independent Java 21 IndustrialEconomyTest: 202,248 assertions passed. Six local source files verified against repository blob hashes; evidence in evidence/resource-economy-v43.txt.
- New headless GameTest checks finite procurement, paid purification, persistent charges, T3 material allocation, repair, exact selected nutrients, full-inventory cancellation and cultivation dose conservation. Added mandatory CI marker for both profiles. Authored, not executed.
- Four older professional GameTest scenarios (progress, rewards, talents, food menu) migrated to current rank thresholds and UTC quota behavior using save-state fixtures only. No live XP progression weakened. Other legacy tests still require review.
- GitHub returned no push run for 5c7fbae; latest visible older run 46936595646 failed and job 143659778219 returned BlobNotFound on log retrieval. Full NeoForge compile, client behavior, physical routes and multiplayer remain unverified.
