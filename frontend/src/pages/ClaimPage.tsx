import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError, api } from '../api';
import { ActionsPanel } from '../components/ActionsPanel';
import { Card, ErrorBanner, PriorityTag, Spinner, StatusBadge } from '../components/Common';
import { Documents } from '../components/Documents';
import { Messages } from '../components/Messages';
import { Timeline } from '../components/Timeline';
import { dateOnly, dateTime, moneyExact } from '../format';
import type { ClaimDetail } from '../types';

type Tab = 'timeline' | 'documents' | 'messages';

export function ClaimPage() {
  const id = Number(useParams().id);
  const qc = useQueryClient();
  const [tab, setTab] = useState<Tab>('timeline');
  const [stale, setStale] = useState(false);

  const q = useQuery({
    queryKey: ['claim', id],
    queryFn: () => api.claim(id),
    refetchInterval: 20_000,   // pick up changes made by others while the adjuster has the claim open
    retry: (n, e) => !(e instanceof ApiError && e.status === 404) && n < 2,
  });

  const reload = async () => { setStale(false); await q.refetch(); };
  const applyUpdate = (c: ClaimDetail) => { setStale(false); qc.setQueryData(['claim', id], c); };

  if (q.isLoading) return <Spinner label="Loading claim…" />;
  if (q.isError && !q.data) {
    const notFound = q.error instanceof ApiError && q.error.status === 404;
    return (
      <div className="stack">
        <Link to="/">← Back to caseload</Link>
        {notFound ? <div className="banner banner-error">Claim not found.</div> : <ErrorBanner error={q.error} onReload={() => q.refetch()} />}
      </div>
    );
  }
  const c = q.data!;
  const cur = c.currency;

  return (
    <div className="stack">
      <Link to="/">← Back to caseload</Link>

      {stale && (
        <ErrorBanner
          error={new ApiError('This claim was changed by someone else while you were working. Your change was not saved.', 409, 'STALE_VERSION')}
          onReload={reload}
        />
      )}
      {q.isError && q.data && (
        <div className="banner banner-warn" role="status">
          Showing last known data. The latest refresh failed: {q.error.message}
          <button onClick={() => q.refetch()}>Retry</button>
        </div>
      )}

      <header className="claim-head">
        <div>
          <h2>{c.claimNumber} <StatusBadge status={c.status} /> <PriorityTag priority={c.priority} /></h2>
          <div className="muted">
            {c.type.toLowerCase()} · {c.market} · assigned to {c.adjusterName} · open {c.ageDays}d
            {c.slaBreached && <span className="sla"> overdue</span>}
          </div>
        </div>
        <div className="muted small">Updated {dateTime(c.updatedAt)} · v{c.version}</div>
      </header>

      <div className="grid-main">
        <div className="stack">
          <Card title="Claim">
            <p>{c.description}</p>
            <dl className="facts">
              <dt>Date of loss</dt><dd>{dateOnly(c.lossDate)}</dd>
              <dt>Reported</dt><dd>{dateTime(c.reportedAt)}</dd>
              <dt>Claimant</dt><dd>{c.claimant.fullName}</dd>
              <dt>Contact</dt><dd>{[c.claimant.email, c.claimant.phone].filter(Boolean).join(' · ') || '—'}</dd>
            </dl>
          </Card>

          <Card title="Policy">
            <dl className="facts">
              <dt>Policy</dt><dd>{c.policy.policyNumber} ({c.policy.productType.replace(/_/g, ' ').toLowerCase()})</dd>
              <dt>Period</dt><dd>{dateOnly(c.policy.startDate)} – {dateOnly(c.policy.endDate)}</dd>
              <dt>Coverage limit</dt><dd>{moneyExact(c.policy.coverageLimit, cur)}</dd>
              <dt>Deductible</dt><dd>{moneyExact(c.policy.deductible, cur)}</dd>
            </dl>
          </Card>

          <Card>
            <div className="tabs" role="tablist">
              {(['timeline', 'documents', 'messages'] as Tab[]).map((t) => (
                <button key={t} role="tab" aria-selected={tab === t} className={tab === t ? 'tab on' : 'tab'} onClick={() => setTab(t)}>
                  {t[0].toUpperCase() + t.slice(1)}
                </button>
              ))}
            </div>
            {tab === 'timeline' && <Timeline claimId={c.id} />}
            {tab === 'documents' && <Documents claimId={c.id} />}
            {tab === 'messages' && <Messages claimId={c.id} market={c.market} />}
          </Card>
        </div>

        <div className="stack">
          <Card title="Financial exposure">
            <dl className="facts">
              <dt>Reserved</dt><dd>{moneyExact(c.reserve, cur)}</dd>
              <dt>Paid</dt><dd>{moneyExact(c.paid, cur)}</dd>
              <dt>Outstanding</dt><dd className="strong">{moneyExact(c.outstanding, cur)}</dd>
            </dl>
          </Card>
          <ActionsPanel claim={c} onChanged={applyUpdate} onStale={() => { setStale(true); q.refetch(); }} />
        </div>
      </div>
    </div>
  );
}
