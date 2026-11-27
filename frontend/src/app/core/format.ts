import { Pipe, PipeTransform } from '@angular/core';
import { InterviewStatus, STATUS_LABEL } from './models';

const dateFmt = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
const timeFmt = new Intl.DateTimeFormat('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true });

@Pipe({ name: 'dt' })
export class DateTimePipe implements PipeTransform {
  transform(v: string | null | undefined): string {
    if (!v) return '—';
    const d = new Date(v);
    return `${dateFmt.format(d)}, ${timeFmt.format(d)}`;
  }
}

@Pipe({ name: 'dateOnly' })
export class DateOnlyPipe implements PipeTransform {
  transform(v: string | null | undefined): string {
    return v ? dateFmt.format(new Date(v)) : '—';
  }
}

@Pipe({ name: 'timeOnly' })
export class TimeOnlyPipe implements PipeTransform {
  transform(v: string | null | undefined): string {
    return v ? timeFmt.format(new Date(v)) : '—';
  }
}

@Pipe({ name: 'statusLabel' })
export class StatusLabelPipe implements PipeTransform {
  transform(s: InterviewStatus): string {
    return STATUS_LABEL[s] ?? s;
  }
}

/** "1h 05m" for a number of minutes. */
export function fmtMinutes(min: number): string {
  const h = Math.floor(min / 60);
  const m = Math.round(min % 60);
  return h ? `${h}h ${String(m).padStart(2, '0')}m` : `${m}m`;
}

/** Countdown text for a deadline: "12:30" remaining, or "+03:10" overdue. */
export function countdown(deadlineIso: string, nowMs: number): { text: string; state: 'good' | 'soon' | 'late' } {
  const diff = Math.round((new Date(deadlineIso).getTime() - nowMs) / 1000);
  const abs = Math.abs(diff);
  const h = Math.floor(abs / 3600);
  const m = Math.floor((abs % 3600) / 60);
  const s = abs % 60;
  const body = h ? `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}` : `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  if (diff < 0) return { text: `+${body}`, state: 'late' };
  return { text: body, state: diff <= 300 ? 'soon' : 'good' };
}

/** yyyy-MM-dd of a Date in local time (for date inputs and API date params). */
export function toDateInput(d: Date = new Date()): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

/** yyyy-MM-ddTHH:mm of an ISO instant in local time (for datetime-local inputs). */
export function toDateTimeInput(iso: string | Date): string {
  const d = typeof iso === 'string' ? new Date(iso) : iso;
  return `${toDateInput(d)}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}

/** Converts a datetime-local value to an ISO instant (empty -> undefined). */
export function fromDateTimeInput(v: string | null | undefined): string | undefined {
  return v ? new Date(v).toISOString() : undefined;
}

export const PIPES = [DateTimePipe, DateOnlyPipe, TimeOnlyPipe, StatusLabelPipe] as const;
