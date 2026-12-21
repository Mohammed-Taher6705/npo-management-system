import { useState } from 'react'
import { BrowserRouter, NavLink, Route, Routes } from 'react-router-dom'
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

export default function App() {
  const [admin, setAdmin] = useState(readAdmin)

  function login(user) {
    saveAdmin(user)
    setAdmin(user)
  }

  function logout() {
    clearAdmin()
    setAdmin(null)
  }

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
          <Route path="/" element={<LookupPage />} />
          {pages.map(([path, , Page]) => (
            <Route key={path} path={path} element={<Page />} />
          ))}
          <Route path="/login" element={<LoginPage onLogin={login} />} />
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
