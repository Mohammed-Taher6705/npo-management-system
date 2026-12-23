import { useState } from 'react'
import { adminApi, notConnected } from '../../admin/adminApi'
import { useLoad } from '../../admin/useLoad'
import NotConnected from './NotConnected'

// Command pattern view: lists the admin commands the backend executed; Undo reverses the last one.
export default function AdminHistory() {
  const { data: history, error, reload } = useLoad(adminApi.history)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  async function undo() {
    setBusy(true)
    setMessage(null)
    try {
      const undone = await adminApi.undo()
      setMessage({ text: `Undone: ${undone.description}` })
    } catch (e) {
      setMessage({ error: true, text: e.message })
    } finally {
      reload()           // a command whose undo failed leaves the history too
      setBusy(false)
    }
  }

  if (error && notConnected(error)) return <NotConnected title="Command history" needs="GET /api/admin/history and POST /api/admin/undo" />

  return (
    <>
      <h1>Command history</h1>
      {error && <p className="notice error" role="alert">Could not load the history: {error.message}</p>}
      {message && <p className={`notice ${message.error ? 'error' : 'success'}`} role="status">{message.text}</p>}
      <div className="lookup-toolbar">
        <button className="primary" disabled={busy || !history || !history.length} onClick={undo}>Undo last command</button>
        <button onClick={reload}>Refresh</button>
      </div>
      <div className="lookup-table">
        <table>
          <caption>Executed commands, newest first</caption>
          <thead><tr><th>Time</th><th>Command</th><th>Details</th><th>By</th></tr></thead>
          <tbody>
            {history && history.map(item => <tr key={item.id}>
              <td>{new Date(item.executedAt).toLocaleString()}</td><td>{item.command}</td><td>{item.description}</td><td>{item.executedBy}</td>
            </tr>)}
            {history && !history.length && <tr><td colSpan={4}>No commands have been executed yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  )
}
