import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, CandidateBody } from '../../core/api.service';
import { PIPES } from '../../core/format';
import { Candidate, Interview } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-candidates',
  imports: [FormsModule, RouterLink, Modal, ...PIPES],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Candidates</h1>
          <div class="sub">People invited for interviews.</div>
        </div>
        <button class="btn" (click)="openNew()">+ New candidate</button>
      </div>

      <div class="toolbar">
        <div class="field" style="min-width:280px"><label for="q">Search</label>
          <input id="q" [ngModel]="q()" (ngModelChange)="onSearch($event)" placeholder="Name, email or phone" /></div>
      </div>

      <div class="card flush">
        <div class="table-wrap">
          <table>
            <thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Added</th><th></th></tr></thead>
            <tbody>
              @for (c of candidates(); track c.id) {
                <tr>
                  <td><strong>{{ c.fullName }}</strong>@if (c.resumeUrl) { <div class="small"><a [href]="c.resumeUrl" target="_blank" rel="noopener">Resume ↗</a></div> }</td>
                  <td>{{ c.email }}</td>
                  <td>{{ c.phone || '—' }}</td>
                  <td>{{ c.createdAt | dateOnly }}</td>
                  <td><div class="actions">
                    <button class="btn secondary small" (click)="openHistory(c)">Interviews</button>
                    <button class="btn secondary small" (click)="openEdit(c)">Edit</button>
                    <a class="btn small" routerLink="/interviews" [queryParams]="{ schedule: 1, candidateId: c.id }">Schedule</a>
                  </div></td>
                </tr>
              } @empty {
                <tr><td colspan="5" class="empty">No candidates found.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      @if (editing()) {
        <app-modal [title]="editingId() ? 'Edit candidate' : 'New candidate'" (closed)="editing.set(false)">
          <div class="form-grid">
            <div class="field"><label for="n">Full name</label><input id="n" [(ngModel)]="form.fullName" /></div>
            <div class="field"><label for="e">Email</label><input id="e" type="email" [(ngModel)]="form.email" /></div>
            <div class="field"><label for="p">Phone</label><input id="p" [(ngModel)]="form.phone" placeholder="+91 98765 43210" /></div>
            <div class="field"><label for="r">Resume link</label><input id="r" [(ngModel)]="form.resumeUrl" placeholder="https://…" /></div>
            <div class="field full"><label for="no">Notes</label><textarea id="no" [(ngModel)]="form.notes"></textarea></div>
          </div>
          <ng-container footer>
            <button class="btn secondary" (click)="editing.set(false)">Cancel</button>
            <button class="btn" (click)="save()" [disabled]="busy() || !form.fullName.trim() || !form.email.trim()">Save</button>
          </ng-container>
        </app-modal>
      }

      @if (history(); as h) {
        <app-modal [title]="'Interviews: ' + h.candidate.fullName" [wide]="true" (closed)="history.set(null)">
          <table>
            <thead><tr><th>ID</th><th>Role</th><th>When</th><th>Status</th></tr></thead>
            <tbody>
              @for (i of h.items; track i.id) {
                <tr>
                  <td class="mono">{{ i.code }}</td><td>{{ i.jobRole.title }}</td>
                  <td>{{ i.scheduledStart | dt }}</td>
                  <td><span class="badge" [class]="i.status">{{ i.status | statusLabel }}</span></td>
                </tr>
              } @empty { <tr><td colspan="4" class="empty">No interviews yet.</td></tr> }
            </tbody>
          </table>
          <ng-container footer><button class="btn secondary" (click)="history.set(null)">Close</button></ng-container>
        </app-modal>
      }
    </div>
  `,
})
export class Candidates {
  private api = inject(ApiService);
  private toast = inject(ToastService);

  readonly candidates = signal<Candidate[]>([]);
  readonly q = signal('');
  readonly editing = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly busy = signal(false);
  readonly history = signal<{ candidate: Candidate; items: Interview[] } | null>(null);
  form: CandidateBody = this.blank();
  private searchTimer: ReturnType<typeof setTimeout> | null = null;

  constructor() { this.load(); }

  onSearch(v: string) {
    this.q.set(v);
    if (this.searchTimer) clearTimeout(this.searchTimer);
    this.searchTimer = setTimeout(() => this.load(), 300);
  }

  openNew() {
    this.form = this.blank();
    this.editingId.set(null);
    this.editing.set(true);
  }

  openEdit(c: Candidate) {
    this.form = { fullName: c.fullName, email: c.email, phone: c.phone ?? '', resumeUrl: c.resumeUrl ?? '', notes: c.notes ?? '' };
    this.editingId.set(c.id);
    this.editing.set(true);
  }

  openHistory(c: Candidate) {
    this.api.candidateInterviews(c.id).subscribe((items) => this.history.set({ candidate: c, items }));
  }

  save() {
    this.busy.set(true);
    const id = this.editingId();
    const req = id ? this.api.updateCandidate(id, this.form) : this.api.createCandidate(this.form);
    req.subscribe({
      next: () => {
        this.toast.success('Candidate saved');
        this.editing.set(false);
        this.busy.set(false);
        this.load();
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }

  private load() { this.api.candidates(this.q().trim()).subscribe((c) => this.candidates.set(c)); }
  private blank(): CandidateBody { return { fullName: '', email: '', phone: '', resumeUrl: '', notes: '' }; }
}
