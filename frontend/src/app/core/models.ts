export type Role = 'TA' | 'RECEPTION' | 'INTERVIEWER';
export type InterviewStatus = 'SCHEDULED' | 'CHECKED_IN' | 'OVERDUE' | 'COMPLETED' | 'CANCELLED' | 'NO_SHOW';

export const STATUS_LABEL: Record<InterviewStatus, string> = {
  SCHEDULED: 'Scheduled',
  CHECKED_IN: 'Checked in',
  OVERDUE: 'Overdue',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
  NO_SHOW: 'No show',
};

export const ROLE_LABEL: Record<Role, string> = {
  TA: 'Talent Acquisition',
  RECEPTION: 'Reception',
  INTERVIEWER: 'Interviewer',
};

export interface User {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  phone: string | null;
  active: boolean;
  createdAt: string;
}

export interface UserSummary {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
}

export interface LoginResponse {
  token: string;
  expiresAt: string;
  user: User;
}

export interface JobRole {
  id: number;
  title: string;
  department: string | null;
  slotMinutes: number;
  description: string | null;
  active: boolean;
  updatedAt: string;
}

export interface Candidate {
  id: number;
  fullName: string;
  email: string;
  phone: string | null;
  resumeUrl: string | null;
  notes: string | null;
  createdAt: string;
}

export interface VisitInfo {
  id: number;
  checkInTime: string;
  allottedMinutes: number;
  extendedMinutes: number;
  expectedCheckOutTime: string;
  checkOutTime: string | null;
  overdueSince: string | null;
  exceededAllottedTime: boolean;
}

export interface Interview {
  id: number;
  code: string;
  status: InterviewStatus;
  scheduledStart: string;
  scheduledEnd: string;
  location: string | null;
  notes: string | null;
  cancelReason: string | null;
  candidate: { id: number; fullName: string; email: string; phone: string | null };
  jobRole: { id: number; title: string; department: string | null; slotMinutes: number };
  interviewer: UserSummary;
  visit: VisitInfo | null;
  createdAt: string;
}

export interface DaySummary {
  date: string;
  total: number;
  scheduled: number;
  inside: number;
  overdue: number;
  completed: number;
  completedLate: number;
  cancelled: number;
  noShow: number;
}

export interface Visit {
  id: number;
  interviewId: number;
  interviewCode: string;
  status: InterviewStatus;
  candidateName: string;
  candidateEmail: string;
  candidatePhone: string | null;
  jobRoleTitle: string;
  interviewerId: number;
  interviewerName: string;
  interviewerEmail: string;
  interviewerPhone: string | null;
  location: string | null;
  scheduledStart: string;
  checkInTime: string;
  allottedMinutes: number;
  extendedMinutes: number;
  expectedCheckOutTime: string;
  checkOutTime: string | null;
  overdueSince: string | null;
  reminderCount: number;
  interviewerAcknowledgedAt: string | null;
  exceededAllottedTime: boolean;
  photoConsent: boolean;
  idProofType: string | null;
  idProofNumber: string | null;
  remarks: string | null;
  checkedInBy: string | null;
  checkedOutBy: string | null;
}

export type NotificationType = 'OVERDUE' | 'REMINDER' | 'INFO';

export interface AppNotification {
  id: number;
  type: NotificationType;
  title: string;
  message: string;
  interviewId: number | null;
  visitId: number | null;
  read: boolean;
  createdAt: string;
}

export interface NotificationFeed {
  unreadCount: number;
  items: AppNotification[];
}

export interface CandidateView {
  accessToken: string;
  code: string;
  status: InterviewStatus;
  candidateName: string;
  jobRoleTitle: string;
  scheduledStart: string;
  scheduledEnd: string;
  location: string | null;
  interviewerName: string;
  checkInTime: string | null;
  expectedCheckOutTime: string | null;
  checkOutTime: string | null;
}

/** RFC 7807 problem response from the backend. */
export interface Problem {
  status: number;
  title?: string;
  detail?: string;
  errors?: Record<string, string>;
}
