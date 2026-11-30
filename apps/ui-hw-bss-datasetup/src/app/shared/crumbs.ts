import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

export interface Crumb { label: string; link: string | readonly (string | number)[]; }

const HOME: Crumb = { label: 'Home', link: '/' };

/** "Home › … › Page" trail; the current page is the page heading unless the page has its own. */
@Component({
  selector: 'app-crumbs',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; }
    nav { display: flex; flex-wrap: wrap; align-items: baseline; font-size: 21px; font-weight: 600; line-height: 1.3; }
    ol { list-style: none; margin: 0; padding: 0; display: contents; }
    li { display: inline-flex; align-items: baseline; }
    a { color: var(--ro-primary); }
    .sep { color: var(--ro-faint); margin: 0 8px; font-weight: 400; }
    h1 { font-size: inherit; font-weight: inherit; letter-spacing: normal; margin: 0; display: inline; }
  `,
  template: `
    <nav aria-label="Breadcrumb">
      <ol>
        @for (c of trail(); track c.label) {
          <li><a [routerLink]="c.link">{{ c.label }}</a><span class="sep" aria-hidden="true">›</span></li>
        }
        <li aria-current="page">
          @if (heading()) { <h1>{{ title() }}</h1> } @else { <span>{{ title() }}</span> }
        </li>
      </ol>
    </nav>
  `,
})
export class Crumbs {
  readonly title = input.required<string>();
  /** The links before the current page; Home by default. */
  readonly trail = input<readonly Crumb[]>([HOME]);
  /** False when the page shows its own h1. */
  readonly heading = input(true);
}

export function homeTrail(...more: Crumb[]): Crumb[] {
  return [HOME, ...more];
}
