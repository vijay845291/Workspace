/**
 * Models of the API contract (docs/api/openapi.yaml, components.schemas), by category as in url-constants.ts.
 * The service leaves out fields that are null, so such fields are optional here.
 */
export type Role = 'ADMIN' | 'CDM' | 'BUSINESS' | 'VIEWER';
export type RequestStatus =
  | 'PENDING' | 'IN_PROGRESS' | 'MAPPING' | 'CONFIGURING' | 'AWAITING_APPROVAL'
  | 'ACTIVATING' | 'COMPLETED' | 'RETURNED' | 'FAILED' | 'CANCELLED';
export type Phase = 'P01' | 'P02' | 'P03' | 'P04' | 'P05' | 'P06';
/** Phases a user completes or returns to. */
export type UserPhase = 'P02' | 'P03' | 'P04';
export type Classification = 'NEW' | 'CONTINUING' | 'CONTINUING_RENAMED' | 'GOING_AWAY';
export type SuggestionSource = 'OTHER_QUARTER' | 'SINGLE_MAPPING' | 'AVAILABILITY_STATE' | 'UNRESOLVED' | 'MANUAL';
export type Decision = 'PENDING' | 'CONFIRMED' | 'KEPT';
export type Severity = 'BLOCKING' | 'WARNING' | 'INFO';
export type Stage = 'LOAD' | 'P02' | 'P03' | 'P04' | 'P05' | 'P06' | 'NIGHTLY';
export type AuditAction = 'CREATE' | 'UPDATE' | 'DELETE' | 'STATUS' | 'PHASE' | 'UPLOAD';

export interface Page<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

/** Exactly one scope per read (contract "Scope"): the data as one setup sees it, or the live offering of one quarter. */
export type SetupScope = { setupId: number };
export type QuarterScope = { exchange: string; quarter: string; planYear: number };
export type DataScope = SetupScope | QuarterScope;

// ---------- renewal windows
export interface RenewalWindow {
  id: number;
  exchange: string;
  quarter: string;
  planYear: number;
  openDate: string;
  closeDate: string;
  state: 'OPEN' | 'OPENS_LATER' | 'CLOSED';
}

// ---------- setups
/** GET /setup/{id}/load-summary: what the BPL load produced (FR-05). */
export interface LoadSummary {
  pulledAt?: string | null;
  counts: Partial<Record<Classification, number>>;
  newBenefitTypes: string[];
  unmappedBplCarriers: string[];
  plansWithoutCarrier: number;
  issues: Issue[];
}
export interface Issue { id: string; code: string; planCode: string; message: string; }

/** GET /setup/{id}/phase-history: a phase change (from and to are phases) or a status change (statuses). */
export interface PhaseChange {
  type: 'PHASE' | 'STATUS';
  from?: string | null;
  to?: string | null;
  reason?: string | null;
  actor: string;
  actorRole?: string | null;
  actedAt: string;
}

export interface Setup {
  id: number;
  exchange: string;
  quarter: string;
  planYear: number;
  planYearStart: string;
  planYearEnd: string;
  status: RequestStatus;
  currentPhase: Phase;
  createdBy: string;
  createdAt: string;
  bplPulledAt?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  activatedAt?: string | null;
  completedAt?: string | null;
  returnedToPhase?: Phase | null;
  returnReason?: string | null;
  failureCause?: string | null;
}

/** POST /setup/{id}/transitions: one body shape per event (TransitionRequest). */
export type TransitionRequest =
  | { event: 'COMPLETE_PHASE'; phase: UserPhase }
  | { event: 'APPROVE' }
  | { event: 'RETURN'; targetPhase: UserPhase; reason: string }
  | { event: 'RETRY' }
  | { event: 'CANCEL'; reason: string }
  | { event: 'RE_PULL' }
  | { event: 'RESOLVE_ISSUE'; issueId: string; reason: string };

// ---------- reports
export interface CheckResult {
  checkId: string;
  severity: Severity;
  result: 'PASS' | 'FAIL' | 'WARN' | 'INFO' | 'NOT_RUN' | 'ERROR';
  description: string;
  fix?: string | null;
  expected?: unknown;
  actual?: unknown;
  rowCount: number;
  rows: Record<string, unknown>[];
}

export interface Report { stage: string; runAt: string; checks: CheckResult[]; runId?: number | null; blockingFailures?: CheckResult[]; }

export interface CancelReport {
  setupId: number;
  reason?: string | null;
  cancelledBy?: string | null;
  cancelledAt?: string | null;
  configurationLeftInPlace: AuditEntry[];
}

export interface RenamedPlan { planCode: string; currentName: string; newName: string; }

/** A going-away entry as the preview lists it. */
export interface GoingAwayEntry {
  planCode: string;
  source: 'MISSING_FROM_BPL' | 'MANUAL';
  decision: Decision;
  reason?: string | null;
  decidedBy?: string | null;
  decidedAt?: string | null;
}

/** A plan as the preview lists it. */
export interface PreviewPlan {
  code: string;
  name: string;
  benefitTypeCode: string;
  offeringCarrierId?: number | null;
  situs: string;
  effectiveDate: string;
}

export interface Preview {
  counts: Partial<Record<Classification, number>>;
  newPlans: PreviewPlan[];
  continuingPlans: string[];
  renamedPlans: RenamedPlan[];
  goingAwayPlans: GoingAwayEntry[];
  configurationChanges: AuditEntry[];
  comparisons: CheckResult[];
  warnings: CheckResult[];
  goingAwayShare?: CheckResult | null;
  validationReport: Report;
}

/** GET /setup/reports/{kind}?setupId: the response type of each kind. */
export interface SetupReports { validation: Report; reconciliation: Report; cancellation: CancelReport; preview: Preview; }

// ---------- plans
export interface CarrierRef { id: number; name: string; }
export interface BenefitTypeRef { code: string; name?: string | null; }
export interface PlanRef { code: string; name?: string | null; }
export interface BasePlanRef { code: string; description?: string | null; }
export interface PlanRegion { region: string; subRegion?: string | null; mandatory?: boolean | null; }
export interface NameRow { name: string; effectiveDate: string; endDate: string; }

/** GET /setup/plan-mapping/summary: counts for the Phase 03 tabs and exit check. */
export interface PlanMappingCounts {
  newPlans: { total: number; withoutCarrier: number };
  continuingPlans: { total: number; renamed: number };
  goingAway: { total: number; pending: number; confirmed: number; kept: number };
}

export type PlanMappingClassification = 'NEW' | 'CONTINUING' | 'RENAMED' | 'GOING_AWAY';

/**
 * GET /setup/plan-mapping: one plan of a setup in Phase 03, whatever its classification (FR-10 to FR-13). The section that
 * fits the classification is filled: newPlan for NEW, continuing for CONTINUING and RENAMED, goingAway for GOING_AWAY.
 */
export interface PlanMappingRow {
  code: string;
  name: string;
  classification: PlanMappingClassification;
  benefitType?: BenefitTypeRef | null;
  situs?: string | null;
  bplCarrier?: string | null;
  carrier?: CarrierRef | null;
  status?: 'ACTIVE' | 'PENDING';
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  newPlan?: {
    category?: string | null;
    widelyAvailable?: boolean | null;
    bundleExclusive?: boolean | null;
    associatedPlanCode?: string | null;
    carrierSource?: SuggestionSource | null;
    regions: PlanRegion[];
    basePlan?: { code: string; description?: string | null; offeringPlanDescription?: string | null } | null;
  } | null;
  /** previousBplCarrier: BR-15 (DD-5 a), the BPL carrier of the plan's offering carrier when BPL now sends another. */
  continuing?: { newName?: string | null; previousBplCarrier?: string | null; nameHistory?: NameRow[] | null } | null;
  goingAway?: {
    source: 'MISSING_FROM_BPL' | 'MANUAL';
    decision: Decision;
    reason?: string | null;
    decidedBy?: string | null;
    decidedAt?: string | null;
    endsOn?: string | null;
  } | null;
}

/** One page of plan mapping rows with the counts of every classification. */
export interface PlanMappingList extends Page<PlanMappingRow> { counts: PlanMappingCounts; }

export type GoingAwayAction = 'END' | 'CONFIRM' | 'KEEP' | 'RESET' | 'REMOVE';

/** PATCH /setup/plan-mapping/{code}: only the fields sent change, and they must fit the plan's classification. */
export interface PlanMappingChange extends PlanChange {
  newName?: string;
  goingAway?: { action: GoingAwayAction; reason?: string | null };
}

/** GET /setup/live-plans and /setup/active-plans: an active plan of a quarter with its regions and base plan. */
export interface OfferedPlan {
  code: string;
  quarter: string;
  name: string;
  benefitType: BenefitTypeRef;
  carrier?: CarrierRef | null;
  situs: string;
  category?: string | null;
  widelyAvailable?: boolean | null;
  bundleExclusive?: boolean | null;
  associatedPlanCode?: string | null;
  effectiveFrom: string;
  effectiveTo?: string | null;
  regions: PlanRegion[];
  basePlan?: BasePlanRef | null;
}

/**
 * The Phase 03 work list: one row per plan of the setup, built in the UI from the new, continuing and going-away lists
 * so the screen can show every plan in one grid.
 */
export interface SetupPlan {
  code: string;
  name: string;
  classification: Classification;
  benefitTypeCode: string;
  situs: string;
  offeringCarrierId?: number | null;
  carrier?: CarrierRef | null;
  planCategoryCode?: string | null;
  widelyAvailable?: boolean | null;
  bundleExclusive?: boolean | null;
  associatedPlanCode?: string | null;
  effectiveDate: string;
  status?: 'ACTIVE' | 'PENDING';
  newName?: string | null;
  bplCarrier?: string | null;
  previousBplCarrier?: string | null;
  suggestionSource?: SuggestionSource | null;
  regions?: PlanRegion[];
  baseMapping?: { basePlanCode: string; basePlanDescription?: string | null; offeringPlanDescription?: string | null } | null;
}

export interface BaseMappingChange { basePlanCode?: string; basePlanDescription?: string; offeringPlanDescription?: string; }

/** PATCH /setup/plan-mapping/new/{code}: corrections to one new plan; only the fields sent change. */
export type PlanChange = Partial<{
  offeringCarrierId: number;
  name: string;
  planCategoryCode: string;
  widelyAvailable: boolean;
  bundleExclusive: boolean;
  associatedPlanCode: string;
  regions: PlanRegion[];
  baseMapping: BaseMappingChange;
}>;

/** PATCH /setup/plan-mapping/new: the same carrier and/or base plan for several new plans, all or none. */
export interface PlanBulkChange { planCodes: string[]; offeringCarrierId?: number; baseMapping?: BaseMappingBulkChange; }
export interface BaseMappingBulkChange { basePlanCode: string; basePlanDescription: string; }

// ---------- carriers
export interface Availability {
  id: number;
  offeringCarrierId: number;
  postalCode?: string | null;
  county?: string | null;
  stateCode: string;
  effectiveDate: string;
  endDate: string;
}

/** An offering carrier with every name it has had; planCount only when read with a scope. */
export interface OfferingCarrier {
  id: number;
  name: string;
  bplCarrier: string;
  exclMedPlan?: string | null;
  nameHistory?: NameRow[];
  planCount?: number | null;
}

/** GET /setup/carrier-mapping: one BPL carrier of a setup (FR-08). */
export interface CarrierMapping {
  bplCarrier: string;
  newPlanCount: number;
  newPlansWithoutCarrier: number;
  mappedOfferingCarriers: CarrierRef[];
}

// ---------- benefit types
export interface BenefitType {
  code: string;
  name: string;
  displaySequence?: number | null;
  mappedBenefitTypeCode?: string | null;
  newInSetup?: boolean;
  setupPlans?: number;
}

/** POST /setup/benefit-types: code is 2 to 10 capital letters or digits. */
export interface NewBenefitType { code: string; name: string; displaySequence?: number | null; }

// ---------- plan-year configuration (Phase 04)
/** Where a dated configuration row stands today. */
export type RowStatus = 'ACTIVE' | 'FUTURE' | 'EXPIRED';
export interface CohortRef { id: number; quarter: string; }
export interface RuleSetRef { id: number; quarter?: string | null; }
export interface DisabilityOptionRef { id: number; description?: string | null; }

/** Dated fields every dated configuration row carries; effectiveTo null means open-ended. */
interface Dated { effectiveFrom: string; effectiveTo?: string | null; status: RowStatus; }

export interface Cohort { id: number; quarter: string; planYears: { id: number; startDate: string; endDate: string; status: RowStatus }[]; }

export interface RuleFlag extends Dated { id: number; key: string; value?: boolean | null; description?: string | null; }
export interface RuleConfig extends Dated { id: number; key: string; value?: string | null; description?: string | null; }
export interface RuleSet extends Dated { id: number; cohort?: CohortRef | null; flags: RuleFlag[]; configs: RuleConfig[]; }

export interface CarrierRule extends Dated {
  id: number;
  ruleSet?: RuleSetRef | null;
  carrier?: CarrierRef | null;
  benefitType?: BenefitTypeRef | null;
  rule?: string | null;
  restriction?: string | null;
  planDeselectionAvailable?: boolean | null;
  primaryCarrier?: boolean | null;
  hqStateCode?: string | null;
  primaryCarriers: { carrierRuleId: number; carrier?: CarrierRef | null }[];
}

export interface BundleQuarter extends Dated { id: number; cohort?: CohortRef | null; ruleSet?: RuleSetRef | null; naicsCodes: string[]; }
export interface Bundle extends Dated {
  id: number;
  name: string;
  type?: string | null;
  planCount: number;
  quarters: BundleQuarter[];
  disabilityOptions: DisabilityOptionRef[];
  defaultPlans: { benefitType?: BenefitTypeRef | null; plan?: PlanRef | null }[];
}
export interface BundlePlan extends Dated { id: number; basePlan: BasePlanRef; carrier?: CarrierRef | null; benefitType?: BenefitTypeRef | null; }

export interface DisabilityOptionPlan {
  id: number;
  benefitType?: BenefitTypeRef | null;
  plan?: PlanRef | null;
  description?: string | null;
  shortDescription?: string | null;
  employeePaid?: boolean | null;
  primaryPlan?: boolean | null;
  taxFree?: boolean | null;
}
export interface DisabilityOption extends Dated {
  id: number;
  description?: string | null;
  region?: string | null;
  standalone?: boolean | null;
  offeredGroupTypeCode?: string | null;
  displaySequence?: number | null;
  plans: DisabilityOptionPlan[];
}

export interface ExcessOption extends Dated { id: number; ruleSet?: RuleSetRef | null; code?: string | null; description?: string | null; }
export interface VoluntaryPlanType extends Dated {
  id: number;
  ruleSet?: RuleSetRef | null;
  benefitType?: BenefitTypeRef | null;
  description?: string | null;
  displayOrder?: number | null;
}

export type SupplementType = 'EXCESS' | 'VOLUNTARY';
/** GET /setup/supplements: an excess option (code) or a voluntary plan type (benefitType, displayOrder), told apart by type. */
export interface Supplement extends Dated {
  id: number;
  type: SupplementType;
  ruleSet?: RuleSetRef | null;
  code?: string | null;
  benefitType?: BenefitTypeRef | null;
  description?: string | null;
  displayOrder?: number | null;
}

/** Flags and configs of a rule set are written as entries told apart by kind. */
export type RuleEntryKind = 'FLAG' | 'CONFIG';

/** A write body of a configuration row: the request fields of its category, by name. */
export type ConfigRowValues = Record<string, unknown>;

// ---------- uploads

export interface UploadResult {
  fileName: string;
  accepted: number;
  skipped: number;
  rejected: number;
  rows: { line: number; result: 'ACCEPTED' | 'SKIPPED' | 'REJECTED'; reason?: string | null; values: Record<string, string> }[];
}

// ---------- live offering
export type OfferingStatus = 'LIVE' | 'IN_SETUP' | 'NOT_SET_UP';

export interface OfferingTile {
  exchange: string;
  quarter: string;
  planYear: number;
  status: OfferingStatus;
  planYearStart?: string | null;
  planYearEnd?: string | null;
  counts?: { plans: number; carriers: number; bundles: number; rules: number } | null;
  activation?: { setupId: number; approvedBy?: string | null; approvedAt?: string | null; activatedAt?: string | null } | null;
}

export interface Offerings {
  planYear: number;
  availableYears: number[];
  defaultYear?: number | null;
  tiles: OfferingTile[];
}

// ---------- validation
export interface RunSummary {
  id: number;
  setupId?: number | null;
  trigger: 'LOAD' | 'PHASE' | 'MANUAL' | 'FULL' | 'ACTIVATION' | 'NIGHTLY';
  stage: Stage;
  area?: string | null;
  startedBy: string;
  startedAt: string;
  outcome: 'PASS' | 'WARN' | 'FAIL';
  blockingFailures: number;
  warnings: number;
  passed: number;
}

export interface RunDetail { run: RunSummary; report: Report; }

export interface Rule {
  pk: number;
  ruleId: string;
  version: number;
  area: string;
  title: string;
  fix?: string | null;
  severity: Severity;
  stages: Stage[];
  kind: 'SQL' | 'BUILT_IN';
  sql?: string | null;
  owner?: string | null;
  status: 'DRAFT' | 'APPROVED' | 'RETIRED';
  createdBy: string;
  createdAt: string;
  approvedBy?: string | null;
  approvedAt?: string | null;
}

/** A rule as the library shows it; the one-rule read adds every version, newest first. */
export interface ValidationRule { rule: Rule; liveVersion?: number | null; versions?: Rule[] | null; }

export interface RuleDefinition {
  ruleId: string;
  area: string;
  title: string;
  fix?: string;
  severity: Severity;
  stages: Stage[];
  sql?: string;
  owner?: string;
}

/** PATCH /setup/validation-rules/{ruleId}: either changed definition fields or a status, never both. */
export type RuleChange = Partial<Omit<RuleDefinition, 'ruleId'>> | { status: 'APPROVED' | 'RETIRED' };

/** POST /setup/validation-rules/test-runs: a saved rule or an unsaved draft. */
export type RuleTestRun = { setupId: number; ruleId: string } | { setupId: number; draft: RuleDefinition };

// ---------- audit
export interface AuditEntry {
  id: number;
  setupId?: number | null;
  table: string;
  key: string;
  action: AuditAction;
  oldValue?: unknown;
  newValue?: unknown;
  actor: string;
  actorRole: string;
  actedAt: string;
}

export interface Problem {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
  checks?: CheckResult[];
  /** The plan codes that blocked an all-or-nothing request. */
  plans?: string[];
  /** carrier-in-use: rows per table that refer to the carrier. */
  references?: Record<string, number>;
}
