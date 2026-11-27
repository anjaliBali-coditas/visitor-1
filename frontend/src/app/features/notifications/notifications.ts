import { Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth.service';
import { PIPES } from '../../core/format';
import { AppNotification } from '../../core/models';
import { NotificationService } from '../../core/notification.service';
import { Router } from '@angular/router';

@Component({
  selector: 'app-notifications',
  imports: [...PIPES],
  styles: [`
    .item { display: flex; gap: 14px; padding: 14px 20px; border-bottom: 1px solid var(--grey-2); cursor: pointer; }
    .item:last-child { border-bottom: none; }
    .item:hover { background: #fcfbfd; }
    .item.unread { background: var(--violet-soft); }
    .dot { width: 10px; height: 10px; border-radius: 50%; margin-top: 6px; flex-shrink: 0; background: var(--turquoise); }
    .dot.OVERDUE { background: var(--red); }
    .dot.REMINDER { background: var(--amber); }
  `],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Notifications</h1>
          <div class="sub">{{ svc.unread() }} unread. New alerts appear automatically.</div>
        </div>
        <button class="btn secondary" (click)="svc.markAllRead()" [disabled]="svc.unread() === 0">Mark all as read</button>
      </div>
      <div class="card flush">
        @for (n of svc.items(); track n.id) {
          <div class="item" [class.unread]="!n.read" (click)="open(n)">
            <span class="dot" [class]="'dot ' + n.type"></span>
            <div class="grow" style="flex:1">
              <div><strong>{{ n.title }}</strong></div>
              <div>{{ n.message }}</div>
              <div class="muted small">{{ n.createdAt | dt }}</div>
            </div>
            @if (!n.read) { <span class="badge warn">New</span> }
          </div>
        } @empty {
          <div class="empty">You're all caught up.</div>
        }
      </div>
    </div>
  `,
})
export class Notifications {
  readonly svc = inject(NotificationService);
  private auth = inject(AuthService);
  private router = inject(Router);

  constructor() { this.svc.refresh(); }

  open(n: AppNotification) {
    this.svc.markRead(n);
    if (n.interviewId) {
      this.router.navigate([this.auth.hasRole('INTERVIEWER') ? '/interviews' : '/board']);
    }
  }
}
