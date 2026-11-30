import { Injectable, computed, signal } from '@angular/core';
import { Role } from './models';

export interface DemoUser { id: string; name: string; role: Role; }

/**
 * Local sign-in stand-in. The backend's local profile identifies the caller from X-User-Id / X-User-Role;
 * in DCP environments these come from the platform's authentication instead.
 */
export const DEMO_USERS: DemoUser[] = [
  { id: 'jdoe', name: 'J. Doe', role: 'ADMIN' },
  { id: 'tnguyen', name: 'T. Nguyen', role: 'ADMIN' },
  { id: 'asmith', name: 'A. Smith', role: 'CDM' },
  { id: 'mlee', name: 'M. Lee', role: 'CDM' },
  { id: 'rpatel', name: 'R. Patel', role: 'BUSINESS' },
  { id: 'kviewer', name: 'K. Viewer', role: 'VIEWER' },
];

/** Mirrors the backend role → permission map (TDD 14.4). Used only to hide actions; the server enforces. */
const PERMISSIONS: Record<Role, string[]> = {
  ADMIN: ['window:write', 'request:create', 'phase:edit', 'phase:complete', 'request:admin', 'read', 'validation:run', 'rule:write', 'rule:approve'],
  CDM: ['request:create', 'phase:edit', 'phase:complete', 'request:approve', 'read', 'validation:run'],
  BUSINESS: ['phase:edit', 'phase:complete', 'request:approve', 'read', 'validation:run'],
  VIEWER: ['read'],
};

const KEY = 'bss-setup.user';
const DEFAULT_USER = DEMO_USERS.find((u) => u.id === 'asmith')!;

@Injectable({ providedIn: 'root' })
export class Session {
  readonly user = signal<DemoUser>(this.restore());
  readonly permissions = computed(() => new Set(PERMISSIONS[this.user().role]));

  can(permission: string): boolean {
    return this.permissions().has(permission);
  }

  switchTo(id: string) {
    const user = DEMO_USERS.find((u) => u.id === id);
    if (!user) return;
    this.user.set(user);
    try { localStorage.setItem(KEY, id); } catch { /* storage unavailable */ }
  }

  private restore(): DemoUser {
    try {
      const id = localStorage.getItem(KEY);
      return DEMO_USERS.find((u) => u.id === id) ?? DEFAULT_USER;
    } catch {
      return DEFAULT_USER;
    }
  }
}
