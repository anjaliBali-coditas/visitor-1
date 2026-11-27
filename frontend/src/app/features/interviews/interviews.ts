import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { PIPES, countdown, fmtMinutes, fromDateTimeInput, toDateInput, toDateTimeInput } from '../../core/format';
import { Candidate, Interview, InterviewStatus, JobRole, STATUS_LABEL, User } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { injectNow, injectPoll } from '../../core/ticker';
import { Modal } from '../../shared/modal';

interface ScheduleForm {
  candidateId: number | null;
  jobRoleId: number | null;
  interviewerId: number | null;
  start: string;
  location: string;
  notes: string;
  sendInvite: boolean;
}

@Component({
  selector: 'app-interviews',
  imports: [FormsModule, RouterLink, Modal, ...PIPES],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>{{ auth.hasRole('INTERVIEWER') ? 'My interviews' : 'Interviews' }}</h1>
          <div class="sub">
            @if (q().trim()) { Search results across all dates. } @else { Showing {{ from() }} to {{ to() }}. }
          </div>
        </div>
        @if (auth.hasRole('TA')) { <button class="btn" (click)="openSchedule()">+ Schedule interview</button> }
      </div>

      <div class="toolbar">
        <div class="field"><label for="f">From</label><input id="f" type="date" [ngModel]="from()" (ngModelChange)="from.set($event); load()" /></div>
        <div class="field"><label for="t">To</label><input id="t" type="date" [ngModel]="to()" (ngModelChange)="to.set($event); load()" /></div>
        <div class="field"><label for="s">Status</label>
          <select id="s" [ngModel]="status()" (ngModelChange)="status.set($event); load()">
            <option value="">All</option>
            @for (s of statuses; track s) { <option [value]="s">{{ labels[s] }}</option> }
          </select></div>
        @if (auth.hasRole('TA')) {
          <div class="field"><label for="iv">Interviewer</label>
            <select id="iv" [ngModel]="interviewerFilter()" (ngModelChange)="interviewerFilter.set($event); load()">
              <option [ngValue]="null">All</option>
              @for (u of interviewers(); track u.id) { <option [ngValue]="u.id">{{ u.fullName }}</option> }
            </select></div>
        }
        <div class="field grow" style="min-width:220px"><label for="q">Search all dates</label>
          <input id="q" [ngModel]="q()" (ngModelChange)="onSearch($event)" placeholder="Interview ID, candidate name or email" /></div>
      </div>

      <div class="card flush">
        <div class="table-wrap">
          <table>
            <thead><tr><th>Interview</th><th>Candidate</th><th>Interviewer</th><th>When</th><th>Status</th><th></th></tr></thead>
            <tbody>
              @for (i of items(); track i.id) {
                <tr>
                  <td><span class="mono"><strong>{{ i.code }}</strong></span><div class="muted small">{{ i.jobRole.title }}</div></td>
                  <td>{{ i.candidate.fullName }}<div class="muted small">{{ i.candidate.email }}</div></td>
                  <td>{{ i.interviewer.fullName }}@if (i.location) { <div class="muted small">{{ i.location }}</div> }</td>
                  <td class="nowrap">{{ i.scheduledStart | dt }}<div class="muted small">{{ fmt(i.jobRole.slotMinutes) }} slot</div></td>
                  <td>
                    <span class="badge" [class]="i.status">{{ i.status | statusLabel }}</span>
                    @if (i.visit && !i.visit.checkOutTime) {
                      <div><span class="timer" [class]="cd(i).state">{{ cd(i).text }}</span></div>
                    }
                    @if (i.status === 'CANCELLED' && i.cancelReason) { <div class="muted small">{{ i.cancelReason }}</div> }
                  </td>
                  <td><div class="actions">
                    @if (i.status === 'SCHEDULED') {
                      @if (auth.hasRole('RECEPTION')) { <a class="btn small" routerLink="/desk" [queryParams]="{ code: i.code }">Check in</a> }
                      @if (auth.hasRole('TA')) {
                        <button class="btn secondary small" (click)="openReschedule(i)">Reschedule</button>
                        <button class="btn secondary small" (click)="resend(i)">Resend invite</button>
                      }
                      @if (auth.hasRole('TA', 'RECEPTION')) { <button class="btn secondary small" (click)="noShow(i)">No show</button> }
                      @if (auth.hasRole('TA')) { <button class="btn danger small" (click)="openCancel(i)">Cancel</button> }
                    }
                    @if (i.visit && !i.visit.checkOutTime && auth.hasRole('INTERVIEWER')) {
                      <button class="btn secondary small" (click)="openExtend(i)">Extend time</button>
                      @if (i.status === 'OVERDUE') { <button class="btn small" (click)="acknowledge(i)">I'll send them out</button> }
                    }
                  </div></td>
                </tr>
              } @empty {
                <tr><td colspan="6" class="empty">No interviews found for these filters.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      <!-- schedule / reschedule -->
      @if (scheduling()) {
        <app-modal [title]="reschedulingId() ? 'Reschedule interview' : 'Schedule interview'" [wide]="true" (closed)="scheduling.set(false)">
          <div class="form-grid">
            @if (!reschedulingId()) {
              <div class="field full"><label for="c">Candidate</label>
                @if (!newCandidate()) {
                  <div class="row">
                    <select id="c" class="grow" style="flex:1" [(ngModel)]="form.candidateId">
                      <option [ngValue]="null">Select a candidate…</option>
                      @for (c of candidates(); track c.id) { <option [ngValue]="c.id">{{ c.fullName }} ({{ c.email }})</option> }
                    </select>
                    <button type="button" class="btn secondary" (click)="newCandidate.set(true)">+ New</button>
                  </div>
                } @else {
                  <div class="form-grid">
                    <input placeholder="Full name" [(ngModel)]="nc.fullName" />
                    <input placeholder="Email" type="email" [(ngModel)]="nc.email" />
                    <input placeholder="Phone (optional)" [(ngModel)]="nc.phone" />
                    <div><button type="button" class="btn ghost" (click)="newCandidate.set(false)">Pick existing instead</button></div>
                  </div>
                }
              </div>
              <div class="field"><label for="jr">Job role</label>
                <select id="jr" [(ngModel)]="form.jobRoleId">
                  <option [ngValue]="null">Select…</option>
                  @for (r of jobRoles(); track r.id) { <option [ngValue]="r.id">{{ r.title }} ({{ fmt(r.slotMinutes) }})</option> }
                </select></div>
            }
            <div class="field"><label for="iv2">Interviewer</label>
              <select id="iv2" [(ngModel)]="form.interviewerId">
                <option [ngValue]="null">Select…</option>
                @for (u of interviewers(); track u.id) { <option [ngValue]="u.id">{{ u.fullName }}</option> }
              </select></div>
            <div class="field"><label for="st">Start</label>
              <input id="st" type="datetime-local" [(ngModel)]="form.start" />
              @if (endHint()) { <span class="hint">{{ endHint() }}</span> }</div>
            <div class="field"><label for="lo">Location</label><input id="lo" [(ngModel)]="form.location" placeholder="e.g. Meeting room 2" /></div>
            <div class="field full"><label for="no">Notes</label><textarea id="no" [(ngModel)]="form.notes"></textarea></div>
            @if (!reschedulingId()) {
              <label class="check full"><input type="checkbox" [(ngModel)]="form.sendInvite" /> Email the invite (with QR code) to the candidate and the interviewer</label>
            }
          </div>
          <ng-container footer>
            <button class="btn secondary" (click)="scheduling.set(false)">Cancel</button>
            <button class="btn" (click)="saveSchedule()" [disabled]="busy()">{{ reschedulingId() ? 'Reschedule' : 'Schedule' }}</button>
          </ng-container>
        </app-modal>
      }

      <!-- cancel -->
      @if (cancelling(); as i) {
        <app-modal title="Cancel interview" (closed)="cancelling.set(null)">
          <p>Cancel <strong>{{ i.code }}</strong> for {{ i.candidate.fullName }}?</p>
          <div class="field"><label for="rs">Reason (optional)</label><textarea id="rs" [(ngModel)]="reason"></textarea></div>
          <ng-container footer>
            <button class="btn secondary" (click)="cancelling.set(null)">Keep interview</button>
            <button class="btn danger" (click)="cancel(i)" [disabled]="busy()">Cancel interview</button>
          </ng-container>
        </app-modal>
      }

      <!-- extend -->
      @if (extending(); as i) {
        <app-modal title="Extend interview time" (closed)="extending.set(null)">
          <p>Give <strong>{{ i.candidate.fullName }}</strong> more time with you.</p>
          <div class="field"><label for="ex">Extra minutes</label>
            <select id="ex" [(ngModel)]="extraMinutes">
              @for (m of [5, 10, 15, 20, 30, 45, 60]; track m) { <option [ngValue]="m">{{ m }} minutes</option> }
            </select></div>
          <ng-container footer>
            <button class="btn secondary" (click)="extending.set(null)">Cancel</button>
            <button class="btn" (click)="extend(i)" [disabled]="busy()">Extend</button>
          </ng-container>
        </app-modal>
      }
    </div>
  `,
})
export class Interviews {
  private api = inject(ApiService);
  private toast = inject(ToastService);
  private router = inject(Router);
  readonly auth = inject(AuthService);
  readonly now = injectNow();

  // optional deep-link inputs: /interviews?schedule=1&candidateId=5
  schedule = input<string>();
  candidateId = input<string>();

  readonly statuses = Object.keys(STATUS_LABEL) as InterviewStatus[];
  readonly labels = STATUS_LABEL;
  fmt = fmtMinutes;

  readonly from = signal(toDateInput());
  readonly to = signal(toDateInput());
  readonly status = signal<InterviewStatus | ''>('');
  readonly interviewerFilter = signal<number | null>(null);
  readonly q = signal('');
  readonly items = signal<Interview[]>([]);

  readonly interviewers = signal<User[]>([]);
  readonly jobRoles = signal<JobRole[]>([]);
  readonly candidates = signal<Candidate[]>([]);

  readonly scheduling = signal(false);
  readonly reschedulingId = signal<number | null>(null);
  readonly newCandidate = signal(false);
  readonly cancelling = signal<Interview | null>(null);
  readonly extending = signal<Interview | null>(null);
  readonly busy = signal(false);
  form: ScheduleForm = this.blank();
  nc = { fullName: '', email: '', phone: '' };
  reason = '';
  extraMinutes = 15;
  private searchTimer: ReturnType<typeof setTimeout> | null = null;

  constructor() {
    injectPoll(() => this.load(), 30000);
    if (this.auth.hasRole('TA')) {
      this.api.users('INTERVIEWER').subscribe((u) => this.interviewers.set(u.filter((x) => x.active)));
    }
    effect(() => {
      if (this.schedule() && this.auth.hasRole('TA')) {
        const cid = Number(this.candidateId());
        this.openSchedule(Number.isFinite(cid) && cid > 0 ? cid : null);
        // drop the deep-link params so a refresh does not reopen the dialog
        this.router.navigate([], { queryParams: { schedule: null, candidateId: null }, queryParamsHandling: 'merge', replaceUrl: true });
      }
    });
  }

  load() {
    const q = this.q().trim();
    this.api
      .interviews({
        from: q ? undefined : this.from(),
        to: q ? undefined : this.to(),
        status: this.status(),
        interviewerId: this.interviewerFilter(),
        q,
      })
      .subscribe((items) => this.items.set(items));
  }

  onSearch(v: string) {
    this.q.set(v);
    if (this.searchTimer) clearTimeout(this.searchTimer);
    this.searchTimer = setTimeout(() => this.load(), 300);
  }

  cd(i: Interview) { return countdown(i.visit!.expectedCheckOutTime, this.now()); }

  endHint(): string {
    const slot = this.slotFor();
    if (!this.form.start || !slot) return '';
    const end = new Date(new Date(this.form.start).getTime() + slot * 60000);
    return `Ends ${end.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })} (${fmtMinutes(slot)})`;
  }

  // ---- schedule / reschedule
  openSchedule(candidateId: number | null = null) {
    this.form = this.blank();
    this.form.candidateId = candidateId;
    this.nc = { fullName: '', email: '', phone: '' };
    this.newCandidate.set(false);
    this.reschedulingId.set(null);
    this.api.jobRoles(true).subscribe((r) => this.jobRoles.set(r));
    this.api.candidates().subscribe((c) => this.candidates.set(c));
    this.scheduling.set(true);
  }

  openReschedule(i: Interview) {
    this.form = {
      candidateId: i.candidate.id, jobRoleId: i.jobRole.id, interviewerId: i.interviewer.id,
      start: toDateTimeInput(i.scheduledStart), location: i.location ?? '', notes: i.notes ?? '', sendInvite: true,
    };
    this.reschedulingId.set(i.id);
    this.newCandidate.set(false);
    this.scheduling.set(true);
  }

  saveSchedule() {
    const f = this.form;
    const start = fromDateTimeInput(f.start);
    if (!start || !f.interviewerId) return this.toast.error('Choose an interviewer and a start time');
    const rid = this.reschedulingId();
    if (rid) {
      this.busy.set(true);
      this.api.reschedule(rid, { scheduledStart: start, interviewerId: f.interviewerId, location: f.location, notes: f.notes }).subscribe(this.done('Interview rescheduled'));
      return;
    }
    if (!f.jobRoleId) return this.toast.error('Choose a job role');
    this.busy.set(true);
    const send = (candidateId: number) =>
      this.api.schedule({
        candidateId, jobRoleId: f.jobRoleId!, interviewerId: f.interviewerId!, scheduledStart: start,
        location: f.location, notes: f.notes, sendInvite: f.sendInvite,
      }).subscribe(this.done('Interview scheduled'));

    if (this.newCandidate()) {
      if (!this.nc.fullName.trim() || !this.nc.email.trim()) {
        this.busy.set(false);
        return this.toast.error('Enter the candidate name and email');
      }
      this.api.createCandidate(this.nc).subscribe({ next: (c) => send(c.id), error: (e) => { this.toast.fail(e); this.busy.set(false); } });
    } else if (f.candidateId) {
      send(f.candidateId);
    } else {
      this.busy.set(false);
      this.toast.error('Choose a candidate');
    }
  }

  // ---- other actions
  openCancel(i: Interview) { this.reason = ''; this.cancelling.set(i); }
  cancel(i: Interview) {
    this.busy.set(true);
    this.api.cancel(i.id, this.reason.trim()).subscribe(this.done('Interview cancelled', () => this.cancelling.set(null)));
  }

  noShow(i: Interview) {
    if (!confirm(`Mark ${i.candidate.fullName} as no-show?`)) return;
    this.api.noShow(i.id).subscribe({ next: () => { this.toast.success('Marked as no-show'); this.load(); }, error: (e) => this.toast.fail(e) });
  }

  resend(i: Interview) {
    this.api.resendInvite(i.id).subscribe({ next: () => this.toast.success('Invite sent again'), error: (e) => this.toast.fail(e) });
  }

  openExtend(i: Interview) { this.extraMinutes = 15; this.extending.set(i); }
  extend(i: Interview) {
    this.busy.set(true);
    this.api.extend(i.visit!.id, this.extraMinutes).subscribe(this.done(`Extended by ${this.extraMinutes} minutes`, () => this.extending.set(null)));
  }

  acknowledge(i: Interview) {
    this.api.acknowledge(i.visit!.id).subscribe({ next: () => { this.toast.success('Acknowledged. Reminders are paused.'); this.load(); }, error: (e) => this.toast.fail(e) });
  }

  private done(message: string, after?: () => void) {
    return {
      next: () => {
        this.toast.success(message);
        this.scheduling.set(false);
        after?.();
        this.busy.set(false);
        this.load();
      },
      error: (e: unknown) => { this.toast.fail(e); this.busy.set(false); },
    };
  }

  private slotFor(): number | null {
    const id = this.reschedulingId();
    if (id) return this.items().find((x) => x.id === id)?.jobRole.slotMinutes ?? null;
    return this.jobRoles().find((r) => r.id === this.form.jobRoleId)?.slotMinutes ?? null;
  }

  private blank(): ScheduleForm {
    const d = new Date();
    d.setMinutes(Math.ceil((d.getMinutes() + 1) / 30) * 30, 0, 0);
    return { candidateId: null, jobRoleId: null, interviewerId: null, start: toDateTimeInput(d), location: '', notes: '', sendInvite: true };
  }
}
