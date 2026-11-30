import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Crumbs } from './crumbs';

/**
 * Frame of the home page and the read-only screens (approved live-offering mock): the breadcrumb heading,
 * one white panel with the "For internal use only" corner, and a Back button to the home page.
 */
@Component({
  selector: 'app-page-panel',
  imports: [Crumbs, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; max-width: 1320px; width: 100%; margin: 0 auto; padding: 24px 32px 40px; }
    .welcome { font-size: 21px; font-weight: 600; color: var(--ro-primary-ink); margin: 4px 0 18px; letter-spacing: normal; }
    app-crumbs { margin: 4px 0 18px; }
    .panel { position: relative; background: var(--surface); border: 1px solid var(--ro-line); border-radius: var(--ro-radius); box-shadow: var(--ro-shadow); padding: 24px; overflow: hidden; }
    .ribbon { position: absolute; top: 0; right: 0; width: 110px; height: 110px; pointer-events: none; }
    .ribbon::before { content: ''; position: absolute; top: 0; right: 0; border-style: solid; border-width: 0 110px 110px 0; border-color: transparent var(--ro-ribbon) transparent transparent; }
    .ribbon span { position: absolute; top: 18px; right: 6px; width: 70px; color: #fff; font-size: 10.5px; line-height: 1.25; text-align: right; font-weight: 600; }
    .back { margin-top: 20px; display: inline-flex; align-items: center; height: 36px; padding: 0 16px; border: 1px solid var(--ro-line-strong); background: #f6f7f9; border-radius: 4px; color: var(--text); }
    .back:hover { text-decoration: none; background: #eef0f3; color: var(--text); }
    .back:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 2px; }
    @media (max-width: 960px) { :host { padding: 16px; } .ribbon { display: none; } }
  `,
  template: `
    @if (welcome()) { <h1 class="welcome">{{ title() }}</h1> } @else { <app-crumbs [title]="title()" /> }
    <section class="panel">
      <div class="ribbon"><span>For internal use only</span></div>
      <ng-content />
      @if (!welcome()) { <a class="back" routerLink="/">Back</a> }
    </section>
  `,
})
export class PagePanel {
  readonly title = input.required<string>();
  /** The home page: the title is a welcome line, with no breadcrumb and no Back button. */
  readonly welcome = input(false);
}
