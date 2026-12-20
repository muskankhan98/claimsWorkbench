// Mirrors the backend contract (backend/src/main/java/.../web/Dtos.java).

export type ClaimStatus =
  | 'NEW' | 'UNDER_REVIEW' | 'INFO_REQUESTED' | 'APPROVED' | 'SETTLED' | 'DENIED' | 'CLOSED';
export type ClaimType = 'MOTOR' | 'PROPERTY';
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type EventType =
  | 'CREATED' | 'STATUS_CHANGE' | 'NOTE' | 'RESERVE_CHANGE' | 'PAYMENT' | 'DOCUMENT_ADDED' | 'MESSAGE_QUEUED';
export type MessageStatus = 'PENDING' | 'SENT' | 'FAILED';

export interface ClaimSummary {
  id: number;
  claimNumber: string;
  type: ClaimType;
  status: ClaimStatus;
  priority: Priority;
  market: string;
  claimantName: string;
  adjusterName: string;
  currency: string;
  reserve: number;
  paid: number;
  outstanding: number;
  ageDays: number;
  slaBreached: boolean;
  reportedAt: string;
  updatedAt: string;
  version: number;
}

export interface ClaimDetail {
  id: number;
  claimNumber: string;
  type: ClaimType;
  status: ClaimStatus;
  priority: Priority;
  market: string;
  currency: string;
  description: string;
  lossDate: string;
  reportedAt: string;
  updatedAt: string;
  claimant: { id: number; fullName: string; email: string | null; phone: string | null };
  policy: {
    policyNumber: string;
    productType: string;
    coverageLimit: number;
    deductible: number;
    startDate: string;
    endDate: string;
  };
  adjusterId: number;
  adjusterName: string;
  reserve: number;
  paid: number;
  outstanding: number;
  ageDays: number;
  slaBreached: boolean;
  allowedTransitions: ClaimStatus[];
  version: number;
}

export interface EventView {
  id: number;
  type: EventType;
  fromStatus: ClaimStatus | null;
  toStatus: ClaimStatus | null;
  note: string | null;
  actor: string;
  createdAt: string;
}

export interface DocumentView {
  id: number;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedBy: string;
  uploadedAt: string;
}

export interface MessageView {
  id: number;
  repairerId: number;
  repairerName: string;
  body: string;
  status: MessageStatus;
  attempts: number;
  lastError: string | null;
  sentBy: string;
  createdAt: string;
  sentAt: string | null;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface ExposureLine {
  market: string;
  currency: string;
  openClaims: number;
  reserve: number;
  paid: number;
  outstanding: number;
}

export interface CaseloadSummary {
  byStatus: Record<ClaimStatus, number>;
  openClaims: number;
  overdueClaims: number;
  slaDays: number;
}

export interface Adjuster { id: number; name: string; email: string }
export interface Repairer { id: number; name: string; market: string }

export interface ClaimFilters {
  status: ClaimStatus[];
  type?: ClaimType;
  q: string;
  overdue: boolean;
  sortBy: 'reportedAt' | 'updatedAt' | 'claimNumber' | 'reserve';
  dir: 'asc' | 'desc';
  page: number;
}
