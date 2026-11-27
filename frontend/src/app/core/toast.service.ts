import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { Problem } from './models';

export interface Toast {
  id: number;
  kind: 'info' | 'success' | 'error';
  text: string;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toasts = signal<Toast[]>([]);
  private nextId = 1;

  info(text: string) { this.push('info', text); }
  success(text: string) { this.push('success', text); }
  error(text: string) { this.push('error', text); }

  /** Shows the backend's problem detail (or a generic message) for a failed request. */
  fail(err: unknown) { this.push('error', errorMessage(err)); }

  private push(kind: Toast['kind'], text: string) {
    const id = this.nextId++;
    this.toasts.update((t) => [...t, { id, kind, text }]);
    setTimeout(() => this.toasts.update((t) => t.filter((x) => x.id !== id)), kind === 'error' ? 6000 : 3500);
  }
}

export function problemOf(err: unknown): Problem | null {
  if (err instanceof HttpErrorResponse && err.error && typeof err.error === 'object') {
    return err.error as Problem;
  }
  return null;
}

export function errorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'Cannot reach the server. Check that the backend is running.';
    }
    const p = problemOf(err);
    if (p?.errors && Object.keys(p.errors).length) {
      return Object.values(p.errors).join(' · ');
    }
    if (p?.detail) {
      return p.detail;
    }
  }
  return 'Something went wrong. Please try again.';
}
