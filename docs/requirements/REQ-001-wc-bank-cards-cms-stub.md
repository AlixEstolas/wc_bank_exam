# WC Bank Backend and In-Repo CMS Stub

- Source: C:\Users\alixe\Documents\Projects\Garage\wc-bank-cards-cms-stub-spec.md
- Projects: wc_bank_backend, wc_bank_cms
- Created: 2026-12-20
- Status: draft

## Scope

- In scope: The deliverable service `wc_bank_backend` — customer-facing card endpoints (`GET /cards/{cardId}`, `POST /cards/{cardId}/lock`, `POST /cards/{cardId}/unlock`, `PUT /cards/{cardId}/controls`), customer ownership enforcement, boundary input validation, the CMS client seam (configurable base URL, explicit timeouts, read retries, no blind write retry), truthful pending and timeout responses, and seeded card data with the `cardId ↔ cmsRef` mapping. The in-repo fake CMS `wc_bank_cms` — its own HTTP API (`GET /cms/cards/{cmsRef}`, `POST /cms/cards/{cmsRef}/lock`, `POST /cms/cards/{cmsRef}/unlock`, `PUT /cms/cards/{cmsRef}/controls`), configurable 1–3s latency, probabilistic non-response timeouts, immediate acceptance with delayed PENDING → APPLIED effect up to 60s, its own card references, bad-input rejection, and matching seeds. Automated tests covering the scenarios in §4 of the source and the test transport/configuration they require.
- Out of scope: Any UI; real bank systems and real PAN/CVV data (the stub is fake); Virtual Card and Installment Conversion; production deployment of `wc_bank_cms` (dev/test only — §5); card onboarding/provisioning flows; the customer authentication mechanism itself (requests arrive with an authenticated customer ID). The source's in-memory persistence is superseded by the 2026-12-20 decision to keep the current project skeletons' MongoDB persistence (see REQ-PLAT-002).

## Requirements

### REQ-PLAT-001 — Two applications in one repository

- Statement: The repository shall contain one deliverable service, `wc_bank_backend`, and one in-repo fake CMS, `wc_bank_cms`, written and owned by the team as a test double.
- Source: §0 The one clarification that matters; §1 Repository layout; §6 Non-negotiable summary items 1–2
- Acceptance criteria:
  - Given the repository, when inspected, then it contains the `wc_bank_backend` and `wc_bank_cms` applications as sibling projects in the same repository.
  - Given the CMS used by the backend in local runs and tests, then it is the in-repo fake `wc_bank_cms`, written and owned by the team, not an externally integrated third-party system.

### REQ-PLAT-002 — Runtime stack and persistence

- Statement: Both applications shall run on Java 25 and Spring Boot 4.2.1 and shall persist their data in MongoDB.
- Source: §0; §1 ("Java 21, Spring Boot 3.x"; "in-memory Map"); §3.1 ("Persistence is in-memory"); §5 ("Persistence is in-memory only") — superseded by the 2026-12-20 decision: the current project skeletons win (Java 25, Spring Boot 4.2.1, MongoDB starters)
- Acceptance criteria:
  - Given either application is built and started, then it runs on Java 25 and Spring Boot 4.2.1.
  - Given card data or the `cardId ↔ cmsRef` mapping is stored or read, then it is persisted in MongoDB rather than an in-memory store.

### REQ-PLAT-003 — Ports and local startup

- Statement: The backend `wc_bank_backend` shall listen on port 8080 and the CMS stub `wc_bank_cms` on port 8081, started alongside each other, with local runs able to start both together through two `bootRun` tasks or a `docker-compose.yml` containing both.
- Source: §0 ("started alongside wc_bank_backend on a different port"); §1 Repository layout ("port 8080", "port 8081", "Local run: two bootRun tasks, or a small docker-compose.yml with both")
- Acceptance criteria:
  - Given both applications are started locally, then `wc_bank_backend` serves on port 8080 and `wc_bank_cms` serves on port 8081.
  - Given a developer starts the applications together locally, then both can be started via two `bootRun` tasks or a `docker-compose.yml` containing both.

### REQ-PLAT-004 — The CMS stub is dev/test only

- Statement: The CMS stub `wc_bank_cms` shall be used only in development and tests and shall never be deployed or operated in production.
- Source: §0 ("dev/test only... Nobody deploys or operates it in production"); §5 ("No production deployment of wc_bank_cms — it is dev/test only"); §6 items 1–2
- Acceptance criteria:
  - Given any production deployment, then `wc_bank_cms` is not deployed or operated there.
  - Given the exam deliverable, then the only deliverable service is `wc_bank_backend`.

### REQ-CFG-001 — CMS stub timing and failure properties

- Statement: The CMS stub shall expose the configurable properties `cms.stub.min-delay-ms` (default 1000), `cms.stub.max-delay-ms` (default 3000), `cms.stub.timeout-rate` (default 0.10), `cms.stub.timeout-ms` (default 30000), and `cms.stub.apply-delay-max-ms` (default 60000), each overridable by configuration.
- Source: §2.1 Config properties (defaults = exam brief; tests override)
- Acceptance criteria:
  - Given the CMS stub starts with no overrides, when it reads its configuration, then the values are 1000, 3000, 0.10, 30000, and 60000 respectively.
  - Given configuration overrides one or more of these properties, when the stub runs, then it uses the overridden values.

### REQ-CFG-002 — Deterministic test profile

- Statement: The CMS stub shall provide a test profile that sets `timeout-rate` to 0, `min-delay-ms` to 0, `max-delay-ms` to 0, and `apply-delay-max-ms` to 0 or a small value so test runs are deterministic.
- Source: §2.1 ("Test profile sets timeout-rate: 0, min-delay-ms: 0, max-delay-ms: 0, apply-delay-max-ms: 0 (or small) for deterministic runs"); §4 bullet 7
- Acceptance criteria:
  - Given the test profile is active, when calls are made, then no call is selected to time out and answered calls incur no configured random delay.
  - Given the test profile sets `apply-delay-max-ms` to a small value, when a change is accepted, then it becomes APPLIED within that configured delay.

### REQ-CFG-003 — Reproducible randomness

- Statement: The CMS stub shall draw its random delays, timeout selections, and apply delays from a configurable `random-seed` so that the same seed and call sequence produce the same results.
- Source: §2.1 ("Randomness is seeded via a configurable random-seed so failures/delays are reproducible")
- Acceptance criteria:
  - Given the same `random-seed` and the same sequence of calls, when two stub runs process them, then both runs produce identical delay durations, timeout selections, and effective times.

### REQ-CMS-001 — CMS card read endpoint

- Statement: The CMS stub shall answer `GET /cms/cards/{cmsRef}` with the card's current status, current controls, and pending-change information.
- Source: §2.2 Endpoints ("GET /cms/cards/{cmsRef} -> current status + controls + pending change"); §2.3 rule 3
- Acceptance criteria:
  - Given a card stored under `cmsRef`, when the call is answered (not timed out), then the response returns the card's current status and controls and indicates whether a change is pending.
  - Given the card has no pending change, when the read is answered, then the response indicates no pending change.

### REQ-CMS-002 — CMS lock endpoint

- Statement: The CMS stub shall accept lock requests on `POST /cms/cards/{cmsRef}/lock`.
- Source: §2.2 Endpoints ("POST /cms/cards/{cmsRef}/lock -> accept lock request")
- Acceptance criteria:
  - Given a card stored under `cmsRef`, when `POST /cms/cards/{cmsRef}/lock` is received and answered, then the stub accepts a lock change for that card per REQ-CMS-008.

### REQ-CMS-003 — CMS unlock endpoint

- Statement: The CMS stub shall accept unlock requests on `POST /cms/cards/{cmsRef}/unlock`.
- Source: §2.2 Endpoints ("POST /cms/cards/{cmsRef}/unlock -> accept unlock request")
- Acceptance criteria:
  - Given a card stored under `cmsRef`, when `POST /cms/cards/{cmsRef}/unlock` is received and answered, then the stub accepts an unlock change for that card per REQ-CMS-008.

### REQ-CMS-004 — CMS controls endpoint

- Statement: The CMS stub shall accept control updates on `PUT /cms/cards/{cmsRef}/controls` with a payload of `online`, `overseas`, `atm`, and `perTransactionLimit`.
- Source: §2.2 Endpoints ("PUT /cms/cards/{cmsRef}/controls -> accept { online, overseas, atm, perTransactionLimit }")
- Acceptance criteria:
  - Given a card stored under `cmsRef`, when `PUT /cms/cards/{cmsRef}/controls` is received with the four control fields and answered, then the stub accepts the control change per REQ-CMS-008.
  - Given the payload contains invalid control values or a negative limit, when received, then the stub rejects it per REQ-CMS-012.

### REQ-CMS-005 — Cards identified only by CMS reference

- Statement: The CMS stub shall identify cards only by its own CMS reference (`cmsRef`), never by the app's `cardId`, and shall return 404 for an unknown `cmsRef`.
- Source: §2.2 ("The CMS identifies cards by its own reference (cmsRef, e.g. CMS-1001), never by the app's cardId"); §2.3 rule 4 ("A request for an unknown cmsRef is a 404"); §6 item 4
- Acceptance criteria:
  - Given a card stored under `cmsRef`, when a request addresses the card by that `cmsRef`, then the stub resolves that card.
  - Given a request addresses a card using an app `cardId` that is not a `cmsRef`, when the stub processes it, then it resolves no card and returns 404.
  - Given a request addresses a `cmsRef` the stub does not hold, when the stub processes it, then it returns 404 and changes nothing.

### REQ-CMS-006 — Per-call latency

- Statement: The CMS stub shall delay every answered call by a random duration between `min-delay-ms` and `max-delay-ms` before responding.
- Source: §2.3 rule 1 ("before responding, every request sleeps random(min-delay-ms, max-delay-ms)"); §2.1; §6 item 4
- Acceptance criteria:
  - Given the stub's configured delay range, when it answers a call, then the response arrives no earlier than `min-delay-ms` and no later than `max-delay-ms` after the call is received.

### REQ-CMS-007 — Timeout simulation leaves the call unanswered

- Statement: With probability `timeout-rate`, the CMS stub shall leave the call unanswered for at least `timeout-ms` instead of responding, and shall never simulate a timeout by returning a 504 or any error response itself.
- Source: §2.3 rule 2 ("with probability timeout-rate, the request sleeps timeout-ms ... or otherwise fails to respond in time. The service's real HTTP timeout must fire. Do not have the stub return a 504 itself"); §2.1; §6 item 4
- Acceptance criteria:
  - Given a call selected by the timeout probability, when it is received, then the stub sends no response and keeps the call unanswered until at least `timeout-ms` has elapsed, so the outcome is determined by the caller's own HTTP timeout.
  - Given `timeout-rate` r between 0 and 1, when a large number of calls are made, then the proportion selected to time out approximates r.
  - Given any call selected to time out, when the stub simulates it, then the stub does not return HTTP 504 or any other status.

### REQ-CMS-008 — Writes accepted immediately, applied state unchanged

- Statement: The CMS stub shall store an accepted lock, unlock, or controls change as the card's pending change and immediately return an accepted 2xx response without changing the card's applied status or controls.
- Source: §2.3 rule 3 ("A write stores the pending change and returns accepted (2xx) immediately. It does not change applied yet")
- Acceptance criteria:
  - Given a card stored under `cmsRef`, when a lock, unlock, or controls write is accepted, then the stub responds 2xx immediately and the card's applied status and controls remain the previously applied values.
  - Given the write is accepted and the card is read before `effectiveAt`, then the applied state still reports the previous values.

### REQ-CMS-009 — Effect time per accepted change

- Statement: The CMS stub shall set each accepted change's `effectiveAt` to the acceptance instant plus a random duration between 0 and `apply-delay-max-ms`.
- Source: §2.3 rule 3 ("pendingChange: optional { change, effectiveAt } where effectiveAt = now + random(0, apply-delay-max-ms)"); §6 item 4
- Acceptance criteria:
  - Given a change accepted at instant T, when the stub computes `effectiveAt`, then `effectiveAt` lies between T and T + `apply-delay-max-ms`, drawn from the stub's seeded randomness.

### REQ-CMS-010 — PENDING then APPLIED

- Statement: The CMS stub shall report an accepted change as PENDING while the current time is before its `effectiveAt`, and from `effectiveAt` onward shall promote the pending change into the applied status or controls and report it as APPLIED.
- Source: §2.3 rule 3 ("A read returns PENDING while now < effectiveAt; once now >= effectiveAt it promotes the pending change into applied and reports APPLIED")
- Acceptance criteria:
  - Given an accepted change whose `effectiveAt` is in the future, when the card is read, then the stub reports the change as PENDING and the applied state remains the previous values.
  - Given the current time reaches or passes `effectiveAt`, when the card is read, then the pending change is promoted into the applied status or controls and reported as APPLIED.
  - Given the promoted change, when the card is read again, then the applied state carries the change's values.

### REQ-CMS-011 — Response distinguishes applied, pending, and effect time

- Statement: The CMS stub's card responses shall let the client distinguish the current applied state, whether a change is pending, and when the pending change will take effect.
- Source: §2.3 rule 3 ("Response shape must let the client distinguish: current applied state, whether a change is pending, and when it will take effect")
- Acceptance criteria:
  - Given a card with a pending change, when the card is read, then the response exposes the applied status and controls, the pending change, and its `effectiveAt` as separately distinguishable data.
  - Given a card with no pending change, when the card is read, then the response indicates that no change is pending.

### REQ-CMS-012 — Invalid control input rejected, not coerced

- Statement: The CMS stub shall reject invalid control values and negative limits with an error and shall not silently coerce them or change stored state.
- Source: §2.3 rule 5 ("reject invalid control values / negative limits the same way a real system would; don't silently coerce")
- Acceptance criteria:
  - Given a controls request with a negative `perTransactionLimit` or an invalid control value (for example a non-boolean toggle), when received, then the stub rejects it with an error and the card's applied and pending state are unchanged.
  - Given a rejected request, when the stub responds, then it does not store a coerced version of the invalid value.

### REQ-API-001 — Customer card view endpoint

- Statement: The backend shall answer `GET /cards/{cardId}` with the card's status and current controls for the card's owning customer.
- Source: §3.1 Customer-facing endpoints ("GET /cards/{cardId} -> status and current controls")
- Acceptance criteria:
  - Given an authenticated customer who owns `cardId`, when they call `GET /cards/{cardId}`, then the response returns the card's status and current controls as reported by the CMS per REQ-STATE-002.

### REQ-API-002 — Customer lock endpoint

- Statement: The backend shall accept a lock request on `POST /cards/{cardId}` for the card's owning customer and submit the lock change to the CMS.
- Source: §3.1 Customer-facing endpoints ("POST /cards/{cardId}/lock")
- Acceptance criteria:
  - Given an authenticated customer who owns `cardId`, when they call `POST /cards/{cardId}/lock`, then the backend submits the lock change to the CMS through the `CmsClient` and responds per REQ-STATE-001.

### REQ-API-003 — Customer unlock endpoint

- Statement: The backend shall accept an unlock request on `POST /cards/{cardId}/unlock` for the card's owning customer and submit the unlock change to the CMS.
- Source: §3.1 Customer-facing endpoints ("POST /cards/{cardId}/unlock")
- Acceptance criteria:
  - Given an authenticated customer who owns `cardId`, when they call `POST /cards/{cardId}/unlock`, then the backend submits the unlock change to the CMS through the `CmsClient` and responds per REQ-STATE-001.

### REQ-API-004 — Customer controls endpoint

- Statement: The backend shall accept control updates on `PUT /cards/{cardId}/controls` with a payload of `online`, `overseas`, `atm`, and `perTransactionLimit` for the card's owning customer and submit the change to the CMS.
- Source: §3.1 Customer-facing endpoints ("PUT /cards/{cardId}/controls -> { online, overseas, atm, perTransactionLimit }")
- Acceptance criteria:
  - Given an authenticated customer who owns `cardId`, when they call `PUT /cards/{cardId}/controls` with valid controls, then the backend submits the control change to the CMS and responds per REQ-STATE-001.
  - Given the payload fails boundary validation, when received, then the backend rejects it per REQ-API-006.

### REQ-API-005 — Authenticated customer and card ownership

- Statement: The backend shall require every request to carry an authenticated customer ID and shall check on every request that the card belongs to that customer, rejecting requests for another customer's card consistently with 404 or 403 without leaking the card.
- Source: §3.1 ("Requests arrive with an authenticated customer ID; every request checks the card belongs to that customer. Never leak another customer's card (404/403, consistent)")
- Acceptance criteria:
  - Given an authenticated customer A, when they call any card endpoint for a card owned by customer B, then the backend rejects the request with the same consistent outcome used for foreign cards, returns no card data, and does not submit any change to the CMS.
  - Given a request without an authenticated customer ID, when it reaches the backend, then it is rejected.

### REQ-API-006 — Boundary input validation

- Statement: The backend shall validate input at the boundary — boolean fields must be booleans, `perTransactionLimit` must be a non-negative PHP amount within a sane upper bound — and shall reject invalid input with a clear 400 without calling the CMS or changing state.
- Source: §3.1 ("Validate input at the boundary: booleans, perTransactionLimit in PHP, non-negative, sane upper bound; reject garbage with a clear 400")
- Acceptance criteria:
  - Given a controls request with a non-boolean toggle, or with `perTransactionLimit` that is non-numeric, negative, or above the upper bound, when received, then the backend responds 400 with a clear error, makes no change, and sends no CMS write.
  - Given valid controls, when received, then validation passes and the change is forwarded to the CMS.

### REQ-SEAM-001 — HTTP-only CMS seam at a configurable base URL

- Statement: The backend shall reach the CMS only over HTTP at the configured `cms.base-url`, read from configuration only (property, env, or `application.yml` profile; development default `http://localhost:8081`), with no hard-coded `localhost`, so that pointing the URL at a different CMS-compatible API leaves the service unchanged.
- Source: §0; §1 ("cms.base-url=http://localhost:8081 from config (property, env, or application.yml profile)"); §3.2 ("The stub's base URL comes from config only. No hard-coded localhost."); §6 item 3
- Acceptance criteria:
  - Given `cms.base-url` is configured to some base URL, when the backend calls the CMS, then every CMS request goes to that base URL.
  - Given the development default configuration, when the backend starts, then `cms.base-url` resolves to `http://localhost:8081`.
  - Given the base URL is configured to a different host or port serving the CMS API, when the backend runs, then it calls that address with no code change and no hard-coded `localhost`.

### REQ-SEAM-002 — Single CmsClient abstraction

- Statement: The backend shall access the CMS through a single `CmsClient` interface with one HTTP implementation built with `RestClient` or `WebClient`.
- Source: §3.2 ("One CmsClient interface; one HTTP implementation built with RestClient (Spring 6.1+) or WebClient"); §1 ("Fast unit tests use an in-process CmsClient fake in test scope")
- Acceptance criteria:
  - Given the backend performs any CMS read or write, then the call goes through the `CmsClient` interface.
  - Given unit tests, then the `CmsClient` interface can be substituted with an in-process fake in test scope.

### REQ-SEAM-003 — Explicit CMS client timeouts

- Statement: The backend's CMS HTTP client shall apply explicit, finite connect and read timeouts, with the read timeout above the CMS's 3-second typical maximum latency and far below an indefinite wait.
- Source: §3.2 ("Explicit timeouts: e.g. connect 1s, read 4s (just above the 3s typical max, well below 'forever')"); §2.3 rule 2
- Acceptance criteria:
  - Given the CMS does not answer, when the backend calls it, then the call fails with a timeout within the configured bounded time rather than waiting indefinitely.
  - Given the CMS responds after its typical maximum latency of 3 seconds, when the backend calls it, then the call completes successfully within the read timeout.

### REQ-SEAM-004 — Bounded retries for CMS reads

- Statement: The backend shall retry a failed or timed-out CMS read (`GET card`) a bounded number of times with short backoff and a bounded total time.
- Source: §3.2 ("Reads (GET card) — safe to retry: e.g. 1–2 retries with short backoff, bounded total time")
- Acceptance criteria:
  - Given a CMS read times out or fails, when the backend retries, then retries stop after the configured retry count, backoff, and total time bound and never continue indefinitely.
  - Given a CMS read succeeds on a retry, when the retry returns, then the backend uses that response.

### REQ-SEAM-005 — No blind retry of timed-out writes

- Statement: The backend shall not blindly retry a timed-out lock, unlock, or controls write; before any retry it shall reconcile with the CMS using a per-request idempotency key passed through or a re-read of the CMS, so a change is never applied twice.
- Source: §3.2 ("Writes (lock/unlock/controls) — do not blindly retry a timed-out write... Use an idempotency key per request (generated by the service, passed through), or re-read the CMS to reconcile before retrying. A retry after a timeout is exactly how you double-apply or show the wrong state."); §4 bullet 5
- Acceptance criteria:
  - Given a lock, unlock, or controls write times out, when the backend handles the timeout, then it does not resend the write without reconciling with the CMS first.
  - Given the CMS actually accepted a write whose response timed out, when the backend reconciles, then the change is applied exactly once and never double-applied.

### REQ-STATE-001 — Accepted write reported as pending, not live

- Statement: When the CMS accepts a lock, unlock, or controls write as pending, the backend's response shall reflect that the change is accepted and pending — including when it takes effect — and shall not state that the card is now locked or unlocked or that the controls are live while the CMS still reports PENDING.
- Source: §3.3 ("On a successful write, the response reflects that the change is accepted and pending (e.g. 202 or a state field like LOCKED_PENDING / controls.pending = true with effectiveAt), not 'your card is now locked' when the CMS still reports PENDING"); §6 item 5
- Acceptance criteria:
  - Given the CMS accepts a write with a pending change, when the backend responds, then the response indicates the change is accepted and pending (not applied) and conveys when it will take effect.
  - Given the CMS still reports the change as PENDING, when the backend responds, then the response does not claim the new status or controls are already live.

### REQ-STATE-002 — Read passes through applied versus pending

- Statement: On a card read, the backend shall pass through the CMS's applied-versus-pending distinction, reporting a pending change as pending and never presenting the pending value as live.
- Source: §3.3 ("On a read, the service passes through the CMS's applied vs pending distinction. If the CMS reports PENDING, the customer-facing response says pending — not the new value as if it were live.")
- Acceptance criteria:
  - Given the CMS reports a change pending on the card, when the owning customer calls `GET /cards/{cardId}`, then the response marks the change as pending with its effective time rather than presenting the pending value as the live value.
  - Given the CMS reports the change as APPLIED, when the owning customer calls `GET /cards/{cardId}`, then the response reports the new values as the applied state.

### REQ-STATE-003 — CMS timeout surfaced as an unconfirmed error

- Statement: The backend shall surface a CMS timeout as an understandable error telling the customer the outcome could not be confirmed and suggesting they try again, and shall never silently claim success.
- Source: §3.3 ("Surface CMS timeouts as an understandable error (e.g. 503 with 'couldn't confirm your change right now — try again'), and never silently claim success. If a write timed out, the honest outcome is 'we couldn't confirm'"); §4 bullet 4; §6 item 5
- Acceptance criteria:
  - Given a CMS call times out for any customer request, when the backend responds, then the response is an error describing that the outcome could not be confirmed and no success or applied state is reported.
  - Given a write timed out, when the backend responds, then the reported outcome is that the change could not be confirmed — not a claim that it succeeded.

### REQ-SEED-001 — Backend seed cards and CMS reference mapping

- Statement: The backend shall seed a set of cards consistent with the customer context — a customer may have several cards and each card belongs to exactly one customer — together with a seeded `cardId ↔ cmsRef` mapping, with no onboarding flow.
- Source: §2.2 ("wc_bank_backend keeps the cardId ↔ cmsRef mapping (seeded in-memory; there is no onboarding flow in this exercise)"); §2.3 rule 4; §3.4 Mapping and seeds
- Acceptance criteria:
  - Given the backend starts with its seeds, when the seeded cards are inspected, then each card has exactly one owning customer ID and one `cmsRef`, and at least one customer owns more than one card.
  - Given a seeded card, when the backend needs its CMS reference, then it resolves the `cardId ↔ cmsRef` mapping, and no card creation or onboarding operation exists.

### REQ-SEED-002 — CMS seeds match the backend seeds

- Statement: The CMS stub shall seed the matching `cmsRef` records so that the CMS stub and the backend seeds agree at startup.
- Source: §3.4 ("wc_bank_cms seeds the matching CMS-1001..1003 records so both sides agree at startup"); §2.2 ("seeds look like CMS-1001, CMS-1002, ...")
- Acceptance criteria:
  - Given both applications start with their seeds, when each backend-seeded card's `cmsRef` is requested from the CMS stub, then the CMS stub holds a record for every such reference.

### REQ-TEST-001 — Tests for card view and ownership rejection

- Statement: The automated test suite shall cover viewing card status and controls and rejecting a request for a card belonging to another customer.
- Source: §4 bullet 1
- Acceptance criteria:
  - Given the test suite, when run, then it includes a test where the owning customer views the card's status and controls, and a test where a request for another customer's card is rejected.

### REQ-TEST-002 — Tests for lock/unlock PENDING to APPLIED

- Statement: The automated test suite shall cover lock/unlock transitions from accepted to PENDING and, after the apply delay, to APPLIED, deterministically using a controllable clock, seed, or configurable delay.
- Source: §4 bullet 2
- Acceptance criteria:
  - Given the test suite, when run, then it includes a test where a lock or unlock is accepted as PENDING and, once the apply delay elapses, is reported as APPLIED.

### REQ-TEST-003 — Tests for controls and validation

- Statement: The automated test suite shall cover controls updates — toggles and per-transaction limit — and validation rejection of bad input such as a negative limit or a non-boolean value.
- Source: §4 bullet 3
- Acceptance criteria:
  - Given the test suite, when run, then it includes tests where control toggles and the per-transaction limit update successfully and tests where bad input is rejected.

### REQ-TEST-004 — Tests for the CMS timeout path

- Statement: The automated test suite shall cover the CMS timeout path: the client times out, the service returns a clear error, and it does not claim success.
- Source: §4 bullet 4
- Acceptance criteria:
  - Given the test suite, when run, then it includes a test with a timed-out CMS call asserting that the client times out, the service returns a clear error, and no success is claimed.

### REQ-TEST-005 — Tests for write timeout without double-apply

- Statement: The automated test suite shall cover a write timeout specifically: the service does not silently double-apply the write, and the reconcile path works.
- Source: §4 bullet 5
- Acceptance criteria:
  - Given the test suite, when run, then it includes a test where a write times out after the CMS handled it, asserting that the change is not applied twice and that the reconcile path works.

### REQ-TEST-006 — Tests for unknown card and unknown cmsRef

- Statement: The automated test suite shall cover an unknown card and an unknown `cmsRef` returning a clean 404.
- Source: §4 bullet 6
- Acceptance criteria:
  - Given the test suite, when run, then it includes tests where an unknown customer card and an unknown `cmsRef` each return 404.

### REQ-TEST-007 — Test transport: fake in unit tests, real sockets in integration tests

- Statement: The test suite shall use an in-process `CmsClient` fake for fast unit tests and shall start the real HTTP CMS stub for integration tests (`@SpringBootTest(webEnvironment = RANDOM_PORT)` on a `wc_bank_cms` test config, Testcontainers, or process start) so timeouts occur over real sockets rather than a mocked `Thread.sleep`.
- Source: §1 Tests; §4 bullet 7
- Acceptance criteria:
  - Given the unit tests, when run, then CMS behavior is faked in-process through the `CmsClient` interface.
  - Given the integration tests, when run, then the CMS stub answers the backend over real HTTP sockets and timeout behavior arises from real sockets, not a mocked sleep.

## Open Questions

- [ ] What exact connect and read timeout values does the backend's CMS HTTP client use? (The spec gives "e.g. connect 1s, read 4s".) (affects REQ-SEAM-003)
- [ ] How many retries, what backoff, and what total time bound apply to CMS reads? (The spec gives "e.g. 1–2 retries with short backoff".) (affects REQ-SEAM-004)
- [ ] For a timed-out write, which mechanism applies: an idempotency key per request (and if so how it is passed and whether the CMS stub accepts and de-duplicates it — the stub's endpoints in §2.2 define none), or reconciling by re-reading the CMS before retrying? (affects REQ-SEAM-005, REQ-CMS-002, REQ-CMS-003, REQ-CMS-004, REQ-TEST-005)
- [ ] Should the backend reconcile a timed-out write via a follow-up read (the source says "optionally reconcile"), and what does the customer see when it does? (affects REQ-STATE-003, REQ-SEAM-005)
- [ ] Which HTTP status does the backend return for a card belonging to another customer — 404 or 403? (The source says "404/403, consistent".) (affects REQ-API-005, REQ-TEST-001)
- [ ] How does the authenticated customer ID arrive on each request (header, token, or other)? (affects REQ-API-005)
- [ ] What is the sane upper bound for `perTransactionLimit`, and what PHP amount precision and format is accepted? (affects REQ-API-004, REQ-API-006)
- [ ] What exact status code and response shape does the backend use for a write accepted as pending (e.g. 202, or 200 with a state field like `LOCKED_PENDING` / `controls.pending = true` and `effectiveAt`)? (affects REQ-STATE-001, REQ-API-002, REQ-API-003, REQ-API-004)
- [ ] What exact status code and message does the backend use when the CMS times out (e.g. 503 "couldn't confirm your change right now — try again")? (affects REQ-STATE-003, REQ-TEST-004)
- [ ] What exact JSON shape does the CMS stub return for a card read — applied status and controls, pending change, `effectiveAt`, and PENDING/APPLIED markers? (affects REQ-CMS-001, REQ-CMS-011)
- [ ] Which exact 2xx status does the CMS stub return when accepting a write, and which error status and body does it return for invalid control values or a negative limit? (affects REQ-CMS-008, REQ-CMS-012)
- [ ] What does the CMS stub do when a write arrives while that card still has a pending change — replace it, reject the new write, or something else — and what does the backend do then? (affects REQ-CMS-008, REQ-CMS-009, REQ-STATE-001)
- [ ] What does a lock request on an already-locked card (or unlock on an already-unlocked card) do — accepted as a pending change, or rejected? (affects REQ-CMS-002, REQ-CMS-003, REQ-API-002, REQ-API-003)
- [ ] Are the example seed identifiers (customer-1 → card-1/CMS-1001 and card-2/CMS-1002; customer-2 → card-3/CMS-1003) fixed values or illustrative, and what status and controls do the seeds start with? (affects REQ-SEED-001, REQ-SEED-002)
- [ ] With MongoDB persistence chosen (REQ-PLAT-002), how are the seed cards loaded into MongoDB so both sides agree at startup, and is a running MongoDB instance required for local runs and tests? (affects REQ-PLAT-002, REQ-SEED-001, REQ-SEED-002, REQ-TEST-007)
