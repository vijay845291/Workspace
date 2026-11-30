import { Bundle, BundlePlan, OfferedPlan, PlanRegion } from '../../core/models';
import { GridColumn, GridRow } from '../../shared/table/table.model';

/** What the Plans page reads for one LIVE quarter. */
export interface PlansData {
  /** Every live plan of the quarter (all pages), with its carrier, regions and base plan. */
  plans: OfferedPlan[];
  bundles: Bundle[];
  /** Every plan of every bundle, with the bundle it belongs to. */
  bundlePlans: { bundle: Bundle; plan: BundlePlan }[];
}

export type PlanTab = 'full' | 'bundle' | 'default' | 'mapping';

const typeOf = (t: { code: string; name?: string | null } | null | undefined) => t?.name ?? t?.code ?? '';

/** Lookups built once per loaded quarter. */
export class PlansContext {
  readonly plansByBase = new Map<string, OfferedPlan[]>();

  constructor(readonly data: PlansData) {
    data.plans.forEach((p) => {
      const base = p.basePlan?.code;
      if (base) this.plansByBase.set(base, [...(this.plansByBase.get(base) ?? []), p]);
    });
  }

  carrierOf(p: OfferedPlan) { return p.carrier?.name ?? ''; }

  /** Bundles that hold the plan, through its base plan (bundle plans list base plan codes). */
  bundlesOf(plan: OfferedPlan): Set<number> {
    const base = plan.basePlan?.code;
    return new Set(this.data.bundlePlans.filter((r) => base && r.plan.basePlan.code === base).map((r) => r.bundle.id));
  }
}

/** One tab of the Plans page: its columns, and its rows narrowed to the chosen plan (null: all). */
export interface PlanTabSpec {
  id: PlanTab;
  label: string;
  columns: GridColumn[];
  rows(ctx: PlansContext, plan: OfferedPlan | null): GridRow[];
}

export const PLAN_TABS: readonly PlanTabSpec[] = [
  {
    id: 'full',
    label: 'Full plans',
    columns: [
      { key: 'code', label: 'Plan code', cell: 'code', filter: 'text' },
      { key: 'name', label: 'Plan description', filter: 'text' },
      { key: 'type', label: 'Benefit type', filter: 'values' },
      { key: 'carrier', label: 'Carrier', filter: 'values' },
      { key: 'situs', label: 'Situs', filter: 'values' },
      { key: 'regions', label: 'Regions', cell: 'tags', filter: 'text' },
    ],
    rows: (ctx, plan) => ctx.data.plans
      .filter((p) => !plan || p.code === plan.code)
      .map((p) => ({
        id: p.code,
        cells: { code: p.code, name: p.name, type: typeOf(p.benefitType), carrier: ctx.carrierOf(p), situs: p.situs, regions: regionTags(p.regions) },
      })),
  },
  {
    id: 'bundle',
    label: 'Bundle plans',
    columns: [
      { key: 'bundle', label: 'Bundle', filter: 'values' },
      { key: 'base', label: 'Base plan', cell: 'code', filter: 'text' },
      { key: 'baseName', label: 'Base plan description', filter: 'text' },
      { key: 'plan', label: 'Regional plan', cell: 'code', filter: 'text' },
      { key: 'planName', label: 'Regional plan description', filter: 'text' },
      { key: 'type', label: 'Benefit type', filter: 'values' },
      { key: 'carrier', label: 'Carrier', filter: 'values' },
    ],
    rows: (ctx, plan) => ctx.data.bundlePlans.flatMap(({ bundle, plan: bp }) => {
      const regional = ctx.plansByBase.get(bp.basePlan.code) ?? [];
      const shared = {
        bundle: bundle.name,
        base: bp.basePlan.code,
        baseName: bp.basePlan.description ?? '',
        type: typeOf(bp.benefitType),
        carrier: bp.carrier?.name ?? '',
      };
      if (!regional.length) return plan ? [] : [{ id: `${bp.id}`, cells: { ...shared, plan: '', planName: '' } }];
      return regional
        .filter((p) => !plan || p.code === plan.code)
        .map((p) => ({ id: `${bp.id}-${p.code}`, cells: { ...shared, plan: p.code, planName: p.name } }));
    }),
  },
  {
    id: 'default',
    label: 'Default plans',
    columns: [
      { key: 'bundle', label: 'Bundle', filter: 'values' },
      { key: 'type', label: 'Benefit type', filter: 'values' },
      { key: 'plan', label: 'Default plan', cell: 'code', filter: 'text' },
      { key: 'planName', label: 'Plan description', filter: 'text' },
    ],
    rows: (ctx, plan) => {
      const bundles = plan ? ctx.bundlesOf(plan) : null;
      return ctx.data.bundles.flatMap((b) => b.defaultPlans
        .filter((d) => !plan || bundles?.has(b.id) || d.plan?.code === plan.code)
        .map((d, i) => ({ id: `${b.id}-${i}`, cells: { bundle: b.name, type: typeOf(d.benefitType), plan: d.plan?.code ?? '', planName: d.plan?.name ?? '' } })));
    },
  },
  {
    id: 'mapping',
    label: 'Base to regional plan mappings',
    columns: [
      { key: 'base', label: 'Base plan', cell: 'code', filter: 'text' },
      { key: 'baseName', label: 'Base plan description', filter: 'text' },
      { key: 'code', label: 'Regional plan', cell: 'code', filter: 'text' },
      { key: 'name', label: 'Regional plan description', filter: 'text' },
      { key: 'carrier', label: 'Carrier', filter: 'values' },
      { key: 'regions', label: 'Regions', cell: 'tags', filter: 'text' },
    ],
    rows: (ctx, plan) => ctx.data.plans
      .filter((p) => p.basePlan && (!plan || p.code === plan.code))
      .map((p) => ({
        id: p.code,
        cells: {
          base: p.basePlan?.code ?? '',
          baseName: p.basePlan?.description ?? '',
          code: p.code,
          name: p.name,
          carrier: ctx.carrierOf(p),
          regions: regionTags(p.regions),
        },
      })),
  },
];

function regionTags(regions: PlanRegion[] | undefined): string[] {
  return (regions ?? []).map((r) => (r.subRegion ? `${r.region} ${r.subRegion}` : r.region));
}
