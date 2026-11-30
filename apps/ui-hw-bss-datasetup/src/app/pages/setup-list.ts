import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Crumbs } from '../shared/crumbs';
import { Router, RouterLink } from '@angular/router';
import { STATUS, phaseName } from '../core/labels';
import { RequestStatus } from '../core/models';
import { Session } from '../core/session';
import { Modal } from '../shared/modal';
import { DayPipe } from '../shared/pipes';
import { SetupListFacade } from './setup-list.facade';

/** FR-02, FR-03 — list, filter and create setups. */
@Component({
  selector: 'app-setup-list',
  imports: [FormsModule, RouterLink, Modal, DayPipe, Crumbs],
  providers: [SetupListFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <div class="row between">
        <div class="stack tight">
          <app-crumbs title="Setups" />
          <span class="muted">One setup per exchange, OE quarter and plan year.</span>
        </div>
        @if (session.can('request:create')) {
          <button type="button" class="btn primary" (click)="openCreate()">New setup</button>
        }
      </div>

      <div class="grid-tiles">
        @for (t of facade.tiles(); track t.label) {
          <div class="tile"><span class="label"><span class="dot" [style.background]="t.color"></span>{{ t.label }}</span><span class="value">{{ t.value }}</span></div>
        }
      </div>

      <section class="card">
        <div class="card-bar">
          <label class="field" style="width: 150px"><span class="sr-only">Exchange</span>
            <select class="select" [(ngModel)]="exchange" (ngModelChange)="load()">
              <option value="">All exchanges</option>
              @for (e of facade.exchanges(); track e) { <option [value]="e">{{ e }}</option> }
            </select>
          </label>
          <label class="field" style="width: 130px"><span class="sr-only">Plan year</span>
            <input class="input" type="number" placeholder="Plan year" [(ngModel)]="planYear" (change)="load()">
          </label>
          <label class="field" style="width: 190px"><span class="sr-only">Status</span>
            <select class="select" [(ngModel)]="status" (ngModelChange)="load()">
              <option value="">All statuses</option>
              @for (s of statuses; track s) { <option [value]="s">{{ STATUS[s].label }}</option> }
            </select>
          </label>
          <span class="spacer"></span>
          <span class="small muted">{{ facade.total() }} setup{{ facade.total() === 1 ? '' : 's' }}</span>
        </div>
        <div class="table-wrap">
          <table class="data">
            <thead><tr><th>Setup</th><th>Scope</th><th>Status</th><th>Phase</th><th>Plan year</th><th>Created</th><th>BPL loaded</th></tr></thead>
            <tbody>
              @for (s of facade.setups(); track s.id) {
                <tr>
                  <td><a [routerLink]="['/setups', s.id]" class="strong">#{{ s.id }}</a></td>
                  <td><span class="strong">{{ s.exchange }} · {{ s.quarter }} · {{ s.planYear }}</span></td>
                  <td><span class="chip" [class]="'chip ' + STATUS[s.status].tone">{{ STATUS[s.status].label }}</span></td>
                  <td>{{ s.currentPhase.slice(1) }} · {{ phaseName(s.currentPhase) }}</td>
                  <td>{{ s.planYearStart | day }} – {{ s.planYearEnd | day }}</td>
                  <td>{{ s.createdAt | day }}<span class="sub">{{ s.createdBy }}</span></td>
                  <td>@if (s.bplPulledAt) { {{ s.bplPulledAt | day }} } @else { <span class="muted">Not yet</span> }</td>
                </tr>
              } @empty {
                <tr><td colspan="7" class="empty">No setups match these filters.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </main>

    @if (dialogOpen()) {
      <app-modal heading="New setup" (closed)="dialogOpen.set(false)">
        <p class="muted" style="margin: 0">A setup can be created only while its renewal window is open.</p>
        <label class="field"><span>Renewal window</span>
          <select class="select" [(ngModel)]="windowId" (ngModelChange)="pickWindow()">
            <option [ngValue]="null">Choose an open window</option>
            @for (w of facade.openWindows(); track w.id) {
              <option [ngValue]="w.id">{{ w.exchange }} · {{ w.quarter }} · {{ w.planYear }} (closes {{ w.closeDate | day }})</option>
            }
          </select>
        </label>
        @if (!facade.openWindows().length) { <div class="notice warn">No renewal window is open today. An Admin opens one under Renewal windows.</div> }
        <label class="field"><span>First day of the new plan year</span>
          <input class="input" type="date" [(ngModel)]="startDate">
          <span class="hint">New records start on this date; records that stop end the day before.</span>
        </label>
        <div footer>
          <button type="button" class="btn" (click)="dialogOpen.set(false)">Cancel</button>
          <button type="button" class="btn primary" [disabled]="!windowId || !startDate || facade.creating()" (click)="create()">Create setup</button>
        </div>
      </app-modal>
    }
  `,
})
export class SetupList {
  protected readonly facade = inject(SetupListFacade);
  private readonly router = inject(Router);
  protected readonly session = inject(Session);
  protected readonly STATUS = STATUS;
  protected readonly phaseName = phaseName;
  protected readonly statuses = Object.keys(STATUS) as RequestStatus[];

  protected exchange = '';
  protected planYear: number | null = null;
  protected status: RequestStatus | '' = '';
  protected readonly dialogOpen = signal(false);
  protected windowId: number | null = null;
  protected startDate = '';

  constructor() {
    this.load();
  }

  protected load() {
    this.facade.load({ exchange: this.exchange, planYear: this.planYear, status: this.status });
  }

  protected openCreate() {
    this.windowId = this.facade.openWindows()[0]?.id ?? null;
    this.pickWindow();
    this.dialogOpen.set(true);
  }

  protected pickWindow() {
    this.startDate = this.facade.defaultStartDate(this.windowId);
  }

  protected create() {
    if (!this.windowId) return;
    this.facade.create(this.windowId, this.startDate, (s) => {
      this.dialogOpen.set(false);
      this.router.navigate(['/setups', s.id]);
    });
  }
}
