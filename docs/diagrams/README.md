# Diagrams

Diagrams follow the TriNet house style of the team documents in `input/reference/team-docs` (Prospect, Bundles, Plan Mapping, Census to Quote).
Edit the generator, never the images, then render the PNGs (headless Chrome, 2x) and put them into the Word documents.

| Image | Used in | Generator |
|---|---|---|
| `benefit-plan-lifecycle-house.png` | **PRD 5. Process overview** (walkthrough: `benefit-plan-lifecycle.md`) | `tools/draw_lifecycle_house.py` |
| `e2e-conceptual-solution.png` | E2E Conceptual Solution | `tools/draw_house_diagrams.py` |
| `e2e-logical-current-state.png` | E2E Logical Solution (current state) | `tools/draw_house_diagrams.py` |
| `e2e-logical-future-state.png` | E2E Logical Solution (future state) | `tools/draw_house_diagrams.py` |
| `tdd-component-diagram.png` | TDD 7.1.1 Component Diagram | `tools/draw_house_diagrams.py` |
| `tdd-sequence-1-create-and-load.png` | TDD 7.2.1, use case 1 | `tools/draw_house_diagrams.py` |
| `tdd-sequence-2-complete-phase.png` | TDD 7.2.1, use case 2 | `tools/draw_house_diagrams.py` |
| `tdd-sequence-3-approve-and-activate.png` | TDD 7.2.1, use case 3 | `tools/draw_house_diagrams.py` |
| `tdd-sequence-4-retry-cancel-repull.png` | TDD 7.2.1, use cases 5 to 7 | `tools/draw_house_diagrams.py` |
| `process-flow-phases.png` | Summary (slides), walkthrough `process-flow.md` | `tools/draw_process_flow.py --cards` |

Commands:
```
python -I tools/draw_lifecycle.py docs/diagrams/benefit-plan-lifecycle.svg
python -I tools/draw_lifecycle_house.py docs/diagrams/benefit-plan-lifecycle-house.svg
python -I tools/draw_house_diagrams.py docs/diagrams
```

The lifecycle steps are defined once in `tools/draw_lifecycle.py` (`PHASES`), which `draw_lifecycle_house.py` reads. The other lifecycle options compared on 29-Nov-2026 (colourful, highlighted headings, phases as columns) are in `archive/diagrams-superseded-29-Nov-2026/lifecycle-options/`.
