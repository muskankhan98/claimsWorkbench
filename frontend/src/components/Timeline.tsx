import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api';
import { dateTime, statusLabel } from '../format';
import type { EventView } from '../types';
import { ErrorBanner, Spinner } from './Common';

function describe(e: EventView): string {
  switch (e.type) {
    case 'STATUS_CHANGE': return `Status ${e.fromStatus ? statusLabel(e.fromStatus) : '?'} → ${e.toStatus ? statusLabel(e.toStatus) : '?'}`;
    case 'NOTE': return 'Note';
    case 'RESERVE_CHANGE': return 'Reserve changed';
    case 'PAYMENT': return 'Payment recorded';
    case 'DOCUMENT_ADDED': return 'Document added';
    case 'MESSAGE_QUEUED': return 'Message to repairer';
    case 'CREATED': return 'Claim registered';
  }
}

export function Timeline({ claimId }: { claimId: number }) {
  const qc = useQueryClient();
  const [text, setText] = useState('');
  const events = useQuery({ queryKey: ['events', claimId], queryFn: () => api.events(claimId) });
  const add = useMutation({
    mutationFn: () => api.addNote(claimId, text.trim()),
    onSuccess: () => { setText(''); qc.invalidateQueries({ queryKey: ['events', claimId] }); },
  });

  return (
    <div className="stack-sm">
      <form className="inline-form" onSubmit={(e) => { e.preventDefault(); add.mutate(); }}>
        <input placeholder="Add a note…" value={text} onChange={(e) => setText(e.target.value)} maxLength={2000} aria-label="New note" />
        <button type="submit" disabled={!text.trim() || add.isPending}>Add note</button>
      </form>
      <ErrorBanner error={add.error} />
      {events.isLoading && <Spinner />}
      {events.isError && <ErrorBanner error={events.error} onReload={() => events.refetch()} />}
      <ol className="timeline">
        {events.data?.map((e) => (
          <li key={e.id}>
            <div><strong>{describe(e)}</strong> <span className="muted small">{e.actor} · {dateTime(e.createdAt)}</span></div>
            {e.note && <div className="note">{e.note}</div>}
          </li>
        ))}
      </ol>
    </div>
  );
}
