import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAdjuster } from '../AdjusterContext';
import { api } from '../api';
import { Card, ErrorBanner, PriorityTag, Spinner, StatusBadge } from '../components/Common';
import { ExposurePanel } from '../components/ExposurePanel';
import { money, statusLabel } from '../format';
import type { ClaimFilters, ClaimStatus, ClaimType } from '../types';

const ALL_STATUSES: ClaimStatus[] = ['NEW', 'UNDER_REVIEW', 'INFO_REQUESTED', 'APPROVED', 'SETTLED', 'DENIED', 'CLOSED'];
const DEFAULT_FILTERS: ClaimFilters = {
  status: [], q: '', overdue: false, sortBy: 'reportedAt', dir: 'asc', page: 0,
};

export function CaseloadPage() {
  const { current } = useAdjuster();
  const adjusterId = current?.id;
  const [filters, setFilters] = useState<ClaimFilters>(DEFAULT_FILTERS);
  const [searchText, setSearchText] = useState('');

  // Changing any filter resets to page 0 so the user never lands on an empty page.
  const update = (patch: Partial<ClaimFilters>) => setFilters((f) => ({ ...f, page: 0, ...patch }));

  const summary = useQuery({
    queryKey: ['caseload', adjusterId],
    queryFn: () => api.caseload(adjusterId),
    enabled: adjusterId !== undefined,
    refetchInterval: 30_000,
  });

  const list = useQuery({
    queryKey: ['claims', adjusterId, filters],
    queryFn: () => api.claims(adjusterId, filters),
    enabled: adjusterId !== undefined,
    placeholderData: keepPreviousData,   // keep rows on screen while the next page/filter loads
    refetchInterval: 30_000,             // freshness: other adjusters/systems change claims too
  });

  const toggleStatus = (s: ClaimStatus) =>
    update({ status: filters.status.includes(s) ? filters.status.filter((x) => x !== s) : [...filters.status, s] });

  const toggleSort = (sortBy: ClaimFilters['sortBy']) =>
    update({ sortBy, dir: filters.sortBy === sortBy && filters.dir === 'asc' ? 'desc' : 'asc' });

  const sortMark = (k: ClaimFilters['sortBy']) => (filters.sortBy === k ? (filters.dir === 'asc' ? ' ▲' : ' ▼') : '');

  return (
    <div className="stack">
      <div className="grid-2">
        <Card title="My caseload">
          {summary.isError && <ErrorBanner error={summary.error} onReload={() => summary.refetch()} />}
          {summary.data && (
            <>
              <div className="tiles">
                <button className="tile" onClick={() => update({ ...DEFAULT_FILTERS })}>
                  <span className="tile-n">{summary.data.openClaims}</span><span>Open claims</span>
                </button>
                <button className={`tile ${summary.data.overdueClaims > 0 ? 'tile-alert' : ''}`}
                        onClick={() => update({ overdue: true, status: [] })}>
                  <span className="tile-n">{summary.data.overdueClaims}</span>
                  <span>Overdue (&gt;{summary.data.slaDays}d)</span>
                </button>
                <button className="tile" onClick={() => update({ status: ['INFO_REQUESTED'], overdue: false })}>
                  <span className="tile-n">{summary.data.byStatus.INFO_REQUESTED}</span><span>Awaiting info</span>
                </button>
                <button className="tile" onClick={() => update({ status: ['NEW'], overdue: false })}>
                  <span className="tile-n">{summary.data.byStatus.NEW}</span><span>New</span>
                </button>
              </div>
            </>
          )}
          {summary.isLoading && <Spinner />}
        </Card>
        <ExposurePanel adjusterId={adjusterId} />
      </div>

      <Card>
        <form className="filters" onSubmit={(e) => { e.preventDefault(); update({ q: searchText }); }}>
          <input
            type="search" placeholder="Search claim # or claimant" aria-label="Search claims"
            value={searchText} onChange={(e) => setSearchText(e.target.value)}
          />
          <button type="submit">Search</button>
          <select aria-label="Claim type" value={filters.type ?? ''}
                  onChange={(e) => update({ type: (e.target.value || undefined) as ClaimType | undefined })}>
            <option value="">All types</option>
            <option value="MOTOR">Motor</option>
            <option value="PROPERTY">Property</option>
          </select>
          <label className="check">
            <input type="checkbox" checked={filters.overdue} onChange={(e) => update({ overdue: e.target.checked })} />
            Overdue only
          </label>
          <button type="button" className="link" onClick={() => { setSearchText(''); setFilters(DEFAULT_FILTERS); }}>
            Clear
          </button>
        </form>
        <div className="chips" role="group" aria-label="Status filter">
          {ALL_STATUSES.map((s) => (
            <button key={s} className={`chip ${filters.status.includes(s) ? 'chip-on' : ''}`}
                    aria-pressed={filters.status.includes(s)} onClick={() => toggleStatus(s)}>
              {statusLabel(s)}
            </button>
          ))}
        </div>

        {list.isError && <ErrorBanner error={list.error} onReload={() => list.refetch()} />}
        {list.isLoading && <Spinner label="Loading claims…" />}

        {list.data && (
          <>
            <div className={`table-wrap ${list.isFetching ? 'fetching' : ''}`}>
              <table className="table">
                <thead>
                  <tr>
                    <th><button className="th-btn" onClick={() => toggleSort('claimNumber')}>Claim{sortMark('claimNumber')}</button></th>
                    <th>Claimant</th>
                    <th>Status</th>
                    <th>Priority</th>
                    <th><button className="th-btn" onClick={() => toggleSort('reportedAt')}>Age{sortMark('reportedAt')}</button></th>
                    <th className="num"><button className="th-btn" onClick={() => toggleSort('reserve')}>Outstanding{sortMark('reserve')}</button></th>
                  </tr>
                </thead>
                <tbody>
                  {list.data.items.length === 0 && (
                    <tr><td colSpan={6} className="muted center">No claims match these filters.</td></tr>
                  )}
                  {list.data.items.map((c) => (
                    <tr key={c.id} className={c.slaBreached ? 'row-alert' : ''}>
                      <td>
                        <Link to={`/claims/${c.id}`}>{c.claimNumber}</Link>
                        <div className="muted small">{c.type.toLowerCase()} · {c.market}</div>
                      </td>
                      <td>{c.claimantName}</td>
                      <td><StatusBadge status={c.status} /></td>
                      <td><PriorityTag priority={c.priority} /></td>
                      <td>
                        {c.ageDays}d {c.slaBreached && <span className="sla" title="Past SLA">overdue</span>}
                      </td>
                      <td className="num">{money(c.outstanding, c.currency)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="pager">
              <span className="muted">
                {list.data.totalItems} claim{list.data.totalItems === 1 ? '' : 's'}
                {list.dataUpdatedAt ? ` · updated ${new Date(list.dataUpdatedAt).toLocaleTimeString()}` : ''}
              </span>
              <span>
                <button disabled={filters.page === 0} onClick={() => setFilters((f) => ({ ...f, page: f.page - 1 }))}>Previous</button>
                <span className="muted"> Page {list.data.page + 1} of {Math.max(list.data.totalPages, 1)} </span>
                <button disabled={filters.page + 1 >= list.data.totalPages} onClick={() => setFilters((f) => ({ ...f, page: f.page + 1 }))}>Next</button>
                <button onClick={() => list.refetch()} disabled={list.isFetching}>Refresh</button>
              </span>
            </div>
          </>
        )}
      </Card>
    </div>
  );
}
