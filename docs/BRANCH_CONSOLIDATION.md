# Branch consolidation — 2026-12-02

Official branch: main. Source head of accumulated game: 3cb27f98efa4b9442889a83a9c88ef2ecad1f383 (V4.3). Previous main: 3d5fd5e9e5dd882c7009014b7237a91916e8f2c6. A two-parent merge preserves both histories without forced update. The earlier main's only distinct commit changes AGENTS.md (retired) and AUTOMATIZACION.md; current docs/AUTOMATIZACION.md contains the same technical guidance, now updated for main. GDD 02 copied from docs/district-01-gdd with status note.

Historical branch audit: comparisons against V4.3 (ahead = commits unique to historical branch; behind = commits unique to V4.3). Old branches retained for exact diffs; not active development. Feature-level reconciliation, not claim of byte-for-byte merge of every divergent commit.

| Historical branch | Ahead / behind | Disposition |
|---|---:|---|
| main (old) | 1 / 463 | merge parent and preserve technical guidance |
| docs/district-01-gdd | 11 / 437 | GDD 02 recovered into official docs |
| experiment/cyberspace-namespace | 0 / 415 | ancestor |
| experiment/unified-runtime-next | 0 / 417 | ancestor |
| experiment/contact-reputation | 4 / 415 | District Link reputation and private offers supersede |
| experiment/npc-dialogue | 5 / 415 | Link conversations, service actions, tracking, professional tree replace prior interfaces |
| experiment/profession-profile | 3 / 415 | Link careers and professional talents |
| experiment/mission-journal | 2 / 415 | Link phone and tracking |
| experiment/mod-parity-preflight | 1 / 417 | check_mod_parity.py matches exact blob SHA 84f48bf1eeb32f1a8c4ff8bb3d2d234dfbaf1a7b |
| experiment/district-protection-next | 2 / 425 | current DistrictProtection + environment GameTest |
| experiment/district-shared-recovery | 2 / 425 | current NPC/player leases + GameTest |
| experiment/cyberware-body-ui | 2 / 434 | current CyberwareScreen retained; old UI is reference |
| experiment/cyberware-visuals | 1 / 434 | retired agent docs only |
| experiment/district-01-unified | 1 / 425 | retired agent docs only |
| experiment/district-integration | 12 / 444 | current clinical sites, map installer, interior regressions replace old namespace |
| experiment/district-playable-cyberware | 1 / 430 | retired agent docs only |
| experiment/district-wardrobe | 1 / 433 | retired agent docs only |
| experiment/faction-life | 1 / 436 | retired agent docs only |
| experiment/workshop-loop | 12 / 444 | current delivery, housing, workshop services replace old pilot |
| phase0/chatgpt-integration | 1 / 454 | retired agent docs only |
| phase0/gametest-validation | 1 / 461 | retired agent docs only |
| phase0/restore-layout | 1 / 462 | retired agent docs only |
| work/organizations-world | 3 / 418 | S02 and Q01 fixtures and route tests present in current DistrictMapGameTests |
| work/professions-economy | 6 / 418 | current clinical consent, XP, treatment payment and independent progress; old branch-scoped agent scripts retained only in historical ref |

No wholesale merge of old calleviva sources: this would reintroduce retired namespaces and conflicting ledgers. Unverified individual differences remain available in their historical refs. Any useful missing functionality must be ported to main by targeted diff, not resumed on legacy branches. No branch deletion, no scheduled agent reactivation, no public release.
