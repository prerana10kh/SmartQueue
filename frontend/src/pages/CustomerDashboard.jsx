import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';
import TurnNotificationBanner from '../components/TurnNotificationBanner';

/**
 * Customer Dashboard:
 * Lets customers track their active token, live position, estimated wait time,
 * turn notifications, and request Smart Rejoin if their turn was skipped.
 */
export default function CustomerDashboard() {
  const [searchParams, setSearchParams] = useSearchParams();
  const urlToken = searchParams.get('token') || '';
  const initialToken = urlToken || localStorage.getItem('smartqueue_active_token') || '';

  const [lookupInput, setLookupInput] = useState(initialToken);
  const [lookupMode, setLookupMode] = useState('token'); // 'token' or 'phone'
  const [token, setToken] = useState(null);
  const [loading, setLoading] = useState(false);
  const [rejoining, setRejoining] = useState(false);
  const [error, setError] = useState(null);
  const [actionMessage, setActionMessage] = useState(null);

  const fetchToken = useCallback(
    async (query, mode = 'token', { silent = false, fromStorage = false, syncUrl = false } = {}) => {
      if (!query || !query.trim()) return;
      if (!silent) setLoading(true);
      if (!silent) setError(null);

      try {
        const data =
          mode === 'phone'
            ? await queueApi.getTokenByPhone(query.trim())
            : await queueApi.getTokenByNumber(query.trim());
        setToken(data);
        setError(null);
        localStorage.setItem('smartqueue_active_token', data.tokenNumber);
        if (syncUrl) {
          setSearchParams({ token: data.tokenNumber }, { replace: true });
        }
      } catch (err) {
        if (fromStorage && err.status === 404) {
          localStorage.removeItem('smartqueue_active_token');
          setToken(null);
          setLookupInput('');
        } else if (!silent) {
          setToken(null);
          setError(err.message);
        }
      } finally {
        if (!silent) setLoading(false);
      }
    },
    [setSearchParams]
  );

  useEffect(() => {
    if (urlToken) {
      setLookupMode('token');
      setLookupInput(urlToken);
      setActionMessage(null);
      fetchToken(urlToken, 'token');
    } else {
      const stored = localStorage.getItem('smartqueue_active_token') || '';
      if (stored) {
        setLookupMode('token');
        setLookupInput(stored);
        fetchToken(stored, 'token', { fromStorage: true });
      }
    }
  }, [urlToken, fetchToken]);

  const activeTokenNumber = token?.tokenNumber;
  const activeTokenStatus = token?.status;

  // Auto-refresh active/skipped token every 5 seconds for real-time turn notifications
  useEffect(() => {
    if (!activeTokenNumber || activeTokenStatus === 'COMPLETED') return;

    const timer = setInterval(() => {
      fetchToken(activeTokenNumber, 'token', { silent: true });
    }, 5000);
    return () => clearInterval(timer);
  }, [activeTokenNumber, activeTokenStatus, fetchToken]);

  const handleLookup = (e) => {
    e.preventDefault();
    setActionMessage(null);
    if (!lookupInput.trim()) {
      setError('Please enter a token number or phone number.');
      return;
    }
    fetchToken(lookupInput, lookupMode, { syncUrl: true });
  };

  const handleSmartRejoin = async () => {
    if (!token) return;
    setRejoining(true);
    setError(null);
    setActionMessage(null);

    try {
      const updated = await queueApi.rejoinQueue(token.tokenNumber);
      setToken(updated);
      setActionMessage(
        `Smart Rejoin successful! You are back in queue at position #${updated.queuePosition}.`
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setRejoining(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Customer Dashboard</h1>
          <p className="page-subtitle">
            Monitor your digital token, live queue position, and turn notifications.
          </p>
        </div>
        <Link to="/generate" className="btn btn-primary">
          + Get New Token
        </Link>
      </div>

      {/* Token Lookup Bar */}
      <div className="card mb-2">
        <form onSubmit={handleLookup} className="lookup-form">
          <select
            className="form-select lookup-select"
            aria-label="Lookup mode"
            value={lookupMode}
            onChange={(e) => setLookupMode(e.target.value)}
          >
            <option value="token">By Token Number</option>
            <option value="phone">By Phone Number</option>
          </select>

          <input
            type="text"
            className="form-input lookup-input"
            placeholder={
              lookupMode === 'token' ? 'Enter token e.g. D1-001' : 'Enter phone e.g. 9876543210'
            }
            value={lookupInput}
            onChange={(e) => setLookupInput(e.target.value)}
          />

          <button type="submit" className="btn btn-primary lookup-btn" disabled={loading}>
            {loading ? 'Searching...' : 'Track Token'}
          </button>
        </form>
      </div>

      {error && <div className="alert alert-DANGER">{error}</div>}
      {actionMessage && <div className="alert alert-SUCCESS">{actionMessage}</div>}

      {token ? (
        <div>
          <TurnNotificationBanner token={token} />

          <div className="grid-2">
            <div className="card">
              <div className="token-spotlight">
                <div style={{ fontSize: '0.85rem', opacity: 0.9 }}>
                  {token.doctorName} &bull; {token.specialization}
                </div>
                <div className="token-spotlight-number">{token.tokenNumber}</div>
                <StatusBadge status={token.status} />
                <div className="mt-2" style={{ fontSize: '0.95rem', opacity: 0.95 }}>
                  Patient: {token.customerName}
                </div>
              </div>

              <div className="flex-row mt-2" style={{ justifyContent: 'space-between' }}>
                <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
                  Phone: {token.phone} &bull; Rejoins used: {token.rejoinCount}
                </span>
                <Link
                  to={`/history?token=${encodeURIComponent(token.tokenNumber)}`}
                  className="btn btn-outline btn-sm"
                >
                  View Token History
                </Link>
              </div>
            </div>

            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '1rem' }}>Live Queue Metrics</h2>
              <div className="grid-3">
                <div className="stat-card">
                  <div className="stat-label">Queue Position</div>
                  <div className="stat-value">
                    {token.queuePosition ? `#${token.queuePosition}` : '—'}
                  </div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">People Ahead</div>
                  <div className="stat-value">
                    {token.status === 'WAITING' ? token.peopleAhead : 0}
                  </div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Est. Wait Time</div>
                  <div className="stat-value">
                    {token.status === 'WAITING' ? `${token.estimatedWaitMinutes}m` : '0m'}
                  </div>
                </div>
              </div>

              {token.status === 'SKIPPED' && (
                <div className="mt-3">
                  {token.canRejoin ? (
                    <button
                      type="button"
                      className="btn btn-warning"
                      onClick={handleSmartRejoin}
                      disabled={rejoining}
                    >
                      {rejoining ? 'Rejoining...' : 'Request Smart Rejoin'}
                    </button>
                  ) : (
                    <p style={{ color: 'var(--danger)', fontSize: '0.9rem' }}>
                      Maximum rejoin attempts reached. Please generate a new token if needed.
                    </p>
                  )}
                </div>
              )}

              <p className="mt-2" style={{ color: 'var(--muted)', fontSize: '0.84rem' }}>
                Auto-refreshes every 5 seconds while your token is active.
              </p>
            </div>
          </div>
        </div>
      ) : (
        <div className="card empty-state">
          <h3 style={{ color: 'var(--text)', marginBottom: '0.4rem' }}>No Active Token Selected</h3>
          <p>
            Enter your token number or phone number above, or{' '}
            <Link to="/generate">generate a new token</Link> to join the virtual queue.
          </p>
        </div>
      )}
    </div>
  );
}

