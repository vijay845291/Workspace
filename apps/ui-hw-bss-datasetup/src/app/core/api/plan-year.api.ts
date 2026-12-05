import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Bundle, BundlePlan, BundleQuarter, CarrierRule, Cohort, ConfigRowValues, DataScope, DisabilityOption, DisabilityOptionPlan,
  ExcessOption, Page, RuleEntryKind, RuleSet, Supplement, SupplementType, UploadResult, VoluntaryPlanType,
} from '../models';
import { MAX_PAGE, allPages, csvForm, toParams } from './http';
import { URLS } from './url-constants';

/**
 * Phase 04 plan-year configuration by category: /setup/cohort, /setup/rules, /setup/bundle, /setup/life-disability and
 * /setup/supplements. Reads take a setup or a live quarter; writes take the setup they belong to. DELETE takes a row out
 * of the new plan year (a row already in effect ends the day before it starts).
 */
@Injectable({ providedIn: 'root' })
export class PlanYearApi {
  private readonly http = inject(HttpClient);
  private readonly setup = (setupId: number) => ({ params: toParams({ setupId }) });

  // ---------- cohort
  cohorts(scope: DataScope) { return this.http.get<Cohort[]>(URLS.cohort.root, { params: toParams({ ...scope }) }); }
  createCohort(setupId: number, body: ConfigRowValues) { return this.http.post<Cohort>(URLS.cohort.root, body, this.setup(setupId)); }
  changeCohort(setupId: number, id: number, body: ConfigRowValues) { return this.http.patch<Cohort>(URLS.cohort.byId(id), body, this.setup(setupId)); }
  removeCohort(setupId: number, id: number) { return this.http.delete<void>(URLS.cohort.byId(id), this.setup(setupId)); }
  addPlanYear(setupId: number, cohortId: number, body: ConfigRowValues) {
    return this.http.post<unknown>(URLS.cohort.planYears(cohortId), body, this.setup(setupId));
  }
  changePlanYear(setupId: number, cohortId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<unknown>(URLS.cohort.planYear(cohortId, id), body, this.setup(setupId));
  }
  removePlanYear(setupId: number, cohortId: number, id: number) { return this.http.delete<void>(URLS.cohort.planYear(cohortId, id), this.setup(setupId)); }

  // ---------- rules
  ruleSets(scope: DataScope) { return this.http.get<RuleSet[]>(URLS.rules.ruleSets, { params: toParams({ ...scope }) }); }
  createRuleSet(setupId: number, body: ConfigRowValues) { return this.http.post<RuleSet>(URLS.rules.ruleSets, body, this.setup(setupId)); }
  removeRuleSet(setupId: number, id: number) { return this.http.delete<void>(URLS.rules.ruleSet(id), this.setup(setupId)); }
  /** Flags and configs are rule set entries told apart by kind; the form's own field names are translated here. */
  addFlag(setupId: number, ruleSetId: number, body: ConfigRowValues) {
    return this.http.post<unknown>(URLS.rules.entries(ruleSetId), entry('FLAG', body, 'ruleKey', 'ruleValue'), this.setup(setupId));
  }
  changeFlag(setupId: number, ruleSetId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<unknown>(URLS.rules.entry(ruleSetId, id), entry('FLAG', body, 'ruleKey', 'ruleValue'), this.kind(setupId, 'FLAG'));
  }
  removeFlag(setupId: number, ruleSetId: number, id: number) { return this.http.delete<void>(URLS.rules.entry(ruleSetId, id), this.kind(setupId, 'FLAG')); }
  addConfig(setupId: number, ruleSetId: number, body: ConfigRowValues) {
    return this.http.post<unknown>(URLS.rules.entries(ruleSetId), entry('CONFIG', body, 'configKey', 'configValue'), this.setup(setupId));
  }
  changeConfig(setupId: number, ruleSetId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<unknown>(URLS.rules.entry(ruleSetId, id), entry('CONFIG', body, 'configKey', 'configValue'), this.kind(setupId, 'CONFIG'));
  }
  removeConfig(setupId: number, ruleSetId: number, id: number) {
    return this.http.delete<void>(URLS.rules.entry(ruleSetId, id), this.kind(setupId, 'CONFIG'));
  }
  carrierRules(scope: DataScope) { return this.http.get<CarrierRule[]>(URLS.rules.carrierRules, { params: toParams({ ...scope }) }); }
  createCarrierRule(setupId: number, body: ConfigRowValues) { return this.http.post<CarrierRule>(URLS.rules.carrierRules, body, this.setup(setupId)); }
  changeCarrierRule(setupId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<CarrierRule>(URLS.rules.carrierRule(id), body, this.setup(setupId));
  }
  removeCarrierRule(setupId: number, id: number) { return this.http.delete<void>(URLS.rules.carrierRule(id), this.setup(setupId)); }
  /** The whole set of primary carrier rules for the new plan year. */
  setPrimaryCarriers(setupId: number, id: number, carrierRuleIds: number[]) {
    return this.http.put<CarrierRule>(URLS.rules.primaryCarriers(id), { carrierRuleIds }, this.setup(setupId));
  }

  // ---------- bundle
  bundles(scope: DataScope) { return this.http.get<Bundle[]>(URLS.bundle.root, { params: toParams({ ...scope }) }); }
  createBundle(setupId: number, body: ConfigRowValues) { return this.http.post<Bundle>(URLS.bundle.root, body, this.setup(setupId)); }
  changeBundle(setupId: number, id: number, body: ConfigRowValues) { return this.http.patch<Bundle>(URLS.bundle.byId(id), body, this.setup(setupId)); }
  removeBundle(setupId: number, id: number) { return this.http.delete<void>(URLS.bundle.byId(id), this.setup(setupId)); }
  /** Every plan of one bundle, page by page. */
  bundlePlans(bundleId: number, scope: DataScope) {
    return allPages((page) => this.http.get<Page<BundlePlan>>(URLS.bundle.plans(bundleId), { params: toParams({ ...scope, page, size: MAX_PAGE }) }));
  }
  addBundlePlan(setupId: number, bundleId: number, body: ConfigRowValues) {
    return this.http.post<BundlePlan>(URLS.bundle.plans(bundleId), body, this.setup(setupId));
  }
  changeBundlePlan(setupId: number, bundleId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<BundlePlan>(URLS.bundle.plan(bundleId, id), body, this.setup(setupId));
  }
  removeBundlePlan(setupId: number, bundleId: number, id: number) { return this.http.delete<void>(URLS.bundle.plan(bundleId, id), this.setup(setupId)); }
  importBundlePlans(setupId: number, file: File) {
    return this.http.post<UploadResult>(URLS.bundle.plansImport, csvForm(file), this.setup(setupId));
  }
  addQuarter(setupId: number, bundleId: number, body: ConfigRowValues) {
    return this.http.post<BundleQuarter>(URLS.bundle.quarters(bundleId), body, this.setup(setupId));
  }
  changeQuarter(setupId: number, bundleId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<BundleQuarter>(URLS.bundle.quarter(bundleId, id), body, this.setup(setupId));
  }
  removeQuarter(setupId: number, bundleId: number, id: number) { return this.http.delete<void>(URLS.bundle.quarter(bundleId, id), this.setup(setupId)); }
  setNaicsCodes(setupId: number, bundleId: number, quarterId: number, codes: string[]) {
    return this.http.put<BundleQuarter>(URLS.bundle.naicsCodes(bundleId, quarterId), { codes }, this.setup(setupId));
  }
  setDisabilityOptions(setupId: number, bundleId: number, disabilityOptionIds: number[]) {
    return this.http.put<Bundle>(URLS.bundle.disabilityOptions(bundleId), { disabilityOptionIds }, this.setup(setupId));
  }
  setDefaultPlans(setupId: number, bundleId: number, plans: { benefitTypeCode: string; offeringBenefitPlanCode: string }[]) {
    return this.http.put<Bundle>(URLS.bundle.defaultPlans(bundleId), { plans }, this.setup(setupId));
  }

  // ---------- life and disability
  disabilityOptions(scope: DataScope) { return this.http.get<DisabilityOption[]>(URLS.lifeDisability.options, { params: toParams({ ...scope }) }); }
  createOption(setupId: number, body: ConfigRowValues) { return this.http.post<DisabilityOption>(URLS.lifeDisability.options, body, this.setup(setupId)); }
  changeOption(setupId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<DisabilityOption>(URLS.lifeDisability.option(id), body, this.setup(setupId));
  }
  removeOption(setupId: number, id: number) { return this.http.delete<void>(URLS.lifeDisability.option(id), this.setup(setupId)); }
  addOptionPlan(setupId: number, optionId: number, body: ConfigRowValues) {
    return this.http.post<DisabilityOptionPlan>(URLS.lifeDisability.plans(optionId), body, this.setup(setupId));
  }
  changeOptionPlan(setupId: number, optionId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<DisabilityOptionPlan>(URLS.lifeDisability.plan(optionId, id), body, this.setup(setupId));
  }
  removeOptionPlan(setupId: number, optionId: number, id: number) {
    return this.http.delete<void>(URLS.lifeDisability.plan(optionId, id), this.setup(setupId));
  }

  // ---------- supplements: one resource told apart by type
  supplements(scope: DataScope, type?: SupplementType) {
    return this.http.get<Supplement[]>(URLS.supplements.root, { params: toParams({ ...scope, type }) });
  }
  excessOptions(scope: DataScope) { return this.supplements(scope, 'EXCESS') as Observable<ExcessOption[]>; }
  createExcessOption(setupId: number, body: ConfigRowValues) {
    return this.http.post<Supplement>(URLS.supplements.root, excess(body, true), this.setup(setupId));
  }
  changeExcessOption(setupId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<Supplement>(URLS.supplements.byId(id), excess(body, false), this.type(setupId, 'EXCESS'));
  }
  removeExcessOption(setupId: number, id: number) { return this.http.delete<void>(URLS.supplements.byId(id), this.type(setupId, 'EXCESS')); }
  voluntaryPlanTypes(scope: DataScope) { return this.supplements(scope, 'VOLUNTARY') as Observable<VoluntaryPlanType[]>; }
  createVoluntaryPlanType(setupId: number, body: ConfigRowValues) {
    return this.http.post<Supplement>(URLS.supplements.root, { ...body, type: 'VOLUNTARY' }, this.setup(setupId));
  }
  changeVoluntaryPlanType(setupId: number, id: number, body: ConfigRowValues) {
    return this.http.patch<Supplement>(URLS.supplements.byId(id), body, this.type(setupId, 'VOLUNTARY'));
  }
  removeVoluntaryPlanType(setupId: number, id: number) { return this.http.delete<void>(URLS.supplements.byId(id), this.type(setupId, 'VOLUNTARY')); }

  private kind(setupId: number, kind: RuleEntryKind) { return { params: toParams({ setupId, kind }) }; }
  private type(setupId: number, type: SupplementType) { return { params: toParams({ setupId, type }) }; }
}

/** The form's key and value fields become key and value; a flag's yes/no value is sent as "true" or "false". */
function entry(kind: RuleEntryKind, body: ConfigRowValues, keyField: string, valueField: string) {
  const out: Record<string, unknown> = { kind };
  if (body[keyField] !== undefined) out['key'] = body[keyField];
  if (body[valueField] !== undefined) out['value'] = body[valueField] === null ? null : String(body[valueField]);
  if (body['description'] !== undefined) out['description'] = body['description'];
  return out;
}

/** The excess option form's optionCode and excessOptionDescription become code and description. */
function excess(body: ConfigRowValues, create: boolean) {
  const out: Record<string, unknown> = create ? { type: 'EXCESS' } : {};
  if (body['offeringRuleSetId'] !== undefined) out['offeringRuleSetId'] = body['offeringRuleSetId'];
  if (body['optionCode'] !== undefined) out['code'] = body['optionCode'];
  if (body['excessOptionDescription'] !== undefined) out['description'] = body['excessOptionDescription'];
  return out;
}
