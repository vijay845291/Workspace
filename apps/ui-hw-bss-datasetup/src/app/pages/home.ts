import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { PagePanel } from '../shared/page-panel';
import { Area, AreaTile } from './area-tile';
import { HomeFacade } from './home.facade';

/** SVG path data of the area icons (24 × 24, stroked), from the approved mock. */
const ICONS = {
  setups: 'M9 5h11M9 12h11M9 19h11M4 5l1 1 2-2M4 12l1 1 2-2M4 19l1 1 2-2',
  windows: 'M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM16 3v4M8 3v4M3 11h18',
  plans: 'M12 3l8 4v5c0 5-3.5 8-8 9-4.5-1-8-4-8-9V7z',
  carriers: 'M3 21h18M5 21V8l7-5 7 5v13M9 21v-6h6v6',
  rules: 'M4 6h10M4 12h16M4 18h7M17 4a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM14 16a2 2 0 1 0 0 4 2 2 0 0 0 0-4z',
  overview: 'M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1zM15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z',
  library: 'M9 11l3 3 8-8M20 12v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h9',
  audit: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2',
};

const AREAS = {
  setups: { link: '/setups', icon: ICONS.setups, title: 'Setups', description: 'Run the yearly setup for an exchange, quarter and plan year, through six phases to activation.' },
  windows: { link: '/windows', icon: ICONS.windows, title: 'Renewal windows', description: 'Open the window for each quarter and plan year; at most three months long.' },
  plans: { link: '/plans', icon: ICONS.plans, title: 'Plans', description: 'Full plans, bundle plans, default plans and base to regional plan mappings, by exchange, quarter and plan year. Read only.' },
  carriers: { link: '/carriers', icon: ICONS.carriers, title: 'Carriers', description: 'Offering carriers, their BPL carrier, name history and ZIP availability.' },
  rules: { link: '/rules-and-configs', icon: ICONS.rules, title: 'Rules and configs', description: 'Rule sets, rule flags and configs, carrier rules and NAICS defaults, per exchange, quarter and plan year. Read only.' },
  overview: { link: '/offering', icon: ICONS.overview, title: 'Offering overview', description: 'One tile per exchange and quarter: live, in setup or not set up, with counts.' },
  library: { link: '/validation-rules', icon: ICONS.library, title: 'Validation rule library', description: 'The checks that run on every setup: versions, test runs and approvals.' },
  audit: { link: '/audit', icon: ICONS.audit, title: 'Audit log', description: 'Every change, decision and approval: who, when, old and new values.' },
} satisfies Record<string, Area>;

/** Home page (TDD 10): the work areas as tiles, each with one line of counts. */
@Component({
  selector: 'app-home',
  imports: [PagePanel, AreaTile],
  providers: [HomeFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .lead { margin: 0 0 18px; font-size: 15px; padding-right: 100px; }
    ul { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 16px; }
    .stat { margin-top: auto; border-top: 1px solid var(--ro-line); padding-top: 10px; color: var(--ro-muted); font-size: 12.5px; display: flex; gap: 14px; flex-wrap: wrap; }
    .stat b { color: var(--text); }
    @media (max-width: 960px) { .lead { padding-right: 0; } }
  `,
  template: `
    <app-page-panel title="Welcome to BSS Data Setup" [welcome]="true">
      <p class="lead">Set up each exchange and quarter for the new plan year, and see what is live once it is approved.</p>
      <ul aria-label="Work areas">
          <li>
            <app-area-tile [area]="areas.setups">
              @if (facade.setupCounts(); as c) {
                <span class="stat"><span><b>{{ c.inProgress }}</b> in progress</span><span><b>{{ c.awaitingApproval }}</b> awaiting approval</span></span>
              }
            </app-area-tile>
          </li>
          <li>
            <app-area-tile [area]="areas.windows">
              @if (facade.openWindows() !== null) { <span class="stat"><span><b>{{ facade.openWindows() }}</b> open now</span></span> }
            </app-area-tile>
          </li>
          <li><app-area-tile [area]="areas.plans" /></li>
          <li>
            <app-area-tile [area]="areas.carriers">
              @if (facade.carrierCount() !== null) { <span class="stat"><span><b>{{ facade.carrierCount() }}</b> offering carriers</span></span> }
            </app-area-tile>
          </li>
          <li><app-area-tile [area]="areas.rules" /></li>
          <li>
            <app-area-tile [area]="areas.overview">
              @if (facade.quarters(); as q) {
                <span class="stat"><span><b>{{ q.live }}</b> of {{ q.total }} live</span><span><b>{{ q.inSetup }}</b> in setup</span></span>
              }
            </app-area-tile>
          </li>
          <li><app-area-tile [area]="areas.library" /></li>
          <li><app-area-tile [area]="areas.audit" /></li>
        </ul>
    </app-page-panel>
  `,
})
export class Home {
  protected readonly facade = inject(HomeFacade);
  protected readonly areas = AREAS;
}
