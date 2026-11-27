import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { ROLE_LABEL, Role } from '../core/models';
import { NotificationService } from '../core/notification.service';

interface NavItem { label: string; path: string; icon: string; roles: Role[] }

const NAV: NavItem[] = [
  { label: 'Dashboard', path: '/dashboard', icon: '📊', roles: ['TA'] },
  { label: 'Front desk', path: '/desk', icon: '🛎️', roles: ['RECEPTION'] },
  { label: 'Interviews', path: '/interviews', icon: '🗓️', roles: ['TA', 'RECEPTION'] },
  { label: 'My interviews', path: '/interviews', icon: '🗓️', roles: ['INTERVIEWER'] },
  { label: 'Live board', path: '/board', icon: '🟢', roles: ['TA', 'RECEPTION'] },
  { label: 'Visit log', path: '/visits', icon: '📒', roles: ['TA', 'RECEPTION'] },
  { label: 'Candidates', path: '/candidates', icon: '🧑‍💼', roles: ['TA'] },
  { label: 'Job roles', path: '/job-roles', icon: '💼', roles: ['TA'] },
  { label: 'Staff', path: '/staff', icon: '👥', roles: ['TA'] },
  { label: 'Notifications', path: '/notifications', icon: '🔔', roles: ['TA', 'RECEPTION', 'INTERVIEWER'] },
];

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styles: [`
    :host { display: flex; min-height: 100vh; }
    aside { width: 232px; background: #1d1626; color: #fff; display: flex; flex-direction: column; padding: 18px 12px; position: sticky; top: 0; height: 100vh; flex-shrink: 0; }
    .brand { padding: 4px 10px 6px; }
    .brand img { height: 26px; display: block; }
    .brand small { display: block; margin-top: 6px; color: #b9aecb; font-family: var(--font-heading); font-weight: 600; letter-spacing: .04em; }
    nav { display: flex; flex-direction: column; gap: 2px; margin-top: 22px; flex: 1; }
    nav a { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 8px; color: #d8d0e6; font-weight: 500; }
    nav a:hover { background: rgba(255,255,255,.07); text-decoration: none; }
    nav a.active { background: var(--gradient); color: #fff; }
    .badge-count { margin-left: auto; background: var(--red); color: #fff; border-radius: 999px; font-size: 11px; font-weight: 700; padding: 1px 7px; }
    .me { border-top: 1px solid rgba(255,255,255,.12); padding: 14px 10px 0; }
    .me .name { font-weight: 600; }
    .me .role { color: #b9aecb; font-size: 12px; margin-bottom: 10px; }
    .me .links { display: flex; gap: 8px; }
    .me button, .me a { background: rgba(255,255,255,.1); color: #fff; border: 0; border-radius: 6px; padding: 6px 10px; font: 500 12px var(--font-body); cursor: pointer; }
    .me button:hover, .me a:hover { background: rgba(255,255,255,.2); text-decoration: none; }
    main { flex: 1; min-width: 0; }
    .topbar { display: none; }
    @media (max-width: 860px) {
      :host { flex-direction: column; }
      aside { width: 100%; height: auto; position: static; padding: 10px 12px; }
      nav { flex-direction: row; flex-wrap: wrap; margin-top: 10px; }
      nav a { padding: 7px 10px; }
      .me { display: none; }
    }
  `],
  template: `
    <aside>
      <div class="brand">
        <img src="https://coditas-brand-assets.web.app/logos/lite.png" alt="Coditas" />
        <small>VISITOR DESK</small>
      </div>
      <nav>
        @for (item of nav(); track item.path + item.label) {
          <a [routerLink]="item.path" routerLinkActive="active">
            <span aria-hidden="true">{{ item.icon }}</span> {{ item.label }}
            @if (item.path === '/notifications' && notifications.unread() > 0) {
              <span class="badge-count">{{ notifications.unread() }}</span>
            }
          </a>
        }
      </nav>
      <div class="me">
        <div class="name">{{ auth.user()?.fullName }}</div>
        <div class="role">{{ roleLabel() }}</div>
        <div class="links">
          <a routerLink="/account">Password</a>
          <button type="button" (click)="auth.logout()">Sign out</button>
        </div>
      </div>
    </aside>
    <main><router-outlet /></main>
  `,
})
export class Shell {
  readonly auth = inject(AuthService);
  readonly notifications = inject(NotificationService);
  readonly nav = computed(() => NAV.filter((n) => this.auth.hasRole(...n.roles)));
  readonly roleLabel = computed(() => (this.auth.role() ? ROLE_LABEL[this.auth.role()!] : ''));
}
