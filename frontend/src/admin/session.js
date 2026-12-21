import { isAdmin } from './rules.js'

// The logged-in admin is kept in sessionStorage, so it is gone when the tab closes.
const KEY = 'npo-admin'

export function readAdmin(storage = sessionStorage) {
  try {
    const user = JSON.parse(storage.getItem(KEY))
    return isAdmin(user) ? user : null
  } catch {
    return null
  }
}

export function saveAdmin(user, storage = sessionStorage) {
  storage.setItem(KEY, JSON.stringify(user))
}

export function clearAdmin(storage = sessionStorage) {
  storage.removeItem(KEY)
}
