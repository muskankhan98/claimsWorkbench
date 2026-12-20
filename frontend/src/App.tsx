import { Link, Route, Routes } from 'react-router-dom';
import { useAdjuster } from './AdjusterContext';
import { ErrorBanner } from './components/Common';
import { CaseloadPage } from './pages/CaseloadPage';
import { ClaimPage } from './pages/ClaimPage';

export default function App() {
  const { adjusters, current, select, error, loading } = useAdjuster();

  return (
    <>
      <header className="topbar">
        <Link to="/" className="brand">ProtectYou · Claims Workbench</Link>
        <label className="who">
          Working as{' '}
          <select value={current?.id ?? ''} onChange={(e) => select(Number(e.target.value))} aria-label="Current adjuster">
            {adjusters.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
          </select>
        </label>
      </header>
      <main className="container">
        {error && <ErrorBanner error={error} />}
        {loading && <div className="muted">Loading…</div>}
        {current && (
          <Routes>
            <Route path="/" element={<CaseloadPage />} />
            <Route path="/claims/:id" element={<ClaimPage />} />
            <Route path="*" element={<div className="banner banner-error">Page not found.</div>} />
          </Routes>
        )}
      </main>
    </>
  );
}
