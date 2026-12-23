# Phase 2 – End-to-end checklist

A walk through the whole system, one module at a time, to show that every pattern works from the React page down to MongoDB.

## Before you start
1. Start MongoDB, the backend (`cd backend`, `mvn spring-boot:run`) and the frontend (`cd frontend`, `npm run dev`).
2. Open http://localhost:5173/health. It must show `Backend: UP | MongoDB: UP`.
3. On an empty database run `node seed/seed.mjs`. It prints the dashboard numbers and the admin login (`admin@npo.org` / `demo1234`).
4. Automated tests: `mvn test` in `backend` (125 tests) and `npm test` in `frontend` (11 tests). On JDK 25 use `mvn test -DargLine="-Dnet.bytebuddy.experimental=true"`, or Mockito cannot mock.

The expected results below are for freshly seeded data, with the steps done in order.

## Log in first (admin login)
The Events, Donations, Volunteers, Beneficiaries and Lookups pages send a guest to the login page, so log in before the rest.

| # | Step | Expected |
|---|---|---|
| 1 | Open http://localhost:5173/admin without logging in | You are sent to the login page. The menu shows "Admin login" only, not the Admin link |
| 2 | Log in as admin with a wrong password | "Wrong email or password" |
| 3 | Log in as `admin@npo.org` / `demo1234` | The dashboard opens and the Admin link appears in the menu. Opening `/login` again goes straight to the dashboard |

## Events (State, Iterator, Decorator, Observer)
| # | Step | Expected |
|---|---|---|
| 4 | Events page, open "Charity gala" | Status UPCOMING. Two attendees: Omar Hassan with "Basic ticket + VIP + Vegetarian meal" at 350, Laila Samir with "Basic ticket" at 100 |
| 5 | Look at the gala's status buttons (do not press one yet, step 23 starts the gala) | Only "Start" (ONGOING) and "Cancel event" (CANCELLED) are offered. The backend refuses to complete an upcoming event ("has not started yet") |
| 6 | Send a reminder for the gala | Saved as SENT with 2 recipients, and both attendees get a notification |
| 7 | Open "First aid workshop" (1 seat) | Karim Adel is registered, Laila Samir is on the waiting list |
| 8 | Cancel Karim's registration | Laila moves from the waiting list to the attendees automatically and is notified |
| 8a | Open the gala again and change its location under "Edit event" | "Event saved. Attendees were notified." Omar's notifications show the new place |

## Donations (Factory Method, Strategy, Adapter, Template Method, Façade)
| # | Step | Expected |
|---|---|---|
| 9 | Donations page, "All donations" | 2 money donations, both COMPLETED (one cash, one through the external gateway adapter), and 2 in-kind donations, both RECEIVED |
| 10 | Record a new money donation and take the payment | The donation becomes COMPLETED and the donor's total goes up by the amount |
| 10a | Set that new donation to CANCELLED | You are asked to confirm the refund. The donation is refunded, and its status cannot change any more |
| 11 | Open the document of a completed donation | A "DONATION RECEIPT" with the ImpactHub header and the issue date |
| 12 | Open the tax document of Omar Hassan | A "TAX DEDUCTION STATEMENT" listing his completed and received donations with the total |
| 13 | Users page, notification history of Sara Admin | One "Donation ... was received" message per donation (Observer) |

## Volunteers (Template Method)
| # | Step | Expected |
|---|---|---|
| 14 | Volunteers page, open Laila Samir | 4 hours logged on "Pack food boxes" |
| 15 | Open her certificate | A "CERTIFICATE OF APPRECIATION" with her total hours |
| 15a | Open the task "First aid desk" and assign Karim Adel | Refused: the task needs the skill First aid, which only Laila has |

## Beneficiaries (Observer)
| # | Step | Expected |
|---|---|---|
| 16 | Beneficiaries page, add a HIGH priority need | Every admin gets an "URGENT" notification |

## Admin pages (Façade, distributions)
| # | Step | Expected |
|---|---|---|
| 17 | Dashboard | 7 users (2 donors, 2 volunteers, 2 beneficiaries), 5 donations, 2 events, 4 needs, 1 distribution (step 10 added a donation and step 16 a need) |
| 18 | Admin, Users: filter by DONOR, search "omar" | Only Omar Hassan is listed. Your own row shows "You" and has no Delete button |
| 19 | Admin, Distributions: impact report | 25% of needs fulfilled, 5 items given out, 1 family served |
| 20 | Give Hany Fathy's food need 100 food boxes | Refused: "Insufficient available quantity" (35 are in stock) |
| 21 | Give the same need 3 food boxes | Saved. The need is fulfilled, the report shows 50%, 8 items and 2 families, stock is 32 |
| 22 | Log out | Back on the login page, and the Admin link is gone |

## Admin backend (Command, Proxy)
Log in again first (step 22 logged you out). The pages call `GET /api/admin/history`, `POST /api/admin/undo` and `GET /api/admin/logs` with the session cookie (`frontend/src/admin/adminApi.js`). The history and the log are kept in memory, so restarting the backend empties both.

| # | Step | Expected |
|---|---|---|
| 23 | Open Admin, Command history. Then press "Start" on the "Charity gala" (Events page) and look at the history again | The distribution from step 21 is already listed ("Distributed 3 x Food box to Hany Fathy"), above the distribution and assignment made by the seed script if the backend has not restarted since. The status change appears at the top: ChangeEventStatus, "Changed event 'Charity gala' from UPCOMING to ONGOING", by Sara Admin. Assigning a volunteer and deleting a user are listed the same way |
| 24 | Press "Undo last command" | "Undone: Changed event 'Charity gala' from UPCOMING to ONGOING". The gala is UPCOMING again and the entry leaves the history. If a change can no longer be taken back (for example the event was deleted since), the page says why and drops that entry |
| 25 | Admin, Admin logs | Newest first, one line for every call that went through the proxy, page views included (for example "View dashboard", "Change event status", "Undo last command"), with the user's name and Allowed or Denied |
| 26 | Call an admin endpoint without logging in and then as a donor (commands below), and refresh Admin logs | `401` "Please log in first", then `403` "Administrator access required". Both are listed as Denied, by "Not logged in" and "Omar Hassan" |

Commands for step 26 (Git Bash, from any folder; delete `donor.txt` afterwards):
```bash
curl http://localhost:8080/api/admin/history
curl -c donor.txt -H "Content-Type: application/json" -d "{\"role\":\"DONOR\",\"email\":\"omar@mail.com\",\"password\":\"demo1234\"}" http://localhost:8080/api/users/login
curl -b donor.txt http://localhost:8080/api/admin/history
```
