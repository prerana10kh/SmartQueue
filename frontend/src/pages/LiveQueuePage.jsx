import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Live Queue Status Page:
 * Public waiting-room board showing currently serving token, waiting queue,
 * and dynamically calculated waiting times.
 */
export default function LiveQueuePage() {
  const [queue, setQueue] = useState(null);
  const [error, setError] = useState(null);

  const loadQueue = useCallback(async () => {
    try {
      const data = await queueApi.getLiveStatus();
      setQueue(data);
      setError(null);
    } catch (err) {
      setError(err.message);
    }
  }, []);

  useEffect(() => {
    loadQueue();
    const timer = setInterval(loadQueue, 5000);
    return () => clearInterval(timer);
  }, [loadQueue]);

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Live Queue Status</h1>
          <p className="page-subtitle">
            Real-time queue board (auto-refreshes every 5 seconds).
          </p>
        </div>
        <div className="flex-row">
          <button type="button" className="btn btn-outline" onClick={loadQueue}>
            Refresh Now
          </button>
          <Link to="/generate" className="btn btn-primary">
            Join Queue
          </Link>
        </div>
      </div>

      {error && <div className="alert alert-DANGER">{error}</div>}

      {queue && (
        <>
          <div className="grid-3 mb-2">
            <div className="stat-card">
              <div className="stat-label">People Waiting</div>
              <div className="stat-value">{queue.totalWaiting}</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Avg. Service Duration</div>
              <div className="stat-value">{queue.averageServiceMinutes} min</div>
            </div>
            <div className="stat-card">
              <div className="stat-label">Served Today</div>
              <div className="stat-value">{queue.totalCompleted}</div>
            </div>
          </div>

          <div className="grid-2">
            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>Currently Serving</h2>
              {queue.currentlyServing ? (
                <div className="token-spotlight">
                  <div style={{ fontSize: '0.82rem', opacity: 0.9 }}>NOW AT COUNTER</div>
                  <div className="token-spotlight-number">
                    {queue.currentlyServing.tokenNumber}
                  </div>
                  <StatusBadge status={queue.currentlyServing.status} />
                  <div className="mt-2">
                    {queue.currentlyServing.customerName} &bull;{' '}
                    {queue.currentlyServing.serviceType}
                  </div>
                </div>
              ) : (
                <div className="empty-state">No token is currently being served.</div>
              )}
            </div>

            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>Up Next</h2>
              {queue.waitingQueue.length > 0 ? (
                <div>
                  <div style={{ fontSize: '2rem', fontWeight: 800, color: 'var(--primary)' }}>
                    {queue.waitingQueue[0].tokenNumber}
                  </div>
                  <p className="mt-1">
                    <strong>{queue.waitingQueue[0].customerName}</strong> &bull;{' '}
                    {queue.waitingQueue[0].serviceType}
                  </p>
                  <p className="mt-1" style={{ color: 'var(--muted)' }}>
                    Estimated wait: ~{queue.waitingQueue[0].estimatedWaitMinutes} min
                  </p>
                </div>
              ) : (
                <div className="empty-state">The waiting queue is currently empty.</div>
              )}
            </div>
          </div>

          <div className="card mt-3">
            <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>Waiting Line</h2>
            {queue.waitingQueue.length === 0 ? (
              <div className="empty-state">No customers waiting right now.</div>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Position</th>
                      <th>Token #</th>
                      <th>Customer</th>
                      <th>Service</th>
                      <th>People Ahead</th>
                      <th>Est. Wait</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {queue.waitingQueue.map((item) => (
                      <tr key={item.id}>
                        <td>
                          <strong>#{item.queuePosition}</strong>
                        </td>
                        <td>
                          <Link to={`/?token=${encodeURIComponent(item.tokenNumber)}`}>
                            <strong>{item.tokenNumber}</strong>
                          </Link>
                        </td>
                        <td>{item.customerName}</td>
                        <td>{item.serviceType}</td>
                        <td>{item.peopleAhead}</td>
                        <td>{item.estimatedWaitMinutes} min</td>
                        <td>
                          <StatusBadge status={item.status} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}

