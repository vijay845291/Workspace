# Yearly benefit plan setup: how it works (draft)

Diagram: `process-flow-draft.png` (source `process-flow-draft.svg`, drawn by `tools/draw_process_flow.py`).

## In one sentence
Each year, for each exchange and quarter, the business team takes the new plans from BPL, checks and adjusts them in BSS, a second person approves, and the system then switches everything live at once.

## Who does what
| Role | What they do in the setup |
|---|---|
| **Admin** | Opens the renewal window. Can also retry, cancel or re-pull a setup when something goes wrong. |
| **Requester** (Admin or CDM) | Starts the setup. |
| **Business team** (CDM or Business) | Does the work: confirms carriers and benefit types, maps the plans, sets up the plan year. |
| **System** | Loads the plans, runs the checks, makes everything live, and confirms the result. |
| **Reviewer** (CDM or Business, not the requester) | Approves the setup or sends it back. |
| **Everyone** | Sees what is live, read only. |

## The steps
1. **Open the renewal window.** An Admin opens a window for one exchange, one quarter and one plan year. The window can be open for at most three months. A setup can only be started while its window is open.
2. **Create the setup.** The requester starts the setup and enters the first day of the new plan year. Only one setup can be open for the same exchange, quarter and plan year.
3. **Load plans from BPL.** The system reads the plans from BPL (it never changes BPL) and sorts every plan:
   - **New:** not in BSS yet. It is added, but stays hidden from everyone until the setup is activated.
   - **Continuing:** unchanged. Nothing to do.
   - **Renamed:** same plan, new name. The new name will apply from the first day of the new plan year.
   - **Going away:** in BSS but no longer in BPL. It is proposed for ending; nothing ends yet.

   The system also suggests a carrier for each new plan where it can.
4. **Confirm benefit types and carriers.** The business team checks anything new in BPL: a new benefit type is mapped to an existing one or added; a new BPL carrier gets an offering carrier. This step is finished when its checks pass.
5. **Map the plans.** The business team:
   - gives every new plan an offering carrier, many plans at once where they share a BPL carrier;
   - confirms or keeps each going-away plan (a kept plan needs a reason). Confirmed plans will end on the last day of the current plan year;
   - checks the base plan of each new plan, one at a time, for a selection, or by file upload.
6. **Set up the plan year.** The business team adds the new plan year and changes only what is different from last year: rules, bundles, defaults and supplements. Everything else carries over without copying.
7. **Check and compare.** The system runs every check and compares the new year with the same quarter last year and with the most recent quarter of the exchange. Any difference that nobody made through the setup blocks approval.
   - **Checks pass? No:** the screen lists what failed and links to the records. The business team fixes them and the checks run again.
8. **Approve.** A reviewer who did not create the setup looks at the summary and the comparison.
   - **Approve? No:** the reviewer returns the setup with a reason to the step that needs work. Work already done is kept.
9. **Activate.** The system makes the setup live in one step: all new plans become visible together, confirmed going-away plans end on the last day of the current plan year, and renamed plans take their new names. If anything fails, nothing changes and an Admin can try again.
10. **Reconcile and close.** The system confirms that what went live matches exactly what was approved, stores the report, and closes the setup.

**Live offering.** From then on, everyone can see the live plans, carriers, bundles and rules for each exchange, quarter and plan year, read only.

## Not shown on this page (separate exception page later)
- BPL cannot be read, or sends invalid data: nothing is loaded; an Admin retries.
- BPL changes after the plans were loaded: approval is blocked until an Admin re-pulls; work on unchanged plans is kept.
- An Admin cancels a setup before it goes live: its new plans are removed (they were never visible).
