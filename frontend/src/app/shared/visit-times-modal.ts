import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { fromDateTimeInput, toDateTimeInput } from '../core/format';
import { Visit } from '../core/models';
import { ToastService } from '../core/toast.service';
import { Modal } from './modal';

/** Reception's manual correction of check-in / check-out time and allotted minutes. */
@Component({
  selector: 'app-visit-times-modal',
  imports: [FormsModule, Modal],
  template: `
    <app-modal [title]="'Correct times: ' + visit().candidateName" (closed)="closed.emit()">
      <div class="form-grid">
        <div class="field"><label for="ci">Check-in time</label>
          <input id="ci" type="datetime-local" [(ngModel)]="checkIn" /></div>
        <div class="field"><label for="co">Check-out time</label>
          <input id="co" type="datetime-local" [(ngModel)]="checkOut" [disabled]="!visit().checkOutTime" />
          @if (!visit().checkOutTime) { <span class="hint">Not checked out yet.</span> }</div>
        <div class="field"><label for="al">Allotted minutes</label>
          <input id="al" type="number" min="5" max="480" step="5" [(ngModel)]="allotted" /></div>
        <div class="field full"><label for="rm">Remarks</label><textarea id="rm" [(ngModel)]="remarks"></textarea></div>
      </div>
      <p class="muted small">Corrections are recorded in the audit log.</p>
      <ng-container footer>
        <button class="btn secondary" (click)="closed.emit()">Cancel</button>
        <button class="btn" (click)="save()" [disabled]="busy()">Save changes</button>
      </ng-container>
    </app-modal>
  `,
})
export class VisitTimesModal {
  private api = inject(ApiService);
  private toast = inject(ToastService);

  visit = input.required<Visit>();
  closed = output<void>();
  saved = output<Visit>();

  readonly busy = signal(false);
  checkIn = '';
  checkOut = '';
  allotted = 0;
  remarks = '';

  ngOnInit() {
    const v = this.visit();
    this.checkIn = toDateTimeInput(v.checkInTime);
    this.checkOut = v.checkOutTime ? toDateTimeInput(v.checkOutTime) : '';
    this.allotted = v.allottedMinutes;
    this.remarks = v.remarks ?? '';
  }

  save() {
    const v = this.visit();
    const body: { checkInTime?: string; checkOutTime?: string; allottedMinutes?: number; remarks?: string } = {};
    const ci = fromDateTimeInput(this.checkIn);
    if (ci && toDateTimeInput(v.checkInTime) !== this.checkIn) body.checkInTime = ci;
    const co = fromDateTimeInput(this.checkOut);
    if (co && v.checkOutTime && toDateTimeInput(v.checkOutTime) !== this.checkOut) body.checkOutTime = co;
    if (this.allotted && this.allotted !== v.allottedMinutes) body.allottedMinutes = this.allotted;
    if ((v.remarks ?? '') !== this.remarks.trim()) body.remarks = this.remarks.trim();
    if (!Object.keys(body).length) {
      this.closed.emit();
      return;
    }
    this.busy.set(true);
    this.api.updateTimes(v.id, body).subscribe({
      next: (updated) => {
        this.toast.success('Times updated');
        this.saved.emit(updated);
        this.busy.set(false);
      },
      error: (e) => { this.toast.fail(e); this.busy.set(false); },
    });
  }
}
