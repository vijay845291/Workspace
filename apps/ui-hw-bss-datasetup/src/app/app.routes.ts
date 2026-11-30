import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', loadComponent: () => import('./pages/home').then((m) => m.Home), title: 'BSS Data Setup' },
  { path: 'setups', loadComponent: () => import('./pages/setup-list').then((m) => m.SetupList), title: 'Setups · BSS Data Setup' },
  {
    path: 'setups/:id',
    loadComponent: () => import('./pages/setup/setup-shell').then((m) => m.SetupShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'overview' },
      { path: 'overview', loadComponent: () => import('./pages/setup/overview').then((m) => m.Overview), title: 'Overview · Setup' },
      { path: 'benefit-types-carriers', loadComponent: () => import('./pages/setup/foundation').then((m) => m.Foundation), title: 'Benefit types and carriers · Setup' },
      { path: 'foundation', redirectTo: 'benefit-types-carriers' }, // old link
      { path: 'plans', loadComponent: () => import('./pages/setup/plan-mapping').then((m) => m.PlanMapping), title: 'Plan mapping · Setup' },
      { path: 'plan-year', loadComponent: () => import('./pages/setup/plan-year').then((m) => m.PlanYear), title: 'Plan-year setup · Setup' },
      { path: 'validation', loadComponent: () => import('./pages/setup/validation').then((m) => m.Validation), title: 'Validation · Setup' },
      { path: 'review', loadComponent: () => import('./pages/setup/review').then((m) => m.Review), title: 'Review · Setup' },
      { path: 'history', loadComponent: () => import('./pages/setup/history').then((m) => m.History), title: 'History · Setup' },
    ],
  },
  { path: 'windows', loadComponent: () => import('./pages/windows').then((m) => m.Windows), title: 'Renewal windows · BSS Data Setup' },
  { path: 'plans', loadComponent: () => import('./pages/offering/plans-page').then((m) => m.PlansPage), title: 'Plans · BSS Data Setup' },
  { path: 'carriers', loadComponent: () => import('./pages/carriers').then((m) => m.Carriers), title: 'Carriers · BSS Data Setup' },
  {
    path: 'rules-and-configs',
    loadComponent: () => import('./pages/offering/rules-configs-page').then((m) => m.RulesConfigsPage),
    title: 'Rules and configs · BSS Data Setup',
  },
  { path: 'offering', loadComponent: () => import('./pages/offering/offering-overview').then((m) => m.OfferingOverview), title: 'Offering overview · BSS Data Setup' },
  { path: 'active-plans', loadComponent: () => import('./pages/active-plans').then((m) => m.ActivePlans), title: 'Active plans · BSS Data Setup' },
  { path: 'validation-rules', loadComponent: () => import('./pages/rules').then((m) => m.Rules), title: 'Validation rule library · BSS Data Setup' },
  { path: 'rules', redirectTo: 'validation-rules' },
  { path: 'audit', loadComponent: () => import('./pages/audit-log').then((m) => m.AuditLog), title: 'Audit log · BSS Data Setup' },
  { path: '**', redirectTo: '' },
];
