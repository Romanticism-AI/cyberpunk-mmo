# U01/U02 — ecology, water, food and community supply

## U01 hunting
Cooking generates organic offcuts from actual material conversion. Each new rat consumes two organic units; maximum three registered individuals. UUIDs persist; missing entities are reconciled only in loaded habitat. Ordinary melee, fists and managed POWER/TECH/SMART weapons hunt registered rats in U01; not PvP or arbitrary external guns. No kill XP. Bodies can be sold to Ivo for cooking/trade XP, or butchered at Cook N2 with a knife. Ivo processes bodies in separate stages. Skewers consume meat and a stick. The existing rank-gated U01 hunting order remains available when demand and budget permit.

## U02 water and crops
The well supplies up to 32 bottles of stagnant water per active day. Purification at the industrial machine costs 1 credit and one raw water bottle; no charcoal is consumed. Utility treasury persists; clean water is used for both irrigation and drinking. The canteen sells limited imported sealed water (2 credits) and one daily cup of relief for severely thirsty players while stock lasts. See HYDRATION.md.

Four fixed plots: two public, two protected for Alchemist N2. Only vanilla wheat and beetroot are harvested; older mutant-grain item stacks remain millable for compatibility. Hold beetroot seed to plant beetroot, otherwise wheat. Seeds are returned with a successful harvest. Base growth: wheat 5 minutes (public) / 8 minutes (protected); beetroot 4 / 6. Base yields 3 / 5. All consume one seed and treated water, protected beds also require serum. Alchemist rank and existing talents shorten growth, improve yield. Actual wheat and beetroot appearance is rendered using vanilla crop models in 8 saved-clock stages, never vanilla random ticks. Public mature crops can be taken by another player or raided once by a nearby rat. Protected owner priority lasts one district day; other qualified alchemists can recover afterward. Neutral accreditation: pay for treatment and synthesize serum from clean water and bioprotein. Q01-specific maintenance remains separate.

Starter kit: 2 credits, wheat/beetroot seeds, bottle and sticks. Refill: 1 credit, both seeds. Supply import bounded. Mill two wheat into one flour; pizza consumes flour, protein and substrate. Beetroot edible and restores one hydration point. B01 retains its prior culture rules.

## N02 community kitchen
Daily demand: eight abstract neighborhood meals and nine named workers on U02 maps. Named workers physically travel to Ivo for a finite meal during staggered breaks (Ivo eats at his own station); prior meal debt slows work movement. Neighborhood meals use a bounded civic subsidy, not individual simulated NPC visits. Workers already carrying important cargo finish their route before a meal break.

Paid external raw imports go into Nela's finite depot, not directly into Ivo's stock. Rook collects up to six units and delivers only when physically at the canteen with Ivo present; cargo persists and has priority over new work. If the local stock stays low, Ivo offers a paid four-bioprotein contract to known contacts; acceptance remains voluntary. After a minute of shortage with four or fewer rations, Mara publishes a public emergency offer accessible without prior contacts or profession rank. One exclusive order with ten-credit escrow and reserved protein capacity; only its owner can deliver, cancel or receive payment. Both routes share the same order and daily completion limit.

The district may simulate without a player in its area if all nine actual workers are in entity-ticking chunks; no chunk tickets are created. If chunks unload, the server stops or pauses, no food or logistics are fabricated. Raw external trade remains a bounded economic abstraction. No claim of autonomous rat hunting by NPCs.

## Acceptance
Install a new disposable map for the machine, crop displays and communal furnishings. Older maps retain the paid vanilla fixture; no automatic destructive map migration. Real client visual and simultaneous multiplayer acceptance remain necessary. Inventory/ledger save is not abrupt-crash atomic.
