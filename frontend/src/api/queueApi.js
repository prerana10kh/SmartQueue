const API_BASE = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '');

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
    ...options,
  });

  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const error = new Error(data.message || 'Something went wrong');
    error.status = response.status;
    error.data = data;
    throw error;
  }
  return data;
}

export const queueApi = {
  // Doctor & Specialization endpoints
  getSpecializations: () => request('/queue/specializations'),

  getDoctors: (specialization = '') =>
    request(
      specialization
        ? `/queue/doctors?specialization=${encodeURIComponent(specialization)}`
        : '/queue/doctors'
    ),

  // Patient & Public Queue endpoints
  generateToken: (payload) =>
    request('/queue/tokens', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getTokenByNumber: (tokenNumber) =>
    request(`/queue/tokens/${encodeURIComponent(tokenNumber)}`),

  getTokenByPhone: (phone) =>
    request(`/queue/tokens/by-phone?phone=${encodeURIComponent(phone)}`),

  rejoinQueue: (tokenNumber) =>
    request(`/queue/tokens/${encodeURIComponent(tokenNumber)}/rejoin`, {
      method: 'POST',
    }),

  getLiveStatus: (doctorId) =>
    request(doctorId ? `/queue/status?doctorId=${encodeURIComponent(doctorId)}` : '/queue/status'),

  getHistory: (tokenNumber = '') =>
    request(
      tokenNumber
        ? `/queue/history?tokenNumber=${encodeURIComponent(tokenNumber)}`
        : '/queue/history'
    ),

  // Admin endpoints
  addDoctor: (payload) =>
    request('/admin/doctors', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getAdminDoctors: () => request('/admin/doctors'),

  getAdminDashboard: (doctorId) =>
    request(
      doctorId ? `/admin/dashboard?doctorId=${encodeURIComponent(doctorId)}` : '/admin/dashboard'
    ),

  callNextCustomer: (doctorId) =>
    request(`/admin/call-next?doctorId=${encodeURIComponent(doctorId)}`, {
      method: 'POST',
    }),

  completeToken: (tokenNumber) =>
    request(`/admin/tokens/${encodeURIComponent(tokenNumber)}/complete`, {
      method: 'POST',
    }),

  skipToken: (tokenNumber) =>
    request(`/admin/tokens/${encodeURIComponent(tokenNumber)}/skip`, {
      method: 'POST',
    }),

  updateServiceDuration: (averageServiceMinutes, doctorId) =>
    request(
      doctorId
        ? `/admin/settings/service-duration?doctorId=${encodeURIComponent(doctorId)}`
        : '/admin/settings/service-duration',
      {
        method: 'PUT',
        body: JSON.stringify({ averageServiceMinutes }),
      }
    ),
};
