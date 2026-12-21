import { useEffect, useState } from 'react'
import { api } from '../../api'
import { useLoad } from '../../admin/useLoad'
import { distributableDonations, openNeeds } from '../../admin/rules'

const impactRows = [
  ['fulfillmentRate', 'Needs fulfilled', value => `${value}%`],
  ['fulfilledNeeds', 'Fulfilled needs'],
  ['openNeeds', 'Open needs'],
  ['totalItemsDistributed', 'Items given out'],
  ['totalDistributions', 'Distributions'],
  ['familiesServed', 'Families served'],
]

function loadAll() {
  return Promise.all([
    api.get('/facade/impact'),
    api.get('/distributions'),
    api.get('/beneficiaries'),
    api.get('/donations'),
  ]).then(([impact, distributions, beneficiaries, donations]) => ({ impact, distributions, beneficiaries, donations }))
}

// Resource distribution (DistributionController) with the impact report from NpoFacade.getImpactReport().
export default function AdminDistributions() {
  const { data, error, reload } = useLoad(loadAll)
  const [form, setForm] = useState({ beneficiaryId: '', needId: '', donationId: '', quantity: 1 })
  const [available, setAvailable] = useState(null)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)

  // show how much of the chosen donation is still in stock
  useEffect(() => {
    if (!form.donationId) return
    let active = true
    api.get(`/distributions/available/${form.donationId}`)
      .then(result => { if (active) setAvailable(result.availableQuantity) })
      .catch(() => { if (active) setAvailable(null) })
    return () => { active = false }
  }, [form.donationId, data])

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setMessage(null)
    try {
      await api.post('/distributions', { ...form, quantity: Number(form.quantity) })
      setMessage({ text: 'Distribution saved. The need is now fulfilled.' })
      setForm({ beneficiaryId: '', needId: '', donationId: '', quantity: 1 })
      reload()
    } catch (e) {
      setMessage({ error: true, text: e.message })
    } finally {
      setBusy(false)
    }
  }

  if (error) return <p className="notice error" role="alert">Could not load distributions: {error.message}</p>
  if (!data) return <p>Loading...</p>

  const { impact, distributions, beneficiaries, donations } = data
  const beneficiary = beneficiaries.find(b => b.id === form.beneficiaryId)
  const needs = openNeeds(beneficiary)
  const stock = distributableDonations(donations)
  const nameOf = id => beneficiaries.find(b => b.id === id)?.name || id

  return (
    <>
      <h1>Distributions</h1>
      <h2>Impact report</h2>
      <div className="stat-grid">
        {impactRows.map(([key, label, format]) => (
          <div className="stat-card" key={key}>
            <span className="stat-value">{format ? format(impact[key]) : impact[key]}</span>
            <span className="stat-label">{label}</span>
          </div>
        ))}
      </div>

      {message && <p className={`notice ${message.error ? 'error' : 'success'}`} role="status">{message.text}</p>}
      <form className="lookup-form" onSubmit={submit}>
        <h2>Give a resource to a beneficiary</h2>
        <fieldset disabled={busy}>
          <label>Beneficiary
            <select required value={form.beneficiaryId} onChange={e => setForm({ ...form, beneficiaryId: e.target.value, needId: '' })}>
              <option value="">Choose a beneficiary</option>
              {beneficiaries.map(b => <option key={b.id} value={b.id}>{b.name} (family of {b.familySize})</option>)}
            </select>
          </label>
          <label>Open need
            <select required value={form.needId} onChange={e => setForm({ ...form, needId: e.target.value })}>
              <option value="">{beneficiary ? (needs.length ? 'Choose a need' : 'No open needs') : 'Choose a beneficiary first'}</option>
              {needs.map(n => <option key={n.id} value={n.id}>{n.category} ({n.priority})</option>)}
            </select>
          </label>
          <label>Received in-kind donation
            <select required value={form.donationId} onChange={e => { setAvailable(null); setForm({ ...form, donationId: e.target.value }) }}>
              <option value="">{stock.length ? 'Choose a donation' : 'No received in-kind donations'}</option>
              {stock.map(d => <option key={d.id} value={d.id}>{d.itemName} (donated: {d.quantity})</option>)}
            </select>
          </label>
          {form.donationId && available !== null && <p className="muted">Still in stock: {available}</p>}
          <label>Quantity<input type="number" min="1" required value={form.quantity} onChange={e => setForm({ ...form, quantity: e.target.value })} /></label>
          <div className="actions"><button className="primary" type="submit">{busy ? 'Saving...' : 'Distribute'}</button></div>
        </fieldset>
      </form>

      <div className="lookup-table">
        <table>
          <caption>Distribution records</caption>
          <thead><tr><th>Date</th><th>Beneficiary</th><th>Item</th><th>Quantity</th></tr></thead>
          <tbody>
            {distributions.map(d => <tr key={d.id}>
              <td>{new Date(d.distributedAt).toLocaleString()}</td><td>{nameOf(d.beneficiaryId)}</td><td>{d.itemName}</td><td>{d.quantity}</td>
            </tr>)}
            {!distributions.length && <tr><td colSpan={4}>Nothing has been distributed yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  )
}
