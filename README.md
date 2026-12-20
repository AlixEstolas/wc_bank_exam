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

# 1. How to run it and run the tests.

## Prerequisites

### Docker (recommended)

- Docker Desktop (Windows/macOS) or Docker Engine with the Compose plugin (Linux).
- PowerShell 5.1+ only if you want to use `console-ui.ps1` or `test-data.ps1`.
- JDK 25+ only if you want to run the automated Maven tests on the host (not needed for Docker).
- No MongoDB installation is needed on the host; the images build and run everything.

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

This starts five containers (`mongo-ai-native-exam-instance`, `cms`, `transactions`, `virtual-card`, `backend`) on a shared network. On the host:

- Backend: http://localhost:8089
- CMS: http://localhost:8067
- Transactions: http://localhost:8070
- Virtual card: http://localhost:8072
- MongoDB: `mongodb://localhost:27017/local`

The services reach each other by container name (`http://cms:8067`, `http://transactions:8070`,
`http://virtual-card:8072`, `mongodb://mongo-ai-native-exam-instance:27017/local`); see `docker-compose.yml`.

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

## Run the automated tests

Each of the four Spring Boot services has its own Maven wrapper and test suite. The tests are unit and MockMvc tests
with mocked repositories/clients, so they need **no MongoDB and no running services** — only a host JDK 25+ (the
wrapper downloads Maven itself).

From the repository root:

```powershell
Push-Location wc_bank_backend; .\mvnw.cmd test; Pop-Location
Push-Location wc_bank_cms; .\mvnw.cmd test; Pop-Location
Push-Location wc_transactions_department_service; .\mvnw.cmd test; Pop-Location
Push-Location wc_virtual_card_service; .\mvnw.cmd test; Pop-Location
```

In Git Bash / Linux / macOS, use `./mvnw test` inside each service directory:

```bash
(cd wc_bank_backend && ./mvnw test)
(cd wc_bank_cms && ./mvnw test)
(cd wc_transactions_department_service && ./mvnw test)
(cd wc_virtual_card_service && ./mvnw test)
```

Expected results (105 tests total):

| Service                              | Tests |
|--------------------------------------|-------|
| `wc_bank_backend`                    | 49    |
| `wc_bank_cms`                        | 33    |
| `wc_transactions_department_service` | 16    |
| `wc_virtual_card_service`            | 7     |

Surefire reports land in `<service>/target/surefire-reports/`. You can also run these with Docker if you do not have a
JDK, e.g.:

```powershell
docker run --rm -v "${PWD}\wc_bank_backend:/app" -w /app maven:3.9-eclipse-temurin-25 mvn -B test
```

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

## How to use and how to test

With the Backend (and its dependencies) running (see above), two PowerShell helper scripts at the repository root drive
the app end to end:

| Script | What it does |
|--------|--------------|
| `test-data.ps1` | Creates sample users (each with 3 random cards) and lists existing users. |
| `console-ui.ps1` | Interactive console client: view a user's cards, lock/unlock, edit controls, view transactions and installment loans, convert transactions to installments, and request virtual cards. |

Launch either script by right-clicking it and choosing **Run with PowerShell**, or from the repository root:

```powershell
powershell -ExecutionPolicy Bypass -File .\test-data.ps1
powershell -ExecutionPolicy Bypass -File .\console-ui.ps1
```

Both scripts talk to `http://localhost:8089`. If you change the Backend's host port, update `$BackendBase` at the top of
both scripts. They can run side by side in two terminals.

### How to use it

1. **Create test users** — run `test-data.ps1`, choose `[1] Create users`, enter how many users to create, and read the
   result screen. Each user is listed as `Name (userId)`; the `userId` is the 6-character ID you need next. Choose
   `[2] List users` at any time to see existing users as `userId  username`.
2. **Open a user** — run `console-ui.ps1`, choose `[1] View a user's cards`, and paste the `userId` from step 1 (the
   ID, not the name). The user's card numbers are listed; enter one to open its card page.
3. **Use the card page** — type a letter:

   | Action | What it does |
   |--------|--------------|
   | `[e]` Edit controls | Toggle Online / Overseas / ATM and set the per-transaction limit (100–1,000,000, up to 2 decimals), then `[s]` Save or `[c]` Cancel. |
   | `[l]` Lock / unlock | Locks an unlocked card or unlocks a locked one. |
   | `[t]` Transactions | Lists the card's transactions; pick one to see installment options (credit cards only: 3/6/9/12 months at 1.50/2.00/2.50/3.00% monthly interest) and convert it. |
   | `[i]` Installment loans | Lists installment plans created from this card's transactions. |
   | `[v]` Request virtual card | Creates a virtual card for this parent card and shows its number, cardholder name, expiry, and CVV (shown only once). |
   | `[b]` Back | Returns to the card list. |

### What to expect while testing

- **The CMS is deliberately slow.** Every card call to the CMS waits 1–4 s, while the Backend's timeout is 4 s, so
  roughly 1 in 4 CMS-dependent calls returns `408 Request Timeout` and the UI shows a yellow timeout message. Retry
  the action — that is the normal workflow.
- **Changes are pending, not instant.** Lock, unlock, and control edits return `202 Accepted` immediately and the CMS
  applies them after 10–60 s. Until then the card keeps its stored value and the changed field is shown in yellow, e.g.
  `Locked: False (pending - new value: true)`. Leave the card and re-open it after the delay to see the applied value.
- **One change at a time per card.** While a change is pending (the cache lives up to 65 s), any other lock/unlock/edit
  on that card returns `409 Conflict`: `A previous change is still pending for this card - please try again later.`
- **Transactions and loans.** Transactions are generated lazily once per card (5–15 entries). Converting one to an
  installment plan marks it `(Installment - N months)` and adds a line to the card's installment loans.
- **Virtual cards.** The bundled compose stack includes the `virtual-card` service. The new card appears in the user's
  card list with cardholder name, expiry, and parent card on its page (the CVV is only shown once, at creation).
- **Colours.** White = success/accepted, yellow = validation, pending, not-found, or timeout, red = Backend unreachable
  or an unexpected status (e.g. `500` if `virtual-card` is stopped, `503` on transactions/loans after a CMS timeout).
  Right after `virtual-card` is stopped, `[v]` usually shows the yellow `408` timeout notice instead of the red `500`
  (see section 1.5 of the guide).

### Smoke test (~5 minutes)

1. `docker compose up --build -d` and confirm all containers are up with `docker compose ps`.
2. Run `test-data.ps1` -> `[1]` -> create 2 users -> copy a userId from the output -> `[0]`.
3. Run `console-ui.ps1` -> `[1]` -> paste the userId -> open a **Credit** card (create more users if needed).
4. Check the fresh card values (`Locked/Online/Overseas/ATM` all `False`), press `l`, and confirm the yellow pending
   label; after 10–60 s re-open the card to see `Locked: True`.
5. Press `e`, toggle `Online`, set the limit to `150.50`, save, and confirm the pending labels; while pending, a second
   save shows the `409` message.
6. Once the change applies, press `t`, convert one transaction to 3 months, then press `i` to see the loan.
7. Press `v` to request a virtual card and confirm the new card in the card list (CVV shown once).
8. Press `b`, then blank, then `[0]` to quit.

### Full reference

See [`docs/console-ui-guide.md`](docs/console-ui-guide.md) for the complete guide: exact screens and messages, the
item-by-item test checklists (`TD-01`–`TD-08` for `test-data.ps1`, `UI-01`–`UI-29` for `console-ui.ps1`), reset and
troubleshooting steps, and the screen-to-endpoint reference table.

# 2. Key decisions — especially how you handle CMS slowness, timeouts, and changes that are not immediately effective — and the trade-offs you accepted.

- I handled CMS slowness by adding a retry to the GET method this will retry the api call and help a more smoother user
  experience despite the CMS issues.
- Because of this retry mechanism, I decided to use it to simulate the "1 in 10 calls is a timeout" situation.
- For POST requests, I added a mongoDB "processingCache" collection. This will make sure that edits to the card remain
  PENDING until the CMS system finally finishes saving the changes. It also helps prevent duplicate edits to the card. A
  user would not be able to edit the card multiple times while a PENDING operation is ongoing which would prevent data
  from being lost due to conflicting changes and state differences during save (e.g. 1st request has 50 second delay but
  2nd request has 12 second delay). If the CMS is restarted while a change is pending, the processingCache record
  survives in MongoDB: on startup the CMS deletes the old record, saves a fresh one, and starts a new virtual thread
  that waits another random 10-60 seconds before persisting the pending fields to the card and clearing the record,
  so an accepted change is not lost across a restart and the original delay behavior is preserved. Records are also
  purged on read once they expire after 65 seconds (5 seconds beyond the 60s maximum CMS POST delay), so a pending
  state is never shown once it can no longer apply.
  The trade off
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
7. Maximum and Minimum transaction limits?

# 5. AI usage notes — which tools you used, what they generated, and what you changed, rejected, or verified yourself, with one or two concrete examples.

- i used Qoder as my AI-assistant.
- They generated the whole Transactions, Installments, and Virtual Card generation flow
- Some of the creations that they made that I rejected/modified were:
    1. it tried to create a JSONValidator with the strictest validation possible for the Edit Control ChangeList. I
       rejected and reverted this because the code it was about to generate was way too over-engineered and it would
       make additions to this changeList very tedious.
    2. the first implementation of the project made it rely too much on a single collection. This would make it
       difficult to use the processingCache trick to handle the slow persistence of data. Not to mention that it would
       be logically unsound given that the reason for the slowdown is likely that collection.
    3. The "60 seconds" that the original brief outlined was taken by the LLM as a fixed schedule instead of a variable
       delay for the API. I had to stop it before it generated a plan.
    4. I tried to use harness engineering for this project but quickly found out that the gaps being left behind for the exam are causing it to assume and give me suggestions that are way too much work and over-engineered for this demo.

# 6. How I would operate
Starting out, to get productive on a shared codebase I would have to understand the flow of the application that relates to my team. Which APIs are commonly my team's responsibility for example. From there I can trace which methods and which files I can edit safely. I can also check git history and see who frequently edits which method or file or API. I can then understand who to contact in case I need to coordinate changes with them, and also map out which parts are *usually* "ours".

If the PO is slow to reply and the story is unclear, I would consult my team first. If they are also unsure then I would find a task in my story that I can work on while waiting for the reply. I can also review the story and code for any hints that might help clarify details.

Given the limitations of the environment where they often have a very short window to test, I would outline an AC list that I covered during my last change that was merged into the environment and give it to them so that they can test a part of my story early.
I can also help mock data like I did in the project where we can use the test-data.ps1 to populate the tables with mock data.

I would suggest that we can show that the change is PENDING on the UI while the CMS is taking its time to persist the change.
If the PO insists that it must update quicker then I would ask the PO to coordinate with the team responsible for the CMS tool.
As mentioned in the brief: The app tells the truth. If we make the labels update instantly then we would be lying to the user and possibly causing harm.
