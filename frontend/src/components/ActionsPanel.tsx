import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { api } from '../api';
import { moneyExact, statusLabel } from '../format';
import type { ClaimDetail, ClaimStatus } from '../types';
import { Card, ErrorBanner } from './Common';

const NOTE_REQUIRED: ClaimStatus[] = ['DENIED', 'INFO_REQUESTED'];

/**
 * Every write sends the version the adjuster was looking at. If somebody else changed the claim in the
 * meantime the server answers 409 and we show "Load latest" rather than silently overwriting their work.
 */
export function ActionsPanel({ claim, onChanged, onStale }: {
  claim: ClaimDetail;
  onChanged: (c: ClaimDetail) => void;
  onStale: () => void;
}) {
  const qc = useQueryClient();
  const [target, setTarget] = useState<ClaimStatus | null>(null);
  const [note, setNote] = useState('');
  const [reserve, setReserve] = useState('');
  const [reserveReason, setReserveReason] = useState('');
  const [payment, setPayment] = useState('');
  const [paymentNote, setPaymentNote] = useState('');

  const done = (c: ClaimDetail) => {
    onChanged(c);
    qc.invalidateQueries({ queryKey: ['events', claim.id] });
    qc.invalidateQueries({ queryKey: ['claims'] });
    qc.invalidateQueries({ queryKey: ['caseload'] });
    qc.invalidateQueries({ queryKey: ['exposure'] });
  };
  const failed = (e: unknown) => { if ((e as { isStale?: boolean }).isStale) onStale(); };

  const transition = useMutation({
    mutationFn: () => api.transition(claim.id, target!, note.trim(), claim.version),
    onSuccess: (c) => { setTarget(null); setNote(''); done(c); },
    onError: failed,
  });
  const reserveM = useMutation({
    mutationFn: () => api.setReserve(claim.id, Number(reserve), reserveReason.trim(), claim.version),
    onSuccess: (c) => { setReserve(''); setReserveReason(''); done(c); },
    onError: failed,
  });
  const payM = useMutation({
    mutationFn: () => api.pay(claim.id, Number(payment), paymentNote.trim(), claim.version),
    onSuccess: (c) => { setPayment(''); setPaymentNote(''); done(c); },
    onError: failed,
  });

  const financialsOpen = claim.status !== 'CLOSED' && claim.status !== 'DENIED';
  const canPay = claim.status === 'APPROVED' || claim.status === 'SETTLED';
  const busy = transition.isPending || reserveM.isPending || payM.isPending;
  const needsNote = target !== null && NOTE_REQUIRED.includes(target);

  return (
    <>
      <Card title="Update status">
        {claim.allowedTransitions.length === 0 && <div className="muted">This claim is closed. No further actions.</div>}
        <div className="btn-row">
          {claim.allowedTransitions.map((s) => (
            <button key={s} className={target === s ? 'primary' : ''} disabled={busy}
                    onClick={() => { transition.reset(); setTarget(target === s ? null : s); }}>
              {statusLabel(s)}
            </button>
          ))}
        </div>
        {target && (
          <form className="stack-sm" onSubmit={(e) => { e.preventDefault(); transition.mutate(); }}>
            <label>
              {needsNote ? 'Reason (required)' : 'Note (optional)'}
              <textarea value={note} onChange={(e) => setNote(e.target.value)} rows={2} maxLength={2000} />
            </label>
            <button className="primary" type="submit" disabled={busy || (needsNote && !note.trim())}>
              {transition.isPending ? 'Saving…' : `Move to ${statusLabel(target)}`}
            </button>
          </form>
        )}
        <ErrorBanner error={transition.error} onReload={onStale} />
      </Card>

      {financialsOpen && (
        <Card title="Reserve & payments">
          <form className="stack-sm" onSubmit={(e) => { e.preventDefault(); reserveM.mutate(); }}>
            <label>
              Set reserve ({claim.currency}) <span className="muted">limit {moneyExact(claim.policy.coverageLimit, claim.currency)}</span>
              <input type="number" min="0" step="0.01" value={reserve} onChange={(e) => setReserve(e.target.value)}
                     placeholder={String(claim.reserve)} />
            </label>
            <label>
              Reason
              <input value={reserveReason} onChange={(e) => setReserveReason(e.target.value)} maxLength={2000} />
            </label>
            <button type="submit" disabled={busy || reserve === '' || !reserveReason.trim()}>
              {reserveM.isPending ? 'Saving…' : 'Update reserve'}
            </button>
            <ErrorBanner error={reserveM.error} onReload={onStale} />
          </form>

          <hr />
          {canPay ? (
            <form className="stack-sm" onSubmit={(e) => { e.preventDefault(); payM.mutate(); }}>
              <label>
                Record payment ({claim.currency}) <span className="muted">outstanding {moneyExact(claim.outstanding, claim.currency)}</span>
                <input type="number" min="0.01" step="0.01" value={payment} onChange={(e) => setPayment(e.target.value)} />
              </label>
              <label>
                Note
                <input value={paymentNote} onChange={(e) => setPaymentNote(e.target.value)} maxLength={2000} />
              </label>
              <button type="submit" disabled={busy || payment === '' || Number(payment) <= 0}>
                {payM.isPending ? 'Saving…' : 'Record payment'}
              </button>
              <ErrorBanner error={payM.error} onReload={onStale} />
            </form>
          ) : (
            <div className="muted">Payments can be recorded once the claim is approved.</div>
          )}
        </Card>
      )}
    </>
  );
}
