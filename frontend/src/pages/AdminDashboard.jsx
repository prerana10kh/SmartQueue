import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Admin Dashboard:
 * Enables staff to call the next customer, complete or skip (no-show) tokens,
 * adjust average service duration, and inspect waiting/skipped/completed customers.
 */
export default function AdminDashboard() {
  const [dashboard, setDashboard] = useState(null);
  const [durationInput, setDurationInput] = useState(5);
  const [activeTab, setActiveTab] = useState('waiting');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);
  const [error, setError] = useState(null);

  const loadDashboard = useCallback(async (syncDuration = false) => {
    try {
      const data = await queueApi.getAdminDashboard();
      setDashboard(data);
      if (syncDuration) {
        setDurationInput(data.averageServiceMinutes);
      }
      setError(null);
    } catch (err) {
      setError(err.message);
    }
  }, []);

  useEffect(() => {
    loadDashboard(true);
    const timer = setInterval(() => loadDashboard(false), 5000);
    return () => clearInterval(timer);
  }, [loadDashboard]);

  const runAction = async (fn, successMsg) => {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      await fn();
      setMessage(successMsg);
      await loadDashboard(false);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleUpdateDuration = async (e) => {
    e.preventDefault();
    const mins = Number(durationInput);
    await runAction(
      () => queueApi.updateServiceDuration(mins),
      `Average service duration updated to ${mins} min and waiting times recalculated.`
    );
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Admin Dashboard</h1>
          <p className="page-subtitle">
            Manage active tokens, call next customer, handle no-shows, and tune service duration.
          </p>
        </div>
        <button
          type="button"
          className="btn btn-primary"
          disabled={busy || !dashboard || dashboard.totalWaiting === 0 || !!dashboard.currentlyServing}
          onClick={() =>
            runAction(() => queueApi.callNextCustomer(), 'Next customer called to the counter.')
          }
        >
          Call Next Customer
        </button>
      </div>

      {error && <div className="alert alert-DANGER">{error}</div>}
      {message && <div className="alert alert-SUCCESS">{message}</div>}

      {dashboard && (
        <>
          <div className="grid-2 mb-2">
            {/* Currently Serving Control Card */}
            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>Currently Serving</h2>
              {dashboard.currentlyServing ? (
                <div>
                  <div className="flex-row" style={{ justifyContent: 'space-between' }}>
                    <div>
                      <div style={{ fontSize: '1.9rem', fontWeight: 800, color: 'var(--success)' }}>
                        {dashboard.currentlyServing.tokenNumber}
                      </div>
                      <div>
                        <strong>{dashboard.currentlyServing.customerName}</strong> &bull;{' '}
                        {dashboard.currentlyServing.phone}
                      </div>
                      <div style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
                        Service: {dashboard.currentlyServing.serviceType}
                      </div>
                    </div>
                    <StatusBadge status={dashboard.currentlyServing.status} />
                  </div>

                  <div className="flex-row mt-3">
                    <button
                      type="button"
                      className="btn btn-success"
                      disabled={busy}
                      onClick={() =>
                        runAction(
                          () => queueApi.completeToken(dashboard.currentlyServing.tokenNumber),
                          `Token ${dashboard.currentlyServing.tokenNumber} marked as COMPLETED.`
                        )
                      }
                    >
                      Complete Service
                    </button>
                    <button
                      type="button"
                      className="btn btn-danger"
                      disabled={busy}
                      onClick={() =>
                        runAction(
                          () => queueApi.skipToken(dashboard.currentlyServing.tokenNumber),
                          `Token ${dashboard.currentlyServing.tokenNumber} marked as No-Show (SKIPPED).`
                        )
                      }
                    >
                      Mark No-Show / Skip
                    </button>
                  </div>
                </div>
              ) : (
                <div className="empty-state">
                  No customer currently at counter. Click <strong>Call Next Customer</strong> when
                  ready.
                </div>
              )}
            </div>

            {/* Dynamic Wait-Time Settings Card */}
            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>
                Dynamic Wait-Time Prediction
              </h2>
              <p style={{ color: 'var(--muted)', fontSize: '0.9rem', marginBottom: '1rem' }}>
                Current average service duration:{' '}
                <strong>{dashboard.averageServiceMinutes} minutes</strong>. Changing this
                automatically recalculates all waiting customers&apos; ETAs.
              </p>

              <form onSubmit={handleUpdateDuration} className="flex-row">
                <input
                  type="number"
                  min={1}
                  max={120}
                  className="form-input"
                  style={{ width: '120px' }}
                  value={durationInput}
                  onChange={(e) => setDurationInput(e.target.value)}
                  required
                />
                <button type="submit" className="btn btn-outline" disabled={busy}>
                  Update Duration (min)
                </button>
              </form>

              <div className="grid-3 mt-3">
                <div className="stat-card">
                  <div className="stat-label">Waiting</div>
                  <div className="stat-value">{dashboard.totalWaiting}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Skipped</div>
                  <div className="stat-value">{dashboard.totalSkipped}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Completed</div>
                  <div className="stat-value">{dashboard.totalCompleted}</div>
                </div>
              </div>
            </div>
          </div>

          {/* Queue Management Tabs */}
          <div className="card mt-3">
            <div className="tabs">
              <button
                type="button"
                className={`tab-btn ${activeTab === 'waiting' ? 'active' : ''}`}
                onClick={() => setActiveTab('waiting')}
              >
                Waiting ({dashboard.totalWaiting})
              </button>
              <button
                type="button"
                className={`tab-btn ${activeTab === 'skipped' ? 'active' : ''}`}
                onClick={() => setActiveTab('skipped')}
              >
                Skipped / No-Show ({dashboard.totalSkipped})
              </button>
              <button
                type="button"
                className={`tab-btn ${activeTab === 'completed' ? 'active' : ''}`}
                onClick={() => setActiveTab('completed')}
              >
                Completed ({dashboard.totalCompleted})
              </button>
            </div>

            {activeTab === 'waiting' && (
              <div className="table-wrap">
                {dashboard.waitingQueue.length === 0 ? (
                  <div className="empty-state">No waiting customers.</div>
                ) : (
                  <table>
                    <thead>
                      <tr>
                        <th>Pos</th>
                        <th>Token</th>
                        <th>Customer</th>
                        <th>Phone</th>
                        <th>Service</th>
                        <th>Est. Wait</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {dashboard.waitingQueue.map((t) => (
                        <tr key={t.id}>
                          <td>#{t.queuePosition}</td>
                          <td>
                            <strong>{t.tokenNumber}</strong>
                          </td>
                          <td>{t.customerName}</td>
                          <td>{t.phone}</td>
                          <td>{t.serviceType}</td>
                          <td>{t.estimatedWaitMinutes} min</td>
                          <td>
                            <div className="flex-row">
                              <button
                                type="button"
                                className="btn btn-danger btn-sm"
                                disabled={busy}
                                onClick={() =>
                                  runAction(
                                    () => queueApi.skipToken(t.tokenNumber),
                                    `Token ${t.tokenNumber} marked as absent.`
                                  )
                                }
                              >
                                Mark Absent
                              </button>
                              <Link
                                to={`/history?token=${encodeURIComponent(t.tokenNumber)}`}
                                className="btn btn-outline btn-sm"
                              >
                                History
                              </Link>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            )}

            {activeTab === 'skipped' && (
              <div className="table-wrap">
                {dashboard.skippedTokens.length === 0 ? (
                  <div className="empty-state">No skipped tokens.</div>
                ) : (
                  <table>
                    <thead>
                      <tr>
                        <th>Token</th>
                        <th>Customer</th>
                        <th>Phone</th>
                        <th>Rejoins Used</th>
                        <th>Eligible to Rejoin</th>
                        <th>History</th>
                      </tr>
                    </thead>
                    <tbody>
                      {dashboard.skippedTokens.map((t) => (
                        <tr key={t.id}>
                          <td>
                            <strong>{t.tokenNumber}</strong>
                          </td>
                          <td>{t.customerName}</td>
                          <td>{t.phone}</td>
                          <td>{t.rejoinCount}</td>
                          <td>{t.canRejoin ? 'Yes' : 'Limit Reached'}</td>
                          <td>
                            <Link
                              to={`/history?token=${encodeURIComponent(t.tokenNumber)}`}
                              className="btn btn-outline btn-sm"
                            >
                              View History
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            )}

            {activeTab === 'completed' && (
              <div className="table-wrap">
                {dashboard.completedTokens.length === 0 ? (
                  <div className="empty-state">No completed tokens yet.</div>
                ) : (
                  <table>
                    <thead>
                      <tr>
                        <th>Token</th>
                        <th>Customer</th>
                        <th>Phone</th>
                        <th>Service</th>
                        <th>Rejoins</th>
                        <th>Status</th>
                        <th>History</th>
                      </tr>
                    </thead>
                    <tbody>
                      {dashboard.completedTokens.map((t) => (
                        <tr key={t.id}>
                          <td>
                            <strong>{t.tokenNumber}</strong>
                          </td>
                          <td>{t.customerName}</td>
                          <td>{t.phone}</td>
                          <td>{t.serviceType}</td>
                          <td>{t.rejoinCount}</td>
                          <td>
                            <StatusBadge status={t.status} />
                          </td>
                          <td>
                            <Link
                              to={`/history?token=${encodeURIComponent(t.tokenNumber)}`}
                              className="btn btn-outline btn-sm"
                            >
                              View History
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}

