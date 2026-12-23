// View for DonationController.
// Lists donations, records a new money or in-kind donation, changes status, deletes, shows a summary.

import { useCallback, useEffect, useState } from 'react'
import { request } from '../api'

// Statuses that can be set by hand (same rules as manualStatuses() on the server).
// Money becomes COMPLETED only through "Take payment".
const MONEY_STATUSES = ['PENDING', 'FAILED', 'CANCELLED']
const IN_KIND_STATUSES = ['PENDING', 'RECEIVED', 'CANCELLED']

// Statuses an admin may pick next: paid money can only be cancelled, and cancelled money stays so.
function nextStatuses(d) {
  if (d.type === 'IN_KIND') return IN_KIND_STATUSES
  if (d.status === 'COMPLETED') return ['CANCELLED']
  if (d.status === 'CANCELLED') return []
  return MONEY_STATUSES
}

const api = {
  list: () => request('/donations'),
  get: (id) => request(`/donations/${id}`),
  pay: (id, data) => request(`/donations/${id}/pay`, {
    method: 'POST',
    body: JSON.stringify(data),
  }),
  create: (data) => request('/donations', {
    method: 'POST',
    body: JSON.stringify(data),
  }),
  setStatus: (id, status) =>
    request(`/donations/${id}`, {
      method: 'PUT',
      body: JSON.stringify({ status }),
    }),
  remove: (id) => request(`/donations/${id}`, {
    method: 'DELETE',
  }),
  // Template Method on the server: every document is generate() = header + body + footer
  receipt: (id) => request(`/donations/${id}/receipt`),
  tax: (donorId) => request(`/donations/tax/${donorId}`),
}

// ---- Helpers ----
const isInKind = (d) =>
  String(d.type || '').toLowerCase().includes('kind')

const donorLabel = (d) =>
  typeof d.donor === 'object' && d.donor !== null
    ? d.donor.name || d.donor.id || ''
    : d.donor || d.donorId || ''

// stored class name -> short label for the table
const PAYMENT_LABELS = {
  CashPayment: 'Cash',
  CheckPayment: 'Check',
  OnlinePayment: 'Online',
  PaymentGatewayAdapter: 'Gateway',
}

const detailsOf = (d) =>
  isInKind(d)
    ? `${d.quantity} × ${d.itemName} (est. ${d.estimatedValue} EGP)`
    : `${d.amount} ${d.currency ?? ''}${d.paymentMethod ? ` · ${PAYMENT_LABELS[d.paymentMethod] || d.paymentMethod}` : ''}`

const dateOf = (d) =>
  d.date ? String(d.date).slice(0, 10) : ''

// Payment method choices (Strategy pattern on the server).
// 'gateway' uses the external gateway through PaymentGatewayAdapter (Adapter pattern).
// '' means pay later.
const EMPTY_PAYMENT = {
  paymentMethod: '',
  receivedBy: '',
  checkNo: '',
  bankName: '',
  cardHolder: '',
  accountEmail: '',
}

// Returns { data } with the fields the chosen method needs, or { error }.
function paymentPayload(p) {
  switch (p.paymentMethod) {
    case 'cash':
      return p.receivedBy.trim()
        ? {
            data: {
              paymentMethod: 'cash',
              receivedBy: p.receivedBy.trim(),
            },
          }
        : { error: 'Select the admin who received the cash.' }

    case 'check':
      if (!/^\d+$/.test(p.checkNo.trim())) {
        return { error: 'Check number must be digits only.' }
      }

      if (!p.bankName.trim()) {
        return { error: 'Enter the bank name.' }
      }

      return {
        data: {
          paymentMethod: 'check',
          checkNo: p.checkNo.trim(),
          bankName: p.bankName.trim(),
        },
      }

    case 'online':
      return p.cardHolder.trim()
        ? {
            data: {
              paymentMethod: 'online',
              cardHolder: p.cardHolder.trim(),
            },
          }
        : { error: 'Enter the card holder name.' }

    case 'gateway':
      return p.accountEmail.includes('@')
        ? {
            data: {
              paymentMethod: 'gateway',
              accountEmail: p.accountEmail.trim(),
            },
          }
        : { error: 'Enter a valid gateway account email.' }

    default:
      return { data: {} } // Pay later
  }
}

// ---- Payment Fields ----
function PaymentFields({ value, onChange, admins }) {
  const set = (field) => (e) =>
    onChange({ ...value, [field]: e.target.value })

  return (
    <>
      <label>
        Payment method
        <select
          value={value.paymentMethod}
          onChange={set('paymentMethod')}
        >
          <option value="">Pay later</option>
          <option value="cash">Cash</option>
          <option value="check">Check</option>
          <option value="online">Online (card)</option>
          <option value="gateway">Payment gateway</option>
        </select>
      </label>

      {value.paymentMethod === 'cash' && (
        <label>
          Received by
          <select
            value={value.receivedBy}
            onChange={set('receivedBy')}
            required
          >
            <option value="">Select an admin</option>

            {admins.map((admin) => (
              <option key={admin.id} value={admin.name}>
                {admin.name} ({admin.email})
              </option>
            ))}
          </select>

          {admins.length === 0 && (
            <span className="muted">
              No administrators found. Register an ADMIN user first.
            </span>
          )}
        </label>
      )}

      {value.paymentMethod === 'check' && (
        <>
          <label>
            Check number
            <input
              value={value.checkNo}
              onChange={set('checkNo')}
              required
            />
          </label>

          <label>
            Bank name
            <input
              value={value.bankName}
              onChange={set('bankName')}
              required
            />
          </label>
        </>
      )}

      {value.paymentMethod === 'online' && (
        <label>
          Card holder name
          <input
            value={value.cardHolder}
            onChange={set('cardHolder')}
            required
          />
        </label>
      )}

      {value.paymentMethod === 'gateway' && (
        <label>
          Gateway account email
          <input
            type="email"
            value={value.accountEmail}
            onChange={set('accountEmail')}
            required
          />
        </label>
      )}
    </>
  )
}

const EMPTY_FORM = {
  type: 'money',
  donorId: '',
  amount: '',
  currency: 'EGP',
  itemName: '',
  quantity: '1',
  estimatedValue: '',
  categoryId: '',
  ...EMPTY_PAYMENT,
}

// ---- View ----
export default function DonationPage() {
  const [items, setItems] = useState([])
  const [donors, setDonors] = useState([])
  const [admins, setAdmins] = useState([])
  const [categories, setCategories] = useState([])   // ItemCategory lookup table

  const [form, setForm] = useState(null)
  const [selected, setSelected] = useState(null)
  const [payForm, setPayForm] = useState(null)
  const [doc, setDoc] = useState(null)   // generated document text

  const [message, setMessage] = useState(null)
  const [loading, setLoading] = useState(false)

  const showMessage = (text) =>
    setMessage({ kind: 'ok', text })

  const showError = (text) =>
    setMessage({ kind: 'error', text })

  const refresh = useCallback(async () => {
    setLoading(true)

    try {
      setItems(await api.list())
    } catch (e) {
      setItems([])
      showError(`Could not load donations: ${e.message}`)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    refresh()
  }, [refresh])

  // Load users and separate donors from administrators.
  useEffect(() => {
    request('/users')
      .then((users) => {
        setDonors(
          users.filter((user) => user.role === 'DONOR')
        )

        setAdmins(
          users.filter((user) => user.role === 'ADMIN')
        )
      })
      .catch((e) => {
        showError(`Could not load users: ${e.message}`)
      })

    request('/lookups/item-categories')
      .then(setCategories)
      .catch((e) => {
        showError(`Could not load item categories: ${e.message}`)
      })
  }, [])

  const set = (field) => (e) =>
    setForm({ ...form, [field]: e.target.value })

  // ---- Record Donation ----
  const save = async (e) => {
    e.preventDefault()

    if (!form.donorId.trim()) {
      return showError('Select a donor.')
    }

    let data

    if (form.type === 'money') {
      if (!(Number(form.amount) > 0)) {
        return showError('Enter an amount greater than 0.')
      }

      if (!form.currency.trim()) {
        return showError('Enter a currency.')
      }

      const pay = paymentPayload(form)

      if (pay.error) {
        return showError(pay.error)
      }

      data = {
        type: 'money',
        donorId: form.donorId.trim(),
        amount: Number(form.amount),
        currency: form.currency.trim(),
        ...pay.data,
      }
    } else {
      if (!form.itemName.trim()) {
        return showError('Enter the item name.')
      }

      if (!(Number(form.quantity) >= 1)) {
        return showError('Quantity must be at least 1.')
      }

      if (
        form.estimatedValue === '' ||
        Number(form.estimatedValue) < 0
      ) {
        return showError('Enter the estimated value (0 or more).')
      }

      data = {
        type: 'in-kind',
        donorId: form.donorId.trim(),
        itemName: form.itemName.trim(),
        quantity: Number(form.quantity),
        estimatedValue: Number(form.estimatedValue),
        categoryId: form.categoryId,
      }
    }

    try {
      const saved = await api.create(data)

      if (saved.status === 'FAILED') {
        showError('Donation recorded, but the payment was declined.')
      } else {
        showMessage('Donation recorded.')
      }

      setForm(null)
      refresh()
    } catch (err) {
      showError(`Could not record donation: ${err.message}`)
    }
  }

  // ---- Take Payment ----
  const payNow = async (e) => {
    e.preventDefault()

    const pay = paymentPayload(payForm)

    if (pay.error) {
      return showError(pay.error)
    }

    try {
      const paid = await api.pay(payForm.id, pay.data)

      if (paid.status !== 'COMPLETED') {
        showError('The payment was declined.')
      } else {
        showMessage('Payment received.')
      }

      setPayForm(null)
      refresh()
    } catch (err) {
      showError(`Could not take payment: ${err.message}`)
    }
  }

  // ---- Change Status ----
  const changeStatus = async (d, status) => {
    const paid = !isInKind(d) && d.status === 'COMPLETED'

    if (paid && !window.confirm(`Cancel this donation and refund ${d.amount} ${d.currency}? This cannot be undone.`)) {
      return
    }

    try {
      const changed = await api.setStatus(d.id, status)

      showMessage(changed.refundedAt
        ? `Donation cancelled and ${d.amount} ${d.currency} refunded.`
        : `Status changed to ${status}.`)
      refresh()
    } catch (err) {
      showError(`Could not change status: ${err.message}`)
    }
  }

  // ---- Delete Donation ----
  const remove = async (d) => {
    if (!window.confirm('Delete this donation? This cannot be undone.')) {
      return
    }

    try {
      await api.remove(d.id)

      showMessage('Donation deleted.')

      if (selected?.id === d.id) {
        setSelected(null)
      }

      refresh()
    } catch (err) {
      showError(`Could not delete: ${err.message}`)
    }
  }

  // ---- Donation Summary ----
  const showDonationSummary = async (d) => {
    try {
      setSelected(await api.get(d.id))
    } catch (err) {
      showError(`Could not load donation: ${err.message}`)
    }
  }

  // show the donor's name instead of the id
  const donorName = (d) => {
    const donor = donors.find((u) => u.id === d.donorId)
    return donor ? donor.name : donorLabel(d)
  }

  const categoryName = (d) =>
    categories.find((c) => c.id === d.categoryId)?.name || 'None'

  const showDocument = async (load) => {
    try {
      const res = await load()
      setDoc(res.document)
    } catch (err) {
      showError(`Could not generate document: ${err.message}`)
    }
  }

  // Overview: money actually paid, per currency.
  const totals = {}

  items.filter((d) => !isInKind(d) && d.status === 'COMPLETED').forEach((d) => {
    totals[d.currency] =
      (totals[d.currency] || 0) + Number(d.amount || 0)
  })

  const totalsText = Object.entries(totals)
    .map(([currency, value]) => `${value} ${currency}`)
    .join(', ')

  return (
    <section
      className="lookup-page"
      aria-labelledby="donations-title"
    >
      <p className="eyebrow">NPO Management</p>

      <h1 id="donations-title">Donations</h1>

      <p className="muted">
        Record and manage money and in-kind donations.
      </p>

      {message && (
        <p
          role="status"
          className={`notice ${
            message.kind === 'error' ? 'error' : 'success'
          }`}
        >
          {message.text}
        </p>
      )}

      <p className="muted">
        {items.length} donation{items.length === 1 ? '' : 's'}
        {totalsText && ` · money received so far: ${totalsText}`}
      </p>

      <div className="lookup-toolbar">
        <button
          className="primary"
          onClick={() => setForm({ ...EMPTY_FORM })}
        >
          Record donation
        </button>

        <button onClick={refresh} disabled={loading}>
          {loading ? 'Loading…' : 'Refresh'}
        </button>
      </div>

      {/* Record Donation Form */}
      {form && (
        <form className="lookup-form" onSubmit={save}>
          <h2>Record donation</h2>

          <label>
            Donation type
            <select
              value={form.type}
              onChange={set('type')}
            >
              <option value="money">Money</option>
              <option value="in-kind">In-kind (items)</option>
            </select>
          </label>

          <label>
            Donor
            <select
              value={form.donorId}
              onChange={set('donorId')}
              required
            >
              <option value="">Select a donor</option>

              {donors.map((donor) => (
                <option key={donor.id} value={donor.id}>
                  {donor.name} ({donor.email})
                </option>
              ))}
            </select>
          </label>

          {donors.length === 0 && (
            <p className="muted">
              No donors found. Register a user with the DONOR role first.
            </p>
          )}

          {form.type === 'money' ? (
            <>
              <label>
                Amount
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.amount}
                  onChange={set('amount')}
                />
              </label>

              <label>
                Currency
                <input
                  maxLength={3}
                  title="3-letter code, for example EGP"
                  value={form.currency}
                  onChange={set('currency')}
                />
              </label>

              <PaymentFields
                value={form}
                onChange={setForm}
                admins={admins}
              />
            </>
          ) : (
            <>
              <label>
                Item name
                <input
                  value={form.itemName}
                  onChange={set('itemName')}
                />
              </label>

              <label>
                Category (optional)
                <select value={form.categoryId} onChange={set('categoryId')}>
                  <option value="">No category</option>

                  {categories.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name} (per {c.unit})
                    </option>
                  ))}
                </select>
              </label>

              <label>
                Quantity
                <input
                  type="number"
                  min="1"
                  step="1"
                  value={form.quantity}
                  onChange={set('quantity')}
                />
              </label>

              <label>
                Estimated value (EGP)
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.estimatedValue}
                  onChange={set('estimatedValue')}
                />
              </label>
            </>
          )}

          <div className="actions">
            <button type="submit" className="primary">
              Record donation
            </button>

            <button
              type="button"
              onClick={() => setForm(null)}
            >
              Cancel
            </button>
          </div>
        </form>
      )}

      {/* Take Payment Form */}
      {payForm && (
        <form className="lookup-form" onSubmit={payNow}>
          <h2>Take payment</h2>

          <PaymentFields
            value={payForm}
            onChange={setPayForm}
            admins={admins}
          />

          <div className="actions">
            <button type="submit" className="primary">
              Take payment
            </button>

            <button
              type="button"
              onClick={() => setPayForm(null)}
            >
              Cancel
            </button>
          </div>
        </form>
      )}

      {/* Donation Summary */}
      {selected && (
        <section className="lookup-form">
          <h2>Donation summary</h2>

          <dl className="donation-summary">
            <dt>Type</dt>
            <dd>{isInKind(selected) ? 'In-kind' : 'Money'}</dd>

            <dt>Donor</dt>
            <dd>{donorName(selected)}</dd>

            <dt>Details</dt>
            <dd>{detailsOf(selected)}</dd>

            {isInKind(selected) && (
              <>
                <dt>Category</dt>
                <dd>{categoryName(selected)}</dd>
              </>
            )}

            {(selected.paymentDetails?.transactionId || selected.paymentDetails?.transactionRef) && (
              <>
                <dt>Transaction</dt>
                <dd>{selected.paymentDetails.transactionId || selected.paymentDetails.transactionRef}</dd>
              </>
            )}

            {selected.refundedAt && (
              <>
                <dt>Refunded</dt>
                <dd>{String(selected.refundedAt).slice(0, 10)}</dd>
              </>
            )}

            <dt>Status</dt>
            <dd>{selected.status}</dd>

            <dt>Date</dt>
            <dd>{dateOf(selected)}</dd>

            <dt>Id</dt>
            <dd>{selected.id}</dd>
          </dl>

          <button onClick={() => setSelected(null)}>
            Close
          </button>
        </section>
      )}

      {doc && (
        <section className="lookup-form">
          <h2>Document</h2>
          <pre>{doc}</pre>
          <button onClick={() => setDoc(null)}>Close</button>
        </section>
      )}

      {/* All Donations */}
      <h2>All donations</h2>

      <div className="lookup-table">
        <table className="donations-table">
          <thead>
            <tr>
              <th scope="col">Date</th>
              <th scope="col">Type</th>
              <th scope="col">Donor</th>
              <th scope="col">Details</th>
              <th scope="col">Status</th>
              <th scope="col">Actions</th>
            </tr>
          </thead>

          <tbody>
            {items.map((d) => (
              <tr key={d.id}>
                <td className="nowrap">{dateOf(d)}</td>

                <td className="nowrap">
                  {isInKind(d) ? 'In-kind' : 'Money'}
                </td>

                <td>{donorName(d)}</td>

                <td>{detailsOf(d)}</td>

                <td>
                  <select
                    value={d.status}
                    onChange={(e) =>
                      changeStatus(d, e.target.value)
                    }
                    aria-label="Donation status"
                  >
                    {[...new Set([d.status, ...nextStatuses(d)])]
                      .filter(Boolean)
                      .map((status) => (
                        <option key={status}>
                          {status}
                        </option>
                      ))}
                  </select>
                </td>

                <td>
                  <div className="actions">
                    {!isInKind(d) && ['PENDING', 'FAILED'].includes(d.status) && (
                      <button
                        onClick={() =>
                          setPayForm({
                            id: d.id,
                            ...EMPTY_PAYMENT,
                            paymentMethod: 'cash',
                          })
                        }
                      >
                        Take payment
                      </button>
                    )}

                    <button onClick={() => showDonationSummary(d)}>
                      View
                    </button>

                    <button onClick={() => showDocument(() => api.receipt(d.id))}>
                      Receipt
                    </button>

                    <button onClick={() => showDocument(() => api.tax(d.donorId))}>
                      Tax doc
                    </button>

                    <button
                      className="danger"
                      onClick={() => remove(d)}
                    >
                      Delete
                    </button>
                  </div>
                </td>
              </tr>
            ))}

            {!loading && items.length === 0 && (
              <tr>
                <td colSpan={6}>
                  No donations yet. Use “Record donation” to add the first one.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </section>
  )
}

