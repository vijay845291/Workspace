# Mock BPL responses

`MockBplClient` serves `{exchange}_{quarter}.json` from this folder for every exchange and OE quarter in PRD Appendix A. The format is the BPL contract in `BplPayload` (TDD 7.4, OI-26). `bss.setup.bpl.mock-behaviour` switches every response to `INVALID` (duplicate plan ID) or `UNAVAILABLE` (HTTP 503) to exercise E1.

Seeded BSS data comes in two sets, chosen by Liquibase context:
- `900-demo-seed.sql` (context `demo`, profiles `local` and `mysql`): the large TN-III Q1 data set with its 2026 plan year live (1039 active plans, 15 offering carriers, 5 bundles). It is generated with `TN-III_Q1.json` and `SCENARIO-Q1-2027.md` by `tools/generate_demo_seed.py` (`python -I tools/generate_demo_seed.py --seed 2027`); do not edit these three files by hand.
- `901-test-seed.sql` (context `test`, the automated tests): the small TN-III Q1 set (8 plans, and KP-7001 in Q2). The tests read their BPL fixture from `src/test/resources/mock-bpl-test/TN-III_Q1.json` (14 plans).

Only TN-III Q1 is seeded, so in the other quarters almost every plan loads as NEW.

**Plan IDs are unique per quarter** (questions.md Q-01): the same plan offered in several quarters has a different ID in each, with the same name and benefit type (Q-03, Q-04). The second digit of the number shows the quarter: 1–4 = TN-III Q1–Q4, 5 = AC, 6 = SM, 7 = SY, 8 = 8Y, 9 = AL (e.g. "Kaiser Gold HMO 2027" is KP-1001 in Q1 and KP-2001 in Q2; "Aetna PPO 100" is AE-3001 in Q1 and AE-9001 in AL).

| File | Plans | What it exercises |
|---|---|---|
| `TN-III_Q1.json` | 1113 | The 2027 scenario against the demo seed: unchanged, renamed, going-away, new plans of single- and multi-carrier BPL carriers, a brand-new BPL carrier (Oscar Health), new benefit type VIS2, carrier and attribute changes, new base plans. Counts, examples and the phase-by-phase path are in `SCENARIO-Q1-2027.md` |
| `TN-III_Q2.json` | 9 | KP-7001 continuing (seeded in Q2); Q1 plans offered again under Q2 IDs with the same names; HSA with dependent |
| `TN-III_Q3.json` | 10 | New carrier Cigna (must be mapped in Phase 02); second HighMark plan; VIS2 again |
| `TN-III_Q4.json` | 9 | New benefit types LIFE and STD; MetLife as a new carrier; bundle-exclusive life plan |
| `TN-I_AC.json` | 8 | California-only exchange; Blue Shield of California (new carrier); HSA with dependent; Kaiser plans named as in TN-III Q1 (KP-5001, KP-5101) |
| `TN-II_SM.json` | 7 | UnitedHealthcare in NY and NJ (one BPL carrier, several offering carriers); Guardian and EyeMed (new carriers) |
| `TN-II_SY.json` | 8 | Same exchange, second quarter: plans named as in SM under SY IDs; new benefit type LTD |
| `TN-IV_8Y.json` | 7 | South-east: Florida Blue, Humana, Davis Vision, MetLife (all new carriers); LIFE |
| `TN-XI_AL.json` | 8 | Multi-state: Aetna IL with HSA and dependent, plans named as in TN-III under AL IDs (AE-9001, KP-9102, VS-9001); MetLife dental and LTD |

No renewal windows are seeded: an Admin opens each window explicitly (PRD FR-01).

The other fixtures were written against the small seed. Against the demo seed, carriers they call new may already exist (Cigna, MetLife, Blue Shield of California, UnitedHealthcare, Guardian, EyeMed), benefit types LIFE, STD and LTD already exist, and KP-7001 in Q2 loads as NEW.
