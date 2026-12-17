import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { queueApi } from '../api/queueApi';
import StatusBadge from '../components/StatusBadge';

/**
 * Token Generation Page:
 * Allows a customer to register their details and receive a unique digital token.
 */
export default function GenerateTokenPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({
    name: '',
    phone: '',
    email: '',
    serviceType: 'General Service',
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [duplicateToken, setDuplicateToken] = useState(null);
  const [createdToken, setCreatedToken] = useState(null);

  const handleChange = (e) => {
    setForm((prev) => ({ ...prev, [e.target.name]: e.target.value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setDuplicateToken(null);

    try {
      const token = await queueApi.generateToken(form);
      localStorage.setItem('smartqueue_active_token', token.tokenNumber);
      setCreatedToken(token);
    } catch (err) {
      setError(err.message);
      if (err.data?.existingTokenNumber) {
        setDuplicateToken(err.data.existingTokenNumber);
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Join the Virtual Queue</h1>
          <p className="page-subtitle">
            Register your details to generate a digital token and monitor your turn remotely.
          </p>
        </div>
        <Link to="/live" className="btn btn-outline">
          View Live Queue
        </Link>
      </div>

      <div className="grid-2">
        <div className="card">
          <h2 style={{ fontSize: '1.15rem', marginBottom: '1rem' }}>Customer Registration</h2>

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

          <form onSubmit={handleSubmit}>
            <div className="form-group">
              <label className="form-label" htmlFor="name">
                Full Name *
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

            <div className="form-group">
              <label className="form-label" htmlFor="serviceType">
                Service Type
              </label>
              <select
                id="serviceType"
                name="serviceType"
                className="form-select"
                value={form.serviceType}
                onChange={handleChange}
              >
                <option value="General Service">General Service</option>
                <option value="Billing & Payments">Billing &amp; Payments</option>
                <option value="Technical Support">Technical Support</option>
                <option value="Consultation">Consultation</option>
              </select>
            </div>

            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? 'Generating Token...' : 'Generate Digital Token'}
            </button>
          </form>
        </div>

        <div className="card">
          {createdToken ? (
            <div>
              <div className="token-spotlight">
                <div style={{ fontSize: '0.85rem', opacity: 0.9 }}>YOUR DIGITAL TOKEN</div>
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
                  onClick={() => setCreatedToken(null)}
                >
                  Register Another Customer
                </button>
              </div>
            </div>
          ) : (
            <div className="empty-state">
              <h3 style={{ marginBottom: '0.5rem', color: 'var(--text)' }}>How SmartQueue Works</h3>
              <p>1. Enter your name and phone number to get a unique digital token.</p>
              <p className="mt-1">2. Wait from anywhere while tracking your live position &amp; ETA.</p>
              <p className="mt-1">
                3. Receive automatic turn alerts when your turn is approaching or called.
              </p>
              <p className="mt-1">
                4. Missed your turn? Request a Smart Rejoin without losing your token history.
              </p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

