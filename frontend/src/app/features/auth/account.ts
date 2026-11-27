import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { ROLE_LABEL } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-account',
  imports: [FormsModule],
  template: `
    <div class="page">
      <div class="page-head"><div><h1>My account</h1></div></div>
      <div class="grid cols-2" style="align-items:start">
        <div class="card">
          <h3 style="margin-bottom:14px">Profile</h3>
          <dl class="details">
            <dt>Name</dt><dd>{{ auth.user()?.fullName }}</dd>
            <dt>Email</dt><dd>{{ auth.user()?.email }}</dd>
            <dt>Department</dt><dd>{{ role }}</dd>
          </dl>
        </div>
        <form class="card stack" (ngSubmit)="save()">
          <h3>Change password</h3>
          <div class="field"><label for="cur">Current password</label>
            <input id="cur" name="cur" type="password" [(ngModel)]="current" autocomplete="current-password" required /></div>
          <div class="field"><label for="new">New password</label>
            <input id="new" name="new" type="password" [(ngModel)]="next" autocomplete="new-password" required minlength="8" />
            <span class="hint">8 to 72 characters.</span></div>
          <div class="field"><label for="conf">Confirm new password</label>
            <input id="conf" name="conf" type="password" [(ngModel)]="confirm" autocomplete="new-password" required /></div>
          @if (confirm && next !== confirm) { <span class="err">Passwords do not match.</span> }
          <div><button class="btn" type="submit" [disabled]="busy() || !current || next.length < 8 || next !== confirm">Update password</button></div>
        </form>
      </div>
    </div>
  `,
})
export class Account {
  private api = inject(ApiService);
  private toast = inject(ToastService);
  readonly auth = inject(AuthService);

  current = '';
  next = '';
  confirm = '';
  readonly busy = signal(false);
  get role() { return this.auth.role() ? ROLE_LABEL[this.auth.role()!] : ''; }

  save() {
    this.busy.set(true);
    this.api.changePassword(this.current, this.next).subscribe({
      next: () => {
        this.toast.success('Password updated');
        this.current = this.next = this.confirm = '';
        this.busy.set(false);
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }
}
