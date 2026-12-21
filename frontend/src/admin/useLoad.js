import { useEffect, useState } from 'react'

// Loads data when the page opens and again after reload() is called.
export function useLoad(loader) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    let active = true
    loader()
      .then(result => { if (active) { setData(result); setError(null) } })
      .catch(e => { if (active) setError(e) })
    return () => { active = false }
    // the loader is the same for the whole life of a page, so only revision starts a new load
  }, [revision])

  return { data, error, reload: () => setRevision(value => value + 1) }
}
