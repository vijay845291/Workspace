import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Crumbs } from '../shared/crumbs';
import { RenewalWindow } from '../core/models';
import { Session } from '../core/session';
import { Modal } from '../shared/modal';
import { DayPipe } from '../shared/pipes';
import { WindowsFacade } from './windows.facade';

const STATE: Record<RenewalWindow['state'], { label: string; tone: string }> = {
  OPEN: { label: 'Open', tone: 'green' },
  OPENS_LATER: { label: 'Opens later', tone: 'blue' },
  CLOSED: { label: 'Closed', tone: 'grey' },
};

/** PRD FR-01: a renewal window is at most three months long (same rule as the backend). */
const MAX_WINDOW_MONTHS = 3;

type WindowForm ={ id: number | null; exchange: string; quarter: string; planYear: number; openDate: string; closeDate: string };

/** FR-01 — renewal windows (Admin writes). */
@Component({
  selector: 'app-windows',
  imports: [FormsModule, Modal, DayPipe, Crumbs],
  providers: [WindowsFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <div class="row between">
        <div class="stack tight">
          <app-crumbs title="Renewal windows" />
          <span class="muted">An Admin opens each window explicitly; a window is at most {{ maxMonths }} months long. Setups can be created only while their window is open. Changing dates does not affect setups already created.</span>
        </div>
        @if (session.can('window:write')) { <button type="button" class="btn primary" (click)="openNew()">New window</button> }
      </div>
      <section class="card">
        <div class="table-wrap">
          <table class="data">
            <thead><tr><th>Exchange</th><th>OE quarter</th><th>Plan year</th><th>Opens</th><th>Closes</th><th>State</th><th></th></tr></thead>
            <tbody>
              @for (w of facade.windows(); track w.id) {
                <tr>
                  <td class="strong">{{ w.exchange }}</td><td>{{ w.quarter }}</td><td>{{ w.planYear }}</td>
                  <td>{{ w.openDate | day }}</td><td>{{ w.closeDate | day }}</td>
                  <td><span class="chip" [class]="'chip ' + STATE[w.state].tone">{{ STATE[w.state].label }}</span></td>
                  <td style="text-align: right">
                    @if (session.can('window:write')) { <button type="button" class="btn sm" (click)="openEdit(w)">Change dates</button> }
                  </td>
                </tr>
              } @empty { <tr><td colspan="7" class="empty">No renewal windows yet.</td></tr> }
            </tbody>
          </table>
        </div>
      </section>
    </main>

    @if (editing(); as e) {
      <app-modal [heading]="e.id ? 'Change window dates' : 'New renewal window'" (closed)="editing.set(null)">
        @if (!e.id) {
          <div class="form-grid">
            <label class="field"><span>Exchange</span>
              <select class="select" [(ngModel)]="e.exchange" (ngModelChange)="e.quarter = facade.quartersOf($event).at(0) ?? ''">
                @for (x of facade.exchanges(); track x.code) { <option [value]="x.code">{{ x.code }}</option> }
              </select>
            </label>
            <label class="field"><span>OE quarter</span>
              <select class="select" [(ngModel)]="e.quarter">
                @for (q of facade.quartersOf(e.exchange); track q) { <option [value]="q">{{ q }}</option> }
              </select>
            </label>
            <label class="field"><span>Plan year</span><input class="input" type="number" [(ngModel)]="e.planYear"></label>
          </div>
        } @else {
          <p class="strong" style="margin: 0">{{ e.exchange }} · {{ e.quarter }} · {{ e.planYear }}</p>
        }
        <div class="form-grid">
          <label class="field"><span>Opens</span><input class="input" type="date" [(ngModel)]="e.openDate"></label>
          <label class="field"><span>Closes</span><input class="input" type="date" [min]="e.openDate" [max]="latestClose(e.openDate)" [(ngModel)]="e.closeDate"></label>
        </div>
        @if (dateProblem(e); as problem) { <p class="muted" style="margin: 0">{{ problem }}</p> }
        <div footer>
          <button type="button" class="btn" (click)="editing.set(null)">Cancel</button>
          <button type="button" class="btn primary" [disabled]="!e.openDate || !e.closeDate || !!dateProblem(e)" [title]="dateProblem(e) ?? ''" (click)="save(e)">Save</button>
        </div>
      </app-modal>
    }
  `,
})
export class Windows {
  protected readonly facade = inject(WindowsFacade);
  protected readonly session = inject(Session);
  protected readonly editing = signal<WindowForm | null>(null);
  protected readonly STATE = STATE;
  protected readonly maxMonths = MAX_WINDOW_MONTHS;
  private readonly closeEditor = () => this.editing.set(null);

  protected openNew() {
    const first = this.facade.exchanges()[0];
    this.editing.set({ id: null, exchange: first?.code ?? '', quarter: first?.quarters[0] ?? '', planYear: new Date().getFullYear() + 1, openDate: '', closeDate: '' });
  }

  protected openEdit(w: RenewalWindow) { this.editing.set({ ...w }); }

  /** FR-01: the last allowed close date, open date + 3 months (ISO yyyy-mm-dd), or '' before an open date is chosen. */
  protected latestClose(openDate: string): string {
    if (!openDate) return '';
    const [y, m, d] = openDate.split('-').map(Number);
    const target = new Date(Date.UTC(y, m - 1 + MAX_WINDOW_MONTHS, 1));
    const lastDay = new Date(Date.UTC(target.getUTCFullYear(), target.getUTCMonth() + 1, 0)).getUTCDate();
    target.setUTCDate(Math.min(d, lastDay));
    return target.toISOString().slice(0, 10);
  }

  protected dateProblem(e: WindowForm): string | null {
    if (!e.openDate || !e.closeDate) return null;
    if (e.closeDate < e.openDate) return 'The close date must be on or after the open date.';
    const latest = this.latestClose(e.openDate);
    return e.closeDate > latest ? `A window can be at most ${MAX_WINDOW_MONTHS} months long: close it on or before ${latest}.` : null;
  }

  protected save(e: WindowForm) {
    if (e.id) {
      this.facade.changeDates(e.id, e.openDate, e.closeDate, this.closeEditor);
    } else {
      this.facade.create({ exchange: e.exchange, quarter: e.quarter, planYear: Number(e.planYear), openDate: e.openDate, closeDate: e.closeDate },
        this.closeEditor);
    }
  }
}
