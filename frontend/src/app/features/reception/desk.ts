import { Component, effect, inject, input, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { PIPES, fmtMinutes, fromDateTimeInput, toDateInput, toDateTimeInput } from '../../core/format';
import { Interview, Visit } from '../../core/models';
import { ToastService, errorMessage } from '../../core/toast.service';
import { injectPoll } from '../../core/ticker';
import { CameraCapture } from '../../shared/camera-capture';

const ID_TYPES = ['Aadhaar', 'PAN', 'Driving licence', 'Passport', 'Voter ID', 'Company ID', 'Other'];

@Component({
  selector: 'app-desk',
  imports: [FormsModule, RouterLink, CameraCapture, ...PIPES],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Front desk</h1>
          <div class="sub">Look up the candidate's Interview ID, take a photo and check them in.</div>
        </div>
      </div>

      <div class="grid cols-2" style="grid-template-columns: minmax(0,3fr) minmax(0,2fr); align-items:start">
        <div class="stack">
          <!-- lookup -->
          <form class="card" (ngSubmit)="lookup()">
            <div class="row" style="align-items:end">
              <div class="field grow" style="flex:1">
                <label for="code">Interview ID</label>
                <input id="code" name="code" [(ngModel)]="code" placeholder="INT-2026-00042 (type or scan the QR code)" autocomplete="off" autofocus />
              </div>
              <button class="btn" type="submit" [disabled]="!code.trim() || looking()">Find</button>
            </div>
            @if (lookupError()) { <div class="alert error" style="margin-top:12px">{{ lookupError() }}</div> }
          </form>

          @if (success(); as v) {
            <div class="card stack" style="border-left:4px solid var(--green)">
              <h2>✅ {{ v.candidateName }} checked in</h2>
              <dl class="details">
                <dt>Interview</dt><dd class="mono">{{ v.interviewCode }}</dd>
                <dt>Interviewer</dt><dd>{{ v.interviewerName }}@if (v.location) { · {{ v.location }} }</dd>
                <dt>Checked in</dt><dd>{{ v.checkInTime | timeOnly }}</dd>
                <dt>Expected check-out</dt><dd><strong>{{ v.expectedCheckOutTime | timeOnly }}</strong> ({{ fmt(v.allottedMinutes) }})</dd>
              </dl>
              <div class="row">
                <a class="btn secondary" routerLink="/board">Open live board</a>
                <button class="btn ghost" (click)="success.set(null)">Next candidate</button>
              </div>
            </div>
          }

          @if (interview(); as i) {
            <form class="card stack" (ngSubmit)="submit(i)">
              <div class="row" style="justify-content:space-between">
                <div>
                  <h2>{{ i.candidate.fullName }}</h2>
                  <div class="muted">{{ i.candidate.email }}@if (i.candidate.phone) { · {{ i.candidate.phone }} }</div>
                </div>
                <span class="badge" [class]="i.status">{{ i.status | statusLabel }}</span>
              </div>
              <dl class="details">
                <dt>Interview</dt><dd><span class="mono">{{ i.code }}</span> · {{ i.jobRole.title }}</dd>
                <dt>Scheduled</dt><dd>{{ i.scheduledStart | dt }} ({{ fmt(i.jobRole.slotMinutes) }})</dd>
                <dt>Interviewer</dt><dd>{{ i.interviewer.fullName }}@if (i.location) { · {{ i.location }} }</dd>
              </dl>

              @if (i.status !== 'SCHEDULED') {
                <div class="alert warn">
                  This interview is <strong>{{ i.status | statusLabel }}</strong> and cannot be checked in.
                  @if (i.visit) { <a routerLink="/board">See the live board.</a> }
                </div>
              } @else {
                @if (!isToday(i)) {
                  <div class="alert warn">This interview is scheduled for {{ i.scheduledStart | dateOnly }}, not today. Ask TA to reschedule it.</div>
                }

                <div class="grid cols-2" style="align-items:start">
                  <div>
                    <div class="field"><label>Candidate photo</label></div>
                    <app-camera-capture (photo)="photo = $event" />
                  </div>
                  <div class="stack">
                    <div class="field"><label for="idt">ID proof</label>
                      <select id="idt" name="idt" [(ngModel)]="idType">
                        <option value="">Not collected</option>
                        @for (t of idTypes; track t) { <option [value]="t">{{ t }}</option> }
                      </select></div>
                    <div class="field"><label for="idn">ID number</label>
                      <input id="idn" name="idn" [(ngModel)]="idNumber" [disabled]="!idType" /></div>
                    <div class="field"><label for="al">Allotted time (minutes)</label>
                      <input id="al" name="al" type="number" min="5" max="480" step="5" [(ngModel)]="allotted" />
                      <span class="hint">Default from the job role. Change it if the TA team asked for a different time.</span></div>
                  </div>
                </div>

                <details>
                  <summary class="muted" style="cursor:pointer">Set check-in time manually</summary>
                  <div class="field" style="margin-top:10px"><label for="cit">Check-in time</label>
                    <input id="cit" name="cit" type="datetime-local" [ngModel]="checkInTime" (ngModelChange)="checkInTime = $event; timeEdited = true" />
                    <span class="hint">Leave untouched to use the exact time you press Check in.</span></div>
                </details>

                <div class="field"><label for="rm">Remarks</label><textarea id="rm" name="rm" [(ngModel)]="remarks"></textarea></div>

                <label class="check">
                  <input type="checkbox" name="consent" [(ngModel)]="consent" />
                  <span>The candidate has agreed to their photo being taken and stored for visitor security records.</span>
                </label>

                <div class="row">
                  <button class="btn success" type="submit" [disabled]="busy() || !photo || !consent || !isToday(i)">
                    {{ busy() ? 'Checking in…' : 'Check in' }}
                  </button>
                  <button class="btn secondary" type="button" (click)="reset()">Clear</button>
                </div>
              }
            </form>
          }
        </div>

        <!-- today's arrivals -->
        <div class="card flush">
          <div style="padding:16px 20px"><h3>Expected today</h3><div class="muted small">Tap a name to start check-in.</div></div>
          <div class="table-wrap">
            <table>
              <tbody>
                @for (i of arrivals(); track i.id) {
                  <tr style="cursor:pointer" (click)="select(i)">
                    <td><strong>{{ i.candidate.fullName }}</strong><div class="muted small mono">{{ i.code }}</div></td>
                    <td class="right nowrap">{{ i.scheduledStart | timeOnly }}<div class="muted small">{{ i.interviewer.fullName }}</div></td>
                  </tr>
                } @empty {
                  <tr><td class="empty">No one else is expected today.</td></tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  `,
})
export class Desk {
  private api = inject(ApiService);
  private toast = inject(ToastService);
  private camera = viewChild(CameraCapture);

  /** Optional ?code= deep link from the interviews list. */
  codeParam = input<string>('', { alias: 'code' });

  readonly idTypes = ID_TYPES;
  fmt = fmtMinutes;
  code = '';
  readonly interview = signal<Interview | null>(null);
  readonly arrivals = signal<Interview[]>([]);
  readonly success = signal<Visit | null>(null);
  readonly lookupError = signal('');
  readonly looking = signal(false);
  readonly busy = signal(false);

  photo: File | null = null;
  consent = false;
  idType = '';
  idNumber = '';
  allotted: number | null = null;
  checkInTime = '';
  timeEdited = false;
  remarks = '';

  constructor() {
    injectPoll(() => this.loadArrivals(), 30000);
    effect(() => {
      const c = this.codeParam();
      if (c) {
        this.code = c;
        this.lookup();
      }
    });
  }

  isToday(i: Interview) { return toDateInput(new Date(i.scheduledStart)) === toDateInput(); }

  lookup() {
    const code = this.code.trim();
    if (!code) return;
    this.looking.set(true);
    this.lookupError.set('');
    this.success.set(null);
    this.api.interviewByCode(code).subscribe({
      next: (i) => { this.select(i); this.looking.set(false); },
      error: (e) => {
        this.interview.set(null);
        this.lookupError.set(errorMessage(e));
        this.looking.set(false);
      },
    });
  }

  select(i: Interview) {
    this.reset();
    this.code = i.code;
    this.lookupError.set('');
    this.success.set(null);
    this.allotted = i.jobRole.slotMinutes;
    this.checkInTime = toDateTimeInput(new Date());
    this.interview.set(i);
  }

  submit(i: Interview) {
    if (!this.photo) return;
    const form = new FormData();
    form.append('photo', this.photo);
    form.append('interviewCode', i.code);
    form.append('photoConsent', String(this.consent));
    if (this.idType) form.append('idProofType', this.idType);
    if (this.idType && this.idNumber.trim()) form.append('idProofNumber', this.idNumber.trim());
    if (this.allotted && this.allotted !== i.jobRole.slotMinutes) form.append('allottedMinutes', String(this.allotted));
    // only send a check-in time when reception edited it; otherwise the server uses "now"
    const manual = this.timeEdited ? fromDateTimeInput(this.checkInTime) : undefined;
    if (manual) form.append('checkInTime', manual);
    if (this.remarks.trim()) form.append('remarks', this.remarks.trim());

    this.busy.set(true);
    this.api.checkIn(form).subscribe({
      next: (v) => {
        this.success.set(v);
        this.toast.success(`${v.candidateName} checked in`);
        this.reset();
        this.interview.set(null);
        this.code = '';
        this.busy.set(false);
        this.loadArrivals();
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }

  reset() {
    this.photo = null;
    this.consent = false;
    this.idType = '';
    this.idNumber = '';
    this.remarks = '';
    this.timeEdited = false;
    this.camera()?.reset();
  }

  private loadArrivals() {
    this.api.interviews({ status: 'SCHEDULED' }).subscribe((items) => this.arrivals.set(items));
  }
}
