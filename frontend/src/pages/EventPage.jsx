// View for EventController (MVC).
// Decorator: the ticket options (VIP, meal) are sent to the backend, which wraps a BasicTicket.
// Observer: registering or changing the status notifies the attendees; their messages are shown below.
// Observer: attendees are also notified when the date or location is edited.
// State: the backend sends the moves allowed from the current state (nextStatuses), so only valid buttons show.
// Extra: reminders are sent to every attendee of an upcoming event.
import { useEffect, useState } from 'react'
import { api } from '../api'

const day = d => new Date(d).toLocaleDateString('en-CA')
const EMPTY_EVENT = { title: '', eventType: 'FUNDRAISER', date: '', location: '', capacity: 10 }
const EMPTY_TICKET = { userId: '', vip: false, mealType: '' }

export default function EventPage() {
  const [events, setEvents] = useState([])
  const [users, setUsers] = useState([])
  const [form, setForm] = useState(EMPTY_EVENT)
  const [selected, setSelected] = useState(null)
  const [edit, setEdit] = useState(EMPTY_EVENT)
  const [ticket, setTicket] = useState(EMPTY_TICKET)
  const [notes, setNotes] = useState([])
  const [message, setMessage] = useState('')
  const [isError, setIsError] = useState(false)
  const [reminders, setReminders] = useState([])
  const [reminderText, setReminderText] = useState('')

  function showMessage(text, error = false) {
    setMessage(text)
    setIsError(error)
  }
  const fail = err => showMessage(err.message, true)

  function loadEvents() {
    api.get('/events').then(setEvents).catch(fail)
  }

  useEffect(() => {
    loadEvents()
    api.get('/users').then(setUsers).catch(fail)
  }, [])

  // open an event and fill the edit form with its current details
  function select(ev) {
    setSelected(ev)
    setEdit({ title: ev.title, date: day(ev.date), location: ev.location, capacity: ev.capacity })
  }

  // after every change: show the new event data and refresh the list
  function done(event, text) {
    select(event)
    showMessage(text)
    loadEvents()
  }

  function createEvent(e) {
    e.preventDefault()
    api.post('/events', form)
      .then(ev => { setForm(EMPTY_EVENT); setNotes([]); setReminders([]); done(ev, 'Event created.') })
      .catch(fail)
  }

  function register(e) {
    e.preventDefault()
    api.post(`/events/${selected.id}/register`, ticket)
      .then(ev => { setTicket(EMPTY_TICKET); done(ev, 'Registration saved.') })
      .catch(fail)
  }

  function editEvent(e) {
    e.preventDefault()
    const moved = edit.date !== day(selected.date) || edit.location.trim() !== selected.location
    api.put(`/events/${selected.id}`, edit)
      .then(ev => done(ev, moved ? 'Event saved. Attendees were notified.' : 'Event saved.'))
      .catch(fail)
  }

  function leaveWaitingList(userId) {
    api.del(`/events/${selected.id}/waitlist/${userId}`)
      .then(ev => done(ev, 'Removed from the waiting list.'))
      .catch(fail)
  }

  function changeStatus(status) {
    api.put(`/events/${selected.id}/status`, { status })
      .then(ev => done(ev, 'Status changed. Attendees were notified.'))
      .catch(fail)
  }

  function cancel(userId) {
    api.del(`/events/${selected.id}/register/${userId}`)
      .then(ev => done(ev, 'Registration cancelled.'))
      .catch(fail)
  }

  function markAttended(userId) {
    api.put(`/events/${selected.id}/attend/${userId}`, {})
      .then(ev => done(ev, 'Attendance marked.'))
      .catch(fail)
  }

  function deleteEvent(id) {
    api.del(`/events/${id}`)
      .then(() => { setSelected(null); showMessage('Event deleted.'); loadEvents() })
      .catch(fail)
  }

  function openEvent(ev) {
    select(ev)
    setNotes([])
    setReminderText('')
    loadReminders(ev.id)
  }

  function loadReminders(id) {
    api.get(`/events/${id}/reminders`).then(setReminders).catch(fail)
  }

  function sendReminder(e) {
    e.preventDefault()
    api.post(`/events/${selected.id}/remind`, { message: reminderText })
      .then(r => {
        setReminderText('')
        showMessage(`Reminder sent to ${r.recipients} attendee(s).`)
        loadReminders(selected.id)
      })
      .catch(fail)
  }

  function showNotifications(userId) {
    api.get(`/users/${userId}/notifications`).then(setNotes).catch(fail)
  }

  const set = key => e => setForm({ ...form, [key]: e.target.value })
  const setE = key => e => setEdit({ ...edit, [key]: e.target.value })

  // same prices as the backend decorators, only for the preview
  let price = 100
  let description = 'Basic ticket'
  if (ticket.vip) { price += 200; description += ' + VIP' }
  if (ticket.mealType) { price += 50; description += ' + ' + ticket.mealType + ' meal' }

  return (
    <section className="lookup-page" aria-labelledby="events-title">
      <p className="eyebrow">NPO Management</p>
      <h1 id="events-title">Events</h1>
      <p className="muted">Manage events, ticket registrations, attendees, and notifications.</p>

      {message && (
        <p className={`notice ${isError ? 'error' : 'success'}`} role={isError ? 'alert' : 'status'}>{message}</p>
      )}

      <form className="lookup-form" onSubmit={createEvent}>
        <h2>Create event</h2>
        <fieldset>
          <label>
            Title
            <input placeholder="Title" value={form.title} onChange={set('title')} required />
          </label>

          <label>
            Event type
            <select value={form.eventType} onChange={set('eventType')}>
              <option>FUNDRAISER</option>
              <option>WORKSHOP</option>
              <option>OUTREACH</option>
            </select>
          </label>

          <label>
            Date
            <input type="date" value={form.date} onChange={set('date')} required />
          </label>

          <label>
            Location
            <input placeholder="Location" value={form.location} onChange={set('location')} required />
          </label>

          <label>
            Capacity
            <input type="number" min="1" value={form.capacity} onChange={set('capacity')} required />
          </label>

          <div className="actions">
            <button className="primary" type="submit">Create</button>
          </div>
        </fieldset>
      </form>

      <h2>All events</h2>
      <div className="lookup-table">
        <table>
          <caption>Events</caption>
          <thead>
            <tr>
              <th scope="col">Title</th>
              <th scope="col">Type</th>
              <th scope="col">Date</th>
              <th scope="col">Location</th>
              <th scope="col">Seats</th>
              <th scope="col">Status</th>
              <th scope="col">Actions</th>
            </tr>
          </thead>
          <tbody>
            {events.map(ev => (
              <tr key={ev.id}>
                <td>{ev.title}</td>
                <td>{ev.eventType}</td>
                <td>{day(ev.date)}</td>
                <td>{ev.location}</td>
                <td>{ev.registrations.length} / {ev.capacity}</td>
                <td>{ev.status}</td>
                <td>
                  <div className="actions">
                    <button onClick={() => openEvent(ev)}>Open</button>
                    <button className="danger" onClick={() => deleteEvent(ev.id)}>Delete</button>
                  </div>
                </td>
              </tr>
            ))}
            {!events.length && (
              <tr>
                <td colSpan={7}>No events to display. Create an event to get started.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {selected && (
        <section className="lookup-form">
          <h2>{selected.title} ({selected.status})</h2>

          <h3>Change event status (State)</h3>
          {selected.nextStatuses.length ? (
            <>
              <p className="muted">Only the moves allowed from {selected.status} are shown. Attendees are notified.</p>
              <div className="actions">
                {selected.nextStatuses.map(s => (
                  <button key={s} className={s === 'CANCELLED' ? 'danger' : ''} onClick={() => changeStatus(s)}>
                    {s === 'ONGOING' ? 'Start' : s === 'COMPLETED' ? 'Complete' : 'Cancel event'}
                  </button>
                ))}
              </div>
            </>
          ) : (
            <p className="muted">This event is {selected.status}. It is closed and cannot change any more.</p>
          )}

          {selected.nextStatuses.length > 0 && (
            <form onSubmit={editEvent}>
              <h3>Edit event</h3>
              <p className="muted">Attendees are notified when the date or the location changes.</p>
              <fieldset>
                <label>
                  Title
                  <input value={edit.title} onChange={setE('title')} required />
                </label>

                <label>
                  Date
                  <input type="date" value={edit.date} onChange={setE('date')} required />
                </label>

                <label>
                  Location
                  <input value={edit.location} onChange={setE('location')} required />
                </label>

                <label>
                  Capacity
                  <input type="number" min="1" value={edit.capacity} onChange={setE('capacity')} required />
                </label>

                <div className="actions">
                  <button className="primary" type="submit">Save changes</button>
                </div>
              </fieldset>
            </form>
          )}

          <h3>Register a user (Decorator)</h3>
          {!selected.canRegister && (
            <p className="muted">Registration is closed because the event is {selected.status}.</p>
          )}
          <form onSubmit={register}>
            <fieldset disabled={!selected.canRegister}>
              <label>
                User
                <select value={ticket.userId} onChange={e => setTicket({ ...ticket, userId: e.target.value })} required>
                  <option value="">Choose user</option>
                  {users.map(u => (
                    <option key={u.id} value={u.id}>{u.name} ({u.role})</option>
                  ))}
                </select>
              </label>

              <label className="vip-option">
  <input
    type="checkbox"
    checked={ticket.vip}
    onChange={e => setTicket({ ...ticket, vip: e.target.checked })}
  />
  VIP (+200)
</label>

              <label>
                Meal type
                <select value={ticket.mealType} onChange={e => setTicket({ ...ticket, mealType: e.target.value })}>
                  <option value="">No meal</option>
                  <option>Standard</option>
                  <option>Vegetarian</option>
                </select>
              </label>

              <div className="actions">
                <button className="primary" type="submit">Register</button>
              </div>
            </fieldset>
          </form>

          <div className="lookup-form">
            <h3>Ticket preview</h3>
            <p>{description} = {price}</p>
            <p className="muted">If the event is full, the user joins the waiting list.</p>
          </div>

          <h3>Attendees</h3>
          <div className="lookup-table">
            <table>
              <caption>Event attendees</caption>
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Role</th>
                  <th scope="col">Ticket</th>
                  <th scope="col">Price</th>
                  <th scope="col">Attended</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {selected.registrations.map(r => (
                  <tr key={r.userId}>
                    <td>{r.name}</td>
                    <td>{r.role}</td>
                    <td>{r.ticket}</td>
                    <td>{r.price}</td>
                    <td>{r.attended ? 'Yes' : 'No'}</td>
                    <td>
                      <div className="actions">
                        <button onClick={() => markAttended(r.userId)}>Attended</button>
                        {selected.nextStatuses.length > 0 && (
                          <button className="danger" onClick={() => cancel(r.userId)}>Cancel</button>
                        )}
                        <button onClick={() => showNotifications(r.userId)}>Notifications</button>
                      </div>
                    </td>
                  </tr>
                ))}
                {!selected.registrations.length && (
                  <tr>
                    <td colSpan={6}>No attendees registered yet.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          <h3>Waiting list</h3>
          <div className="lookup-table">
            <table>
              <caption>Waiting list</caption>
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {selected.waitingList.map(w => (
                  <tr key={w.userId}>
                    <td>{w.name}</td>
                    <td>
                      {selected.nextStatuses.length > 0 && (
                        <button className="danger" onClick={() => leaveWaitingList(w.userId)}>Remove</button>
                      )}
                    </td>
                  </tr>
                ))}
                {!selected.waitingList.length && (
                  <tr>
                    <td colSpan={2}>No users on the waiting list.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          <h3>Event reminders</h3>
          {selected.canRemind ? (
            <form onSubmit={sendReminder}>
              <fieldset>
                <label>
                  Extra note (optional)
                  <input
                    placeholder="e.g. Please bring your ID"
                    value={reminderText}
                    onChange={e => setReminderText(e.target.value)}
                  />
                </label>
                <div className="actions">
                  <button className="primary" type="submit" disabled={!selected.registrations.length}>
                    Send reminder to {selected.registrations.length} attendee(s)
                  </button>
                </div>
              </fieldset>
            </form>
          ) : (
            <p className="muted">Reminders can only be sent while the event is UPCOMING.</p>
          )}
          <div className="lookup-table">
            <table>
              <caption>Sent reminders</caption>
              <thead>
                <tr>
                  <th scope="col">Sent</th>
                  <th scope="col">Days before</th>
                  <th scope="col">Recipients</th>
                  <th scope="col">Note</th>
                </tr>
              </thead>
              <tbody>
                {reminders.map(r => (
                  <tr key={r.id}>
                    <td>{new Date(r.sendDate).toLocaleString()}</td>
                    <td>{r.daysBefore}</td>
                    <td>{r.recipients}</td>
                    <td>{r.message || '-'}</td>
                  </tr>
                ))}
                {!reminders.length && (
                  <tr>
                    <td colSpan={4}>No reminders sent yet.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          <h3>Notifications (Observer)</h3>
          <div className="lookup-table">
            <table>
              <caption>Attendee notifications</caption>
              <thead>
                <tr>
                  <th scope="col">Status</th>
                  <th scope="col">Message</th>
                </tr>
              </thead>
              <tbody>
                {notes.map((n, i) => (
                  <tr key={i}>
                    <td>{n.status}</td>
                    <td style={{ whiteSpace: 'pre-wrap' }}>{n.content}</td>
                  </tr>
                ))}
                {!notes.length && (
                  <tr>
                    <td colSpan={2}>No notifications to display.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </section>
  )
}

