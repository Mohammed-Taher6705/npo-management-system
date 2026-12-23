# Milestone 2 – Core Modules and Facade Pattern

- **Project:** NPO Management System
- **Responsibility:** Member 4 – Core Modules
- **Branch:** `phase2-facade-core`

## 1. Overview

This task focuses on simplifying the donation workflow, implementing resource distribution, and providing dashboard statistics and impact reports.

The Facade Design Pattern was introduced to coordinate existing subsystems without changing the original donation API contract.

## 2. Facade Design Pattern

The `NpoFacade` class provides three main operations:

- `makeDonation()` – Registers donations, coordinates payment processing, and generates receipts when applicable.
- `getDashboardStats()` – Collects system-wide statistics from MongoDB.
- `getImpactReport()` – Calculates resource distribution and beneficiary impact metrics.

### Pattern Integration

The Facade works with several existing design patterns:

| Pattern | Responsibility |
|---|---|
| Facade | Simplifies subsystem interactions |
| Factory Method | Creates and registers donations |
| Strategy | Supports different payment methods |
| Adapter | Integrates the external payment gateway |
| Observer | Handles donation notifications |
| Template Method | Generates donation receipts |
| Singleton | Provides shared database access |

## 3. Resource Distribution

The distribution module records resources delivered to beneficiaries using a dedicated MongoDB collection named `distributions`.

Each distribution contains:

- Distribution ID
- Beneficiary ID
- Need ID
- Donation ID
- Item name
- Distributed quantity
- Distribution date

### Business Rules

- The beneficiary must exist.
- The selected need must belong to the beneficiary.
- The need must be open.
- Only received in-kind donations can be distributed. An in-kind donation is RECEIVED as soon as it is recorded.
- A donation whose items were already distributed cannot be deleted, cancelled or set back to PENDING.
- The requested quantity must be positive.
- The requested quantity cannot exceed available stock.
- Duplicate distributions for the same need are rejected.
- Successful distributions mark the associated need as fulfilled.
- ObjectIds are normalized before storage and comparison.

Available stock is calculated as:

`Available Quantity = Original Quantity - Total Distributed Quantity`

## 4. Dashboard Statistics

The dashboard provides:

- Total users, donors, volunteers, and beneficiaries.
- Total donations, monetary donations, and in-kind donations.
- Total events.
- Total, fulfilled, and open needs.
- Total distributions.

## 5. Impact Report

The impact report includes:

| Metric | Description |
|---|---|
| Total Needs | Number of registered needs |
| Fulfilled Needs | Number of completed needs |
| Open Needs | Number of outstanding needs |
| Fulfillment Rate | Percentage of fulfilled needs |
| Total Items Distributed | Sum of distributed quantities |
| Total Distributions | Number of distribution records |
| Families Served | Number of distinct beneficiaries receiving resources |

The fulfillment rate is calculated as:

`Fulfillment Rate = (Fulfilled Needs / Total Needs) × 100`

When no needs exist, the fulfillment rate is zero.

## 6. API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/donations` | Register a donation through the Facade |
| GET | `/api/facade/dashboard` | Retrieve dashboard statistics (admin only) |
| GET | `/api/facade/impact` | Retrieve the impact report (admin only) |
| POST | `/api/distributions` | Create a resource distribution (admin only) |
| GET | `/api/distributions` | List distribution records |
| GET | `/api/distributions/{id}` | Retrieve a specific distribution |
| GET | `/api/distributions/available/{donationId}` | Check available stock |

### Distribution Request

```json
{
  "beneficiaryId": "<beneficiary-id>",
  "needId": "<need-id>",
  "donationId": "<donation-id>",
  "quantity": 3
}
```

### HTTP Responses

| Status | Meaning |
|---|---|
| 200 | Successful retrieval |
| 201 | Distribution created |
| 400 | Invalid input |
| 404 | Distribution not found |
| 409 | Business rule conflict |
| 500 | Unexpected server error or operation requiring verification |

## 7. Implementation Files

### New Source Files

- `Distribution.java`
- `DistributionService.java`
- `DistributionController.java`
- `NpoFacade.java`
- `FacadeController.java`

### Modified Source Files

- `DonationController.java`

### New Test Files

- `DistributionServiceTest.java`
- `DistributionControllerTest.java`
- `NpoFacadeTest.java`
- `FacadeStatisticsTest.java`

## 8. Testing

The original project contained 21 automated tests. This task introduced 23 additional tests.

| Test Class | Passed Tests |
|---|---:|
| DistributionServiceTest | 13 |
| DistributionControllerTest | 2 |
| NpoFacadeTest | 4 |
| FacadeStatisticsTest | 4 |
| Existing Project Tests | 21 |
| Total | 44 |

### Automated Test Results

- Tests executed: 44
- Tests passed: 44
- Failures: 0
- Errors: 0
- Skipped: 0
- Build status: SUCCESS

### End-to-End Testing

The following scenarios were verified using live REST API requests:

- Monetary donation registration and payment.
- Donor contribution updates.
- Donation receipt retrieval.
- Donation notification record creation.
- In-kind donation registration.
- Resource distribution.
- Automatic need fulfillment.
- Available stock calculation.
- Dashboard statistics.
- Impact report calculation.
- Duplicate distribution rejection.
- Insufficient stock rejection.
- Uppercase and lowercase ObjectId handling.

## 9. Bug Fixes

Two issues were identified during live API testing.

### Incorrect HTTP Status

Rejected distributions initially returned HTTP 500 instead of HTTP 409.

The controller exception handler was updated to return the appropriate conflict response.

### ObjectId Case Sensitivity

Uppercase ObjectIds could produce incorrect available stock calculations because distribution references were stored as strings.

ObjectId normalization was introduced to ensure consistent storage and comparison.

Regression tests were added for both issues.

### Donation Status Rules

- A money donation becomes COMPLETED only through a payment, and can be paid only once.
- A paid money donation can only be cancelled, and a cancelled money donation cannot be reopened. Cancelling a paid one refunds the payment.
- The donor's total is added up again after every payment, status change or deletion.
- A request that breaks these rules returns HTTP 409.

`DonationRulesTest` and `DeletedAccountsTest` cover these rules and records that point to deleted accounts.

## 10. Running the Project

Requirements:

- Java 17 or later
- Apache Maven
- MongoDB
- Spring Boot

From the backend directory, with MongoDB running, run the automated tests:

```bash
mvn clean test
```

Start the backend:

```bash
mvn spring-boot:run
```

The backend runs on `localhost:8080`.

## 11. Integration Notes and Limitations

- Existing donation API response structures were preserved.
- Creating a distribution and reading the reports go through `AdminServiceProxy` (admins only), and a distribution can be undone from the admin command history.
- Frontend integration must be verified with the frontend team.
- Distribution synchronization protects operations within the same service instance.
- Multi-document operations are not fully atomic under the current standalone MongoDB configuration.
- A successful distribution fulfills one complete need because the current need model does not specify a required quantity.
- Item-to-need category matching is not currently enforced.
- Families served represents distinct beneficiary records rather than independently verified households.
- Receipt generation is coordinated by the Facade, while the existing receipt endpoint remains available.
- Live testing verified notification records, not external email delivery.

## 12. Conclusion

The core modules and Facade implementation were completed and tested successfully. The donation workflow is now coordinated through a simplified interface, while the distribution module tracks resource delivery, available inventory, and beneficiary impact.

All 44 automated tests of that stage passed. The module has since been integrated with the rest of the system; `PHASE2-CHECKLIST.md` has the current test count and the full walk-through.