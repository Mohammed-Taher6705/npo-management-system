// Shown while the admin backend (Command + Proxy) is not part of the running backend.
export default function NotConnected({ title, needs }) {
  return (
    <>
      <h1>{title}</h1>
      <p className="notice error" role="alert">
        The admin backend is not connected yet. This page needs {needs}.
      </p>
    </>
  )
}
