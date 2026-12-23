import { useEffect, useState } from 'react'
import { BrowserRouter, NavLink, Navigate, Route, Routes } from 'react-router-dom'
import HealthPage from './pages/HealthPage'
import UserPage from './pages/UserPage'
import EventPage from './pages/EventPage'
import DonationPage from './pages/DonationPage'
import VolunteerPage from './pages/VolunteerPage'
import BeneficiaryPage from './pages/BeneficiaryPage'
import LookupPage from './pages/LookupPage'
import LoginPage from './pages/LoginPage'
import AdminLayout from './pages/admin/AdminLayout'
import AdminDashboard from './pages/admin/AdminDashboard'
import AdminUsers from './pages/admin/AdminUsers'
import AdminDistributions from './pages/admin/AdminDistributions'
import AdminHistory from './pages/admin/AdminHistory'
import AdminLogs from './pages/admin/AdminLogs'
import { api } from './api'
import { clearAdmin, readAdmin, saveAdmin } from './admin/session'

const pages = [
  ['/health', 'Health', HealthPage],
  ['/users', 'Users', UserPage],
  ['/events', 'Events', EventPage],
  ['/donations', 'Donations', DonationPage],
  ['/volunteers', 'Volunteers', VolunteerPage],
  ['/beneficiaries', 'Beneficiaries', BeneficiaryPage],
  ['/lookups', 'Lookups', LookupPage],
]

// The backend answers these pages only for a logged-in administrator.
const ADMIN_ONLY = ['/events', '/donations', '/volunteers', '/beneficiaries', '/lookups']

export default function App() {
  const [admin, setAdmin] = useState(readAdmin)

  function login(user) {
    saveAdmin(user)
    setAdmin(user)
  }

  function forgetAdmin() {
    clearAdmin()
    setAdmin(null)
  }

  function logout() {
    api.post('/users/logout').catch(() => {})     // ends the backend session too
    forgetAdmin()
  }

  useEffect(() => {
    window.addEventListener('session-ended', forgetAdmin)
    return () => window.removeEventListener('session-ended', forgetAdmin)
  }, [])

  return (
    <BrowserRouter>
      <nav className="nav">
        <strong>NPO System</strong>
        {pages.map(([path, label]) => (
          <NavLink key={path} to={path} end>{label}</NavLink>
        ))}
        {/* the Admin link exists only for a logged-in admin */}
        {admin && <NavLink to="/admin">Admin</NavLink>}
        {admin
          ? <button className="nav-button" onClick={logout}>Log out</button>
          : <NavLink to="/login">Admin login</NavLink>}
      </nav>

      <main className="content">
        <Routes>
          <Route path="/" element={<Navigate to={admin ? '/admin' : '/login'} replace />} />
          {pages.map(([path, , Page]) => (
            <Route key={path} path={path} element={
              ADMIN_ONLY.includes(path) && !admin ? <Navigate to="/login" replace /> : <Page key={admin ? admin.id : 'guest'} admin={admin} />
            } />
          ))}
          {/* a logged-in admin has no use for the login form, so /login goes on to the dashboard */}
          <Route path="/login" element={admin ? <Navigate to="/admin" replace /> : <LoginPage onLogin={login} />} />
          <Route path="/admin" element={<AdminLayout admin={admin} />}>
            <Route index element={<AdminDashboard />} />
            <Route path="users" element={<AdminUsers />} />
            <Route path="distributions" element={<AdminDistributions />} />
            <Route path="history" element={<AdminHistory />} />
            <Route path="logs" element={<AdminLogs />} />
          </Route>
        </Routes>
      </main>
    </BrowserRouter>
  )
}
