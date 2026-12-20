import { useQuery } from '@tanstack/react-query';
import { api } from '../api';
import { money } from '../format';
import { Card, ErrorBanner } from './Common';

/**
 * Outstanding liability, grouped by market + currency. Currencies are never summed together:
 * adding USD to GBP would produce a meaningless number.
 */
export function ExposurePanel({ adjusterId }: { adjusterId?: number }) {
  const q = useQuery({
    queryKey: ['exposure', adjusterId],
    queryFn: () => api.exposure(adjusterId),
    refetchInterval: 30_000,
  });

  return (
    <Card title="Outstanding exposure">
      {q.isError && <ErrorBanner error={q.error} onReload={() => q.refetch()} />}
      {q.isLoading && <div className="muted">Loading…</div>}
      {q.data && q.data.length === 0 && <div className="muted">No open exposure.</div>}
      {q.data && q.data.length > 0 && (
        <table className="table compact">
          <thead>
            <tr><th>Market</th><th className="num">Open</th><th className="num">Reserved</th><th className="num">Paid</th><th className="num">Outstanding</th></tr>
          </thead>
          <tbody>
            {q.data.map((l) => (
              <tr key={`${l.market}-${l.currency}`}>
                <td>{l.market} <span className="muted">({l.currency})</span></td>
                <td className="num">{l.openClaims}</td>
                <td className="num">{money(l.reserve, l.currency)}</td>
                <td className="num">{money(l.paid, l.currency)}</td>
                <td className="num strong">{money(l.outstanding, l.currency)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </Card>
  );
}
