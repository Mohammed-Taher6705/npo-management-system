// Seed data for a demo. It only uses the REST API, so the backend must be running:
//   node seed/seed.mjs            (backend on http://localhost:8080)
//   node seed/seed.mjs http://localhost:8080/api
// Running it twice is safe: it stops if an admin already exists.
// If a run stops halfway, drop the npo database and run it again.

const API = (process.argv[2] || 'http://localhost:8080/api').replace(/\/$/, '')
const PASSWORD = 'demo1234'

let cookie = ''   // the admin's session, sent back with every call like a browser does

async function call(method, url, body) {
  const res = await fetch(API + url, {
    method,
    headers: { 'Content-Type': 'application/json', Cookie: cookie },
    body: body ? JSON.stringify(body) : undefined,
  })
  const newCookie = res.headers.getSetCookie().at(-1)
  if (newCookie) cookie = newCookie.split(';')[0]
  const text = await res.text()
  if (!res.ok) throw new Error(`${method} ${url} -> ${res.status} ${text}`)
  return text ? JSON.parse(text) : null
}
const post = (url, body) => call('POST', url, body)
const put = (url, body) => call('PUT', url, body)
const get = url => call('GET', url)
const health = () => get('/health')

function user(role, name, email, extra) {
  return post('/users/register', { role, name, email, phone: '01000000000', password: PASSWORD, preferredChannel: 'EMAIL', ...extra })
}

await health().catch(() => {
  console.error(`Cannot reach the backend at ${API}. Start it first.`)
  process.exit(1)
})

// The admin comes first: donations and urgent needs notify every admin, and only an
// empty system lets an admin register without being logged in.
const admin = await user('ADMIN', 'Sara Admin', 'admin@npo.org').catch(e => {
  console.log(`Nothing was added: this database already has an administrator. (${e.message})`)
  console.log('For demo data, drop the npo database and run this again.')
  process.exit(0)
})

// assigning a task, distributing and the reports are only for a logged-in admin
await post('/users/login', { role: 'ADMIN', email: 'admin@npo.org', password: PASSWORD })

// lookup tables
const firstAid = await post('/lookups/skills', { name: 'First aid', level: 'Intermediate' })
await post('/lookups/skills', { name: 'Teaching', level: 'Advanced' })
const foodBox = await post('/lookups/item-categories', { name: 'Food box', unit: 'box' })
const blanket = await post('/lookups/item-categories', { name: 'Blanket', unit: 'piece' })
const food = await post('/lookups/need-categories', { name: 'Food', description: 'Monthly food supplies' })
const winter = await post('/lookups/need-categories', { name: 'Winter clothing', description: 'Blankets and warm clothes' })

// users
const omar = await user('DONOR', 'Omar Hassan', 'omar@mail.com', { donorType: 'INDIVIDUAL' })
const nile = await user('DONOR', 'Nile Foods Co', 'nile@mail.com', { donorType: 'CORPORATE' })
const laila = await user('VOLUNTEER', 'Laila Samir', 'laila@mail.com', { availability: 'Weekends' })
const karim = await user('VOLUNTEER', 'Karim Adel', 'karim@mail.com', { availability: 'Evenings' })
const mona = await user('BENEFICIARY', 'Mona Ali', 'mona@mail.com', { address: '12 Tahrir St, Cairo', familySize: 5 })
const hany = await user('BENEFICIARY', 'Hany Fathy', 'hany@mail.com', { address: '7 Port Said St, Giza', familySize: 3 })

// events: one with registrations (Decorator tickets), one small one to show the waiting list
const gala = await post('/events', { title: 'Charity gala', eventType: 'FUNDRAISER', date: '2027-02-15', location: 'Cairo', capacity: 50 })
await post(`/events/${gala.id}/register`, { userId: omar.id, vip: true, mealType: 'Vegetarian' })
await post(`/events/${gala.id}/register`, { userId: laila.id, vip: false, mealType: '' })
const workshop = await post('/events', { title: 'First aid workshop', eventType: 'WORKSHOP', date: '2027-03-01', location: 'Giza', capacity: 1 })
await post(`/events/${workshop.id}/register`, { userId: karim.id, vip: false, mealType: '' })
await post(`/events/${workshop.id}/register`, { userId: laila.id, vip: false, mealType: '' })   // joins the waiting list

// donations: money through two payment methods, and in-kind stock
await post('/donations', { type: 'money', donorId: omar.id, amount: 1500, currency: 'EGP', paymentMethod: 'cash', receivedBy: 'Sara Admin' })
await post('/donations', { type: 'money', donorId: nile.id, amount: 20000, currency: 'EGP', paymentMethod: 'gateway', accountEmail: 'finance@nilefoods.com' })
const boxes = await post('/donations', { type: 'in-kind', donorId: nile.id, itemName: 'Food box', quantity: 40, estimatedValue: 12000, categoryId: foodBox.id })
await put(`/donations/${boxes.id}`, { status: 'RECEIVED' })
const blankets = await post('/donations', { type: 'in-kind', donorId: omar.id, itemName: 'Blanket', quantity: 10, estimatedValue: 2500, categoryId: blanket.id })
await put(`/donations/${blankets.id}`, { status: 'RECEIVED' })

// needs: a HIGH one alerts every admin (Observer)
// adding a need returns the beneficiary with all of their needs
const monaWithNeed = await post(`/beneficiaries/${mona.id}/needs`, { categoryId: food.id, priority: 'HIGH' })
const monaFoodNeed = monaWithNeed.needs[0]
await post(`/beneficiaries/${mona.id}/needs`, { categoryId: winter.id, priority: 'MEDIUM' })
await post(`/beneficiaries/${hany.id}/needs`, { categoryId: food.id, priority: 'LOW' })

// volunteer work: the second task belongs to an event and needs a skill only Laila has
await post(`/tasks/skills/${laila.id}`, { skillId: firstAid.id })
const packing = await post('/tasks', { title: 'Pack food boxes', date: '2027-01-10', location: 'Warehouse' })
await post(`/tasks/${packing.id}/assign`, { volunteerId: laila.id })
await post('/tasks', { title: 'First aid desk', date: '2027-03-01', location: 'Giza', eventId: workshop.id, skillId: firstAid.id })
await post('/tasks/hours', { volunteerId: laila.id, taskId: packing.id, hours: 4 })

// one distribution, so the impact report is not empty
await post('/distributions', { beneficiaryId: mona.id, needId: monaFoodNeed.id, donationId: boxes.id, quantity: 5 })

const stats = await get('/facade/dashboard')
const impact = await get('/facade/impact')
console.log('Seed data added.')
console.log('Dashboard:', JSON.stringify(stats))
console.log('Impact:', JSON.stringify(impact))
console.log(`Admin login: admin@npo.org / ${PASSWORD}  (id ${admin.id})`)
