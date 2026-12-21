// Small rules used by the admin pages. Kept out of the components so they can be tested with node --test.

export function isAdmin(user) {
  return Boolean(user) && user.role === 'ADMIN'
}

export function canDeleteUser(admin, user) {
  return admin.id !== user.id
}

// role is 'ALL' or one of the four roles; query matches the name or the email
export function filterUsers(users, role, query) {
  const text = query.trim().toLowerCase()
  return users.filter(user =>
    (role === 'ALL' || user.role === role) &&
    `${user.name} ${user.email}`.toLowerCase().includes(text))
}

export function openNeeds(beneficiary) {
  if (!beneficiary) return []
  return beneficiary.needs.filter(need => need.status === 'OPEN')
}

// the backend only distributes in-kind donations that were received
export function distributableDonations(donations) {
  return donations.filter(d => d.type === 'IN_KIND' && d.status === 'RECEIVED')
}
