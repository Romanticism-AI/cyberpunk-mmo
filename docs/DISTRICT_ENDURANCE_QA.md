# District endurance acceptance

The existing single-day joint simulation remains mandatory. The same physical workers then continue for three more 24,000-tick days with biofood, sewer and agriculture enabled. No injected supplies, teleportation or daily reset. This is a player-absent stress fixture, not a claim that hunger never occurs: shortages and missed meals are measured rather than concealed. Existing map tests cover geometry; wild animals require eligible players and are not exercised by this fixture.

The test verifies stable civilian identities and health, bounded stocks and treasuries, conservation of workshop/merchant transfers and ordinary exports (no player sales or special fertilizer lots in this scenario), incident history and rest closures, paused ledger, and saved food, cargo, treasury and faction state at midnight. The controller is re-created twice without replacing entities. This tests SavedData serialization, not a dedicated-server restart. Per-role observations report home, panic, blocked-route samples and longest consecutive blocked duration. No strict route-time threshold is imposed before baseline measurements are available.

`district_endurance_three_days` is mandatory in every headless profile. `ND_ENDURANCE_DAY` and `ND_ENDURANCE_NPC` are diagnostic telemetry. Verified on commit `f4801d2e1b81da3344b07dca9ff31a43d1a8bebe`, run `47752600600`: all three profiles passed (113 baseline, 114 FramedBlocks, 117 TaCZ). Each reported the same three-day telemetry below. New revisions still require independent validation.

| Day | Resident meals / 9 | Outside meals / 8 | Remaining rations | Kitchen funds | Cumulative industrial harvests |
|---|---:|---:|---:|---:|---:|
| 1 | 9 | 8 | 7 | 132 | 1 |
| 2 | 9 | 6 | 0 | 143 | 2 |
| 3 | 7 | 3 | 0 | 138 | 4 |

The critical second industrial lot improved day 3 from six to seven resident meals; water and substrate are still paid and finite. No real player deliveries, wildlife harvesting, client interaction, dedicated restart or concurrent authenticated players are certified by this test.
