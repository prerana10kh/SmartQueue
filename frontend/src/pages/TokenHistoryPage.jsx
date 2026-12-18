import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Token History Page:
 * Displays full lifecycle audit logs (CREATED, CALLED, COMPLETED, SKIPPED, REJOINED)
 * either across all recent tokens or filtered to a specific token number.
 */
export default function TokenHistoryPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialFilter = searchParams.get('token') || '';

  const [filterInput, setFilterInput] = useState(initialFilter);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const loadHistory = useCallback(async (tokenFilter = '') => {
    setLoading(true);
    setError(null);
    try {
      const data = await queueApi.getHistory(tokenFilter);
      setHistory(data);
    } catch (err) {
      setHistory([]);
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    setFilterInput(initialFilter);
    loadHistory(initialFilter);
  }, [initialFilter, loadHistory]);

  const handleSearch = (e) => {
    e.preventDefault();
    const cleaned = filterInput.trim();
    if (cleaned) {
      setSearchParams({ token: cleaned });
    } else {
      setSearchParams({});
    }
    loadHistory(cleaned);
  };

  const handleClear = () => {
    setFilterInput('');
    setSearchParams({});
    loadHistory('');
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Token Activity History</h1>
          <p className="page-subtitle">
            Complete audit log of token creation, calls, skips, smart rejoins, and completions.
          </p>
        </div>
        <button
          type="button"
          className="btn btn-outline"
          disabled={loading}
          onClick={() => loadHistory(initialFilter)}
        >
          Refresh
        </button>
      </div>

      <div className="card mb-2">
        <form onSubmit={handleSearch} className="search-form">
          <input
            type="text"
            className="form-input search-input"
            placeholder="Filter by Token Number (e.g. D1-001) or leave blank for all recent"
            value={filterInput}
            onChange={(e) => setFilterInput(e.target.value)}
          />
          <div className="flex-row">
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? 'Loading...' : 'Search History'}
            </button>
            {(filterInput || initialFilter) && (
              <button type="button" className="btn btn-outline" onClick={handleClear}>
                Show All
              </button>
            )}
          </div>
        </form>
      </div>

      {error && <div className="alert alert-DANGER">{error}</div>}

      <div className="card">
        {history.length === 0 ? (
          <div className="empty-state">No token activity history found.</div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Time</th>
                  <th>Token #</th>
                  <th>Doctor</th>
                  <th>Patient</th>
                  <th>Event</th>
                  <th>Status After</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {history.map((item) => (
                  <tr key={item.id}>
                    <td style={{ whiteSpace: 'nowrap', color: 'var(--muted)' }}>
                      {new Date(item.eventTime).toLocaleString()}
                    </td>
                    <td>
                      <strong>{item.tokenNumber}</strong>
                    </td>
                    <td>
                      {item.doctorName}{' '}
                      <span style={{ color: 'var(--muted)', fontSize: '0.82rem' }}>
                        ({item.specialization})
                      </span>
                    </td>
                    <td>{item.customerName}</td>
                    <td>
                      <strong>{item.action}</strong>
                    </td>
                    <td>
                      <StatusBadge status={item.statusAfter} />
                    </td>
                    <td>{item.notes}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

