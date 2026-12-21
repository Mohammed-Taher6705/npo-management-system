import { adminApi, notConnected } from '../../admin/adminApi'
import { useLoad } from '../../admin/useLoad'
import NotConnected from './NotConnected'

// Proxy pattern view: the admin proxy checks the role and logs every attempt; this page lists that log.
export default function AdminLogs() {
  const { data: logs, error, reload } = useLoad(adminApi.logs)

  if (error && notConnected(error)) return <NotConnected title="Admin logs" needs="GET /api/admin/logs" />

  return (
    <>
      <h1>Admin logs</h1>
      {error && <p className="notice error" role="alert">Could not load the logs: {error.message}</p>}
      <div className="lookup-toolbar"><button onClick={reload}>Refresh</button></div>
      <div className="lookup-table">
        <table>
          <caption>Every admin action that went through the proxy</caption>
          <thead><tr><th>Time</th><th>Admin</th><th>Action</th><th>Result</th></tr></thead>
          <tbody>
            {logs && logs.map(log => <tr key={log.id}>
              <td>{new Date(log.date).toLocaleString()}</td><td>{log.adminName}</td><td>{log.action}</td>
              <td>{log.allowed ? 'Allowed' : 'Denied'}</td>
            </tr>)}
            {logs && !logs.length && <tr><td colSpan={4}>Nothing has been logged yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  )
}
