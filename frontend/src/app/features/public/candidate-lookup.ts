import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { errorMessage } from '../../core/toast.service';

/** Candidates without their email link find the interview with Interview ID + email. */
@Component({
  selector: 'app-candidate-lookup',
  imports: [FormsModule, RouterLink],
  styles: [`
    :host { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 20px; background: var(--gradient); }
    .panel { width: 100%; max-width: 420px; background: #fff; border-radius: 16px; padding: 28px; box-shadow: 0 20px 60px rgba(0,0,0,.25); }
    img { height: 28px; margin-bottom: 16px; }
  `],
  template: `
    <div class="panel">
      <img src="https://coditas-brand-assets.web.app/logos/gradient.png" alt="Coditas" />
      <h1 style="font-size:24px">Find your interview</h1>
      <p class="muted" style="margin:6px 0 18px">Enter the Interview ID from your invite and the email address we sent it to.</p>
      <form class="stack" (ngSubmit)="find()">
        @if (error()) { <div class="alert error">{{ error() }}</div> }
        <div class="field"><label for="code">Interview ID</label>
          <input id="code" name="code" [(ngModel)]="code" placeholder="INT-2026-00042" autocomplete="off" required /></div>
        <div class="field"><label for="email">Email</label>
          <input id="email" name="email" type="email" [(ngModel)]="email" required /></div>
        <button class="btn block" type="submit" [disabled]="busy() || !code.trim() || !email.trim()">{{ busy() ? 'Searching…' : 'Find my interview' }}</button>
      </form>
      <p class="small" style="margin-top:16px; text-align:center"><a routerLink="/login">Staff sign in</a></p>
    </div>
  `,
})
export class CandidateLookup {
  private api = inject(ApiService);
  private router = inject(Router);

  code = '';
  email = '';
  readonly busy = signal(false);
  readonly error = signal('');

  find() {
    this.busy.set(true);
    this.error.set('');
    this.api.publicLookup(this.code.trim(), this.email.trim()).subscribe({
      next: (v) => this.router.navigate(['/candidate', v.accessToken]),
      error: (e) => { this.error.set(errorMessage(e)); this.busy.set(false); },
    });
  }
}
