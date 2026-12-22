# Phase 2 – End-to-end checklist

A walk through the whole system, one module at a time, to show that every pattern works from the React page down to MongoDB.

## Before you start
1. Start MongoDB, the backend (`cd backend`, `mvn spring-boot:run`) and the frontend (`cd frontend`, `npm run dev`).
2. Open http://localhost:5173/health. It must show `Backend: UP | MongoDB: UP`.
3. On an empty database run `node seed/seed.mjs`. It prints the dashboard numbers and the admin login (`admin@npo.org` / `demo1234`).
4. Automated tests: `mvn test` in `backend` (48 tests) and `npm test` in `frontend` (9 tests).

The expected results below are for the seed data.

## Events (State, Iterator, Decorator, Observer)
| # | Step | Expected |
|---|---|---|
| 1 | Events page, open "Charity gala" | Status UPCOMING. Two attendees: Omar Hassan with "Basic ticket + VIP + Vegetarian meal" at 350, Laila Samir with "Basic ticket" at 100 |
| 2 | Change the gala's status | Only ONGOING and CANCELLED are offered. COMPLETED is refused for an upcoming event ("has not started yet") |
| 3 | Send a reminder for the gala | Saved as SENT with 2 recipients, and both attendees get a notification |
| 4 | Open "First aid workshop" (1 seat) | Karim Adel is registered, Laila Samir is on the waiting list |
| 5 | Cancel Karim's registration | Laila moves from the waiting list to the attendees automatically and is notified |

## Donations (Factory Method, Strategy, Adapter, Template Method, Façade)
| # | Step | Expected |
|---|---|---|
| 6 | Donations page, "All donations" | 2 money donations, both COMPLETED (one cash, one through the external gateway adapter), and 2 in-kind donations, both RECEIVED |
| 7 | Record a new money donation and take the payment | The donation becomes COMPLETED and the donor's total goes up by the amount |
| 8 | Open the document of a completed donation | A "DONATION RECEIPT" with the ImpactHub header and the issue date |
| 9 | Open the tax document of Omar Hassan | A "TAX DEDUCTION STATEMENT" listing his completed and received donations with the total |
| 10 | Users page, notification history of Sara Admin | One "Donation ... was received" message per donation (Observer) |

## Volunteers (Template Method)
| # | Step | Expected |
|---|---|---|
| 11 | Volunteers page, open Laila Samir | 4 hours logged on "Pack food boxes" |
| 12 | Open her certificate | A "CERTIFICATE OF APPRECIATION" with her total hours |

## Beneficiaries (Observer)
| # | Step | Expected |
|---|---|---|
| 13 | Beneficiaries page, add a HIGH priority need | Every admin gets an "URGENT" notification |

## Admin pages (login, Façade, distributions)
| # | Step | Expected |
|---|---|---|
| 14 | Open http://localhost:5173/admin without logging in | You are sent to the login page. The menu shows "Admin login" only, not the Admin link |
| 15 | Log in as admin with a wrong password | "Wrong email or password" |
| 16 | Log in as `admin@npo.org` / `demo1234` | The dashboard opens and the Admin link appears in the menu |
| 17 | Dashboard | 7 users (2 donors, 2 volunteers, 2 beneficiaries), 4 donations, 2 events, 3 needs, 1 distribution |
| 18 | Admin, Users: filter by DONOR, search "omar" | Only Omar Hassan is listed. Your own row shows "You" and has no Delete button |
| 19 | Admin, Distributions: impact report | 33.33% of needs fulfilled, 5 items given out, 1 family served |
| 20 | Give Hany Fathy's food need 100 food boxes | Refused: "Insufficient available quantity" (35 are in stock) |
| 21 | Give the same need 3 food boxes | Saved. The need is fulfilled, the report shows 66.67%, 8 items and 2 families, stock is 32 |
| 22 | Log out | Back on the login page, and the Admin link is gone |

## Admin backend (Command, Proxy)
These steps need the admin backend to be running with the rest. Until then the two pages say "The admin backend is not connected yet".
The pages call `GET /api/admin/history`, `POST /api/admin/undo` and `GET /api/admin/logs` with the admin's id in an `X-User-Id` header (all in `frontend/src/admin/adminApi.js`, with the fields each list needs).

| # | Step | Expected |
|---|---|---|
| 23 | Do an admin action (assign a volunteer, change an event status, delete a user, distribute a resource) | It appears at the top of Admin, Command history |
| 24 | Press "Undo last command" | The action is reversed and leaves the history |
| 25 | Admin, Admin logs | One line per admin action with who did it and whether the proxy allowed it |
| 26 | Call an admin endpoint as a non-admin user | Refused by the proxy, and the refusal is in the logs |
