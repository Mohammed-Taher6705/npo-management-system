import { request } from '../api'
import { readAdmin } from './session'

// Calls to the admin backend (Command + Proxy), all in one place.
// AdminServiceProxy has to know who is calling, so every request carries the admin's id.
function adminRequest(url, options = {}) {
  const admin = readAdmin()
  return request(`/admin${url}`, { ...options, headers: { 'X-User-Id': admin ? admin.id : '' } })
}

export const adminApi = {
  history: () => adminRequest('/history'),            // executed commands, newest first
  undo: () => adminRequest('/undo', { method: 'POST' }), // undo the last command
  logs: () => adminRequest('/logs'),                  // what the proxy wrote to admin_logs
}

// Spring answers 404 while the admin endpoints are not part of the running backend
export function notConnected(error) {
  return error.status === 404
}
