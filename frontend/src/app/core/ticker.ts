import { DestroyRef, inject, signal } from '@angular/core';

/** A signal with the current time in ms, refreshed every second. Cleans up with the component. */
export function injectNow(intervalMs = 1000) {
  const now = signal(Date.now());
  const id = setInterval(() => now.set(Date.now()), intervalMs);
  inject(DestroyRef).onDestroy(() => clearInterval(id));
  return now;
}

/** Runs `fn` now and then every `ms`; stops when the component is destroyed. */
export function injectPoll(fn: () => void, ms: number) {
  fn();
  const id = setInterval(fn, ms);
  inject(DestroyRef).onDestroy(() => clearInterval(id));
}
