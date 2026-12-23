import { request } from '../api'

// Calls to the admin backend (Command + Proxy), all in one place. AdminController answers with:
//   history: [{ id, executedAt, command, description, executedBy }]   newest first
//   logs:    [{ id, date, adminName, action, allowed }]              newest first
// The proxy knows who is calling from the session cookie, which request() already sends.
export const adminApi = {
  history: () => request('/admin/history'),                  // executed commands
  undo: () => request('/admin/undo', { method: 'POST' }),    // answers with the history entry it undid
  logs: () => request('/admin/logs'),                        // what the proxy logged
}

export { notConnected } from './rules'
