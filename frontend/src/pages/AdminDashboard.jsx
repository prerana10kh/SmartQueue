import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Admin Dashboard:
 * Enables staff to add doctors (name + specialization) and manage each doctor's
 * independent queue (call next, complete, mark no-show/skip, and adjust service duration).
 */
export default function AdminDashboard() {
  const [doctors, setDoctors] = useState([]);
  const [selectedDoctorId, setSelectedDoctorId] = useState('');
  const selectedDoctorIdRef = useRef('');
  const [dashboard, setDashboard] = useState(null);

  const [doctorForm, setDoctorForm] = useState({ name: '', specialization: '' });
  const [durationInput, setDurationInput] = useState(5);
  const [activeTab, setActiveTab] = useState('waiting');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);
  const [error, setError] = useState(null);

  const loadDashboard = useCallback(async (syncDuration = false, doctorIdOverride = null) => {
    try {
      const doctorList = await queueApi.getAdminDoctors();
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
        const data = await queueApi.getAdminDashboard(targetId);
        setDashboard(data);
        if (syncDuration) {
          setDurationInput(data.averageServiceMinutes);
        }
      } else {
        setDashboard(null);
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

  const runAction = async (fn, successMsg, doctorIdToKeep = selectedDoctorIdRef.current, syncDuration = false) => {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      await fn();
      setMessage(successMsg);
      await loadDashboard(syncDuration, doctorIdToKeep);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleSelectDoctor = (id) => {
    selectedDoctorIdRef.current = id;
    setSelectedDoctorId(id);
    loadDashboard(false, id);
  };

  const handleAddDoctor = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const created = await queueApi.addDoctor({
        name: doctorForm.name.trim(),
        specialization: doctorForm.specialization.trim(),
      });
      setDoctorForm({ name: '', specialization: '' });
      const newId = String(created.id);
      selectedDoctorIdRef.current = newId;
      setSelectedDoctorId(newId);
      setMessage(`Added ${created.name} (${created.specialization}).`);
      await loadDashboard(doctors.length === 0, newId);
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
      () => queueApi.updateServiceDuration(mins, selectedDoctorIdRef.current || null),
      `Average service duration updated to ${mins} min and all doctors' waiting times recalculated.`,
      selectedDoctorIdRef.current,
      true
    );
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Admin Dashboard</h1>
          <p className="page-subtitle">
            Add doctors and manage each doctor&apos;s independent virtual queue.
          </p>
        </div>
        {dashboard && (
          <button
            type="button"
            className="btn btn-primary"
            disabled={
              busy ||
              !selectedDoctorId ||
              dashboard.totalWaiting === 0 ||
              !!dashboard.currentlyServing
            }
            onClick={() =>
              runAction(
                () => queueApi.callNextCustomer(selectedDoctorId),
                `Next patient called for ${dashboard.doctorName}.`
              )
            }
          >
            Call Next ({dashboard.doctorName})
          </button>
        )}
      </div>

      {error && <div className="alert alert-DANGER">{error}</div>}
      {message && <div className="alert alert-SUCCESS">{message}</div>}

      {/* Add Doctor & Select Active Doctor Queue */}
      <div className="grid-2 mb-2">
        <div className="card">
          <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>Add New Doctor</h2>
          <form onSubmit={handleAddDoctor}>
            <div className="form-group">
              <label className="form-label" htmlFor="docName">
                Doctor Name *
              </label>
              <input
                id="docName"
                type="text"
                className="form-input"
                placeholder="e.g. Dr. Meera Nair"
                value={doctorForm.name}
                onChange={(e) => setDoctorForm((p) => ({ ...p, name: e.target.value }))}
                required
                minLength={2}
              />
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="docSpec">
                Specialization *
              </label>
              <input
                id="docSpec"
                type="text"
                className="form-input"
                placeholder="e.g. Cardiology"
                value={doctorForm.specialization}
                onChange={(e) => setDoctorForm((p) => ({ ...p, specialization: e.target.value }))}
                required
                minLength={2}
              />
            </div>

            <button type="submit" className="btn btn-primary" disabled={busy}>
              + Add Doctor
            </button>
          </form>
        </div>

        <div className="card">
          <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>
            Select Doctor Queue ({doctors.length} Doctors)
          </h2>
          {doctors.length === 0 ? (
            <div className="empty-state">
              No doctors added yet. Use the form on the left to add your first doctor.
            </div>
          ) : (
            <>
              <div className="form-group">
                <label className="form-label" htmlFor="adminDoctorSelect">
                  Active Queue
                </label>
                <select
                  id="adminDoctorSelect"
                  className="form-select"
                  value={selectedDoctorId}
                  onChange={(e) => handleSelectDoctor(e.target.value)}
                >
                  {doctors.map((doc) => (
                    <option key={doc.id} value={doc.id}>
                      {doc.name} ({doc.specialization}) — {doc.waitingCount} waiting
                      {doc.currentlyServingToken ? ` • Serving ${doc.currentlyServingToken}` : ''}
                    </option>
                  ))}
                </select>
              </div>

              <div className="table-wrap" style={{ maxHeight: '170px', overflowY: 'auto' }}>
                <table>
                  <thead>
                    <tr>
                      <th>Doctor</th>
                      <th>Specialization</th>
                      <th>Serving</th>
                      <th>Waiting</th>
                    </tr>
                  </thead>
                  <tbody>
                    {doctors.map((doc) => (
                      <tr
                        key={doc.id}
                        className={String(doc.id) === selectedDoctorId ? 'row-selected' : ''}
                        style={{ cursor: 'pointer' }}
                        onClick={() => handleSelectDoctor(String(doc.id))}
                      >
                        <td>
                          <strong>{doc.name}</strong>
                        </td>
                        <td>{doc.specialization}</td>
                        <td>{doc.currentlyServingToken || '—'}</td>
                        <td>{doc.waitingCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </div>
      </div>

      {dashboard && (
        <>
          <div className="grid-2 mb-2">
            {/* Currently Serving Control Card */}
            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>
                Currently Serving — {dashboard.doctorName}
              </h2>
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
                        {dashboard.doctorName} ({dashboard.specialization})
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
                  No patient currently with {dashboard.doctorName}. Click{' '}
                  <strong>Call Next</strong> when ready.
                </div>
              )}
            </div>

            {/* Dynamic Wait-Time Settings Card */}
            <div className="card">
              <h2 style={{ fontSize: '1.1rem', marginBottom: '0.9rem' }}>
                Dynamic Wait-Time Prediction
              </h2>
              <p style={{ color: 'var(--muted)', fontSize: '0.9rem', marginBottom: '1rem' }}>
                Average service duration:{' '}
                <strong>{dashboard.averageServiceMinutes} minutes</strong>. Changing this
                automatically recalculates waiting times for all doctors.
              </p>

              <form onSubmit={handleUpdateDuration} className="flex-row duration-form">
                <input
                  type="number"
                  min={1}
                  max={120}
                  className="form-input duration-input"
                  aria-label="Average service duration in minutes"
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

          {/* Doctor-Specific Queue Tabs */}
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
                  <div className="empty-state">
                    No waiting patients for {dashboard.doctorName}.
                  </div>
                ) : (
                  <table>
                    <thead>
                      <tr>
                        <th>Pos</th>
                        <th>Token</th>
                        <th>Patient</th>
                        <th>Phone</th>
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
                  <div className="empty-state">No skipped tokens for {dashboard.doctorName}.</div>
                ) : (
                  <table>
                    <thead>
                      <tr>
                        <th>Token</th>
                        <th>Patient</th>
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
                  <div className="empty-state">
                    No completed tokens yet for {dashboard.doctorName}.
                  </div>
                ) : (
                  <table>
                    <thead>
                      <tr>
                        <th>Token</th>
                        <th>Patient</th>
                        <th>Phone</th>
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
