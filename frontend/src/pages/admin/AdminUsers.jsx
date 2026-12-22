import { useState } from 'react'
import { useOutletContext } from 'react-router-dom'
import { api } from '../../api'
import { useLoad } from '../../admin/useLoad'
import { canDeleteUser, deletePath, filterUsers } from '../../admin/rules'

const ROLES = ['ALL', 'ADMIN', 'DONOR', 'VOLUNTEER', 'BENEFICIARY']
const loadUsers = () => api.get('/users')

export default function AdminUsers() {
  const admin = useOutletContext()
  const { data: users, error, reload } = useLoad(loadUsers)
  const [role, setRole] = useState('ALL')
  const [query, setQuery] = useState('')
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  async function remove(user) {
    if (!window.confirm(`Delete ${user.name} (${user.role})?`)) return
    setBusy(true)
    setMessage(null)
    try {
      await api.del(deletePath(user))
      setMessage({ text: `${user.name} was deleted.` })
      reload()
    } catch (e) {
      setMessage({ error: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }

  const visible = users ? filterUsers(users, role, query) : []
  return (
    <>
      <h1>User management</h1>
      {error && <p className="notice error" role="alert">Could not load users: {error.message}</p>}
      {message && <p className={`notice ${message.error ? 'error' : 'success'}`} role="status">{message.text}</p>}
      <div className="lookup-types" role="group" aria-label="Role">
        {ROLES.map(r => <button key={r} aria-pressed={role === r} onClick={() => setRole(r)}>{r === 'ALL' ? 'All' : r}</button>)}
      </div>
      <div className="lookup-toolbar">
        <label>Search by name or email<input type="search" value={query} onChange={e => setQuery(e.target.value)} /></label>
        <button onClick={reload}>Refresh</button>
      </div>
      <div className="lookup-table">
        <table>
          <caption>{users ? `${visible.length} of ${users.length} users` : 'Loading users...'}</caption>
          <thead><tr><th>Name</th><th>Role</th><th>Email</th><th>Phone</th><th>Channel</th><th>Actions</th></tr></thead>
          <tbody>
            {visible.map(user => <tr key={user.id}>
              <td>{user.name}</td><td>{user.role}</td><td>{user.email}</td><td>{user.phone}</td><td>{user.preferredChannel}</td>
              <td>{canDeleteUser(admin, user)
                ? <button className="danger" disabled={busy} onClick={() => remove(user)}>Delete</button>
                : <span className="muted">You</span>}</td>
            </tr>)}
            {users && !visible.length && <tr><td colSpan={6}>No users match.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  )
}
