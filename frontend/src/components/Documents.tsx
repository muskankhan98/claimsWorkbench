import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRef } from 'react';
import { api } from '../api';
import { dateTime, fileSize } from '../format';
import { ErrorBanner, Spinner } from './Common';

const MAX_BYTES = 10 * 1024 * 1024;

export function Documents({ claimId }: { claimId: number }) {
  const qc = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const docs = useQuery({ queryKey: ['documents', claimId], queryFn: () => api.documents(claimId) });
  const upload = useMutation({
    mutationFn: (file: File) => {
      if (file.size > MAX_BYTES) return Promise.reject(new Error('File exceeds the 10MB limit.'));
      return api.upload(claimId, file);
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['documents', claimId] });
      qc.invalidateQueries({ queryKey: ['events', claimId] });
    },
    onSettled: () => { if (input.current) input.current.value = ''; },
  });

  return (
    <div className="stack-sm">
      <div className="inline-form">
        <input ref={input} type="file" accept=".pdf,.png,.jpg,.jpeg,.docx" aria-label="Choose document"
               onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); }} />
        {upload.isPending && <span className="muted">Uploading…</span>}
      </div>
      <ErrorBanner error={upload.error} />
      {docs.isLoading && <Spinner />}
      {docs.isError && <ErrorBanner error={docs.error} onReload={() => docs.refetch()} />}
      {docs.data?.length === 0 && <div className="muted">No documents attached yet.</div>}
      <ul className="list">
        {docs.data?.map((d) => (
          <li key={d.id}>
            <a href={api.documentUrl(d.id)} download>{d.fileName}</a>
            <span className="muted small"> {fileSize(d.sizeBytes)} · {d.uploadedBy} · {dateTime(d.uploadedAt)}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}
