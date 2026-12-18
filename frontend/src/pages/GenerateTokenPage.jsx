import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Token Generation Page:
 * Allows a patient to choose a specialization, view doctors in that specialization,
 * select a doctor, and generate a doctor-specific digital token.
 */
export default function GenerateTokenPage() {
  const navigate = useNavigate();
  const [specializations, setSpecializations] = useState([]);
  const [selectedSpec, setSelectedSpec] = useState('');
  const [doctors, setDoctors] = useState([]);

  const [form, setForm] = useState({
    doctorId: '',
    name: '',
    phone: '',
    email: '',
  });
  const [loading, setLoading] = useState(false);
  const [loadingDoctors, setLoadingDoctors] = useState(true);
  const [error, setError] = useState(null);
  const [duplicateToken, setDuplicateToken] = useState(null);
  const [createdToken, setCreatedToken] = useState(null);

  useEffect(() => {
    async function loadSpecializations() {
      try {
        const specs = await queueApi.getSpecializations();
        setSpecializations(specs);
        if (specs.length > 0) {
          setSelectedSpec(specs[0]);
        } else {
          setLoadingDoctors(false);
        }
      } catch (err) {
        setError(err.message);
        setLoadingDoctors(false);
      }
    }
    loadSpecializations();
  }, []);

  useEffect(() => {
    if (!selectedSpec) return;

    async function loadDoctorsForSpec() {
      setLoadingDoctors(true);
      try {
        const list = await queueApi.getDoctors(selectedSpec);
        setDoctors(list);
        setForm((prev) => ({
          ...prev,
          doctorId: list.length > 0 ? String(list[0].id) : '',
        }));
      } catch (err) {
        setError(err.message);
      } finally {
        setLoadingDoctors(false);
      }
    }
    loadDoctorsForSpec();
  }, [selectedSpec]);

  const handleChange = (e) => {
    setError(null);
    setDuplicateToken(null);
    setForm((prev) => ({ ...prev, [e.target.name]: e.target.value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!form.doctorId) {
      setError('Please select a doctor first.');
      return;
    }

    setLoading(true);
    setError(null);
    setDuplicateToken(null);

    try {
      const token = await queueApi.generateToken({
        doctorId: Number(form.doctorId),
        name: form.name.trim(),
        phone: form.phone.trim(),
        email: form.email.trim() || null,
      });
      localStorage.setItem('smartqueue_active_token', token.tokenNumber);
      setCreatedToken(token);
      // Refresh doctors list so waiting count reflects new token
      const updatedDoctors = await queueApi.getDoctors(selectedSpec);
      setDoctors(updatedDoctors);
    } catch (err) {
      setError(err.message);
      if (err.data?.existingTokenNumber) {
        setDuplicateToken(err.data.existingTokenNumber);
      }
    } finally {
      setLoading(false);
    }
  };

  const handleResetForNextPatient = () => {
    setCreatedToken(null);
    setError(null);
    setDuplicateToken(null);
    setForm((prev) => ({
      ...prev,
      name: '',
      phone: '',
      email: '',
    }));
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Join a Doctor&apos;s Queue</h1>
          <p className="page-subtitle">
            Choose a specialization, select your doctor, and generate a digital token.
          </p>
        </div>
        <Link to="/live" className="btn btn-outline">
          View Live Queue
        </Link>
      </div>

      <div className="grid-2">
        <div className="card">
          <h2 style={{ fontSize: '1.15rem', marginBottom: '1rem' }}>
            Patient Registration &amp; Doctor Selection
          </h2>

          {error && (
            <div className="alert alert-DANGER">
              <div>{error}</div>
              {duplicateToken && (
                <button
                  type="button"
                  className="btn btn-outline btn-sm mt-1"
                  onClick={() => {
                    localStorage.setItem('smartqueue_active_token', duplicateToken);
                    navigate(`/?token=${encodeURIComponent(duplicateToken)}`);
                  }}
                >
                  Open My Active Token ({duplicateToken})
                </button>
              )}
            </div>
          )}

          {!loadingDoctors && specializations.length === 0 ? (
            <div className="alert alert-WARNING">
              No doctors have been added yet. Please add a doctor from the{' '}
              <Link to="/admin">Admin Dashboard</Link> first.
            </div>
          ) : (
            <form onSubmit={handleSubmit}>
              <div className="form-group">
                <label className="form-label" htmlFor="specialization">
                  1. Select Specialization *
                </label>
                <select
                  id="specialization"
                  className="form-select"
                  value={selectedSpec}
                  onChange={(e) => {
                    setError(null);
                    setDuplicateToken(null);
                    setSelectedSpec(e.target.value);
                  }}
                  required
                >
                  {specializations.map((spec) => (
                    <option key={spec} value={spec}>
                      {spec}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="doctorId">
                  2. Select Doctor ({selectedSpec || '—'}) *
                </label>
                {loadingDoctors ? (
                  <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>Loading doctors...</p>
                ) : (
                  <select
                    id="doctorId"
                    name="doctorId"
                    className="form-select"
                    value={form.doctorId}
                    onChange={handleChange}
                    required
                  >
                    {doctors.map((doc) => (
                      <option key={doc.id} value={doc.id}>
                        {doc.name} ({doc.waitingCount} waiting
                        {doc.currentlyServingToken ? ` • Serving ${doc.currentlyServingToken}` : ''})
                      </option>
                    ))}
                  </select>
                )}
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="name">
                  Patient Full Name *
                </label>
                <input
                  id="name"
                  name="name"
                  type="text"
                  className="form-input"
                  placeholder="e.g. Aarav Sharma"
                  value={form.name}
                  onChange={handleChange}
                  required
                  minLength={2}
                />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="phone">
                  Phone Number *
                </label>
                <input
                  id="phone"
                  name="phone"
                  type="tel"
                  className="form-input"
                  placeholder="e.g. 9876543210"
                  value={form.phone}
                  onChange={handleChange}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="email">
                  Email Address (Optional)
                </label>
                <input
                  id="email"
                  name="email"
                  type="email"
                  className="form-input"
                  placeholder="e.g. aarav@example.com"
                  value={form.email}
                  onChange={handleChange}
                />
              </div>

              <button
                type="submit"
                className="btn btn-primary"
                disabled={loading || loadingDoctors || !form.doctorId}
              >
                {loading ? 'Generating Token...' : 'Generate Doctor Token'}
              </button>
            </form>
          )}
        </div>

        <div className="card">
          {createdToken ? (
            <div>
              <div className="token-spotlight">
                <div style={{ fontSize: '0.85rem', opacity: 0.9 }}>
                  {createdToken.doctorName} &bull; {createdToken.specialization}
                </div>
                <div className="token-spotlight-number">{createdToken.tokenNumber}</div>
                <StatusBadge status={createdToken.status} />
              </div>

              <div className="grid-3 mt-2">
                <div className="stat-card">
                  <div className="stat-label">Queue Position</div>
                  <div className="stat-value">#{createdToken.queuePosition}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">People Ahead</div>
                  <div className="stat-value">{createdToken.peopleAhead}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Est. Wait Time</div>
                  <div className="stat-value">{createdToken.estimatedWaitMinutes}m</div>
                </div>
              </div>

              <div className="flex-row mt-3">
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => navigate(`/?token=${encodeURIComponent(createdToken.tokenNumber)}`)}
                >
                  Track Live on Customer Dashboard
                </button>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={handleResetForNextPatient}
                >
                  Register Another Patient
                </button>
              </div>
            </div>
          ) : (
            <div className="empty-state">
              <h3 style={{ marginBottom: '0.5rem', color: 'var(--text)' }}>
                Doctor-Wise Queue Flow
              </h3>
              <p>1. Select the medical specialization you need.</p>
              <p className="mt-1">2. Choose a doctor from that specialization.</p>
              <p className="mt-1">
                3. Receive a unique token numbered specifically for that doctor&apos;s queue.
              </p>
              <p className="mt-1">
                4. Track your live position, wait time, and turn notifications remotely.
              </p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
