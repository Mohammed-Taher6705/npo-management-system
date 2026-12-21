import { NavLink, Navigate, Outlet } from 'react-router-dom'

const tabs = [
  ['/admin', 'Dashboard'],
  ['/admin/users', 'Users'],
  ['/admin/distributions', 'Distributions'],
  ['/admin/history', 'Command history'],
  ['/admin/logs', 'Admin logs'],
]

// Frame around every admin page. Anyone who is not a logged-in admin is sent to the login page.
export default function AdminLayout({ admin }) {
  if (!admin) return <Navigate to="/login" replace />

  return (
    <section className="lookup-page admin-page">
      <p className="eyebrow">Admin panel</p>
      <p className="muted">Signed in as {admin.name} ({admin.email})</p>
      <div className="admin-tabs">
        {tabs.map(([path, label]) => <NavLink key={path} to={path} end>{label}</NavLink>)}
      </div>
      <Outlet context={admin} />
    </section>
  )
}
