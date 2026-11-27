import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { PIPES, fmtMinutes, toDateInput } from '../../core/format';
import { Visit } from '../../core/models';
import { Modal } from '../../shared/modal';
import { VisitPhoto } from '../../shared/visit-photo';
import { VisitTimesModal } from '../../shared/visit-times-modal';

@Component({
  selector: 'app-visit-log',
  imports: [FormsModule, Modal, VisitPhoto, VisitTimesModal, ...PIPES],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Visit log</h1>
          <div class="sub">Every check-in and check-out, by check-in date.</div>
        </div>
      </div>

      <div class="toolbar">
        <div class="field"><label for="f">From</label><input id="f" type="date" [ngModel]="from()" (ngModelChange)="from.set($event); load()" /></div>
        <div class="field"><label for="t">To</label><input id="t" type="date" [ngModel]="to()" (ngModelChange)="to.set($event); load()" /></div>
        <div class="field" style="min-width:240px"><label for="q">Filter</label>
          <input id="q" [ngModel]="filter()" (ngModelChange)="filter.set($event)" placeholder="Name, interviewer or Interview ID" /></div>
      </div>

      <div class="card flush">
        <div class="table-wrap">
          <table>
            <thead><tr><th></th><th>Candidate</th><th>Interviewer</th><th>In</th><th>Out</th><th>Time spent</th><th></th></tr></thead>
            <tbody>
              @for (v of shown(); track v.id) {
                <tr>
                  <td><app-visit-photo [visitId]="v.id" [size]="40" /></td>
                  <td><strong>{{ v.candidateName }}</strong><div class="muted small mono">{{ v.interviewCode }} · {{ v.jobRoleTitle }}</div></td>
                  <td>{{ v.interviewerName }}</td>
                  <td class="nowrap">{{ v.checkInTime | dt }}<div class="muted small">{{ v.checkedInBy }}</div></td>
                  <td class="nowrap">
                    @if (v.checkOutTime) { {{ v.checkOutTime | dt }}<div class="muted small">{{ v.checkedOutBy }}</div> }
                    @else { <span class="badge" [class]="v.status">{{ v.status | statusLabel }}</span> }
                  </td>
                  <td class="nowrap">
                    @if (v.checkOutTime) {
                      {{ fmt(minutesSpent(v)) }}
                      <div class="small" [class.muted]="!v.exceededAllottedTime" [style.color]="v.exceededAllottedTime ? 'var(--red)' : ''">
                        of {{ fmt(v.allottedMinutes + v.extendedMinutes) }}{{ v.exceededAllottedTime ? ' · ran over' : '' }}
                      </div>
                    } @else { — }
                  </td>
                  <td><div class="actions">
                    <button class="btn secondary small" (click)="detail.set(v)">Details</button>
                    @if (auth.hasRole('RECEPTION')) { <button class="btn secondary small" (click)="editing.set(v)">Fix times</button> }
                  </div></td>
                </tr>
              } @empty {
                <tr><td colspan="7" class="empty">No visits in this period.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      @if (detail(); as v) {
        <app-modal [title]="v.candidateName" [wide]="true" (closed)="detail.set(null)">
          <div class="row" style="align-items:flex-start; gap:20px">
            <app-visit-photo [visitId]="v.id" [size]="180" />
            <dl class="details grow" style="flex:1">
              <dt>Interview</dt><dd class="mono">{{ v.interviewCode }} · {{ v.jobRoleTitle }}</dd>
              <dt>Contact</dt><dd>{{ v.candidateEmail }}@if (v.candidatePhone) { · {{ v.candidatePhone }} }</dd>
              <dt>Interviewer</dt><dd>{{ v.interviewerName }}</dd>
              <dt>Checked in</dt><dd>{{ v.checkInTime | dt }} by {{ v.checkedInBy }}</dd>
              <dt>Checked out</dt><dd>@if (v.checkOutTime) { {{ v.checkOutTime | dt }} by {{ v.checkedOutBy }} } @else { Still inside }</dd>
              <dt>Allotted</dt><dd>{{ fmt(v.allottedMinutes) }}@if (v.extendedMinutes) { + {{ v.extendedMinutes }}m extended }</dd>
              <dt>ID proof</dt><dd>{{ v.idProofType || 'Not collected' }}@if (v.idProofNumber) { · {{ v.idProofNumber }} }</dd>
              <dt>Photo consent</dt><dd>{{ v.photoConsent ? 'Given' : 'Not given' }}</dd>
              <dt>Overdue alerts</dt><dd>{{ v.reminderCount }}</dd>
              @if (v.remarks) { <dt>Remarks</dt><dd>{{ v.remarks }}</dd> }
            </dl>
          </div>
          <ng-container footer><button class="btn secondary" (click)="detail.set(null)">Close</button></ng-container>
        </app-modal>
      }

      @if (editing(); as v) {
        <app-visit-times-modal [visit]="v" (closed)="editing.set(null)" (saved)="editing.set(null); load()" />
      }
    </div>
  `,
})
export class VisitLog {
  private api = inject(ApiService);
  readonly auth = inject(AuthService);
  fmt = fmtMinutes;

  readonly from = signal(toDateInput());
  readonly to = signal(toDateInput());
  readonly filter = signal('');
  readonly visits = signal<Visit[]>([]);
  readonly detail = signal<Visit | null>(null);
  readonly editing = signal<Visit | null>(null);

  constructor() { this.load(); }

  shown() {
    const q = this.filter().trim().toLowerCase();
    if (!q) return this.visits();
    return this.visits().filter((v) =>
      [v.candidateName, v.interviewerName, v.interviewCode, v.candidateEmail].some((s) => s.toLowerCase().includes(q)));
  }

  minutesSpent(v: Visit) {
    return Math.max(0, Math.round((new Date(v.checkOutTime!).getTime() - new Date(v.checkInTime).getTime()) / 60000));
  }

  load() { this.api.visits(this.from(), this.to()).subscribe((v) => this.visits.set(v)); }
}
