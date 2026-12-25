# NPO Management System (CSE336 – Design Patterns)

A management system for a non-profit organization: donations, volunteers, events, beneficiaries and communication.

| Layer | Tech | Folder |
|---|---|---|
| View | React (Vite) | `frontend/` |
| Controller + Model | Java 17, Spring Boot (web only) | `backend/` |
| Database | MongoDB (plain Java driver, `DatabaseConnection` Singleton) | – |

## Live site
https://npo-management-system-production.up.railway.app

Hosted on Railway (Docker) with a MongoDB Atlas database, built from the `hosting` branch. That branch adds
`Dockerfile`, `.dockerignore` and one method in `WebConfig`, so Spring Boot also serves the built React pages.
`MONGODB_URI` is set in Railway only, never in the repository. The site holds demo data only (login: step 4 below).

## Requirements
- JDK 17+ and Maven
- VS Code with the *Extension Pack for Java* and *Spring Boot Extension Pack*
- Node.js 20+
- MongoDB Community Server (local) or a MongoDB Atlas cluster

## Run
1. Start MongoDB (local default: `mongodb://localhost:27017`).
   For Atlas, set the `MONGODB_URI` environment variable before running the backend.
2. Backend (port 8080): open the project folder in VS Code and run `NpoApplication`
   from the Run and Debug panel, or from a terminal:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
3. Frontend:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Open http://localhost:5173. The Health page (http://localhost:5173/health) must show `Backend: UP | MongoDB: UP`.
4. Demo data (optional): with the backend running, `node seed/seed.mjs` adds users of every role, events,
   donations, needs and one distribution through the REST API. Admin login: `admin@npo.org` / `demo1234`.
5. Tests: `cd backend` then `mvn test` (MongoDB must be running), and `cd frontend` then `npm test`.
   On JDK 25 the backend tests need one more argument, see step 4 of `PHASE2-CHECKLIST.md`.
6. Full walk-through of every module: `PHASE2-CHECKLIST.md`.

## Design patterns (Phase 1)
| Pattern | Where | What it does |
|---|---|---|
| Singleton | `DatabaseConnection`, `CommandInvoker` (Phase 2) | One shared, thread-safe MongoDB connection for the whole app, and one shared command history |
| Factory Method | `DonationCreator` → `MoneyDonationCreator`, `InKindDonationCreator` | The creator subclass decides which donation type is created |
| Strategy | `Notification` + `EmailStrategy`, `SMSStrategy`, `SocialMediaStrategy` | Each user's preferred channel decides how messages are formatted and sent |
| Strategy | `MoneyDonation` + `CashPayment`, `CheckPayment`, `OnlinePayment` | The payment method is chosen at runtime, and a cancelled donation is refunded the way it was paid |
| Observer | `Event`, `Donation`, `VolunteerTask`, `Need` (subjects) → `User` (observer) | Interested users are notified when something changes |
| Decorator | `BasicTicket` + `VIPDecorator`, `MealDecorator` | Event ticket extras are added by wrapping the basic ticket |
| MVC | Model: `com.npo.*` classes · Controller: `*Controller` · View: React pages | Each module has its own controller and React page |

## Design patterns (Phase 2)
| Pattern | Where | What it does |
|---|---|---|
| State | `Event` + `EventState` → `UpcomingState`, `OngoingState`, `CompletedState`, `CancelledState` | What an event allows (register, remind, cancel) depends on its current state |
| Adapter | `PaymentGatewayAdapter` wraps `ExternalPaymentGateway` | The external gateway (amounts in cents, its own method names) is used as a normal `IPaymentMethod` |
| Template Method | `DocumentGenerator.generate()` → `DonationReceipt`, `TaxDocument`, `VolunteerCertificate` | Every document is built in the same steps (header, body, footer); each subclass fills in its own title and body, and may override the footer |
| Façade | `NpoFacade` (`makeDonation`, `getDashboardStats`, `getImpactReport`) | One simple entry point over the donation, payment, receipt and statistics classes; the controllers and the admin dashboard call it instead of each subsystem |
| Command | `Command` → `ChangeEventStatus`, `AssignVolunteer`, `DeleteUser`, `DistributeResource`, run by `CommandInvoker` (one shared instance) | Each of these four admin changes is an object with `execute` and `undo`; the invoker runs it, keeps the history and can undo the newest one |
| Proxy | `AdminService` → `AdminServiceProxy`, `RealAdminService` | Protection proxy: it checks that the caller is an administrator and logs the attempt, and only then forwards the call to the real service. `AdminInterceptor` uses the same check for every other endpoint |

## Client requirements
Requirements collected from users, on top of the basic project description:

1. **Event waiting list:** when an event is full, new registrations join a waiting list. When a seat opens, the first person waiting is registered automatically and notified.
2. **Volunteer unavailable dates:** volunteers can mark dates they are not available. They cannot be assigned to a task on those dates.
3. **Urgent-need alert:** when a beneficiary need is added (or raised) with HIGH priority, every admin is alerted immediately.
4. **Ticket options:** attendees can add VIP access (+200) and/or a meal (+50, Standard or Vegetarian) to the basic ticket (100).
5. **Payment methods:** money donations can be paid by cash, check, online card or an external payment gateway.
6. **Preferred communication channel:** each user chooses Email, SMS or Social media for their notifications, and can change it at any time.
7. **Attendance tracking:** admins can mark which registered attendees actually attended an event.
8. **Qualified volunteers:** a task can belong to an event and can require a skill. Only volunteers who have that skill can be assigned.
9. **Refunds:** cancelling a paid money donation refunds the payment. A cancelled money donation cannot be reopened.
10. **Several currencies:** totals and tax statements are given per currency. In-kind values are in EGP.

## Access
- Without logging in, only the health check, registering and logging in are available.
- Everything else needs an administrator. A logged-in donor, volunteer or beneficiary can use the API for their own account only.
- The first administrator can register freely; after that only an administrator can add another. The last one cannot be deleted.
- Passwords are stored as salted PBKDF2 hashes. Accounts from before this change are converted at their next login.

## Lookup tables (CRUD)
| Lookup | Extra field | Used by |
|---|---|---|
| `Skill` | level (Beginner / Intermediate / Advanced) | `Volunteer`, `VolunteerTask` (required skill) |
| `ItemCategory` | unit | `InKindDonation` |
| `NeedCategory` | description | `Need` (beneficiaries) |

## Package ownership
| Package | Owner | Contents |
|---|---|---|
| `common` | shared | `DatabaseConnection` (Singleton), `IObserver`, `ISubject`, the admin proxy (`AdminService`, `AdminServiceProxy`, `RealAdminService`), `AccessLog`, `AdminController`, `AdminInterceptor`, `WebConfig` |
| `user` | A | `User`, `Donor`, `Volunteer`, `Beneficiary`, `Admin`, `PasswordHasher`, `UserController` |
| `notification` | A | `Notification`, `ICommunicationStrategy`, Email/SMS/SocialMedia strategies |
| `event` | A | `Event`, `Registration`, `EventController` |
| `ticket` | A | `ITicket`, `BasicTicket`, `TicketDecorator`, `VIPDecorator`, `MealDecorator` |
| `donation` | B | `Donation`, `MoneyDonation`, `InKindDonation`, Creators, `DonationController` |
| `payment` | B | `IPaymentMethod`, Cash/Check/Online payments, `PaymentGatewayAdapter`, `ExternalPaymentGateway`, `SavedPayment` |
| `volunteer` | B | `VolunteerTask`, `HoursLog`, `VolunteerController` |
| `beneficiary` | B | `Need`, `BeneficiaryController` |
| `lookup` | B | `LookupTable`, `ItemCategory`, `Skill`, `NeedCategory`, `LookupController` |
| `document` | B | `DocumentGenerator`, `DonationReceipt`, `TaxDocument`, `VolunteerCertificate` |
| `facade` | Phase 2 | `NpoFacade`, `FacadeController` |
| `distribution` | Phase 2 | `Distribution`, `DistributionService`, `DistributionController` |
| `command` | Phase 2 | `Command`, `CommandInvoker`, `HistoryEntry`, `ChangeEventStatus`, `AssignVolunteer`, `DeleteUser`, `DistributeResource` |

## Frontend pages
| Route | Page | Shows |
|---|---|---|
| `/` | – | Opens the admin dashboard, or the login page |
| `/lookups` | Lookups | CRUD for the 3 lookup tables |
| `/users` | Users | Register users, change channel (Strategy), view notifications (Observer) |
| `/events` | Events | Events, tickets (Decorator), waiting list, attendance, editing and status changes (Observer, State), reminders |
| `/donations` | Donations | Money / in-kind donations (Factory Method), payments (Strategy, Adapter), refunds, receipts and tax documents (Template Method) |
| `/volunteers` | Volunteers | Tasks (optional event and required skill), assignment, hours, skills, unavailable dates, volunteer certificate (Template Method) |
| `/beneficiaries` | Beneficiaries | Beneficiaries, needs, urgent alerts to admins |
| `/health` | Health | Backend and MongoDB status |
| `/login` | Admin login | Signs an admin in; the Admin link in the menu appears only after that |
| `/admin` | Admin dashboard | System totals from `NpoFacade.getDashboardStats()` (Façade) |
| `/admin/users` | User management | All users, filter by role, search, delete |
| `/admin/distributions` | Distributions | Give a received in-kind donation to a beneficiary's open need; impact report (Façade) |
| `/admin/history` | Command history | Executed admin commands, newest first, with who ran them; "Undo last command" reverses the newest one (Command). Kept in memory, so restarting the backend empties it |
| `/admin/logs` | Admin logs | Every call that went through the protection proxy, allowed or denied, with the user's name (Proxy). Kept in memory too |

## Rules
- No `System.out` in model/pattern classes. Output belongs to the React views.
- REST style: `GET /api/x`, `GET /api/x/{id}`, `POST /api/x`, `PUT /api/x/{id}`, `DELETE /api/x/{id}`.
- Work on your own branch, then merge into `main` after each step.

## MongoDB collections
`users` (field `role`), `donations` (field `type`), `events` (registrations and waiting list embedded),
`volunteerTasks`, `hoursLogs`, `needs`, `notifications`, `distributions`,
`skills`, `item_categories`, `need_categories` (lookup tables).
