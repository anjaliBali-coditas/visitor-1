import { Injectable, effect, inject, signal } from '@angular/core';
import { ApiService } from './api.service';
import { AuthService } from './auth.service';
import { AppNotification } from './models';
import { ToastService } from './toast.service';

const POLL_MS = 15000;

/** Polls the user's notifications while logged in and toasts new overrun alerts. */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private api = inject(ApiService);
  private auth = inject(AuthService);
  private toast = inject(ToastService);

  readonly unread = signal(0);
  readonly items = signal<AppNotification[]>([]);

  private timer: ReturnType<typeof setInterval> | null = null;
  private seen = new Set<number>();
  private primed = false;

  constructor() {
    effect(() => {
      if (this.auth.isLoggedIn()) this.start();
      else this.stop();
    });
  }

  refresh() {
    this.api.notifications(false, 50).subscribe({
      next: (feed) => {
        const fresh = feed.items.filter((n) => !n.read && !this.seen.has(n.id));
        if (this.primed) {
          // alerts that arrived since the last poll
          fresh.slice(0, 3).forEach((n) => (n.type === 'INFO' ? this.toast.info(n.title) : this.toast.error(n.title)));
        }
        feed.items.forEach((n) => this.seen.add(n.id));
        this.primed = true;
        this.items.set(feed.items);
        this.unread.set(feed.unreadCount);
      },
      error: () => { /* transient errors are ignored while polling */ },
    });
  }

  markRead(n: AppNotification) {
    if (n.read) return;
    this.api.markRead(n.id).subscribe(() => this.refresh());
  }

  markAllRead() {
    this.api.markAllRead().subscribe(() => this.refresh());
  }

  private start() {
    if (this.timer) return;
    this.refresh();
    this.timer = setInterval(() => this.refresh(), POLL_MS);
  }

  private stop() {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
    this.seen.clear();
    this.primed = false;
    this.items.set([]);
    this.unread.set(0);
  }
}
