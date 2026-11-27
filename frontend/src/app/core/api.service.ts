import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  Candidate, CandidateView, DaySummary, Interview, InterviewStatus, JobRole, NotificationFeed, Role, User, Visit,
} from './models';

function params(obj: Record<string, string | number | boolean | null | undefined>): HttpParams {
  let p = new HttpParams();
  for (const [k, v] of Object.entries(obj)) {
    if (v !== null && v !== undefined && v !== '') p = p.set(k, String(v));
  }
  return p;
}

export interface ScheduleBody {
  candidateId: number;
  jobRoleId: number;
  interviewerId: number;
  scheduledStart: string;
  location?: string;
  notes?: string;
  sendInvite: boolean;
}

export interface RescheduleBody {
  scheduledStart: string;
  interviewerId?: number;
  location?: string;
  notes?: string;
}

export interface JobRoleBody { title: string; department?: string; slotMinutes: number; description?: string; active: boolean }
export interface CandidateBody { fullName: string; email: string; phone?: string; resumeUrl?: string; notes?: string }
export interface UserBody { fullName: string; email: string; role: Role; phone?: string }

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);

  // ---- auth
  me() { return this.http.get<User>('/api/auth/me'); }
  changePassword(currentPassword: string, newPassword: string) {
    return this.http.post<void>('/api/auth/change-password', { currentPassword, newPassword });
  }

  // ---- staff
  users(role?: Role) { return this.http.get<User[]>('/api/users', { params: params({ role }) }); }
  createUser(b: UserBody & { password: string }) { return this.http.post<User>('/api/users', b); }
  updateUser(id: number, b: UserBody & { active: boolean }) { return this.http.put<User>(`/api/users/${id}`, b); }
  resetPassword(id: number, newPassword: string) { return this.http.put<void>(`/api/users/${id}/password`, { newPassword }); }

  // ---- job roles
  jobRoles(activeOnly = false) { return this.http.get<JobRole[]>('/api/job-roles', { params: params({ activeOnly }) }); }
  createJobRole(b: JobRoleBody) { return this.http.post<JobRole>('/api/job-roles', b); }
  updateJobRole(id: number, b: JobRoleBody) { return this.http.put<JobRole>(`/api/job-roles/${id}`, b); }

  // ---- candidates
  candidates(q?: string) { return this.http.get<Candidate[]>('/api/candidates', { params: params({ q, limit: 200 }) }); }
  createCandidate(b: CandidateBody) { return this.http.post<Candidate>('/api/candidates', b); }
  updateCandidate(id: number, b: CandidateBody) { return this.http.put<Candidate>(`/api/candidates/${id}`, b); }
  candidateInterviews(id: number) { return this.http.get<Interview[]>(`/api/candidates/${id}/interviews`); }

  // ---- interviews
  interviews(f: { from?: string; to?: string; status?: InterviewStatus | ''; interviewerId?: number | null; q?: string }) {
    return this.http.get<Interview[]>('/api/interviews', { params: params(f) });
  }
  summary(date?: string) { return this.http.get<DaySummary>('/api/interviews/summary', { params: params({ date }) }); }
  interviewByCode(code: string) { return this.http.get<Interview>(`/api/interviews/code/${encodeURIComponent(code.trim())}`); }
  schedule(b: ScheduleBody) { return this.http.post<Interview>('/api/interviews', b); }
  reschedule(id: number, b: RescheduleBody) { return this.http.put<Interview>(`/api/interviews/${id}/reschedule`, b); }
  cancel(id: number, reason: string) { return this.http.post<Interview>(`/api/interviews/${id}/cancel`, { reason }); }
  noShow(id: number) { return this.http.post<Interview>(`/api/interviews/${id}/no-show`, {}); }
  resendInvite(id: number) { return this.http.post<void>(`/api/interviews/${id}/resend-invite`, {}); }

  // ---- visits
  checkIn(form: FormData) { return this.http.post<Visit>('/api/visits/check-in', form); }
  checkOut(id: number, body: { checkOutTime?: string; remarks?: string } = {}) {
    return this.http.post<Visit>(`/api/visits/${id}/check-out`, body);
  }
  updateTimes(id: number, body: { checkInTime?: string; checkOutTime?: string; allottedMinutes?: number; remarks?: string }) {
    return this.http.put<Visit>(`/api/visits/${id}/times`, body);
  }
  extend(id: number, minutes: number) { return this.http.post<Visit>(`/api/visits/${id}/extend`, { minutes }); }
  acknowledge(id: number) { return this.http.post<Visit>(`/api/visits/${id}/acknowledge`, {}); }
  activeVisits() { return this.http.get<Visit[]>('/api/visits/active'); }
  visits(from?: string, to?: string) { return this.http.get<Visit[]>('/api/visits', { params: params({ from, to }) }); }
  visit(id: number) { return this.http.get<Visit>(`/api/visits/${id}`); }
  visitPhoto(id: number) { return this.http.get(`/api/visits/${id}/photo`, { responseType: 'blob' }); }

  // ---- notifications
  notifications(unreadOnly = false, limit = 50) {
    return this.http.get<NotificationFeed>('/api/notifications', { params: params({ unreadOnly, limit }) });
  }
  markRead(id: number) { return this.http.post<void>(`/api/notifications/${id}/read`, {}); }
  markAllRead() { return this.http.post<void>('/api/notifications/read-all', {}); }

  // ---- public (candidate)
  publicInterview(token: string) { return this.http.get<CandidateView>(`/api/public/interviews/${token}`); }
  publicLookup(code: string, email: string) {
    return this.http.post<CandidateView>('/api/public/interviews/lookup', { code, email });
  }
}
