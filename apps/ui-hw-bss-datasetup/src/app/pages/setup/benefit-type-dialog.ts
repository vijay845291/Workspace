import { ChangeDetectionStrategy, Component, computed, input, linkedSignal, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BenefitType } from '../../core/models';
import { Modal } from '../../shared/modal';
import { TypeChoice } from './foundation.facade';

const CODE = /^[A-Z0-9]{2,10}$/;
const CREATE = '__create';

/**
 * "Map to…" for a new BPL benefit type, or "+ New benefit type" (FR-07, BR-08, DD-2): keep the new type, map it to a
 * BSS type that is not itself mapped (FND-03), or create a BSS benefit type (and map to it).
 */
@Component({
  selector: 'app-benefit-type-dialog',
  imports: [FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [heading]="heading()" (closed)="closed.emit()">
      @if (type(); as t) {
        <p style="margin: 0">{{ t.code }} “{{ t.name }}” is new in BPL and used by {{ t.setupPlans ?? 0 }} plan{{ t.setupPlans === 1 ? '' : 's' }} of this setup. Choose what it uses in BSS.</p>
        <div role="radiogroup" [attr.aria-label]="'Map ' + t.code + ' to'">
          <label class="radio"><input type="radio" name="type-to" [checked]="choice() === t.code" (change)="choice.set(t.code)"> Keep {{ t.code }} as a new type</label>
          @for (x of targets(); track x.code) {
            <label class="radio"><input type="radio" name="type-to" [checked]="choice() === x.code" (change)="choice.set(x.code)"> Map to {{ x.code }} – {{ x.name }}</label>
          }
          <label class="radio"><input type="radio" name="type-to" [checked]="choice() === create" (change)="choice.set(create)"> Create a BSS benefit type and map to it</label>
        </div>
      }
      @if (creating()) {
        <h3 class="section-title">Create a BSS benefit type</h3>
        <div style="display: grid; grid-template-columns: 110px 1fr 110px; gap: 10px">
          <label class="field"><span>Code</span><input class="input mono" maxlength="10" placeholder="VISP" [ngModel]="code()" (ngModelChange)="code.set($event.toUpperCase())"></label>
          <label class="field"><span>Name</span><input class="input" maxlength="100" placeholder="Vision Premium" [ngModel]="name()" (ngModelChange)="name.set($event)"></label>
          <label class="field"><span>Display order</span><input class="input" inputmode="numeric" [ngModel]="order()" (ngModelChange)="order.set($event)"></label>
        </div>
        <span class="hint" [class.err]="!!problem() && touched()">{{ touched() && problem() ? problem() : 'Code: 2 to 10 capital letters or digits. The new type is audited.' }}</span>
      }
      <div footer>
        <button type="button" class="btn" (click)="closed.emit()">Cancel</button>
        <button type="button" class="btn primary" [disabled]="busy() || (creating() && !!problem())" (click)="apply()">{{ type() ? 'Apply' : 'Create' }}</button>
      </div>
    </app-modal>
  `,
})
export class BenefitTypeDialog {
  /** The new BPL type to map; null for "+ New benefit type". */
  readonly type = input<BenefitType | null>(null);
  readonly targets = input.required<readonly BenefitType[]>();
  /** Codes that exist already (409 duplicate otherwise). */
  readonly existing = input.required<readonly string[]>();
  readonly busy = input(false);
  readonly chosen = output<TypeChoice>();
  readonly closed = output<void>();

  protected readonly create = CREATE;
  protected readonly choice = linkedSignal(() => {
    const t = this.type();
    return t ? t.mappedBenefitTypeCode ?? t.code : CREATE;
  });
  protected readonly code = signal('');
  protected readonly name = signal('');
  protected readonly order = signal('');
  protected readonly heading = computed(() => { const t = this.type(); return t ? `Map ${t.code} to…` : 'New benefit type'; });
  protected readonly creating = computed(() => this.choice() === CREATE);
  protected readonly touched = computed(() => !!(this.code() || this.name() || this.order()));
  protected readonly problem = computed(() => {
    const code = this.code().trim();
    if (!CODE.test(code)) return 'Code: 2 to 10 capital letters or digits.';
    if (this.existing().includes(code)) return `${code} already exists.`;
    if (!this.name().trim()) return 'Enter a name.';
    const order = this.order().trim();
    if (order && !/^\d+$/.test(order)) return 'Display order: a whole number, 0 or more.';
    return '';
  });

  protected apply() {
    const t = this.type();
    const choice = this.choice();
    if (choice === CREATE) {
      const order = this.order().trim();
      this.chosen.emit({ kind: 'create', type: { code: this.code().trim(), name: this.name().trim(), displaySequence: order ? Number(order) : null } });
    } else if (t) {
      this.chosen.emit(choice === t.code ? { kind: 'keep' } : { kind: 'map', target: choice });
    }
  }
}
