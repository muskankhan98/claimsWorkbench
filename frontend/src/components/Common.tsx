import type { ReactNode } from 'react';
import { ApiError } from '../api';
import { statusLabel } from '../format';
import type { ClaimStatus, Priority } from '../types';

export function StatusBadge({ status }: { status: ClaimStatus }) {
  return <span className={`badge status-${status}`}>{statusLabel(status)}</span>;
}

export function PriorityTag({ priority }: { priority: Priority }) {
  return <span className={`prio prio-${priority}`}>{priority.toLowerCase()}</span>;
}

export function ErrorBanner({ error, onReload }: { error: unknown; onReload?: () => void }) {
  if (!error) return null;
  const e = error instanceof ApiError ? error : new ApiError(String((error as Error).message ?? error), 0, 'UNKNOWN');
  return (
    <div className={`banner ${e.isStale ? 'banner-warn' : 'banner-error'}`} role="alert">
      <div>
        <strong>{e.isStale ? 'Out of date' : 'Something went wrong'}</strong>
        <div>{e.message}</div>
        {e.fields && (
          <ul>{Object.entries(e.fields).map(([f, m]) => <li key={f}>{f}: {m}</li>)}</ul>
        )}
      </div>
      {onReload && <button onClick={onReload}>{e.isStale ? 'Load latest' : 'Retry'}</button>}
    </div>
  );
}

export function Spinner({ label = 'Loading…' }: { label?: string }) {
  return <div className="muted" role="status">{label}</div>;
}

export function Card({ title, children, actions }: { title?: string; children: ReactNode; actions?: ReactNode }) {
  return (
    <section className="card">
      {(title || actions) && (
        <header className="card-head">
          {title && <h3>{title}</h3>}
          {actions}
        </header>
      )}
      {children}
    </section>
  );
}
