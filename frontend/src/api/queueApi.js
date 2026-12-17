const API_BASE = '/api';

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
  // Customer & Public endpoints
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

  getLiveStatus: () => request('/queue/status'),

  getHistory: (tokenNumber = '') =>
    request(
      tokenNumber
        ? `/queue/history?tokenNumber=${encodeURIComponent(tokenNumber)}`
        : '/queue/history'
    ),

  // Admin endpoints
  getAdminDashboard: () => request('/admin/dashboard'),

  callNextCustomer: () =>
    request('/admin/call-next', {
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

  updateServiceDuration: (averageServiceMinutes) =>
    request('/admin/settings/service-duration', {
      method: 'PUT',
      body: JSON.stringify({ averageServiceMinutes }),
    }),
};

