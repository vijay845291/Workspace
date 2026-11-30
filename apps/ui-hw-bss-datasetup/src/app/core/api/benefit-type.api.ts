import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { BenefitType, NewBenefitType } from '../models';
import { toParams } from './http';
import { URLS } from './url-constants';

/** Phase 02 (/setup/benefit-types): benefit types and their mapping (FR-07, BR-08). */
@Injectable({ providedIn: 'root' })
export class BenefitTypeApi {
  private readonly http = inject(HttpClient);

  /** With a setup, also which types its load added and how many of its plans use each. */
  list(setupId?: number) { return this.http.get<BenefitType[]>(URLS.benefitTypes.root, { params: toParams({ setupId }) }); }
  /** Creates a BSS benefit type, for example as a mapping target (FR-07, DD-2). */
  create(setupId: number, body: NewBenefitType) {
    return this.http.post<BenefitType>(URLS.benefitTypes.root, body, { params: toParams({ setupId }) });
  }
  /** Maps a BPL benefit type to a BSS benefit type; null clears the mapping (BR-08). */
  map(setupId: number, code: string, mappedBenefitTypeCode: string | null) {
    return this.http.put<BenefitType>(URLS.benefitTypes.mapping(code), { mappedBenefitTypeCode }, { params: toParams({ setupId }) });
  }
}
