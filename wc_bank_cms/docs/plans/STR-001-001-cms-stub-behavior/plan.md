# STR-001-001 — Implementation plan (IEEE 830 SRS)

- Story: docs/stories/STR-001-001-cms-stub-behavior.md
- Requirements: REQ-CMS-001, REQ-CMS-002, REQ-CMS-003, REQ-CMS-004, REQ-CMS-005, REQ-CMS-006, REQ-CMS-007, REQ-CMS-008, REQ-CMS-009, REQ-CMS-010, REQ-CMS-011, REQ-CMS-012, REQ-CMS-013 (from REQ-001-cms-stub.md, workspace requirements home `docs/requirements/` at the workspace root, via the story)
- Created: 2026-12-20
- Status: ready
- Confirmed: 2026-12-20
- Proportionality: complex (confirmed 2026-12-20)
- Findings: findings.md

## 1. Introduction

### 1.1 Purpose

This plan specifies the implementation of the CMS stub for the backend service (`wc_bank_cms`): a self-contained Spring Boot service holding pre-populated cards in MongoDB, exposing the four stub HTTP endpoints, reporting status/control changes field by field as PENDING then APPLIED after a configured delay, and simulating 1–3 second call latency with every tenth call left unanswered. It is executed once, in a separate implementation chat, by the `/execute-plan` run on this directory.

### 1.2 Scope

The plan delivers the whole of STR-001-001 — all 30 acceptance criteria — in `wc_bank_cms` only. It adds the card and change-record store model, a manual seed script, configuration, the call-simulation filter, the card service, response/request DTOs, the four endpoints in `CardsController`, exception mapping, and the tests listed in §4. It also adds `PUT` to the existing CORS mapping as an enabling change. Nothing outside `wc_bank_cms` is written.

### 1.3 Definitions, acronyms, and abbreviations

- **CMS** — Cards Management System, the bank's system of record for card status, controls, and limits; here simulated by the stub.
- **CMS card reference** — the CMS's own identifier for a card; the stub's primary key (`_id`) for a card document.
- **App card ID** — the mobile app's identifier for the same card; carried as data only, never used to resolve a card.
- **Change record** — the at-most-one record per card holding the submitted new values of the fields a change modifies, the acceptance instant, and its state.
- **D** — the configured change-effect delay (`cms.change-effect-delay`), a duration greater than zero and at most 60 seconds.
- **PENDING / APPLIED / NONE** — per-field reporting state: change accepted and not yet effective; effective and still the current change record; not modified by any current change record.
- **Async hold** — the Servlet async mechanism (`request.startAsync()`, `asyncContext.setTimeout(0)`, never completed) used to leave a timed-out call unanswered (see Change 2).

### 1.4 References

- Story: `docs/stories/STR-001-001-cms-stub-behavior.md` (STR-001-001, 30 acceptance criteria, no Open Questions, no Contract section).
- Requirements: `docs/requirements/REQ-001-cms-stub.md` at the workspace requirements home (`docs/requirements/` at the workspace root).
- Findings: `findings.md` (same directory).
- No contract artifact is cited by the story; none exists in `wc_bank_cms/docs/contracts`.

### 1.5 Overview

§2 places the stub in the project and states its functions, constraints, and dependencies. §3 specifies the functional requirements (one per acceptance criterion), the external interfaces (HTTP endpoints, JSON shapes, configuration properties, seed script), and non-functional requirements. §4 gives the approach, sequencing, and six changes with their tests. §5 lists risks and open questions. The execution checklist is `tasks.md`.

## 2. Overall description

### 2.1 Product perspective

`wc_bank_cms` is an untouched Spring Boot 4.2.1 skeleton (Java 25, Maven wrapper) with empty `CardsController` and `Card` placeholders, a hard-wired `MongoClient` bean, a CORS mapping missing `PUT`, and only `contextLoads` as a test (findings.md — "How it works today"). The stub is a standalone HTTP service backed by MongoDB (running locally at `localhost:27017`); the backend service (`wc.bank.backend`) will call it later but is untouched here. Spring Data's target database is chosen by `spring.mongodb.database` (Boot 4 `spring.mongodb.*` namespace), not by the `/local` segment in `AppConfig`'s URI (findings.md — "Risks and constraints").

### 2.2 Product functions

The stub serves cards from a stub-owned MongoDB store keyed by CMS card reference, populated before the stub runs (manual seed script; no provisioning endpoint, no startup seeding). `GET /cards/{ref}` returns the card's CMS reference, app card ID, owning customer ID, status (LOCKED or UNLOCKED), and controls (online, overseas, ATM toggles and per-transaction limit in Philippine pesos), each mutable field wrapped as `{value, state}` with state `PENDING`, `APPLIED`, or `NONE` (AC7, AC8, AC12, AC14, AC16, AC17, AC22, AC25, AC26, AC29, AC30). `POST /cards/{ref}/lock`, `POST /cards/{ref}/unlock`, and `PUT /cards/{ref}/controls` accept a change immediately when the card has no pending change, hold it as one change record separate from the card, report the modified fields as PENDING with the submitted new values, and apply it **D** seconds after acceptance, after which the fields report APPLIED and reads return the updated values; a change submitted while another is still pending is rejected with HTTP 409 and changes nothing (AC4–AC8, AC13, AC15, AC18, AC23, AC24, AC28–AC30). Every call received is delayed by a simulated latency of 1–3 seconds, and every tenth call is left unanswered until the caller's HTTP client times out, with no handler run and no state changed (AC1–AC3). Unknown CMS references give HTTP 404 and change nothing; an app card ID is never resolved (AC9–AC11, AC27). The stub uses only its own data and no real bank systems (AC19).

### 2.3 User characteristics

The direct caller is the backend service (server-to-server HTTP), and during development a browser-origin caller at `http://localhost:8089` (the existing CORS configuration). No authentication is required of callers (story Out of scope).

### 2.4 Constraints

- Spring Boot 4.2.1, Java 25, Spring Web MVC, Spring Data MongoDB, Jackson 3 (`tools.jackson`), Maven wrapper `./mvnw`; no new dependencies and no `pom.xml` change (findings.md — "Conventions to follow").
- Package-by-layer under `com.example.old.wc_bank_cms` (`controller`, `entity`, plus new `config`, `dto`, `repository`, `service`, `simulation`, `web`), plain Java classes (no Lombok).
- MongoDB database name set through `spring.mongodb.database`; tests use `wc_bank_cms_test`.
- Limits handled as `BigDecimal`; stored as Decimal128-compatible values; seed script uses `NumberDecimal`.
- No startup seeding and no provisioning operation; the store is populated by hand before the stub runs.
- V1 uses only `wc_bank_cms`; `wc.bank.backend` and the requirements file are read-only.

### 2.5 Assumptions and dependencies

- MongoDB Community server is reachable at `localhost:27017` (Docker container `mongodb`); the test suite requires it.
- `mongosh` is available inside the container (`docker exec -i mongodb mongosh ...`); it is not installed on the host.
- The Maven wrapper and dependencies are cached locally; `./mvnw -o` works offline.
- The injected `Clock` bean (`Clock.systemUTC()` in production) is the single source of "now" for acceptance instants and effect evaluation; simulated latency uses real `Thread.sleep`.
- Tests run sequentially (Surefire default) and share `wc_bank_cms_test`, wiping the collections before each test.

## 3. Specific requirements

### 3.1 Functional requirements

All criteria are `change` (findings.md — "Acceptance criteria status").

| FR | Requirement (shall) | AC | Kind | Changes | Verification |
| --- | --- | --- | --- | --- | --- |
| FR-1 | The stub shall return every call it answers no earlier than 1 second and no later than 3 seconds after the call is received. | AC1 | change | Change 1, Change 2 | `CallSimulationDefaultsTest.answeredCallWithDefaultLatencyTakesBetweenOneAndThreeSeconds` |
| FR-2 | Calls made in sequence shall time out on every tenth call (10th, 20th, …) and every other call shall receive a response. | AC2 | change | Change 2 | `CallSimulationDefaultsTest.tenthCallIsLeftUnansweredUntilClientTimesOut`; `CallSimulationCadenceTest.everyTenthCallTimesOutAndOthersAreAnswered` |
| FR-3 | A timed-out call shall wait 1–3 seconds and send no response, staying unanswered until the caller's HTTP client times out. | AC3 | change | Change 2 | `CallSimulationDefaultsTest.tenthCallIsLeftUnansweredUntilClientTimesOut`; `PendingChangeApiTest.timedOutLockCallChangesNothing` |
| FR-4 | For a held card with no pending change, the stub shall accept a submitted status or control change as part of that call without waiting for it to take effect. | AC4 | change | Change 4 | `PendingChangeApiTest.lockIsAcceptedImmediatelyAndReportedPending` |
| FR-5 | With a configured change-effect delay D of at most 60 seconds, an accepted change shall take effect D seconds after acceptance and be reported APPLIED. | AC5 | change | Change 1, Change 5 | `CardServiceTest.effectBoundaryIsExactlyAcceptedAtPlusDelay`; `PendingChangeApiTest.changeTakesEffectAtConfiguredDelayAndStaysApplied`; `ChangeDelayConfigTest.configuredFortyFiveSecondDelayIsHonored` |
| FR-6 | While a card still has a status or control change pending, the stub shall reject any new status or control change with an error and leave the pending change unchanged. | AC6 | change | Change 4 | `PendingChangeApiTest.secondChangeWhilePendingIsRejectedWith409`; `CardServiceTest.conflictRejectsAnyChangeKindWhilePending`; `ControlsValidationApiTest.invalidPayloadIsRejectedBeforePendingConflict` |
| FR-7 | Before an accepted change takes effect, each field the change modifies shall return the submitted new value marked PENDING and every unchanged field shall be unaffected. | AC7 | change | Change 3, Change 5 | `PendingChangeApiTest.lockIsAcceptedImmediatelyAndReportedPending`; `PendingChangeApiTest.controlsChangeIsReportedPendingThenApplied` |
| FR-8 | After an accepted change takes effect, each field the change modifies shall return the new value marked APPLIED. | AC8 | change | Change 3, Change 5 | `PendingChangeApiTest.changeTakesEffectAtConfiguredDelayAndStaysApplied`; `PendingChangeApiTest.controlsChangeIsReportedPendingThenApplied` |
| FR-9 | A call referring to a held card by its CMS reference shall resolve to that card. | AC9 | change | Change 3 | `CardReadApiTest.readsSeededCardIdentityStatusAndControls` |
| FR-10 | A call supplying only an app card ID that is not a CMS reference shall not resolve, return, or change any card. | AC10 | change | Change 3, Change 4 | `CardReadApiTest.appCardIdIsNotAcceptedAsReference` |
| FR-11 | A call referring to a CMS reference the stub does not hold shall return HTTP 404 Not Found and change nothing. | AC11 | change | Change 3, Change 4 | `CardReadApiTest.unknownCmsReferenceReturns404AndChangesNothing` |
| FR-12 | A read call for a held card shall return the card's current status and controls. | AC12 | change | Change 3 | `CardReadApiTest.readsSeededCardIdentityStatusAndControls` |
| FR-13 | A read after a change to a card takes effect shall return the updated value. | AC13 | change | Change 5 | `PendingChangeApiTest.changeTakesEffectAtConfiguredDelayAndStaysApplied` |
| FR-14 | Returned status and controls shall include the card's status, the online, overseas, and ATM toggles, and the per-transaction limit. | AC14 | change | Change 3 | `CardReadApiTest.readsSeededCardIdentityStatusAndControls` |
| FR-15 | After a change to the status, any toggle, or the limit takes effect, returned status and controls shall carry the updated value. | AC15 | change | Change 5 | `PendingChangeApiTest.controlsChangeIsReportedPendingThenApplied`; `PendingChangeApiTest.unlockIsReportedPendingThenApplied` |
| FR-16 | The returned status shall be LOCKED or UNLOCKED. | AC16 | change | Change 1, Change 3 | `CardReadApiTest.readsLockedAndUnlockedStatuses` |
| FR-17 | The returned per-transaction limit shall equal the card's amount in Philippine pesos with up to two decimal places. | AC17 | change | Change 3 | `CardReadApiTest.readsSeededCardIdentityStatusAndControls`; `ControlsValidationApiTest.acceptsZeroAndTwoDecimalLimits` |
| FR-18 | A controls change submitting a negative, non-numeric, or more-than-two-decimal limit shall be rejected with an error and leave the card's controls unchanged. | AC18 | change | Change 4 | `ControlsValidationApiTest` (`rejectsNegativeLimit`, `rejectsNonNumericLimit`, `rejectsLimitWithMoreThanTwoDecimalPlaces`, `rejectsMissingOrWrongTypedFields`, `malformedJsonReturns400`) |
| FR-19 | The stub shall answer calls using only the data it holds itself, with no real bank systems. | AC19 | change | Change 1 | Runtime/environment check: full suite passes with only local MongoDB running; code check: only webmvc + mongodb starters, no outbound HTTP client or external URL in `src/main` |
| FR-20 | The stub shall use exactly the cards in the pre-populated store keyed by CMS reference and no others. | AC20 | change | Change 1, Change 3 | `CardReadApiTest.returnsOnlyPrePopulatedCards`; `NoStartupSeedingTest.startupDoesNotSeedCardsAndUnknownReferenceIs404` |
| FR-21 | No card provisioning operation shall exist; an attempt to add a card shall leave the set of cards unchanged. | AC21 | change | Change 3 | `CardReadApiTest.noProvisioningOperationExists` |
| FR-22 | `GET /cards/{ref}` for a held card shall return that card's status and current controls. | AC22 | change | Change 3 | `CardReadApiTest.readsSeededCardIdentityStatusAndControls` |
| FR-23 | `POST /cards/{ref}/lock` and `POST /cards/{ref}/unlock` for a held card shall accept the status change and report it per FR-4 to FR-8 (REQ-CMS-003, REQ-CMS-004). | AC23 | change | Change 4, Change 5 | `PendingChangeApiTest.lockIsAcceptedImmediatelyAndReportedPending`; `PendingChangeApiTest.unlockIsReportedPendingThenApplied` |
| FR-24 | `PUT /cards/{ref}/controls` with `online`, `overseas`, `atm`, and `perTransactionLimit` for a held card shall accept the control change and report it per FR-4 to FR-8 (REQ-CMS-003, REQ-CMS-004). | AC24 | change | Change 4, Change 5 | `PendingChangeApiTest.controlsChangeIsReportedPendingThenApplied` |
| FR-25 | The `GET /cards/{ref}` response shall carry the card's CMS card reference, app card ID, owning customer ID, status, and controls. | AC25 | change | Change 3 | `CardReadApiTest.readsSeededCardIdentityStatusAndControls` |
| FR-26 | Each card of a customer owning several cards shall carry that customer's ID and no card shall carry more than one customer ID. | AC26 | change | Change 3 | `CardReadApiTest.customerWithSeveralCardsGetsSameCustomerIdOnEach` |
| FR-27 | A call addressing a card only by its app card ID shall not resolve, return, or change the card. | AC27 | change | Change 3, Change 4 | `CardReadApiTest.appCardIdIsNotAcceptedAsReference` |
| FR-28 | On acceptance the card shall hold one pending change carrying the submitted new value of each field it modifies and the acceptance instant, held separately from the card record. | AC28 | change | Change 1, Change 4 | `CardServiceTest.pendingChangeIsStoredSeparatelyWithValuesAndAcceptedAt` |
| FR-29 | While a change is pending, returned fields it modifies shall show the submitted new values marked PENDING and every other field shall be unaffected. | AC29 | change | Change 3, Change 5 | `PendingChangeApiTest.lockIsAcceptedImmediatelyAndReportedPending`; `PendingChangeApiTest.controlsChangeIsReportedPendingThenApplied` |
| FR-30 | Fields modified by an applied change shall keep returning their submitted new values marked APPLIED until a new change is accepted for the card and replaces the record. | AC30 | change | Change 3, Change 5 | `PendingChangeApiTest.changeTakesEffectAtConfiguredDelayAndStaysApplied`; `PendingChangeApiTest.appliedChangeIsReplacedByNextAcceptedChange`; `CardServiceTest.appliedRecordPersistsUntilReplacedByNewChange` |

### 3.2 External interfaces

HTTP endpoints (all `Content-Type: application/json`; identical base path `/cards` as the existing class-level `@RequestMapping("cards")` in `CardsController.java:8`):

| Method and path | Success | Errors | Behavior |
| --- | --- | --- | --- |
| `GET /cards/{ref}` | 200 `CardResponse` | 404 | Returns the card with per-field state |
| `POST /cards/{ref}/lock` | 200 `CardResponse` | 404, 409 | Accepts status change to LOCKED |
| `POST /cards/{ref}/unlock` | 200 `CardResponse` | 404, 409 | Accepts status change to UNLOCKED |
| `PUT /cards/{ref}/controls` body `{"online": bool, "overseas": bool, "atm": bool, "perTransactionLimit": number}` | 200 `CardResponse` | 400, 404, 409 | Accepts a controls change; all four fields are required; `perTransactionLimit` must be a non-negative number with at most two decimal places |

- `{ref}` is a CMS card reference. An app card ID in `{ref}` finds no card and returns 404.
- Error precedence: 404 (unknown reference) → 400 (missing, wrong-typed, non-numeric, negative, or more-than-two-decimal payload; malformed JSON) → 409 (card has a change still pending). Error body: `{"error": "<message>"}`.
- `CardResponse` (wrapped-fields shape, confirmed 2026-12-20):

```json
{
  "cmsRef": "CMS-0001",
  "appCardId": "APP-0001",
  "customerId": "CUST-1001",
  "status": { "value": "UNLOCKED", "state": "NONE" },
  "controls": {
    "online": { "value": true, "state": "NONE" },
    "overseas": { "value": false, "state": "NONE" },
    "atm": { "value": true, "state": "NONE" },
    "perTransactionLimit": { "value": 5000.00, "state": "NONE" }
  }
}
```

- `state` values: `PENDING` (a change modifying this field is accepted and not yet effective; `value` is the submitted new value), `APPLIED` (effective; `value` is the submitted new value from the current change record), `NONE` (field not modified by the current change record; `value` is the stored value). When a new change is accepted it replaces the previous change record entirely, so fields only in the old record return to `NONE` with their applied stored value.
- Modified fields: lock/unlock modify `status`; `PUT /cards/{ref}/controls` modifies `online`, `overseas`, `atm`, `perTransactionLimit` (all four, regardless of whether a submitted value equals the current one). Fields outside the change type are unaffected.
- Effect boundary: a change is APPLIED when `now >= acceptedAt + D` (exactly D counts as applied); `D = cms.change-effect-delay`.
- `perTransactionLimit`: validated on the submitted `BigDecimal` — `signum() >= 0` and `scale() <= 2` (so `0`, `0.01`, `125000.75` pass; `-1`, `10.123`, `10.500`, `"abc"`, missing/null fail).
- Timeout calls: the stub waits the simulated latency and sends no response; the connection stays open until the client times out, and no controller logic runs (no state change).

Configuration properties in `src/main/resources/application.properties` (bound by `CmsProperties`, prefix `cms`, and Boot's `MongoProperties`, prefix `spring.mongodb`):

| Property | Default | Rule |
| --- | --- | --- |
| `spring.mongodb.database` | `wc_bank_cms` | Database holding `cards` and `card_changes`; tests set `wc_bank_cms_test` in `src/test/resources/application.properties` |
| `cms.change-effect-delay` | `10s` | Duration; startup fails unless `0 < D <= 60s` |
| `cms.latency.min` | `1s` | Duration; startup fails unless `min >= 0` |
| `cms.latency.max` | `2500ms` | Duration; startup fails unless `max >= min` and `max <= 3000ms` (500 ms headroom keeps client-observed latency within 3 s) |

Store documents:

- `cards` (collection of `Card`, `_id` = CMS card reference): `_id`, `appCardId`, `customerId`, `status` (`LOCKED`/`UNLOCKED`), `online`, `overseas`, `atm` (booleans), `perTransactionLimit` (Decimal128-compatible `BigDecimal`).
- `card_changes` (collection of `CardChange`, `_id` = CMS card reference): `_id`, `status` (nullable; set when the change modifies status), `online`, `overseas`, `atm` (nullable Booleans), `perTransactionLimit` (nullable `BigDecimal`), `state` (`PENDING`/`APPLIED`), `acceptedAt` (Instant). At most one document per card; deleted and replaced when a new change is accepted.

Manual seed script `scripts/seed-cards.js` (mongosh; no startup seeding, no provisioning endpoint): deletes existing `cards` documents in `wc_bank_cms` and inserts cards with `NumberDecimal` limits; run with `docker exec -i mongodb mongosh --quiet "mongodb://localhost:27017/wc_bank_cms" < scripts/seed-cards.js`.

### 3.3 Non-functional requirements

- **Latency** — every answered call completes between 1 and 3 seconds after receipt; the simulated delay is drawn uniformly from `[cms.latency.min, cms.latency.max]` (defaults 1 s–2.5 s).
- **Timeout determinism** — exactly every tenth call received (process-wide, across all paths and outcomes, including error responses; the counter starts at the first call after startup) is withheld.
- **Self-containment** — no outbound network calls, no external service configuration, no new dependencies.
- **Consistency** — service methods are synchronized in-process; a change is applied and its record marked APPLIED atomically from the perspective of any caller of the service.
- **Money** — limits as `BigDecimal`, returned as JSON numbers with at most two decimal places.

## 4. Change plan

### Approach

- **Pending change storage and effect timing (confirmed 2026-12-20): MongoDB + lazy apply.** A separate `card_changes` collection holds at most one change record per card. Effect is evaluated lazily on each card operation: at the start of `getCard` and both submit methods, if the record is PENDING and `now >= acceptedAt + D` (with `now = Instant.now(clock)`), the submitted values are written to the card document, the card is saved, the record is marked APPLIED and saved. Rejected alternatives: in-memory map (pending change and APPLIED markers lost on restart while cards persist; not visible as a separate record); scheduled executor (executor lifecycle, re-arming after restart, timing-flaky tests).
- **Response shape (confirmed 2026-12-20): wrapped fields.** Every mutable field is `{value, state}`; `state` ∈ `PENDING`, `APPLIED`, `NONE`. Rejected alternatives: flat values plus a `fieldStates` map; flat values plus a top-level `change` object.
- **Call simulation placement: a servlet `OncePerRequestFilter`.** It covers every request uniformly — 404 unknown paths, 400/409 errors, and all four endpoints — and runs before `DispatcherServlet`, so withheld calls never reach a handler. Rejected alternative: controller-level aspect/interceptor (would miss unmapped paths and deserialization failures).
- **Timeout withholding mechanism: Servlet async hold.** After the latency sleep, a timed-out request calls `request.startAsync()`, sets `asyncContext.setTimeout(0)` (no container timeout, so no later error response is emitted) and returns without invoking the filter chain or completing the async context. No worker thread stays blocked after the sleep; the connection stays unanswered until the client gives up. Rejected alternative: blocking the worker thread indefinitely (thread-pool exhaustion).
- **Test store (confirmed 2026-12-20): real local MongoDB** in `wc_bank_cms_test`, collections wiped and fixtures inserted through `MongoTemplate` before each test. Rejected alternatives: mocked repositories (never exercise mapping or store criteria); Testcontainers/embedded MongoDB (new dependency not in the local cache).
- **Test time control.** A `@Primary MutableClock` test bean replaces `CmsConfig`'s `Clock` for deterministic acceptance/effect tests (the web timing tests use real `Thread.sleep`, unaffected by the clock). HTTP tests override latency to 10–20 ms except the timing tests, which use defaults.
- **CORS (confirmed 2026-12-20): include `PUT`** in `AppConfig`'s existing `/cards/**` mapping as an enabling change.

### Sequencing and dependencies

1. Change 1 (store model, configuration, seed script) — everything else compiles against `Card`, `CardChange`, `CmsProperties`, `Clock`.
2. Change 2 (call-simulation filter) — independent of the card logic; tests hit any path (a 404 is an answered call) so it can land before the endpoints and stays valid after them.
3. Change 3 (read API and reporting DTOs) — needs Change 1; its response composition reads a change record when present (Change 1's model).
4. Change 4 (change acceptance, validation, conflict) — needs Change 3's service, DTOs, and exception handler; stores PENDING records.
5. Change 5 (lazy effect application) — needs Change 4's records; switches conflict checks from "record exists as PENDING" to "after applying any elapsed change, record still PENDING"; replaces records on acceptance.
6. Change 6 (CORS `PUT`) — independent; last.

### Change 1 — Card store model, configuration, and manual seed

- Files: `src/main/java/com/example/old/wc_bank_cms/entity/Card.java` (modify), `entity/CardStatus.java` (create), `entity/CardChange.java` (create), `entity/ChangeState.java` (create), `repository/CardRepository.java` (create), `repository/CardChangeRepository.java` (create), `config/CmsProperties.java` (create), `config/CmsConfig.java` (create), `src/main/resources/application.properties` (modify), `scripts/seed-cards.js` (create), `src/test/resources/application.properties` (create).
- Change:
  - `Card`: `@Document(collection = "cards")`; `@Id String cmsRef`; `String appCardId`; `String customerId`; `CardStatus status`; `boolean online`; `boolean overseas`; `boolean atm`; `BigDecimal perTransactionLimit`; no-arg constructor, getters and setters; remove the misplaced `@JsonPOJOBuilder` annotation/import.
  - `CardStatus`: enum `LOCKED`, `UNLOCKED`.
  - `CardChange`: `@Document(collection = "card_changes")`; `@Id String cmsRef`; nullable `CardStatus status`; nullable `Boolean online`, `overseas`, `atm`; nullable `BigDecimal perTransactionLimit`; `ChangeState state`; `Instant acceptedAt`; no-arg constructor, getters and setters.
  - `ChangeState`: enum `PENDING`, `APPLIED`.
  - `CardRepository extends MongoRepository<Card, String>`, `CardChangeRepository extends MongoRepository<CardChange, String>`.
  - `CmsProperties`: `@ConfigurationProperties(prefix = "cms")` record `(Duration changeEffectDelay, Duration latencyMin, Duration latencyMax)` with defaults 10 s, 1 s, 2500 ms (`@DefaultValue`), compact-constructor validation: `changeEffectDelay` non-null and `0 < D <= 60s`; `latencyMin` non-null and `>= 0`; `latencyMax` non-null, `>= latencyMin`, `<= 3000ms`; violations throw `IllegalArgumentException` with the property name and rule in the message.
  - `CmsConfig`: `@Configuration @EnableConfigurationProperties(CmsProperties.class)` with `@Bean Clock clock()` returning `Clock.systemUTC()`.
  - `application.properties`: add `spring.mongodb.database=wc_bank_cms`, `cms.change-effect-delay=10s`, `cms.latency.min=1s`, `cms.latency.max=2500ms`.
  - `scripts/seed-cards.js`: mongosh script dropping existing `cards` documents in the target database and inserting three cards with `NumberDecimal` limits, e.g. CMS-0001/APP-0001/CUST-1001/UNLOCKED, CMS-0002/APP-0002/CUST-1001/UNLOCKED, CMS-0003/APP-0003/CUST-2002/LOCKED.
  - `src/test/resources/application.properties`: `spring.mongodb.database=wc_bank_cms_test`.
- Tests: exercised by the store-reading tests of Change 3 and the service tests of Changes 4–5; the test fixture cards live in `support/CmsTestData.java` (created in Change 3's test task).
- Covers: FR-5 (delay configuration), FR-16 (enum), FR-19 (no outbound dependency added), FR-20 (store), FR-28 (change-record schema).
- Evidence: findings.md — Touch points (`Card.java`, `application.properties`, `CmsProperties` note on `spring.mongodb.*`).
- Integration: collection names `cards` / `card_changes` and field names must match the seed script and `CardServiceTest`'s `MongoTemplate` assertions; database name property must be `spring.mongodb.database` (Boot 4 namespace).

### Change 2 — Call simulation: 1–3 s latency and every tenth call unanswered

- Files: `src/main/java/com/example/old/wc_bank_cms/simulation/CmsCallSimulator.java` (create), `simulation/CmsCallSimulationFilter.java` (create), `src/test/java/com/example/old/wc_bank_cms/simulation/CallSimulationDefaultsTest.java` (create), `simulation/CallSimulationCadenceTest.java` (create).
- Change:
  - `CmsCallSimulator` (`@Component`, injects `CmsProperties`): `AtomicLong counter`; `boolean shouldTimeout()` — `counter.incrementAndGet() % 10 == 0`; `Duration nextLatency()` — `ThreadLocalRandom` uniform millisecond value in `[latencyMin, latencyMax]` inclusive; `void reset()` — sets counter to 0 (test support).
  - `CmsCallSimulationFilter` (`@Component`, extends `OncePerRequestFilter`): in `doFilterInternal`, first `boolean timeout = simulator.shouldTimeout()`, then pick `Duration latency = simulator.nextLatency()` and `Thread.sleep(latency.toMillis())` (on `InterruptedException`, restore the interrupt flag and continue); if `timeout`, call `request.startAsync()`, `asyncContext.setTimeout(0)`, and return without calling `filterChain.doFilter` and without completing the context; otherwise call `filterChain.doFilter(request, response)`. Count at receipt, before sleeping, so arrival order is the sequence order; timed-out calls are part of the count. No configurable cadence — fixed every tenth call.
  - `CallSimulationDefaultsTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT)` with default `cms.*` values, test DB property; JDK `HttpClient`): `answeredCallWithDefaultLatencyTakesBetweenOneAndThreeSeconds` — sends `GET /cards/CMS-0001` (any HTTP response counts as answered, e.g. 404 before Change 3), asserts elapsed ≥ 1000 ms and ≤ 3000 ms (AC1); `tenthCallIsLeftUnansweredUntilClientTimesOut` — reset simulator, send 9 sequential calls expecting HTTP responses, 10th call with request timeout 4 s expects `HttpTimeoutException` after ≥ 3500 ms (no response), 11th call receives an HTTP response (AC2, AC3).
  - `CallSimulationCadenceTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT, properties = {"cms.latency.min=50ms", "cms.latency.max=100ms", test DB property})`): `everyTenthCallTimesOutAndOthersAreAnswered` — reset simulator, send 20 sequential calls with client timeout 500 ms (greater than the 100 ms server latency); calls 10 and 20 throw `HttpTimeoutException`, the other 18 receive an HTTP response.
- Tests: the two test classes above (the timed-out-call-no-effect case is `PendingChangeApiTest.timedOutLockCallChangesNothing` in Change 5).
- Covers: FR-1 (AC1), FR-2 (AC2), FR-3 (AC3).
- Evidence: findings.md — "Integration boundaries" (1, 4), "Risks and constraints" (held-open requests, headroom, global counter).
- Integration: filter must be async-supported (Boot registers `@Component` filters with `asyncSupported = true`); if `startAsync()` throws `IllegalStateException`, register the filter through a `FilterRegistrationBean` with `setAsyncSupported(true)`. The counter must be reset in `@BeforeEach` of every HTTP test class (via `CmsTestData` from Change 3).

### Change 3 — Read API, exception mapping, and wrapped per-field reporting

- Files: `dto/FieldState.java`, `dto/FieldView.java`, `dto/ControlsView.java`, `dto/CardResponse.java`, `dto/ApiError.java` (create), `service/CardService.java` (create), `service/CardNotFoundException.java` (create), `web/ApiExceptionHandler.java` (create), `controller/CardsController.java` (modify), test support `support/MutableClock.java`, `support/MutableClockConfig.java`, `support/CmsTestData.java` (create), `api/CardReadApiTest.java`, `api/NoStartupSeedingTest.java` (create).
- Change:
  - `FieldState`: enum `PENDING`, `APPLIED`, `NONE`. `FieldView<T>`: record `(T value, FieldState state)`. `ControlsView`: record `(FieldView<Boolean> online, FieldView<Boolean> overseas, FieldView<Boolean> atm, FieldView<BigDecimal> perTransactionLimit)`. `CardResponse`: record `(String cmsRef, String appCardId, String customerId, FieldView<CardStatus> status, ControlsView controls)`. `ApiError`: record `(String error)`.
  - `CardService` (`@Service`, injects `CardRepository`, `CardChangeRepository`, `CmsProperties`, `Clock`): `public synchronized CardResponse getCard(String cmsRef)` — `cardRepository.findById(cmsRef)` or `throw new CardNotFoundException(cmsRef)`; loads the optional `CardChange` by id; composes the response field by field: for each mutable field, if the change record modifies it, `FieldView` = submitted value from the record with `state = change.state` (`PENDING` or `APPLIED`); else the card's stored value with `FieldState.NONE`. Composition is one shared private method also used by the submit methods (Change 4).
  - `ApiExceptionHandler` (`@RestControllerAdvice`): `CardNotFoundException` → 404 `new ApiError(message)`.
  - `CardsController`: `@GetMapping("/{ref}")` `getCard(@PathVariable String ref)` returning `CardResponse` (class-level `@RequestMapping("cards")` unchanged).
  - Test support: `MutableClock extends Clock` (settable instant, `advance(Duration)`), `MutableClockConfig` (`@TestConfiguration` with `@Bean @Primary MutableClock`), `CmsTestData` (constants for fixtures: CMS-0001/APP-0001/CUST-1001/UNLOCKED/online=true,overseas=false,atm=true/limit 5000.00; CMS-0002/APP-0002/CUST-1001/UNLOCKED/online=false,overseas=true,atm=false/limit 2500.50; CMS-0003/APP-0003/CUST-2002/LOCKED/online=true,overseas=true,atm=true/limit 10000.00; `wipe()` drops `cards` and `card_changes` via `MongoTemplate`; `seed()` inserts fixtures via `MongoTemplate`; `reset(MutableClock, CmsCallSimulator)` sets the clock to a fixed instant and the simulator counter to 0).
  - `CardReadApiTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT, properties = {"cms.latency.min=10ms", "cms.latency.max=20ms", test DB property})`, `@Import(MutableClockConfig.class)`; JDK `HttpClient` + Jackson `JsonNode` assertions): `@BeforeEach` wipe, seed, reset. Cases: `readsSeededCardIdentityStatusAndControls` (GET CMS-0001 → 200; cmsRef, appCardId, customerId; status `UNLOCKED`/`NONE`; controls values and `NONE`; `perTransactionLimit` numeric value compares equal to 5000.00 with at most two decimal places) (AC9, AC12, AC14, AC17, AC22, AC25); `readsLockedAndUnlockedStatuses` (CMS-0001 `UNLOCKED`, CMS-0003 `LOCKED`) (AC16); `customerWithSeveralCardsGetsSameCustomerIdOnEach` (CMS-0001 and CMS-0002 → `customerId` `CUST-1001`, single string field) (AC26); `unknownCmsReferenceReturns404AndChangesNothing` (GET, POST lock, PUT controls on `CMS-9999` → 404 with `error`; collections unchanged) (AC11); `appCardIdIsNotAcceptedAsReference` (GET, POST lock, PUT controls on `APP-0001` → 404; CMS-0001 unchanged in store) (AC10, AC27); `returnsOnlyPrePopulatedCards` (seeded refs answer, unseeded ref 404, `cards` count equals fixture count) (AC20); `noProvisioningOperationExists` (`POST /cards` with a card JSON and `PUT /cards/CMS-0001` return 4xx; `cards` collection contents unchanged) (AC21).
  - `NoStartupSeedingTest`: wipes the test database, starts a separate application instance with `new SpringApplicationBuilder(WcBankCmsApplication.class).properties("server.port=0", "spring.mongodb.database=wc_bank_cms_test", "cms.latency.min=10ms", "cms.latency.max=20ms").run()`, asserts `cards` and `card_changes` are empty after startup, sends `GET /cards/CMS-0001` to the bound port (via `WebServerApplicationContext.getWebServer().getPort()`) → 404, asserts collections still empty, closes the context.
- Tests: `CardReadApiTest`, `NoStartupSeedingTest` (above).
- Covers: FR-7, FR-8 (reporting composition), FR-9, FR-10, FR-11, FR-12, FR-14, FR-16, FR-17, FR-20, FR-21, FR-22, FR-25, FR-26, FR-27, FR-29, FR-30.
- Evidence: findings.md — Touch points (`CardsController`, `Card`, DTOs, `CardService`), "Conventions to follow" (Jackson 3, records).
- Integration: response field names and shape are the contract fixed in §3.2; seed script field names must match `Card`.

### Change 4 — Change acceptance endpoints, validation, and pending conflict

- Files: `dto/ControlsChangeRequest.java` (create), `service/InvalidChangeException.java`, `service/ChangePendingException.java` (create), `service/CardService.java` (modify), `controller/CardsController.java` (modify), `web/ApiExceptionHandler.java` (modify), `api/ControlsValidationApiTest.java`, `service/CardServiceTest.java` (create).
- Change:
  - `ControlsChangeRequest`: record `(Boolean online, Boolean overseas, Boolean atm, BigDecimal perTransactionLimit)` bound from the request body; absent/null fields arrive as `null`.
  - `CardService` submit methods (both `synchronized`): `CardResponse submitStatusChange(String cmsRef, CardStatus newStatus)` and `CardResponse submitControlsChange(String cmsRef, ControlsChangeRequest request)`. Order of checks: resolve card by CMS reference (else `CardNotFoundException` → 404); for controls, validate — all four fields non-null, `perTransactionLimit.signum() >= 0`, `perTransactionLimit.scale() <= 2` (else `InvalidChangeException` → 400); load the change record; if a record exists whose state is `PENDING` → `throw new ChangePendingException(cmsRef)` (409) with the record and card untouched; otherwise delete any existing record for the card and save a new `CardChange` with `_id = cmsRef`, the modified fields' submitted values (status change: `status = newStatus`; controls change: all four control fields), `state = PENDING`, `acceptedAt = Instant.now(clock)`; return the composed `CardResponse` (the new change is PENDING). (Change 5 inserts the lazy-apply step before the pending check; until then an APPLIED record never occurs in these tests.)
  - `CardsController`: `@PostMapping("/{ref}/lock")` → `submitStatusChange(ref, LOCKED)`; `@PostMapping("/{ref}/unlock")` → `submitStatusChange(ref, UNLOCKED)`; `@PutMapping("/{ref}/controls")` `@RequestBody ControlsChangeRequest request` → `submitControlsChange(ref, request)`; all return `CardResponse` with HTTP 200.
  - `ApiExceptionHandler`: add `InvalidChangeException` → 400 `ApiError`, `ChangePendingException` → 409 `ApiError`, `HttpMessageNotReadableException` (malformed JSON, wrong types such as `"online": "yes"` or `"perTransactionLimit": "abc"`) → 400 `ApiError`.
  - `ControlsValidationApiTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT, properties = fast latency + test DB)`, `@Import(MutableClockConfig.class)`): `rejectsNegativeLimit` (`-1`) (AC18); `rejectsLimitWithMoreThanTwoDecimalPlaces` (`10.123`, `10.500`) (AC18); `rejectsNonNumericLimit` (`"abc"`) (AC18); `rejectsMissingOrWrongTypedFields` (omit `online`; `online: "yes"`; omit `perTransactionLimit`) (AC18) — each asserts 400, `error` present, card document and `card_changes` unchanged; `acceptsZeroAndTwoDecimalLimits` (`0`, `0.01`, `125000.75` → 200, response value equals submitted with two-decimal precision) (AC17, AC18); `invalidPayloadIsRejectedBeforePendingConflict` (make a lock pending, then PUT invalid controls → 400; PUT valid controls → 409) (AC6, AC18); `malformedJsonReturns400` (AC18).
  - `CardServiceTest` (`@SpringBootTest` without web environment, `@Import(MutableClockConfig.class)`, test DB property; injects `CardService`, `MongoTemplate`, `MutableClock`, `CmsCallSimulator`, `CmsProperties`): `@BeforeEach` wipe, seed, reset; `pendingChangeIsStoredSeparatelyWithValuesAndAcceptedAt` — submit lock; `cards` document still has `status = UNLOCKED`; exactly one `card_changes` document for `_id = CMS-0001` with `status = LOCKED`, `state = PENDING`, `acceptedAt` equal to the fixed clock instant (AC28); `conflictRejectsAnyChangeKindWhilePending` — lock pending, then lock, unlock, and controls submissions each throw `ChangePendingException`; record unchanged (AC6).
- Tests: `ControlsValidationApiTest`, `CardServiceTest` cases above.
- Covers: FR-4, FR-6, FR-10, FR-11, FR-18, FR-23, FR-24, FR-27, FR-28.
- Evidence: findings.md — Touch points (`CardService`, `ControlsChangeRequest`, `ApiExceptionHandler`, `CardsController`), "Integration boundaries" (2 — JSON/`HttpMessageNotReadableException`).
- Integration: request field names are the Appendix D payload (`online`, `overseas`, `atm`, `perTransactionLimit`); error precedence 404 → 400 → 409 is enforced by this order; Jackson binding must produce `BigDecimal` preserving scale (direct record component type `BigDecimal`).

### Change 5 — Delayed effect lifecycle: lazy PENDING → APPLIED and record replacement

- Files: `service/CardService.java` (modify), `api/PendingChangeApiTest.java` (create), `service/CardServiceTest.java` (modify: remaining cases), `config/ChangeDelayConfigTest.java` (create).
- Change:
  - `CardService` private helper `applyIfElapsed(Card card, CardChange change, Instant now)`: if `change != null && change.state == PENDING && !now.isBefore(change.acceptedAt.plus(properties.changeEffectDelay()))`, write the change's modified values into the card (`status` if non-null; `online`, `overseas`, `atm`, `perTransactionLimit` where non-null), `cardRepository.save(card)`, set `change.state = APPLIED`, `cardChangeRepository.save(change)`. Called at the start of `getCard`, `submitStatusChange`, and `submitControlsChange` (after the card is resolved and, for controls, after payload validation), so the pending check in the submit methods always sees an elapsed change as APPLIED and allows the new change; accepting a new change deletes the old record and inserts the new PENDING record, which resets previously APPLIED fields (not modified by the new change) to `NONE` with their applied stored value.
  - `PendingChangeApiTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT, properties = fast latency + test DB)`, `@Import(MutableClockConfig.class)`, default `cms.change-effect-delay=10s`): `lockIsAcceptedImmediatelyAndReportedPending` — `POST /cards/CMS-0001/lock` → 200 while the request completes without advancing the clock; response `status = {LOCKED, PENDING}`, controls all `{stored, NONE}`; GET same (AC4, AC7, AC23, AC29); `unlockIsReportedPendingThenApplied` — on CMS-0003: POST unlock → `{UNLOCKED, PENDING}`; advance clock 10 s → GET `{UNLOCKED, APPLIED}`, store updated (AC15, AC16, AC23, AC30); `changeTakesEffectAtConfiguredDelayAndStaysApplied` — locked change: advance 9.999999999 s → GET `PENDING`; advance 1 ns (exactly D) → GET `{LOCKED, APPLIED}` and card document `status = LOCKED`; further GETs still `APPLIED` (AC5, AC8, AC13, AC23, AC30); `controlsChangeIsReportedPendingThenApplied` — PUT controls `{online:false, overseas:true, atm:false, perTransactionLimit:750.25}` → 200 with those four fields `PENDING` and `status` `NONE`; after D → all four `APPLIED` with submitted values, card document updated for each field (AC7, AC8, AC15, AC24, AC29, AC30); `secondChangeWhilePendingIsRejectedWith409` — lock pending, then PUT controls (valid payload) → 409 `error`, GET unchanged (`{LOCKED, PENDING}`, controls `NONE`), advance past D → applied at the original `acceptedAt + 10s` (AC6); `appliedChangeIsReplacedByNextAcceptedChange` — lock applied, then PUT controls → response shows `status {LOCKED, NONE}` and controls `PENDING`; after D controls `APPLIED`, status stays `NONE`; only one `card_changes` document exists (AC30); `timedOutLockCallChangesNothing` — reset simulator, make 9 answered calls, 10th call `POST /cards/CMS-0001/lock` with 500 ms client timeout → `HttpTimeoutException`; 11th call GET → card unchanged (`UNLOCKED`, `NONE`) and no `card_changes` document (AC3, AC23).
  - `CardServiceTest` additions: `effectBoundaryIsExactlyAcceptedAtPlusDelay` — at `acceptedAt + D - 1ns` service read still PENDING and card document unchanged; at `acceptedAt + D` APPLIED and card document updated (AC5); `appliedRecordPersistsUntilReplacedByNewChange` — repeated reads stay APPLIED; new submission replaces the document (new values, new `acceptedAt`, single document), old APPLIED-only fields report NONE (AC30).
  - `ChangeDelayConfigTest`: `configuredFortyFiveSecondDelayIsHonored` — `SpringApplicationBuilder` with `cms.change-effect-delay=45s`, fast latency, test DB, and a `@Primary` mutable clock source; submit lock directly through `CardService`; 44.999999999 s → PENDING; 45 s → APPLIED (AC5); `delayAboveSixtySecondsFailsStartup` (`cms.change-effect-delay=61s` → context startup throws, message names `cms.change-effect-delay` and the 60 s limit) (AC5); `nonPositiveDelayFailsStartup` (`cms.change-effect-delay=0s` → startup throws) (AC5).
- Tests: `PendingChangeApiTest`, `CardServiceTest` additions, `ChangeDelayConfigTest`.
- Covers: FR-5, FR-7, FR-8, FR-13, FR-15, FR-23, FR-24, FR-29, FR-30.
- Evidence: findings.md — "Approach" decision (Mongo + lazy apply), Touch points (`CardService`, `CmsConfig` Clock), "Risks and constraints" (BigDecimal scale, single-JVM consistency).
- Integration: `acceptedAt` comparisons use `Instant` from the injected `Clock`; the delay comes from `CmsProperties.changeEffectDelay()`; the apply writes must use the same field names as `Card` and the seed script.

### Change 6 — CORS `PUT` (enabling)

- Files: `src/main/java/com/example/old/wc_bank_cms/AppConfig.java` (modify).
- Change: add `"PUT"` to the existing `.allowedMethods(...)` for `/cards/**` at `AppConfig.java:30` (becomes `GET`, `POST`, `PUT`, `DELETE`). No other CORS setting changes; the `MongoClient` bean is untouched.
- Tests: none specific — the enabling change covers no acceptance criterion; verified by reading the config change and the full test run.
- Covers: none — enabling: a browser-origin caller at `http://localhost:8089` cannot preflight `PUT /cards/{ref}/controls` without it (findings.md — "Risks and constraints").
- Evidence: findings.md — `AppConfig.java:28-30`.
- Integration: must keep origin `http://localhost:8089` and mapping `/cards/**` as they are.

### Enabling changes

- Change 6 — `PUT` added to the existing CORS mapping; required for the new `PUT /cards/{ref}/controls` endpoint to be callable from the configured browser origin. Covers no acceptance criterion directly.

### Deferred coverage

None.

### Out of scope

- The backend service's endpoints (Appendix D "Suggested Endpoints") — `wc.bank.backend`, untouched.
- Customer authentication — requests arrive with an authenticated customer ID.
- The Virtual Card and Installment Conversion features (Appendix A), including card number, expiry, and CVV.
- Card transaction processing and any UI.

### Follow-ups (not in this plan)

- Multi-instance-safe pending-change handling (the stub is single-JVM, synchronized in-process).
- Removing the misleading `/local` segment from the `MongoClient` URI in `AppConfig.java:17` (the database comes from `spring.mongodb.database`).
- Making the timeout cadence configurable (fixed at every tenth call by requirement).

## 5. Risks and open questions

### Risks

- **Boot 4 property namespace** — `spring.mongodb.database` (not `spring.data.mongodb.database`) selects the database; a wrong key silently falls back to database `test`. Mitigation: property set per findings; every test overrides the database name and would fail against the wrong database.
- **Held-open timeout requests** — each unanswered call keeps a connection/async context until the client closes it; at 1 in 10 calls these accumulate on a long-lived stub. Mitigation: `asyncContext.setTimeout(0)` prevents delayed container error responses; single-process stub usage keeps the count bounded; documented limitation.
- **Client-observed upper latency bound** — a full 3 s sleep could exceed 3 s after serialization; default max is 2.5 s leaving 500 ms headroom. Mitigation: defaults and `latencyMax <= 3000ms` validation.
- **Global timeout counter vs. cached Spring test contexts** — HTTP test classes share contexts and the counter is a singleton; without resets, a later call could be the 10th. Mitigation: every HTTP test class calls `CmsTestData.reset(...)` in `@BeforeEach` and keeps non-timeout tests under 10 calls per test method.
- **Real-time timing tests** — `CallSimulationDefaultsTest` takes ~25 s and depends on wall-clock scheduling. Mitigation: bounds match the requirement (1000–3000 ms) with 500 ms headroom on the server side; the cadence test overrides latency to 50–100 ms.
- **MongoDB dependency** — the suite fails when `localhost:27017` is unreachable; all tests share `wc_bank_cms_test` and must run sequentially (Surefire default). Mitigation: hand-off notes state the prerequisite; no parallel test execution is configured.
- **BigDecimal scale semantics** — JSON numbers parse to `BigDecimal` preserving scale; `10.500` (three decimal places) is rejected while `10.5` is accepted. Mitigation: rule documented in §3.2 and covered by tests.
- **No contract artifact** — the backend is an empty skeleton; the wrapped JSON shape is fixed by this plan only. Mitigation: shape recorded in §3.2 and confirmed 2026-12-20; a later backend contract goes through `single-source-contract`.

### Open questions

None.
