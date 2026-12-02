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
