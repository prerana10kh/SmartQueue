import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Live Queue Status Page:
 * Displays the independent real-time queue board for a selected doctor.
 */
export default function LiveQueuePage() {
  const [doctors, setDoctors] = useState([]);
  const [selectedDoctorId, setSelectedDoctorId] = useState('');
  const selectedDoctorIdRef = useRef('');
  const [queue, setQueue] = useState(null);
  const [error, setError] = useState(null);

  const loadDoctorsAndQueue = useCallback(async (doctorIdOverride = null) => {
    try {
      const doctorList = await queueApi.getDoctors();
      setDoctors(doctorList);

      const preferredId = doctorIdOverride ?? selectedDoctorIdRef.current;
      const stillExists = doctorList.some((doc) => String(doc.id) === String(preferredId));
      const targetId = stillExists
        ? String(preferredId)
        : doctorList.length > 0
          ? String(doctorList[0].id)
          : '';

      selectedDoctorIdRef.current = targetId;
      setSelectedDoctorId(targetId);

      if (targetId) {
        const data = await queueApi.getLiveStatus(targetId);
        setQueue(data);
      } else {
        setQueue(null);
      }
      setError(null);
    } catch (err) {
      setError(err.message);
    }
  }, []);

  useEffect(() => {
    loadDoctorsAndQueue();
    const timer = setInterval(() => loadDoctorsAndQueue(), 5000);
    return () => clearInterval(timer);
  }, [loadDoctorsAndQueue]);

  const handleDoctorChange = (e) => {
    const id = e.target.value;
    selectedDoctorIdRef.current = id;
    setSelectedDoctorId(id);
    loadDoctorsAndQueue(id);
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Live Doctor Queues</h1>
          <p className="page-subtitle">
            Select a doctor to view their live waiting board (auto-refreshes every 5 seconds).
          </p>
        </div>
        <div className="flex-row">
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => loadDoctorsAndQueue(selectedDoctorId)}
          >
            Refresh Now
          </button>
          <Link to="/generate" className="btn btn-primary">
            Join Queue
          </Link>
        </div>
      </div>

      {error && <div className="alert alert-DANGER">{error}</div>}

      {doctors.length === 0 ? (
        <div className="card empty-state">
          No doctors available yet. Please add doctors on the{' '}
          <Link to="/admin">Admin Dashboard</Link>.
        </div>
      ) : (
        <>
          <div className="card mb-2">
            <div className="flex-row">
              <label className="form-label" htmlFor="liveDoctorSelect" style={{ marginBottom: 0 }}>
                Viewing Queue For:
              </label>
              <select
                id="liveDoctorSelect"
                className="form-select doctor-filter-select"
                value={selectedDoctorId}
                onChange={handleDoctorChange}
              >
                {doctors.map((doc) => (
                  <option key={doc.id} value={doc.id}>
                    {doc.name} — {doc.specialization} ({doc.waitingCount} waiting)
                  </option>
                ))}
              </select>
            </div>
          </div>

          {queue && (
            <>
              <div className="grid-3 mb-2">
                <div className="stat-card">
                  <div className="stat-label">Waiting for {queue.doctorName}</div>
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
                      <div style={{ fontSize: '0.82rem', opacity: 0.9 }}>
                        {queue.doctorName} &bull; {queue.specialization}
                      </div>
                      <div className="token-spotlight-number">
                        {queue.currentlyServing.tokenNumber}
                      </div>
                      <StatusBadge status={queue.currentlyServing.status} />
                      <div className="mt-2">{queue.currentlyServing.customerName}</div>
                    </div>
                  ) : (
                    <div className="empty-state">No patient is currently being served.</div>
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
                        {queue.specialization}
                      </p>
                      <p className="mt-1" style={{ color: 'var(--muted)' }}>
                        Estimated wait: ~{queue.waitingQueue[0].estimatedWaitMinutes} min
                      </p>
                    </div>
                  ) : (
                    <div className="empty-state">This doctor&apos;s waiting queue is empty.</div>
                  )}
                </div>
              </div>

              <div className="card mt-3">
                <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>
                  Waiting Line — {queue.doctorName} ({queue.specialization})
                </h2>
                {queue.waitingQueue.length === 0 ? (
                  <div className="empty-state">No patients waiting right now.</div>
                ) : (
                  <div className="table-wrap">
                    <table>
                      <thead>
                        <tr>
                          <th>Position</th>
                          <th>Token #</th>
                          <th>Patient</th>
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
        </>
      )}
    </div>
  );
}
