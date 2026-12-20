import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api';
import { dateTime } from '../format';
import type { MessageView } from '../types';
import { ErrorBanner, Spinner } from './Common';

const label = (m: MessageView) =>
  m.status === 'PENDING' ? (m.attempts > 0 ? `Retrying (attempt ${m.attempts})` : 'Queued') : m.status === 'SENT' ? 'Delivered' : 'Failed';

export function Messages({ claimId, market }: { claimId: number; market: string }) {
  const qc = useQueryClient();
  const [repairerId, setRepairerId] = useState<number | ''>('');
  const [body, setBody] = useState('');

  const repairers = useQuery({ queryKey: ['repairers', market], queryFn: () => api.repairers(market), staleTime: Infinity });
  const messages = useQuery({
    queryKey: ['messages', claimId],
    queryFn: () => api.messages(claimId),
    // Delivery is asynchronous: poll quickly only while something is still in flight.
    refetchInterval: (q) => (q.state.data?.some((m) => m.status === 'PENDING') ? 3_000 : false),
  });

  const refresh = () => {
    qc.invalidateQueries({ queryKey: ['messages', claimId] });
    qc.invalidateQueries({ queryKey: ['events', claimId] });
  };
  const send = useMutation({
    mutationFn: () => api.sendMessage(claimId, Number(repairerId), body.trim()),
    onSuccess: () => { setBody(''); refresh(); },
  });
  const retry = useMutation({ mutationFn: (id: number) => api.retryMessage(id), onSuccess: refresh });

  return (
    <div className="stack-sm">
      <form className="stack-sm" onSubmit={(e) => { e.preventDefault(); send.mutate(); }}>
        <select aria-label="Repairer" value={repairerId} onChange={(e) => setRepairerId(e.target.value ? Number(e.target.value) : '')}>
          <option value="">Select partner repairer…</option>
          {repairers.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
        </select>
        <textarea rows={3} placeholder="Message to repairer…" value={body} onChange={(e) => setBody(e.target.value)} maxLength={4000} />
        <button className="primary" type="submit" disabled={repairerId === '' || !body.trim() || send.isPending}>
          {send.isPending ? 'Queuing…' : 'Send message'}
        </button>
      </form>
      <ErrorBanner error={send.error} />
      <ErrorBanner error={retry.error} />

      {messages.isLoading && <Spinner />}
      {messages.isError && <ErrorBanner error={messages.error} onReload={() => messages.refetch()} />}
      {messages.data?.length === 0 && <div className="muted">No messages yet.</div>}
      <ul className="list">
        {messages.data?.map((m) => (
          <li key={m.id}>
            <div>
              <strong>{m.repairerName}</strong> <span className={`msg msg-${m.status}`}>{label(m)}</span>
              {m.status === 'FAILED' && (
                <button className="link" onClick={() => retry.mutate(m.id)} disabled={retry.isPending}>Retry</button>
              )}
            </div>
            <div className="note">{m.body}</div>
            <div className="muted small">{m.sentBy} · {dateTime(m.createdAt)}{m.lastError && m.status !== 'SENT' ? ` · ${m.lastError}` : ''}</div>
          </li>
        ))}
      </ul>
    </div>
  );
}
