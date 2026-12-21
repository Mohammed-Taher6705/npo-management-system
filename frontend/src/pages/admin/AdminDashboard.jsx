import { api } from '../../api'
import { useLoad } from '../../admin/useLoad'

const cards = [
  ['totalUsers', 'Users'],
  ['totalDonors', 'Donors'],
  ['totalVolunteers', 'Volunteers'],
  ['totalBeneficiaries', 'Beneficiaries'],
  ['totalDonations', 'Donations'],
  ['moneyDonations', 'Money donations'],
  ['inKindDonations', 'In-kind donations'],
  ['totalEvents', 'Events'],
  ['totalNeeds', 'Needs'],
  ['openNeeds', 'Open needs'],
  ['fulfilledNeeds', 'Fulfilled needs'],
  ['totalDistributions', 'Distributions'],
]

const loadStats = () => api.get('/facade/dashboard')

// The numbers come from NpoFacade.getDashboardStats() (Facade), one call for the whole page.
export default function AdminDashboard() {
  const { data: stats, error, reload } = useLoad(loadStats)

  return (
    <>
      <h1>Dashboard</h1>
      {error && <p className="notice error" role="alert">Could not load the dashboard: {error.message}</p>}
      {!stats && !error && <p>Loading...</p>}
      {stats && <div className="stat-grid">
        {cards.map(([key, label]) => (
          <div className="stat-card" key={key}>
            <span className="stat-value">{stats[key]}</span>
            <span className="stat-label">{label}</span>
          </div>
        ))}
      </div>}
      <button onClick={reload}>Refresh</button>
    </>
  )
}
