import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/toast.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule, RouterLink],
  styles: [`
    :host { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 20px; background: var(--gradient); }
    .panel { width: 100%; max-width: 400px; background: #fff; border-radius: 16px; padding: 32px; box-shadow: 0 20px 60px rgba(0,0,0,.25); }
    img { height: 30px; margin-bottom: 18px; }
    h1 { font-size: 26px; margin-bottom: 4px; }
    .links { margin-top: 18px; text-align: center; }
  `],
  template: `
    <div class="panel">
      <img src="https://coditas-brand-assets.web.app/logos/gradient.png" alt="Coditas" />
      <h1>Interview visitor desk</h1>
      <p class="muted" style="margin:4px 0 20px">Sign in with your staff account.</p>
      <form class="stack" (ngSubmit)="submit()">
        @if (error()) { <div class="alert error">{{ error() }}</div> }
        <div class="field">
          <label for="email">Email</label>
          <input id="email" name="email" type="email" [(ngModel)]="email" autocomplete="username" required autofocus />
        </div>
        <div class="field">
          <label for="password">Password</label>
          <input id="password" name="password" type="password" [(ngModel)]="password" autocomplete="current-password" required />
        </div>
        <button class="btn block" type="submit" [disabled]="busy() || !email || !password">
          {{ busy() ? 'Signing in…' : 'Sign in' }}
        </button>
      </form>
      <div class="links small">
        Are you a candidate? <a routerLink="/candidate">Find your interview</a>
      </div>
    </div>
  `,
})
export class Login {
  private auth = inject(AuthService);
  private router = inject(Router);

  email = '';
  password = '';
  readonly busy = signal(false);
  readonly error = signal('');

  submit() {
    this.busy.set(true);
    this.error.set('');
    this.auth.login(this.email.trim(), this.password).subscribe({
      next: (res) => this.router.navigateByUrl(this.auth.homeRoute(res.user.role)),
      error: (err) => {
        this.error.set(errorMessage(err));
        this.busy.set(false);
      },
    });
  }
}
