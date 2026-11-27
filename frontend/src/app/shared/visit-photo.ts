import { Component, DestroyRef, effect, inject, input, signal } from '@angular/core';
import { ApiService } from '../core/api.service';

/** Loads a visit's photo through the authenticated API and shows it. */
@Component({
  selector: 'app-visit-photo',
  styles: [`
    :host { display: inline-block; }
    .ph { background: var(--grey-2); color: var(--grey-1); display: flex; align-items: center; justify-content: center; font-size: 11px; border-radius: 8px; overflow: hidden; }
    img { width: 100%; height: 100%; object-fit: cover; display: block; }
  `],
  template: `
    <div class="ph" [style.width.px]="size()" [style.height.px]="size()">
      @if (url(); as u) { <img [src]="u" alt="Visitor photo" /> } @else { {{ failed() ? 'No photo' : '…' }} }
    </div>
  `,
})
export class VisitPhoto {
  private api = inject(ApiService);
  visitId = input.required<number>();
  size = input(56);

  readonly url = signal<string | null>(null);
  readonly failed = signal(false);

  constructor() {
    let current: string | null = null;
    effect(() => {
      const id = this.visitId();
      this.failed.set(false);
      this.api.visitPhoto(id).subscribe({
        next: (blob) => {
          if (current) URL.revokeObjectURL(current);
          current = URL.createObjectURL(blob);
          this.url.set(current);
        },
        error: () => this.failed.set(true),
      });
    });
    inject(DestroyRef).onDestroy(() => current && URL.revokeObjectURL(current));
  }
}
