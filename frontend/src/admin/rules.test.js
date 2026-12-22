import test from 'node:test'
import assert from 'node:assert/strict'
import { isAdmin, canDeleteUser, deletePath, notConnected, filterUsers, openNeeds, distributableDonations } from './rules.js'
import { readAdmin, saveAdmin, clearAdmin } from './session.js'

const admin = { id: 'a1', role: 'ADMIN', name: 'Sara Admin', email: 'admin@npo.org' }
const donor = { id: 'd1', role: 'DONOR', name: 'Omar Donor', email: 'omar@mail.com' }
const volunteer = { id: 'v1', role: 'VOLUNTEER', name: 'Laila Helper', email: 'laila@mail.com' }

// a small stand-in for the browser's sessionStorage
function fakeStorage() {
  const items = {}
  return {
    getItem: key => (key in items ? items[key] : null),
    setItem: (key, value) => { items[key] = value },
    removeItem: key => { delete items[key] },
  }
}

test('only a user with the ADMIN role is an admin', () => {
  assert.equal(isAdmin(admin), true)
  assert.equal(isAdmin(donor), false)
  assert.equal(isAdmin(null), false)
})

test('an admin cannot delete their own account', () => {
  assert.equal(canDeleteUser(admin, admin), false)
  assert.equal(canDeleteUser(admin, donor), true)
})

test('a beneficiary is deleted through /beneficiaries, which removes the needs too', () => {
  assert.equal(deletePath({ id: 'b1', role: 'BENEFICIARY' }), '/beneficiaries/b1')
  assert.equal(deletePath(donor), '/users/d1')
  assert.equal(deletePath(volunteer), '/users/v1')
})

test('only a missing endpoint counts as not connected', () => {
  assert.equal(notConnected({ status: 404, message: 'No static resource api/admin/history.' }), true)
  assert.equal(notConnected({ status: 404, message: 'User not found' }), false)
  assert.equal(notConnected({ status: 500, message: 'Internal Server Error' }), false)
})

test('users are filtered by role', () => {
  const users = [admin, donor, volunteer]
  assert.deepEqual(filterUsers(users, 'DONOR', ''), [donor])
  assert.deepEqual(filterUsers(users, 'ALL', ''), users)
})

test('users are searched by name or email, ignoring case', () => {
  const users = [admin, donor, volunteer]
  assert.deepEqual(filterUsers(users, 'ALL', 'LAILA'), [volunteer])
  assert.deepEqual(filterUsers(users, 'ALL', 'npo.org'), [admin])
  assert.deepEqual(filterUsers(users, 'DONOR', 'laila'), [])
})

test('only OPEN needs can receive a distribution', () => {
  const beneficiary = { needs: [{ id: 'n1', status: 'OPEN' }, { id: 'n2', status: 'FULFILLED' }] }
  assert.deepEqual(openNeeds(beneficiary), [{ id: 'n1', status: 'OPEN' }])
  assert.deepEqual(openNeeds(undefined), [])
})

test('only received in-kind donations can be distributed', () => {
  const donations = [
    { id: '1', type: 'IN_KIND', status: 'RECEIVED' },
    { id: '2', type: 'IN_KIND', status: 'PENDING' },
    { id: '3', type: 'MONEY', status: 'COMPLETED' },
  ]
  assert.deepEqual(distributableDonations(donations), [donations[0]])
})

test('a saved admin is read back from the session', () => {
  const storage = fakeStorage()
  saveAdmin(admin, storage)
  assert.deepEqual(readAdmin(storage), admin)
})

test('nobody is logged in before login and after logout', () => {
  const storage = fakeStorage()
  assert.equal(readAdmin(storage), null)
  saveAdmin(admin, storage)
  clearAdmin(storage)
  assert.equal(readAdmin(storage), null)
})

test('a non-admin or broken session does not count as logged in', () => {
  const storage = fakeStorage()
  saveAdmin(donor, storage)
  assert.equal(readAdmin(storage), null)
  storage.setItem('npo-admin', 'not json')
  assert.equal(readAdmin(storage), null)
})
