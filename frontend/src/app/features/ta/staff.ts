import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, UserBody } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { ROLE_LABEL, Role, User } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-staff',
  imports: [FormsModule, Modal],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Staff accounts</h1>
          <div class="sub">Talent Acquisition, Reception and Interviewer logins.</div>
        </div>
        <button class="btn" (click)="openNew()">+ New account</button>
      </div>

      <div class="toolbar">
        <div class="field"><label for="r">Department</label>
          <select id="r" [ngModel]="filter()" (ngModelChange)="filter.set($event); load()">
            <option value="">All</option>
            @for (r of roles; track r) { <option [value]="r">{{ label[r] }}</option> }
          </select></div>
      </div>

      <div class="card flush">
        <div class="table-wrap">
          <table>
            <thead><tr><th>Name</th><th>Email</th><th>Department</th><th>Phone</th><th>Status</th><th></th></tr></thead>
            <tbody>
              @for (u of users(); track u.id) {
                <tr>
                  <td><strong>{{ u.fullName }}</strong></td>
                  <td>{{ u.email }}</td>
                  <td>{{ label[u.role] }}</td>
                  <td>{{ u.phone || '—' }}</td>
                  <td><span class="badge" [class]="u.active ? 'ok' : 'off'">{{ u.active ? 'Active' : 'Deactivated' }}</span></td>
                  <td><div class="actions">
                    <button class="btn secondary small" (click)="openEdit(u)">Edit</button>
                    <button class="btn secondary small" (click)="openReset(u)">Reset password</button>
                  </div></td>
                </tr>
              } @empty {
                <tr><td colspan="6" class="empty">No accounts.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      @if (editing()) {
        <app-modal [title]="editingId() ? 'Edit account' : 'New account'" (closed)="editing.set(false)">
          <div class="form-grid">
            <div class="field"><label for="n">Full name</label><input id="n" [(ngModel)]="form.fullName" /></div>
            <div class="field"><label for="e">Email</label><input id="e" type="email" [(ngModel)]="form.email" /></div>
            <div class="field"><label for="ro">Department</label>
              <select id="ro" [(ngModel)]="form.role">
                @for (r of roles; track r) { <option [value]="r">{{ label[r] }}</option> }
              </select></div>
            <div class="field"><label for="p">Phone</label><input id="p" [(ngModel)]="form.phone" placeholder="+91 98765 43210" /></div>
            @if (!editingId()) {
              <div class="field full"><label for="pw">Initial password</label>
                <input id="pw" type="password" [(ngModel)]="password" autocomplete="new-password" />
                <span class="hint">8 to 72 characters. Ask the user to change it after signing in.</span></div>
            } @else {
              <label class="check full"><input type="checkbox" [(ngModel)]="active" [disabled]="editingId() === auth.user()?.id" />
                Account active (deactivated users cannot sign in)</label>
            }
          </div>
          <ng-container footer>
            <button class="btn secondary" (click)="editing.set(false)">Cancel</button>
            <button class="btn" (click)="save()" [disabled]="busy() || !form.fullName.trim() || !form.email.trim() || (!editingId() && password.length < 8)">Save</button>
          </ng-container>
        </app-modal>
      }

      @if (resetUser(); as u) {
        <app-modal [title]="'Reset password: ' + u.fullName" (closed)="resetUser.set(null)">
          <div class="field"><label for="np">New password</label>
            <input id="np" type="password" [(ngModel)]="password" autocomplete="new-password" />
            <span class="hint">8 to 72 characters.</span></div>
          <ng-container footer>
            <button class="btn secondary" (click)="resetUser.set(null)">Cancel</button>
            <button class="btn" (click)="reset(u)" [disabled]="busy() || password.length < 8">Reset password</button>
          </ng-container>
        </app-modal>
      }
    </div>
  `,
})
export class Staff {
  private api = inject(ApiService);
  private toast = inject(ToastService);
  readonly auth = inject(AuthService);

  readonly roles: Role[] = ['TA', 'RECEPTION', 'INTERVIEWER'];
  readonly label = ROLE_LABEL;
  readonly users = signal<User[]>([]);
  readonly filter = signal<Role | ''>('');
  readonly editing = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly resetUser = signal<User | null>(null);
  readonly busy = signal(false);
  form: UserBody = this.blank();
  password = '';
  active = true;

  constructor() { this.load(); }

  load() { this.api.users(this.filter() || undefined).subscribe((u) => this.users.set(u)); }

  openNew() {
    this.form = this.blank();
    this.password = '';
    this.editingId.set(null);
    this.editing.set(true);
  }

  openEdit(u: User) {
    this.form = { fullName: u.fullName, email: u.email, role: u.role, phone: u.phone ?? '' };
    this.active = u.active;
    this.editingId.set(u.id);
    this.editing.set(true);
  }

  openReset(u: User) {
    this.password = '';
    this.resetUser.set(u);
  }

  save() {
    this.busy.set(true);
    const body = { ...this.form, fullName: this.form.fullName.trim(), email: this.form.email.trim(), phone: this.form.phone?.trim() ?? '' };
    const id = this.editingId();
    const req = id ? this.api.updateUser(id, { ...body, active: this.active }) : this.api.createUser({ ...body, password: this.password });
    req.subscribe({
      next: () => {
        this.toast.success('Account saved');
        this.editing.set(false);
        this.busy.set(false);
        this.load();
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }

  reset(u: User) {
    this.busy.set(true);
    this.api.resetPassword(u.id, this.password).subscribe({
      next: () => {
        this.toast.success('Password reset');
        this.resetUser.set(null);
        this.busy.set(false);
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }

  private blank(): UserBody { return { fullName: '', email: '', role: 'INTERVIEWER', phone: '' }; }
}
