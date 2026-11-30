import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { Loading } from './core/loading';
import { DEMO_USERS, Session } from './core/session';
import { ToastHost } from './core/toast';
import { ConfirmHost } from './shared/confirm';

/**
 * App frame as in the approved mock: the brand (a link to the home page) and the signed-in user.
 * There is no top navigation; the home page tiles and each page's breadcrumb lead between areas.
 */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, ToastHost, ConfirmHost],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    header { background: #fff; border-bottom: 1px solid var(--ro-line); position: relative; }
    .bar { height: 60px; display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 0 32px; }
    .brand { display: flex; align-items: center; gap: 10px; font-weight: 600; font-size: 17px; color: var(--text); text-decoration: none; }
    .brand:hover { text-decoration: none; color: var(--text); }
    .brand:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 4px; border-radius: 4px; }
    .mark { width: 30px; height: 30px; border-radius: 7px; background: var(--ro-primary-soft); color: var(--ro-primary); display: grid; place-items: center; }
    .user { display: flex; align-items: center; gap: 10px; color: var(--ro-muted); }
    .avatar { width: 32px; height: 32px; border-radius: 50%; background: var(--ro-primary); color: #fff; font-weight: 600; display: grid; place-items: center; font-size: 12px; }
    .user select { height: 34px; border: 1px solid var(--ro-line-strong); border-radius: 6px; background: #fff; font: inherit; font-size: 13px; padding: 0 8px; color: var(--text); }
    .loading { position: absolute; left: 0; right: 0; bottom: -1px; height: 2px; overflow: hidden; background: var(--ro-primary-soft); }
    .loading::after { content: ''; position: absolute; top: 0; bottom: 0; width: 30%; background: var(--ro-primary); animation: slide 1.2s ease-in-out infinite; }
    @keyframes slide { from { left: -30%; } to { left: 100%; } }
    @media (prefers-reduced-motion: reduce) { .loading::after { animation: none; width: 100%; } }
    @media (max-width: 640px) { .bar { padding: 0 16px; } }
  `,
  template: `
    <header>
      <div class="bar">
        <a class="brand" routerLink="/" aria-label="BSS Data Setup, home">
          <span class="mark" aria-hidden="true">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="16" rx="2"></rect><path d="M3 9h18M9 9v11"></path></svg>
          </span>
          BSS Data Setup
        </a>
        <div class="user">
          <label>
            <span class="sr-only">Signed in as</span>
            <select #userSelect (change)="switchUser(userSelect.value)">
              @for (u of users; track u.id) {
                <option [value]="u.id" [selected]="u.id === session.user().id">{{ u.name }} · {{ u.role }}</option>
              }
            </select>
          </label>
          <span class="avatar" aria-hidden="true">{{ initials() }}</span>
        </div>
      </div>
      @if (loading.active()) { <div class="loading" role="progressbar" aria-label="Loading"></div> }
    </header>
    <router-outlet />
    <app-toasts />
    <app-confirm />
  `,
})
export class App {
  protected readonly session = inject(Session);
  protected readonly loading = inject(Loading);
  private readonly router = inject(Router);
  protected readonly users = DEMO_USERS;
  protected readonly initials = computed(() =>
    this.session.user().name.split(/[ .]+/).filter(Boolean).map((p) => p[0]).join('').slice(0, 2).toUpperCase());

  protected switchUser(id: string) {
    this.session.switchTo(id);
    // reload the current screen so data and actions follow the new role
    const url = this.router.url;
    this.router.navigateByUrl('/', { skipLocationChange: true }).then(() => this.router.navigateByUrl(url));
  }
}
