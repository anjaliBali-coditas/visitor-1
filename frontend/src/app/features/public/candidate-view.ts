import { LowerCasePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { PIPES } from '../../core/format';
import { CandidateView } from '../../core/models';
import { errorMessage } from '../../core/toast.service';

/** Candidate page opened from the invite email (/candidate/:token). No login. */
@Component({
  selector: 'app-candidate-view',
  imports: [RouterLink, LowerCasePipe, ...PIPES],
  styles: [`
    :host { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 20px; background: var(--gradient); }
    .panel { width: 100%; max-width: 460px; background: #fff; border-radius: 16px; padding: 28px; box-shadow: 0 20px 60px rgba(0,0,0,.25); }
    img.logo { height: 28px; margin-bottom: 16px; }
    .qr { display: block; margin: 18px auto 6px; width: 220px; height: 220px; border: 1px solid var(--grey-2); border-radius: 10px; padding: 8px; }
    .code { text-align: center; font-family: var(--font-heading); font-size: 22px; font-weight: 800; letter-spacing: .04em; color: var(--violet); }
  `],
  template: `
    <div class="panel">
      <img class="logo" src="https://coditas-brand-assets.web.app/logos/gradient.png" alt="Coditas" />
      @if (view(); as v) {
        <h1 style="font-size:24px">Hi {{ v.candidateName }},</h1>
        <p class="muted" style="margin:6px 0 16px">Here are your interview details. Show the QR code or your Interview ID at the reception desk.</p>

        <div class="row" style="margin-bottom:10px"><span class="badge" [class]="v.status">{{ v.status | statusLabel }}</span></div>
        <dl class="details" style="grid-template-columns: 110px 1fr">
          <dt>Position</dt><dd>{{ v.jobRoleTitle }}</dd>
          <dt>When</dt><dd>{{ v.scheduledStart | dt }}</dd>
          <dt>Ends about</dt><dd>{{ v.scheduledEnd | timeOnly }}</dd>
          @if (v.location) { <dt>Where</dt><dd>{{ v.location }}</dd> }
          <dt>Interviewer</dt><dd>{{ v.interviewerName }}</dd>
          @if (v.checkInTime) { <dt>Checked in</dt><dd>{{ v.checkInTime | timeOnly }}</dd> }
        </dl>

        @if (v.status === 'SCHEDULED' || v.status === 'CHECKED_IN' || v.status === 'OVERDUE') {
          <img class="qr" [src]="'/api/public/interviews/' + v.accessToken + '/qr'" alt="QR code of your Interview ID" />
          <div class="code">{{ v.code }}</div>
          <div class="muted small" style="text-align:center">Your Interview ID</div>
        } @else {
          <div class="alert" style="margin-top:16px">This interview is {{ v.status | statusLabel | lowercase }}.</div>
        }
        <p class="muted small" style="margin-top:18px">Please carry a photo ID and arrive 10 minutes early.</p>
      } @else if (error()) {
        <h1 style="font-size:22px">We couldn't find that interview</h1>
        <div class="alert error" style="margin:14px 0">{{ error() }}</div>
        <a routerLink="/candidate">Look it up with your Interview ID instead</a>
      } @else {
        <div class="spinner"></div>
      }
    </div>
  `,
})
export class CandidateViewPage {
  private api = inject(ApiService);
  token = input.required<string>();
  readonly view = signal<CandidateView | null>(null);
  readonly error = signal('');

  constructor() {
    effect(() => {
      this.api.publicInterview(this.token()).subscribe({
        next: (v) => this.view.set(v),
        error: (e) => this.error.set(errorMessage(e)),
      });
    });
  }
}
