import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { PIPES, countdown, fmtMinutes } from '../../core/format';
import { Visit } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { injectNow, injectPoll } from '../../core/ticker';
import { Modal } from '../../shared/modal';
import { VisitPhoto } from '../../shared/visit-photo';
import { VisitTimesModal } from '../../shared/visit-times-modal';

@Component({
  selector: 'app-board',
  imports: [FormsModule, Modal, VisitPhoto, VisitTimesModal, ...PIPES],
  styles: [`
    .tile { display: flex; flex-direction: column; gap: 12px; border-top: 4px solid var(--green); }
    .tile.OVERDUE { border-top-color: var(--red); background: #fffafb; }
    .tile.soon { border-top-color: var(--amber); }
    .top { display: flex; gap: 12px; align-items: center; }
    .big { font-size: 30px; }
    .meta { display: grid; grid-template-columns: auto 1fr; gap: 3px 12px; font-size: 13px; }
    .meta span:nth-child(odd) { color: var(--grey-1); }
  `],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Live board</h1>
          <div class="sub">Candidates inside the office, soonest check-out first. Refreshes every 10 seconds.</div>
        </div>
        <div class="row">
          <span class="badge ok">{{ visits().length }} inside</span>
          @if (overdueCount() > 0) { <span class="badge OVERDUE">{{ overdueCount() }} overdue</span> }
        </div>
      </div>

      @if (visits().length === 0) {
        <div class="card empty">Nobody is inside right now.</div>
      }

      <div class="grid cols-3">
        @for (v of visits(); track v.id) {
          <div class="card tile" [class]="'card tile ' + v.status + ' ' + cd(v).state">
            <div class="top">
              <app-visit-photo [visitId]="v.id" [size]="64" />
              <div class="grow" style="flex:1;min-width:0">
                <h3 style="overflow:hidden;text-overflow:ellipsis">{{ v.candidateName }}</h3>
                <div class="muted small mono">{{ v.interviewCode }} · {{ v.jobRoleTitle }}</div>
              </div>
              <span class="badge" [class]="v.status">{{ v.status | statusLabel }}</span>
            </div>
            <div>
              <div class="timer big" [class]="cd(v).state">{{ cd(v).text }}</div>
              <div class="muted small">{{ cd(v).state === 'late' ? 'over the allotted time' : 'until expected check-out' }}</div>
            </div>
            <div class="meta">
              <span>Interviewer</span><span>{{ v.interviewerName }}@if (v.interviewerPhone) { · {{ v.interviewerPhone }} }</span>
              <span>Checked in</span><span>{{ v.checkInTime | timeOnly }}</span>
              <span>Due out</span><span>{{ v.expectedCheckOutTime | timeOnly }} ({{ fmt(v.allottedMinutes + v.extendedMinutes) }}@if (v.extendedMinutes) { incl. +{{ v.extendedMinutes }}m })</span>
              @if (v.location) { <span>Location</span><span>{{ v.location }}</span> }
              @if (v.status === 'OVERDUE') {
                <span>Reminders</span><span>{{ v.reminderCount }} sent@if (v.interviewerAcknowledgedAt) { · acknowledged by interviewer }</span>
              }
            </div>
            @if (auth.hasRole('RECEPTION')) {
              <div class="row">
                <button class="btn success small" (click)="openCheckOut(v)">Check out</button>
                <button class="btn secondary small" (click)="openExtend(v)">Extend</button>
                <button class="btn secondary small" (click)="editing.set(v)">Fix times</button>
              </div>
            }
          </div>
        }
      </div>

      @if (checkingOut(); as v) {
        <app-modal title="Check out" (closed)="checkingOut.set(null)">
          <p>Check out <strong>{{ v.candidateName }}</strong> now?</p>
          <div class="field"><label for="rm">Remarks (optional)</label><textarea id="rm" [(ngModel)]="remarks"></textarea></div>
          <ng-container footer>
            <button class="btn secondary" (click)="checkingOut.set(null)">Cancel</button>
            <button class="btn success" (click)="checkOut(v)" [disabled]="busy()">Check out</button>
          </ng-container>
        </app-modal>
      }

      @if (extending(); as v) {
        <app-modal title="Extend time" (closed)="extending.set(null)">
          <p>Extra time for <strong>{{ v.candidateName }}</strong>.</p>
          <div class="field"><label for="ex">Extra minutes</label>
            <select id="ex" [(ngModel)]="extra">
              @for (m of [5, 10, 15, 20, 30, 45, 60, 90, 120]; track m) { <option [ngValue]="m">{{ m }} minutes</option> }
            </select></div>
          <ng-container footer>
            <button class="btn secondary" (click)="extending.set(null)">Cancel</button>
            <button class="btn" (click)="extend(v)" [disabled]="busy()">Extend</button>
          </ng-container>
        </app-modal>
      }

      @if (editing(); as v) {
        <app-visit-times-modal [visit]="v" (closed)="editing.set(null)" (saved)="editing.set(null); load()" />
      }
    </div>
  `,
})
export class Board {
  private api = inject(ApiService);
  private toast = inject(ToastService);
  readonly auth = inject(AuthService);
  readonly now = injectNow();
  fmt = fmtMinutes;

  readonly visits = signal<Visit[]>([]);
  readonly checkingOut = signal<Visit | null>(null);
  readonly extending = signal<Visit | null>(null);
  readonly editing = signal<Visit | null>(null);
  readonly busy = signal(false);
  remarks = '';
  extra = 15;

  constructor() { injectPoll(() => this.load(), 10000); }

  overdueCount() { return this.visits().filter((v) => v.status === 'OVERDUE').length; }
  cd(v: Visit) { return countdown(v.expectedCheckOutTime, this.now()); }

  load() { this.api.activeVisits().subscribe((v) => this.visits.set(v)); }

  openCheckOut(v: Visit) { this.remarks = ''; this.checkingOut.set(v); }
  checkOut(v: Visit) {
    this.busy.set(true);
    this.api.checkOut(v.id, this.remarks.trim() ? { remarks: this.remarks.trim() } : {}).subscribe({
      next: () => { this.toast.success(`${v.candidateName} checked out`); this.checkingOut.set(null); this.busy.set(false); this.load(); },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }

  openExtend(v: Visit) { this.extra = 15; this.extending.set(v); }
  extend(v: Visit) {
    this.busy.set(true);
    this.api.extend(v.id, this.extra).subscribe({
      next: () => { this.toast.success(`Extended by ${this.extra} minutes`); this.extending.set(null); this.busy.set(false); this.load(); },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }
}
