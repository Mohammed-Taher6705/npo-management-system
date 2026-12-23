// View for VolunteerController (MVC).
// Observer: assigning a volunteer, or changing a task's date/location, notifies the assigned volunteers.
// A task can belong to an event and can require a skill from the lookup table.
// Client requirement: a volunteer cannot be assigned on a date they marked as unavailable.
import { useEffect, useState } from 'react'
import { api } from '../api'

const EMPTY_TASK = { title: '', date: '', location: '', eventId: '', skillId: '' }

// backend dates come as UTC text; show them as the local day "2026-12-01"
const day = d => new Date(d).toLocaleDateString('en-CA')

export default function VolunteerPage() {
  const [tasks, setTasks] = useState([])
  const [volunteers, setVolunteers] = useState([])
  const [form, setForm] = useState(EMPTY_TASK)
  const [selected, setSelected] = useState(null)
  const [edit, setEdit] = useState(EMPTY_TASK)
  const [assignId, setAssignId] = useState('')
  const [hours, setHours] = useState({ volunteerId: '', hours: 1 })
  const [volunteer, setVolunteer] = useState('')
  const [logs, setLogs] = useState([])
  const [offDates, setOffDates] = useState([])
  const [offDate, setOffDate] = useState('')
  const [allSkills, setAllSkills] = useState([])          // Skill lookup table
  const [skills, setSkills] = useState([])                // skills of the volunteer in "Volunteer details"
  const [skillId, setSkillId] = useState('')
  const [assignSkills, setAssignSkills] = useState([])    // skills of the volunteer about to be assigned
  const [message, setMessage] = useState('')
  const [isError, setIsError] = useState(false)
  const [events, setEvents] = useState([])                // a task may belong to an event
  const [certificate, setCertificate] = useState('')   // Template Method document

  function showMessage(text, error = false) {
    setMessage(text)
    setIsError(error)
  }
  const fail = err => showMessage(err.message, true)

  function loadTasks() {
    api.get('/tasks').then(setTasks).catch(fail)
  }

  useEffect(() => {
    loadTasks()
    api.get('/users')
      .then(users => setVolunteers(users.filter(u => u.role === 'VOLUNTEER')))
      .catch(fail)
    api.get('/events').then(setEvents).catch(fail)
    api.get('/lookups/skills').then(setAllSkills).catch(fail)
  }, [])

  function openTask(t) {
    setSelected(t)
    setEdit({ title: t.title, date: day(t.date), location: t.location })
  }

  // after every task change: show the new data and refresh the list
  function done(task, text) {
    openTask(task)
    showMessage(text)
    loadTasks()
  }

  // ----- tasks -----
  function createTask(e) {
    e.preventDefault()
    api.post('/tasks', form)
      .then(t => { setForm(EMPTY_TASK); done(t, 'Task created.') })
      .catch(fail)
  }

  function editTask(e) {
    e.preventDefault()
    api.put(`/tasks/${selected.id}`, edit)
      .then(t => done(t, 'Task updated. Assigned volunteers were notified.'))
      .catch(fail)
  }

  function deleteTask(id) {
    api.del(`/tasks/${id}`)
      .then(() => { setSelected(null); showMessage('Task deleted. Assigned volunteers were notified.'); loadTasks() })
      .catch(fail)
  }

  // show the volunteer's skills before assigning, so the right person is chosen
  function chooseVolunteer(id) {
    setAssignId(id)
    setAssignSkills([])
    if (id) {
      api.get(`/tasks/skills/${id}`).then(setAssignSkills).catch(fail)
    }
  }

  function assign(e) {
    e.preventDefault()
    api.post(`/tasks/${selected.id}/assign`, { volunteerId: assignId })
      .then(t => { chooseVolunteer(''); done(t, 'Volunteer assigned and notified.') })
      .catch(fail)
  }

  function unassign(volunteerId) {
    api.del(`/tasks/${selected.id}/assign/${volunteerId}`)
      .then(t => done(t, 'Volunteer removed from task.'))
      .catch(fail)
  }

  function logHours(e) {
    e.preventDefault()
    api.post('/tasks/hours', { taskId: selected.id, volunteerId: hours.volunteerId, hours: hours.hours })
      .then(() => {
        showMessage('Hours logged.')
        api.get(`/tasks/${selected.id}`).then(openTask)
        if (hours.volunteerId === volunteer) {
          loadVolunteer(volunteer)
        }
      })
      .catch(fail)
  }

  // ----- one volunteer: hours history + unavailable dates -----
  function loadVolunteer(id) {
    setVolunteer(id)
    setCertificate('')
    if (!id) {
      setLogs([])
      setOffDates([])
      setSkills([])
      return
    }
    api.get(`/tasks/hours/${id}`).then(setLogs).catch(fail)
    api.get(`/tasks/unavailable/${id}`).then(setOffDates).catch(fail)
    api.get(`/tasks/skills/${id}`).then(setSkills).catch(fail)
  }

  function addSkill(e) {
    e.preventDefault()
    api.post(`/tasks/skills/${volunteer}`, { skillId })
      .then(list => { setSkills(list); setSkillId(''); showMessage('Skill added.') })
      .catch(fail)
  }

  function removeSkill(id) {
    api.del(`/tasks/skills/${volunteer}/${id}`)
      .then(list => { setSkills(list); showMessage('Skill removed.') })
      .catch(fail)
  }

  // Template Method on the server: VolunteerCertificate.generate()
  function showCertificate() {
    api.get(`/tasks/certificate/${volunteer}`)
      .then(res => setCertificate(res.document))
      .catch(fail)
  }

  function deleteLog(logId) {
    api.del(`/tasks/hours/log/${logId}`)
      .then(() => { showMessage('Hours entry deleted.'); loadVolunteer(volunteer) })
      .catch(fail)
  }

  function addOffDate(e) {
    e.preventDefault()
    api.post(`/tasks/unavailable/${volunteer}`, { date: offDate })
      .then(list => { setOffDates(list); setOffDate(''); showMessage('Unavailable date added.') })
      .catch(fail)
  }

  function removeOffDate(d) {
    api.del(`/tasks/unavailable/${volunteer}/${day(d)}`)
      .then(list => { setOffDates(list); showMessage('Unavailable date removed.') })
      .catch(fail)
  }

  const set = key => e => setForm({ ...form, [key]: e.target.value })
  const setE = key => e => setEdit({ ...edit, [key]: e.target.value })

  let total = 0
  for (const l of logs) {
    total = total + l.hours
  }

  return (
    <section className="lookup-page" aria-labelledby="volunteers-title">
      <p className="eyebrow">NPO Management</p>
      <h1 id="volunteers-title">Volunteers</h1>
      <p className="muted">Manage volunteer tasks, assignments, working hours, and unavailable dates.</p>

      {message && (
        <p className={`notice ${isError ? 'error' : 'success'}`} role={isError ? 'alert' : 'status'}>{message}</p>
      )}

      <form className="lookup-form" onSubmit={createTask}>
        <h2>Create task</h2>
        <fieldset>
          <label>
            Title
            <input placeholder="Title" value={form.title} onChange={set('title')} required />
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
            Event (optional)
            <select value={form.eventId} onChange={set('eventId')}>
              <option value="">Not for an event</option>
              {events.filter(ev => ev.nextStatuses.length > 0).map(ev => (
                <option key={ev.id} value={ev.id}>{ev.title} ({day(ev.date)})</option>
              ))}
            </select>
          </label>

          <label>
            Required skill (optional)
            <select value={form.skillId} onChange={set('skillId')}>
              <option value="">Any volunteer</option>
              {allSkills.map(a => (
                <option key={a.id} value={a.id}>{a.name} ({a.level})</option>
              ))}
            </select>
          </label>

          <div className="actions">
            <button className="primary" type="submit">Create</button>
          </div>
        </fieldset>
      </form>

      <h2>All tasks</h2>
      <div className="lookup-table">
        <table>
          <caption>Tasks</caption>
          <thead>
            <tr>
              <th scope="col">Title</th>
              <th scope="col">Date</th>
              <th scope="col">Location</th>
              <th scope="col">Event</th>
              <th scope="col">Required skill</th>
              <th scope="col">Volunteers</th>
              <th scope="col">Actions</th>
            </tr>
          </thead>
          <tbody>
            {tasks.map(t => (
              <tr key={t.id}>
                <td>{t.title}</td>
                <td>{day(t.date)}</td>
                <td>{t.location}</td>
                <td>{t.event || '-'}</td>
                <td>{t.requiredSkill || '-'}</td>
                <td>{t.assignees.length}</td>
                <td>
                  <div className="actions">
                    <button onClick={() => openTask(t)}>Open</button>
                    <button className="danger" onClick={() => deleteTask(t.id)}>Delete</button>
                  </div>
                </td>
              </tr>
            ))}
            {!tasks.length && (
              <tr>
                <td colSpan={7}>No tasks to display. Create a task to get started.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {selected && (
        <section className="lookup-form">
          <h2>{selected.title}</h2>

          <form onSubmit={editTask}>
            <h3>Change date / location</h3>
            <p className="muted">Updating the task date or location notifies assigned volunteers.</p>

            <fieldset>
              <label>
                Date
                <input type="date" value={edit.date} onChange={setE('date')} required />
              </label>

              <label>
                Location
                <input placeholder="Location" value={edit.location} onChange={setE('location')} required />
              </label>

              <div className="actions">
                <button className="primary" type="submit">Save</button>
              </div>
            </fieldset>
          </form>

          <h3>Assign volunteer</h3>
          {selected.requiredSkill && (
            <p className="muted">Only volunteers with the skill {selected.requiredSkill} can be assigned.</p>
          )}
          <form onSubmit={assign}>
            <fieldset>
              <label>
                Volunteer
                <select value={assignId} onChange={e => chooseVolunteer(e.target.value)} required>
                  <option value="">Choose volunteer</option>
                  {volunteers.map(v => (
                    <option key={v.id} value={v.id}>{v.name} ({v.availability})</option>
                  ))}
                </select>
              </label>

              {assignId && (
                <p className="muted">
                  Skills: {assignSkills.map(s => `${s.name} (${s.level})`).join(', ') || 'none recorded'}
                </p>
              )}

              <div className="actions">
                <button className="primary" type="submit">Assign</button>
              </div>
            </fieldset>
          </form>

          <h3>Assigned volunteers</h3>
          <div className="lookup-table">
            <table>
              <caption>Assigned volunteers</caption>
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Availability</th>
                  <th scope="col">Total hours</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {selected.assignees.map(a => (
                  <tr key={a.id}>
                    <td>{a.name}</td>
                    <td>{a.availability}</td>
                    <td>{a.totalHours}</td>
                    <td>
                      <button className="danger" onClick={() => unassign(a.id)}>Remove</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <h3>Log hours</h3>
          <form onSubmit={logHours}>
            <fieldset>
              <label>
                Volunteer
                <select value={hours.volunteerId} onChange={e => setHours({ ...hours, volunteerId: e.target.value })} required>
                  <option value="">Choose volunteer</option>
                  {selected.assignees.map(a => (
                    <option key={a.id} value={a.id}>{a.name}</option>
                  ))}
                </select>
              </label>

              <label>
                Hours
                <input
                  type="number"
                  min="0.5"
                  step="0.5"
                  value={hours.hours}
                  onChange={e => setHours({ ...hours, hours: e.target.value })}
                  required
                />
              </label>

              <div className="actions">
                <button className="primary" type="submit">Log</button>
              </div>
            </fieldset>
          </form>
        </section>
      )}

      <h2>Volunteer details</h2>
      <div className="lookup-toolbar">
        <label>
          Select volunteer
          <select value={volunteer} onChange={e => loadVolunteer(e.target.value)}>
            <option value="">Choose volunteer</option>
            {volunteers.map(v => (
              <option key={v.id} value={v.id}>{v.name}</option>
            ))}
          </select>
        </label>
      </div>

      {volunteer && (
        <section className="lookup-form">
          <div className="actions">
            <button onClick={showCertificate}>Certificate</button>
          </div>

          {certificate && (
            <>
              <pre>{certificate}</pre>
              <button onClick={() => setCertificate('')}>Close certificate</button>
            </>
          )}

          <h3>Hours history (total: {total})</h3>

          <div className="lookup-table">
            <table>
              <caption>Volunteer hours history</caption>
              <thead>
                <tr>
                  <th scope="col">Date</th>
                  <th scope="col">Task</th>
                  <th scope="col">Hours</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {logs.map(l => (
                  <tr key={l.id}>
                    <td>{day(l.date)}</td>
                    <td>{l.taskTitle}</td>
                    <td>{l.hours}</td>
                    <td>
                      <button className="danger" onClick={() => deleteLog(l.id)}>Delete</button>
                    </td>
                  </tr>
                ))}
                {!logs.length && (
                  <tr>
                    <td colSpan={4}>No hours recorded yet.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          <h3>Skills</h3>
          <form onSubmit={addSkill}>
            <fieldset>
              <label>
                Skill
                <select value={skillId} onChange={e => setSkillId(e.target.value)} required>
                  <option value="">Choose skill</option>
                  {allSkills.filter(a => !skills.some(s => s.id === a.id)).map(a => (
                    <option key={a.id} value={a.id}>{a.name} ({a.level})</option>
                  ))}
                </select>
              </label>

              <div className="actions">
                <button className="primary" type="submit">Add skill</button>
              </div>
            </fieldset>
          </form>

          <div className="lookup-table">
            <table>
              <caption>Skills</caption>
              <thead>
                <tr>
                  <th scope="col">Skill</th>
                  <th scope="col">Level</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {skills.map(s => (
                  <tr key={s.id}>
                    <td>{s.name}</td>
                    <td>{s.level}</td>
                    <td>
                      <button className="danger" onClick={() => removeSkill(s.id)}>Remove</button>
                    </td>
                  </tr>
                ))}
                {!skills.length && (
                  <tr>
                    <td colSpan={3}>No skills recorded.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>

          <h3>Unavailable dates</h3>
          <form onSubmit={addOffDate}>
            <fieldset>
              <label>
                Date
                <input type="date" value={offDate} onChange={e => setOffDate(e.target.value)} required />
              </label>

              <div className="actions">
                <button className="primary" type="submit">Add</button>
              </div>
            </fieldset>
          </form>

          <div className="lookup-table">
            <table>
              <caption>Unavailable dates</caption>
              <thead>
                <tr>
                  <th scope="col">Date</th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {offDates.map(d => (
                  <tr key={d}>
                    <td>{day(d)}</td>
                    <td>
                      <button className="danger" onClick={() => removeOffDate(d)}>Remove</button>
                    </td>
                  </tr>
                ))}
                {!offDates.length && (
                  <tr>
                    <td colSpan={2}>No unavailable dates recorded.</td>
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

