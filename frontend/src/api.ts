import type {
  Adjuster, CaseloadSummary, ClaimDetail, ClaimFilters, ClaimStatus, ClaimSummary, DocumentView,
  EventView, ExposureLine, MessageView, PageResponse, Repairer,
} from './types';

/** Normalised error. `code` comes from the backend's problem+json; status 0 means the network failed. */
export class ApiError extends Error {
  constructor(
    message: string,
    public status: number,
    public code: string,
    public fields?: Record<string, string>,
  ) {
    super(message);
  }
  get isStale() { return this.code === 'STALE_VERSION'; }
}

// Set by the app when the selected adjuster changes; sent as the audit actor.
let actor = 'unknown';
export const setActor = (name: string) => { actor = name; };

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('X-Actor', actor);
  if (init.body && !(init.body instanceof FormData)) headers.set('Content-Type', 'application/json');

  let res: Response;
  try {
    res = await fetch(`/api${path}`, { ...init, headers });
  } catch {
    throw new ApiError('Cannot reach the server. Check your connection and try again.', 0, 'NETWORK');
  }

  if (!res.ok) {
    let problem: { detail?: string; code?: string; fields?: Record<string, string> } = {};
    try { problem = await res.json(); } catch { /* non-JSON error body */ }
    throw new ApiError(
      problem.detail ?? `Request failed (${res.status})`,
      res.status,
      problem.code ?? `HTTP_${res.status}`,
      problem.fields,
    );
  }
  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

const json = (body: unknown): RequestInit => ({ method: 'POST', body: JSON.stringify(body) });

export function buildClaimsQuery(adjusterId: number | undefined, f: ClaimFilters, size = 15): string {
  const p = new URLSearchParams();
  if (adjusterId !== undefined) p.set('adjusterId', String(adjusterId));
  f.status.forEach((s) => p.append('status', s));
  if (f.type) p.set('type', f.type);
  if (f.q.trim()) p.set('q', f.q.trim());
  if (f.overdue) p.set('overdue', 'true');
  p.set('sortBy', f.sortBy);
  p.set('dir', f.dir);
  p.set('page', String(f.page));
  p.set('size', String(size));
  return p.toString();
}

export const api = {
  adjusters: () => request<Adjuster[]>('/adjusters'),
  repairers: (market: string) => request<Repairer[]>(`/repairers?market=${encodeURIComponent(market)}`),
  claims: (adjusterId: number | undefined, f: ClaimFilters) =>
    request<PageResponse<ClaimSummary>>(`/claims?${buildClaimsQuery(adjusterId, f)}`),
  caseload: (adjusterId?: number) =>
    request<CaseloadSummary>(`/caseload/summary${adjusterId ? `?adjusterId=${adjusterId}` : ''}`),
  exposure: (adjusterId?: number) =>
    request<ExposureLine[]>(`/exposure${adjusterId ? `?adjusterId=${adjusterId}` : ''}`),

  claim: (id: number) => request<ClaimDetail>(`/claims/${id}`),
  events: (id: number) => request<EventView[]>(`/claims/${id}/events`),
  transition: (id: number, target: ClaimStatus, note: string, expectedVersion: number) =>
    request<ClaimDetail>(`/claims/${id}/transitions`, json({ target, note: note || null, expectedVersion })),
  setReserve: (id: number, amount: number, reason: string, expectedVersion: number) =>
    request<ClaimDetail>(`/claims/${id}/reserve`, { method: 'PUT', body: JSON.stringify({ amount, reason, expectedVersion }) }),
  pay: (id: number, amount: number, note: string, expectedVersion: number) =>
    request<ClaimDetail>(`/claims/${id}/payments`, json({ amount, note: note || null, expectedVersion })),
  addNote: (id: number, text: string) => request<EventView>(`/claims/${id}/notes`, json({ text })),

  documents: (id: number) => request<DocumentView[]>(`/claims/${id}/documents`),
  upload: (id: number, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return request<DocumentView>(`/claims/${id}/documents`, { method: 'POST', body: form });
  },
  documentUrl: (docId: number) => `/api/documents/${docId}/content`,

  messages: (id: number) => request<MessageView[]>(`/claims/${id}/messages`),
  sendMessage: (id: number, repairerId: number, body: string) =>
    request<MessageView>(`/claims/${id}/messages`, json({ repairerId, body })),
  retryMessage: (messageId: number) => request<MessageView>(`/messages/${messageId}/retry`, { method: 'POST' }),
};
