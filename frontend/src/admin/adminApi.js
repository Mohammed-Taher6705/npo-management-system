import { request } from '../api'
import { readAdmin } from './session'

// Calls to the admin backend (part 3: Command + Proxy), all in one place.
// That part is not merged yet, so these are the names the pages expect:
//   history: [{ id, executedAt, command, description, executedBy }]
//   logs:    [{ id, date, adminName, action, allowed }]
// The proxy has to know who is calling, so every request carries the admin's id.
function adminRequest(url, options = {}) {
  const admin = readAdmin()
  return request(`/admin${url}`, { ...options, headers: { 'X-User-Id': admin ? admin.id : '' } })
}

export const adminApi = {
  history: () => adminRequest('/history'),            // executed commands, newest first
  undo: () => adminRequest('/undo', { method: 'POST' }), // undo the last command
  logs: () => adminRequest('/logs'),                  // what the proxy logged
}

export { notConnected } from './rules'
