import { Component, input, output } from '@angular/core';

/** Simple modal dialog. Content goes in the default slot, buttons in [footer]. */
@Component({
  selector: 'app-modal',
  template: `
    <div class="backdrop" (mousedown)="onBackdrop($event)">
      <div class="modal" [class.wide]="wide()" role="dialog" aria-modal="true">
        <div class="modal-head">
          <h3>{{ title() }}</h3>
          <button class="btn ghost small" type="button" (click)="closed.emit()" aria-label="Close">✕</button>
        </div>
        <div class="modal-body"><ng-content /></div>
        <div class="modal-foot"><ng-content select="[footer]" /></div>
      </div>
    </div>
  `,
})
export class Modal {
  title = input.required<string>();
  wide = input(false);
  closed = output<void>();

  onBackdrop(e: MouseEvent) {
    if ((e.target as HTMLElement).classList.contains('backdrop')) this.closed.emit();
  }
}
