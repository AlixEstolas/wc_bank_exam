# 1. How to run it and run the tests.

## Prerequisites

### Docker (recommended)

- Docker Desktop (Windows/macOS) or Docker Engine with the Compose plugin (Linux).
- PowerShell 5.1+ only if you want to use `console-ui.ps1`.
- No JDK or MongoDB installation is needed on the host; the images build and run everything.

Verify with:

```powershell
docker --version
docker compose version
```

## Run with Docker

From the repository root:

```powershell
docker compose up --build
```

This starts five containers (`mongo`, `cms`, `transactions`, `virtual-card`, `backend`) on a shared network. On the host:

- Backend: http://localhost:8089
- CMS: http://localhost:8067
- Transactions: http://localhost:8070
- Virtual card: http://localhost:8072
- MongoDB: `mongodb://localhost:27017/local`

The services reach each other by container name (`http://cms:8067`, `http://transactions:8070`,
`http://virtual-card:8072`, `mongodb://mongo:27017/local`); see `docker-compose.yml`.

Useful commands:

```powershell
docker compose up --build -d      # start in the background
docker compose ps                 # show container status
docker compose logs -f backend    # follow a service's logs
docker compose down               # stop and remove containers (data is kept)
docker compose down -v            # also delete the MongoDB volume (fresh start)
```

Data persists in the `mongo_data` volume between restarts. The images build with Maven inside Docker (multi-stage), so
the first build takes a few minutes.

## Configuration

All connection targets can be overridden with environment variables (or the equivalent `--app.*` / `--spring.*`
arguments):

| Variable                    | Used by               | Default                           |
|-----------------------------|-----------------------|-----------------------------------|
| `SPRING_MONGODB_URI`        | all services          | `mongodb://localhost:27017/local` |
| `APP_CMS_BASE_URL`          | backend, transactions | `http://localhost:8067`           |
| `APP_TRANSACTIONS_BASE_URL` | backend               | `http://localhost:8070`           |
| `APP_VIRTUAL_CARD_BASE_URL` | backend               | `http://localhost:8072`           |

`docker-compose.yml` sets these to the container names so the same jars work unchanged in both modes.

## Console UI

With the Backend (and its dependencies) running:

- Right-click `console-ui.ps1` then click `Run with powershell`

OR go to the root folder of the project, open Command Prompt and then enter command:

```powershell
powershell -ExecutionPolicy Bypass -File .\console-ui.ps1
```

The script talks to `http://localhost:8089`. If you change the Backend's host port, update `$BackendBase` at the top of
`console-ui.ps1`.

# 2. Key decisions — especially how you handle CMS slowness, timeouts, and changes that are not immediately effective — and the trade-offs you accepted.

- I handled CMS slowness by adding a retry to the GET method this will retry the api call and help a more smoother user
  experience despite the CMS issues.
- For POST requests, I added a mongoDB "processingCache" collection. This will make sure that edits to the card remain
  PENDING until the CMS system finally finishes saving the changes. It also helps prevent duplicate edits to the card. A
  user would not be able to edit the card multiple times while a PENDING operation is ongoing which would prevent data
  from being lost due to conflicting changes and state differences during save (e.g. 1st request has 50 second delay but
  2nd request has 12 second delay). When the CMS is restarted, the processingCache will keep the record, this is ok
  because these records will expire after 65 seconds (5 seconds beyond the 60s maximum CMS POST delay). The trade off
  would be user limited user actions but in this case data integrity is better than making more edits available to the
  user. There are things that can be done to mitigate this such as building changes on top of existing processingCache
  records however to keep the app simple during my limited time I chose not to add this for now.
- The PENDING changes are shown in the headers instead of the payload. This is to keep the returned Card object clean.
  Any app that would require information on pending changes would be able to retrieve the details from the headers
- When creating a Virtual Card, I made the decision to not save nor show the CVV and Expiry Date a second time. This is
  because the app I based it on, BDO Online, does not show the CVV and Expiry Date of their cards.
- When turning a transaction into an Installment, I made the choice to mock the "calculation provider" as an actual
  microservice to mimic what I think would be the behavior in the shared repo.
- While developing, I chose to do 2 things that would make the testing easier for examiners: 1. A powershell console
  "UI" to make it easier to do requests. 2. A test data generator in the UI to make it easier for mock data to be
  available.
- I chose to use Docker containers as this would make it easier for examiners to test my work.
- The customer identity comes from an `X-Customer-Id` header sent by the caller, standing in for the authenticated
  customer ID a real gateway would provide. Every card route and the per-user routes (`GET /user/{userId}`,
  `POST /user/{userId}/virtual-card`) require it (400 when missing, 404 when it does not match the requested resource),
  since a virtual card CVV must only ever be shown to the card's owner. There is no real authentication, and
  `POST /test/user` (creates a user + 3 cards) and `GET /user` (lists users) are left open as test/demo helpers.

# 3. What you left out and what you would do next with more time.

- I left out encryption due to time constraints and for simplicity's sake. If i was given a chance to work on this
  project again I would encrypt data between APIs and sensitive data within the collections.
- I didn't let the user edit more fields while an ongoing change is PENDING. Given another chance I would try to find a
  way to keep states fresh whenever multiple edits come in.

# 4. Questions you would take to the Product Owner or Tech Lead before this went to production.

1. do we ignore new changes while a change is still ongoing?
2. documentation of the CMS API contracts
3. do we stop the card from spending while card changes are pending? If payment operations are in a microservice outside
   our team's responsibility then we would need to give that payment microservice a network access request.
4. I would need the endpoint for requesting a new card otherwise this feature can only be partially shipped. Because
   from the brief it seems that we don't control the creation of new cards.
5. I would need the endpoint for requesting an installment otherwise this feature can not be realistically shipped with
   any meaningful purpose (interest rate, available terms, etc). I would propose an email sending feature to be sent to
   the relevant department until this endpoint is received.
6. is the "PENDING" and "APPLIED" per-field or for the whole card no matter how small the change?
8. Maximum and Minimum transaction limits?

# 5. AI usage notes — which tools you used, what they generated, and what you changed, rejected, or verified yourself, with one or two concrete examples.

- i used Qoder as my AI-assistant.
- They generated the whole Transactions, Installments, and Virtual Card generation flow
- Some of the creations that they made that I rejected/modified were:
    1. it tried to create a JSONValidator with the strictest validation possible for the Edit Control ChangeList. I
       rejected and reverted this because the code it was about to generate was way too over-engineered and it would
       make additions to this changeList very tedious.
    1. the first implementation of the project made it rely too much on a single collection. This would make it
       difficult to use the processingCache trick to handle the slow persistence of data. Not to mention that it would
       be logically unsound given that the reason for the slowdown is likely that collection.
    2. The "60 seconds" that the original brief outlined was taken by the LLM as a fixed schedule instead of a variable
       delay for the API. I had to stop it before it generated a plan.
    3. I tried to use harness engineering for this project but quickly found out that the gaps being left behind for the exam are causing it to assume and give me suggestions that are way too much work and over-engineered for this demo. I scrapped it after the first execution.

# WC Bank Cards

Four Spring Boot services backed by MongoDB, plus a PowerShell console client:

| Component    | Directory                            | Port  | Purpose                                          |
|--------------|--------------------------------------|-------|--------------------------------------------------|
| Backend      | `wc_bank_backend`                    | 8089  | Public API consumed by the console UI            |
| CMS          | `wc_bank_cms`                        | 8067  | Card management system (card creation, controls) |
| Transactions | `wc_transactions_department_service` | 8070  | Transactions, installments, loans                |
| Virtual card | `wc_virtual_card_service`            | 8072  | Virtual card creation                            |
| MongoDB      | —                                    | 27017 | Shared database (`local`) for all four services  |
| Console UI   | `console-ui.ps1`                     | —     | Interactive PowerShell client for the Backend    |

