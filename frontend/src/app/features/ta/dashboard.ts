import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { DaySummary, Visit } from '../../core/models';
import { PIPES, countdown, toDateInput } from '../../core/format';
import { injectNow, injectPoll } from '../../core/ticker';

@Component({
  selector: 'app-dashboard',
  imports: [FormsModule, RouterLink, ...PIPES],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Dashboard</h1>
          <div class="sub">Interview day at a glance. Refreshes automatically.</div>
        </div>
        <div class="row">
          <div class="field"><label for="d">Date</label>
            <input id="d" type="date" [ngModel]="date()" (ngModelChange)="setDate($event)" /></div>
          <a class="btn" routerLink="/interviews" [queryParams]="{ schedule: 1 }">+ Schedule interview</a>
        </div>
      </div>

      @if (summary(); as s) {
        <div class="grid cols-4" style="margin-bottom:20px">
          <div class="card stat"><span class="num">{{ s.total }}</span><span class="lbl">Interviews</span></div>
          <div class="card stat info"><span class="num">{{ s.scheduled }}</span><span class="lbl">Yet to arrive</span></div>
          <div class="card stat ok"><span class="num">{{ s.inside }}</span><span class="lbl">Inside now</span></div>
          <div class="card stat" [class.warn]="s.overdue > 0"><span class="num">{{ s.overdue }}</span><span class="lbl">Overdue</span></div>
          <div class="card stat"><span class="num">{{ s.completed }}</span><span class="lbl">Completed</span></div>
          <div class="card stat" [class.warn]="s.completedLate > 0"><span class="num">{{ s.completedLate }}</span><span class="lbl">Ran over time</span></div>
          <div class="card stat"><span class="num">{{ s.noShow }}</span><span class="lbl">No show</span></div>
          <div class="card stat"><span class="num">{{ s.cancelled }}</span><span class="lbl">Cancelled</span></div>
        </div>
      }

      <div class="card flush">
        <div class="row" style="padding:16px 20px; justify-content:space-between">
          <h2>Inside the office now</h2>
          <a routerLink="/board">Open live board →</a>
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Candidate</th><th>Interviewer</th><th>Checked in</th><th>Time left</th><th>Status</th></tr></thead>
            <tbody>
              @for (v of active(); track v.id) {
                <tr>
                  <td><strong>{{ v.candidateName }}</strong><div class="muted small">{{ v.interviewCode }} · {{ v.jobRoleTitle }}</div></td>
                  <td>{{ v.interviewerName }}</td>
                  <td>{{ v.checkInTime | timeOnly }}</td>
                  <td><span class="timer" [class]="cd(v).state">{{ cd(v).text }}</span></td>
                  <td><span class="badge" [class]="v.status">{{ v.status | statusLabel }}</span></td>
                </tr>
              } @empty {
                <tr><td colspan="5" class="empty">Nobody is inside right now.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    </div>
  `,
})
export class Dashboard {
  private api = inject(ApiService);
  readonly now = injectNow();
  readonly date = signal(toDateInput());
  readonly summary = signal<DaySummary | null>(null);
  readonly active = signal<Visit[]>([]);

  constructor() {
    injectPoll(() => this.load(), 30000);
  }

  setDate(d: string) {
    this.date.set(d);
    this.load();
  }

  cd(v: Visit) { return countdown(v.expectedCheckOutTime, this.now()); }

  private load() {
    this.api.summary(this.date()).subscribe((s) => this.summary.set(s));
    this.api.activeVisits().subscribe((a) => this.active.set(a));
  }
}
