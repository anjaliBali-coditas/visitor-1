import { Routes } from '@angular/router';
import { authGuard, homeRedirect, roleGuard } from './core/guards';

export const routes: Routes = [
  // ---- public
  { path: 'login', loadComponent: () => import('./features/auth/login').then((m) => m.Login) },
  { path: 'candidate', loadComponent: () => import('./features/public/candidate-lookup').then((m) => m.CandidateLookup) },
  { path: 'candidate/:token', loadComponent: () => import('./features/public/candidate-view').then((m) => m.CandidateViewPage) },

  // ---- staff
  {
    path: '',
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', canActivate: [homeRedirect], children: [] },
      { path: 'dashboard', canActivate: [roleGuard('TA')], loadComponent: () => import('./features/ta/dashboard').then((m) => m.Dashboard) },
      { path: 'desk', canActivate: [roleGuard('RECEPTION')], loadComponent: () => import('./features/reception/desk').then((m) => m.Desk) },
      { path: 'interviews', loadComponent: () => import('./features/interviews/interviews').then((m) => m.Interviews) },
      { path: 'board', canActivate: [roleGuard('TA', 'RECEPTION')], loadComponent: () => import('./features/reception/board').then((m) => m.Board) },
      { path: 'visits', canActivate: [roleGuard('TA', 'RECEPTION')], loadComponent: () => import('./features/reception/visit-log').then((m) => m.VisitLog) },
      { path: 'candidates', canActivate: [roleGuard('TA')], loadComponent: () => import('./features/ta/candidates').then((m) => m.Candidates) },
      { path: 'job-roles', canActivate: [roleGuard('TA')], loadComponent: () => import('./features/ta/job-roles').then((m) => m.JobRoles) },
      { path: 'staff', canActivate: [roleGuard('TA')], loadComponent: () => import('./features/ta/staff').then((m) => m.Staff) },
      { path: 'notifications', loadComponent: () => import('./features/notifications/notifications').then((m) => m.Notifications) },
      { path: 'account', loadComponent: () => import('./features/auth/account').then((m) => m.Account) },
    ],
  },
  { path: '**', redirectTo: '' },
];
