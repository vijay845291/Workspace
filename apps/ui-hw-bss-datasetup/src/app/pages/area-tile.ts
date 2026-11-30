import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/** One work area on the home page. */
export interface Area { link: string; icon: string; title: string; description: string; }

/** Home-page tile: icon, title and description, linking to its area; an optional one-line stat is projected below. */
@Component({
  selector: 'app-area-tile',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; height: 100%; }
    a { height: 100%; background: #fff; border: 1px solid var(--ro-line); border-radius: var(--ro-radius); padding: 18px; display: flex; flex-direction: column; gap: 10px; min-height: 150px; color: var(--text); transition: border-color 0.15s, box-shadow 0.15s; }
    a:hover { border-color: #b9c8e3; box-shadow: 0 2px 8px rgba(43, 95, 180, 0.08); text-decoration: none; color: var(--text); }
    a:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 2px; }
    .head { display: flex; align-items: center; gap: 12px; }
    .icon { width: 40px; height: 40px; border-radius: 50%; background: var(--ro-primary-soft); color: var(--ro-primary); display: grid; place-items: center; flex: none; }
    .title { font-weight: 600; font-size: 15.5px; }
    .desc { color: var(--ro-muted); font-size: 13px; }
    @media (prefers-reduced-motion: reduce) { a { transition: none; } }
  `,
  template: `
    <a [routerLink]="area().link">
      <span class="head">
        <span class="icon" aria-hidden="true">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="area().icon" /></svg>
        </span>
        <span class="title">{{ area().title }}</span>
      </span>
      <span class="desc">{{ area().description }}</span>
      <ng-content />
    </a>
  `,
})
export class AreaTile {
  readonly area = input.required<Area>();
}
