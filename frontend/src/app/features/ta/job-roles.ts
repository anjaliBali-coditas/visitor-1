import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, JobRoleBody } from '../../core/api.service';
import { fmtMinutes } from '../../core/format';
import { JobRole } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-job-roles',
  imports: [FormsModule, Modal],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Job roles</h1>
          <div class="sub">Each role has an allotted interview time. Reception's check-out timer starts from it.</div>
        </div>
        <button class="btn" (click)="openNew()">+ New job role</button>
      </div>

      <div class="card flush">
        <div class="table-wrap">
          <table>
            <thead><tr><th>Title</th><th>Department</th><th>Allotted time</th><th>Status</th><th></th></tr></thead>
            <tbody>
              @for (r of roles(); track r.id) {
                <tr>
                  <td><strong>{{ r.title }}</strong>@if (r.description) { <div class="muted small">{{ r.description }}</div> }</td>
                  <td>{{ r.department || '—' }}</td>
                  <td>{{ fmt(r.slotMinutes) }}</td>
                  <td><span class="badge" [class]="r.active ? 'ok' : 'off'">{{ r.active ? 'Active' : 'Inactive' }}</span></td>
                  <td><div class="actions"><button class="btn secondary small" (click)="openEdit(r)">Edit</button></div></td>
                </tr>
              } @empty {
                <tr><td colspan="5" class="empty">No job roles yet.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      @if (editing()) {
        <app-modal [title]="editingId() ? 'Edit job role' : 'New job role'" (closed)="editing.set(false)">
          <div class="form-grid">
            <div class="field full"><label for="t">Title</label><input id="t" [(ngModel)]="form.title" required /></div>
            <div class="field"><label for="dep">Department</label><input id="dep" [(ngModel)]="form.department" /></div>
            <div class="field"><label for="slot">Allotted time (minutes)</label>
              <input id="slot" type="number" min="5" max="480" step="5" [(ngModel)]="form.slotMinutes" />
              <span class="hint">Between 5 and 480.</span></div>
            <div class="field full"><label for="desc">Description</label><textarea id="desc" [(ngModel)]="form.description"></textarea></div>
            <label class="check full"><input type="checkbox" [(ngModel)]="form.active" /> Active (can be selected when scheduling)</label>
          </div>
          <ng-container footer>
            <button class="btn secondary" (click)="editing.set(false)">Cancel</button>
            <button class="btn" (click)="save()" [disabled]="busy() || !form.title.trim() || !form.slotMinutes">Save</button>
          </ng-container>
        </app-modal>
      }
    </div>
  `,
})
export class JobRoles {
  private api = inject(ApiService);
  private toast = inject(ToastService);

  readonly roles = signal<JobRole[]>([]);
  readonly editing = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly busy = signal(false);
  form: JobRoleBody = this.blank();
  fmt = fmtMinutes;

  constructor() { this.load(); }

  openNew() {
    this.form = this.blank();
    this.editingId.set(null);
    this.editing.set(true);
  }

  openEdit(r: JobRole) {
    this.form = { title: r.title, department: r.department ?? '', slotMinutes: r.slotMinutes, description: r.description ?? '', active: r.active };
    this.editingId.set(r.id);
    this.editing.set(true);
  }

  save() {
    this.busy.set(true);
    const body: JobRoleBody = { ...this.form, title: this.form.title.trim() };
    const id = this.editingId();
    (id ? this.api.updateJobRole(id, body) : this.api.createJobRole(body)).subscribe({
      next: () => {
        this.toast.success('Job role saved');
        this.editing.set(false);
        this.busy.set(false);
        this.load();
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }

  private load() { this.api.jobRoles().subscribe((r) => this.roles.set(r)); }
  private blank(): JobRoleBody { return { title: '', department: '', slotMinutes: 30, description: '', active: true }; }
}
