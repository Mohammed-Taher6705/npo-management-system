import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'

// MVC View: admin login. The check itself is done by UserController (POST /api/users/login).
export default function LoginPage({ onLogin }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const navigate = useNavigate()

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const user = await api.post('/users/login', { role: 'ADMIN', email: email.trim(), password })
      onLogin(user)
      navigate('/admin')
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="lookup-page login-page" aria-labelledby="login-title">
      <p className="eyebrow">NPO Management</p>
      <h1 id="login-title">Admin login</h1>
      <p className="muted">Only administrators can open the admin pages.</p>
      {error && <p className="notice error" role="alert">{error}</p>}
      <form className="lookup-form" onSubmit={submit}>
        <fieldset disabled={busy}>
          <label>Email<input type="email" required value={email} onChange={e => setEmail(e.target.value)} /></label>
          <label>Password<input type="password" required value={password} onChange={e => setPassword(e.target.value)} /></label>
          <div className="actions"><button className="primary" type="submit">{busy ? 'Signing in...' : 'Sign in'}</button></div>
        </fieldset>
      </form>
    </section>
  )
}
