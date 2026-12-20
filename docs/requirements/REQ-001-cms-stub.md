# CMS Stub Behavior

- Source: SE_Practical_Exam_WC_Bank_Cards.pdf (workspace root) — Appendix D "CMS Stub Behavior" and Appendix B CMS facts, with card data from Appendix A and Appendix D and the build constraint from Part 1
- Created: 2026-12-20
- Updated: 2026-12-20
- Status: draft

## Scope

- In scope: The CMS stub's behavior from Appendix D "CMS Stub Behavior" — 1–3 second call latency, roughly 1 in 10 calls timing out with no response, status or control changes accepted immediately and taking effect up to 60 seconds later, reported as PENDING then APPLIED, and identification of cards by the CMS's own reference. The CMS facts from Appendix B — system of record for card status, controls, and limits; 1–3 second typical response time; occasional timeouts. The card data the stub holds — the card's CMS card reference as its key, the app's card ID, the owning customer's ID, card status, the online, overseas, and ATM toggles, and the per-transaction limit (Appendix A; Appendix D), with per-transaction limits in Philippine pesos (Appendix D "What We Know About the Customer") — and the ownership rule that a customer can have several cards while each card belongs to exactly one customer (Appendix D "What We Know About the Customer"). The constraint that the stub uses no real bank systems and may persist in memory (Part 1).
- Out of scope: The backend service's endpoints (Appendix D "Suggested Endpoints"); customer authentication (requests arrive with an authenticated customer ID, Appendix D "What We Know About the Customer"); the Virtual Card and Installment Conversion features (Appendix A), including card number, expiry, and CVV; card transaction processing and any UI (Part 1).

## Requirements

### REQ-CMS-001 — Call latency of 1 to 3 seconds

- Statement: The CMS stub shall take between 1 and 3 seconds to complete every call.
- Source: Appendix D — CMS Stub Behavior, bullet 1 ("Every call takes 1–3 seconds"); Appendix B — Squad & Environment Notes (CMS typical response time is 1–3 seconds)
- Acceptance criteria:
  - Given the CMS stub is running, when it receives a call that it answers, then the response is returned no earlier than 1 second and no later than 3 seconds after the call is received.

### REQ-CMS-002 — Timeouts with no response

- Statement: The CMS stub shall time out exactly every tenth call it receives, with no response.
- Source: Open Questions decision, 2026-12-20; Appendix D — CMS Stub Behavior, bullet 2 ("Roughly 1 in 10 calls times out with no response"); Appendix B — Squad & Environment Notes ("it occasionally times out")
- Acceptance criteria:
  - Given the CMS stub is running, when calls are made in sequence, then every tenth call (the 10th, 20th, and so on) times out and every other call receives a response.
  - Given a call is one that the stub times out, when it is received, then the stub waits 1–3 seconds and sends no response, and the call stays unanswered until the caller's HTTP client times out.

### REQ-CMS-003 — Immediate acceptance, delayed effect

- Statement: The CMS stub shall accept a status or control change immediately and take effect for card transactions after a fixed configured delay of no more than 60 seconds from acceptance.
- Source: Open Questions decision, 2026-12-20; Appendix D — CMS Stub Behavior, bullet 3 ("A status or control change is accepted immediately, but can take up to 60 seconds to take effect for card transactions.")
- Acceptance criteria:
  - Given a card the CMS stub holds and no change pending on that card, when a status or control change is submitted, then the stub accepts the change as part of that call without waiting for the change to take effect.
  - Given the stub is configured with a change-effect delay of D seconds, where D is no more than 60, when a status or control change is accepted, then the change takes effect D seconds after acceptance and the stub reports it as APPLIED.
  - Given a card that still has a status or control change pending, when another status or control change is submitted for that card, then the stub rejects the new change with an error and the pending change continues unchanged.

### REQ-CMS-004 — PENDING then APPLIED reporting

- Statement: The CMS stub shall report an accepted status or control change field by field, showing each changed field's submitted new value as PENDING until the change takes effect, then as APPLIED.
- Source: Open Questions decision, 2026-12-20; Appendix D — CMS Stub Behavior, bullet 3 ("During that time the CMS reports it as PENDING, then APPLIED.")
- Acceptance criteria:
  - Given an accepted change that has not yet taken effect, when the stub reports the affected card's status or controls, then each field the change modifies returns the submitted new value marked PENDING and every unchanged field is unaffected.
  - Given an accepted change that has taken effect, when the stub reports the affected card's status or controls, then each field the change modifies returns the new value marked APPLIED.

### REQ-CMS-005 — Card identity by CMS reference

- Statement: The CMS stub shall identify cards by its own CMS card reference, not by the app's card ID.
- Source: Open Questions decision, 2026-12-20; Appendix D — CMS Stub Behavior, bullet 4 ("The CMS identifies cards by its own reference, not by the app's card ID.")
- Acceptance criteria:
  - Given a card the CMS stub holds under a CMS reference, when a call refers to the card by that CMS reference, then the stub resolves it to that card.
  - Given a call supplies only an app card ID that is not a CMS reference, when the stub processes the call, then it does not resolve, return, or change any card through that ID.
  - Given a call refers to a CMS reference the stub does not hold, when the stub processes the call, then it returns HTTP 404 Not Found and changes nothing.

### REQ-CMS-006 — System of record for card status, controls, and limits

- Statement: The CMS stub shall act as the system of record for card status, controls, and limits, answering reads and applying accepted updates for the cards it holds.
- Source: Appendix B — Squad & Environment Notes (CMS is the bank's system of record for card status, controls, and limits; the app reads and updates it through the bank's APIs)
- Acceptance criteria:
  - Given a card the CMS stub holds, when the stub receives a read call for that card, then it returns the card's current status and controls.
  - Given a card the CMS stub holds, when a read occurs after a change to that card takes effect, then the stub returns the updated value.

### REQ-CMS-007 — Card status and spending controls held per card

- Statement: The CMS stub shall hold, per card, the card's status — LOCKED or UNLOCKED — and spending controls: the online, overseas, and ATM transaction toggles and a per-transaction spending limit.
- Source: Open Questions decision, 2026-12-20; Appendix A — Cards Backlog (Card Lock / Unlock; Card Spending Controls — online, overseas, and ATM transactions on or off per card, per-transaction spending limit); Appendix B — Squad & Environment Notes (CMS is system of record for card status, controls, and limits)
- Acceptance criteria:
  - Given a card the CMS stub holds, when the stub returns the card's status and controls, then they include the card's status, the online, overseas, and ATM toggles, and the per-transaction limit.
  - Given the card's status, any of the online, overseas, and ATM toggles, or the per-transaction limit is changed and the change takes effect, when the stub returns the card's status and controls, then they carry the updated value.
  - Given a card the CMS stub holds, when the stub returns the card's status, then the status is LOCKED or UNLOCKED.

### REQ-CMS-008 — Per-transaction limits in Philippine pesos

- Statement: The CMS stub shall express per-transaction limits as non-negative decimal amounts in Philippine pesos with up to two decimal places.
- Source: Open Questions decision, 2026-12-20; Appendix D — What We Know About the Customer, bullet 3 ("Per-transaction limits are in Philippine pesos.")
- Acceptance criteria:
  - Given a card whose per-transaction limit is a peso amount, when the stub returns the card's controls, then the per-transaction limit equals that amount in Philippine pesos with up to two decimal places.
  - Given a controls change submits a per-transaction limit that is negative, non-numeric, or has more than two decimal places, when the stub processes the change, then the stub rejects the change with an error and the card's controls are unchanged.

### REQ-CMS-009 — No real bank systems

- Statement: The CMS stub shall operate self-contained, with no dependency on real bank systems.
- Source: Part 1 — Build, bullet 4 ("Talk to a CMS stub you write yourself ... no real bank systems"); Part 1 ("Persistence can be in-memory.")
- Acceptance criteria:
  - Given the CMS stub runs in an environment with no real bank systems available, when it receives calls, then it answers them using only the data it holds itself.

### REQ-CMS-010 — Cards come from a pre-populated store

- Statement: The CMS stub shall take its cards from a stub-owned data store that is populated with cards keyed by CMS reference before the stub runs, providing no provisioning operation and no startup seeding.
- Source: Open Questions decision, 2026-12-20
- Acceptance criteria:
  - Given a data store populated before the stub runs with cards keyed by CMS reference, when the stub handles reads and changes, then it uses exactly those cards and no others.
  - Given the running CMS stub, when a caller attempts to add a card through the stub, then no provisioning operation exists and the set of cards is unchanged.

### REQ-CMS-011 — Stub HTTP interface mirroring Appendix D

- Statement: The CMS stub shall expose HTTP endpoints keyed by CMS card reference mirroring Appendix D's suggested endpoints: `GET /cards/{ref}` returns the card's status and current controls, `POST /cards/{ref}/lock` and `POST /cards/{ref}/unlock` submit lock and unlock status changes, and `PUT /cards/{ref}/controls` accepts a control payload of `online`, `overseas`, `atm`, and `perTransactionLimit`.
- Source: Open Questions decision, 2026-12-20; Appendix D — Suggested Endpoints ("GET /cards/{cardId} status and current controls", "POST /cards/{cardId}/lock", "POST /cards/{cardId}/unlock", "PUT /cards/{cardId}/controls { online, overseas, atm, perTransactionLimit }")
- Acceptance criteria:
  - Given a card the CMS stub holds under a CMS reference, when the caller sends `GET /cards/{ref}`, then the stub returns that card's status and current controls.
  - Given a card the CMS stub holds under a CMS reference, when the caller sends `POST /cards/{ref}/lock` or `POST /cards/{ref}/unlock`, then the stub accepts the status change and reports it per REQ-CMS-003 and REQ-CMS-004.
  - Given a card the CMS stub holds under a CMS reference, when the caller sends `PUT /cards/{ref}/controls` with `online`, `overseas`, `atm`, and `perTransactionLimit`, then the stub accepts the control change and reports it per REQ-CMS-003 and REQ-CMS-004.

### REQ-CMS-012 — Card identity and ownership fields

- Statement: The CMS stub shall hold, per card, the card's CMS card reference as its key, the app's card ID for the same card, and the ID of the customer that owns the card.
- Source: Open Questions decision, 2026-12-20; Appendix D — CMS Stub Behavior, bullet 4 ("The CMS identifies cards by its own reference, not by the app's card ID"); Appendix D — What We Know About the Customer, bullets 1–2 ("A customer can have several cards; each card belongs to exactly one customer")
- Acceptance criteria:
  - Given a card the CMS stub holds, when the stub returns the card from `GET /cards/{ref}`, then the response carries the card's CMS card reference, the app's card ID, the owning customer's ID, its status, and its controls.
  - Given a customer who owns several cards, when each of those cards is returned from `GET /cards/{ref}`, then each carries that customer's ID and no card carries more than one customer ID.
  - Given a card the stub holds under an app card ID, when a call addresses the card only by that app card ID, then the stub does not resolve, return, or change the card (REQ-CMS-005).

### REQ-CMS-013 — Pending change held per card

- Statement: The CMS stub shall hold, per card, at most one pending change made of the submitted new value of each field the change modifies and the instant the change was accepted.
- Source: Open Questions decision, 2026-12-20; Appendix D — CMS Stub Behavior, bullet 3 ("A status or control change is accepted immediately, but can take up to 60 seconds to take effect for card transactions. During that time the CMS reports it as PENDING, then APPLIED.")
- Acceptance criteria:
  - Given a card with no pending change, when a status or control change is accepted, then the card holds one pending change carrying the submitted new value of each field the change modifies and the acceptance instant.
  - Given a card holding a pending change that has not yet taken effect, when the stub returns the card, then each field the change modifies returns its submitted new value marked PENDING and every other field is unaffected.
  - Given a card whose pending change has taken effect, when the stub returns the card before a new change is accepted, then each field that change modified returns its submitted new value marked APPLIED, and it is replaced only when a new change is accepted for that card.

## Open Questions

- [x] What does "times out with no response" mean on the wire — does the stub never reply (the caller times out), close the connection without a response, or something else — and does a timed-out call still take 1–3 seconds? (affects REQ-CMS-001, REQ-CMS-002) — answered 2026-12-20: the stub waits 1–3 seconds, then sends no response; the call stays unanswered until the caller's HTTP client times out. REQ-CMS-002 AC2 rewritten; REQ-CMS-001 unchanged.
- [x] What tolerance defines "roughly 1 in 10" timeouts — over how many calls is it measured, and is the rate fixed at 10% or configurable? (affects REQ-CMS-002) — answered 2026-12-20: deterministic — the stub times out exactly every tenth call it receives (the 10th, 20th, and so on); REQ-CMS-002 statement and criteria updated.
- [x] Is the up-to-60-second time to take effect fixed, random within 60 seconds, or configurable, and does it start when the change is accepted? (affects REQ-CMS-003, REQ-CMS-004) — answered 2026-12-20; revised 2026-12-20: every accepted change takes effect after a fixed delay configured for the stub, measured from acceptance and no more than 60 seconds — the up-to-60-second window is a ceiling that mimics the bank's slow system, not a fixed 60-second schedule; REQ-CMS-003 statement and AC2 and REQ-CMS-013 AC2–AC3 updated.
- [x] While a change is PENDING, what does a read return for the affected value — the new value flagged PENDING, the previous value, or both? Is PENDING/APPLIED tracked per change, per field, or per card? (affects REQ-CMS-004, REQ-CMS-007) — answered 2026-12-20: per field — a read returns the submitted new value for each changed field marked PENDING until it takes effect, then APPLIED, with unchanged fields unaffected; REQ-CMS-004 statement and criteria rewritten.
- [x] What happens when a new status or control change is submitted for a card that still has a change pending? (affects REQ-CMS-003, REQ-CMS-004) — answered 2026-12-20: the stub rejects the new change with an error (exact status code left to the stub's design) and the pending change continues unchanged; REQ-CMS-003 gained AC3, AC1 scoped to cards with no pending change.
- [x] What, if anything, does "take effect for card transactions" require of the stub beyond reporting APPLIED, given the stub processes no transactions? (affects REQ-CMS-003, REQ-CMS-004) — answered 2026-12-20: reporting only — the stub has no transaction path; taking effect is observable only as the change moving from PENDING to APPLIED; no requirement change.
- [x] How are cards and their CMS references provisioned or seeded in the stub, and what does the stub return for a CMS reference it does not know? (affects REQ-CMS-005, REQ-CMS-006) — answered 2026-12-20: cards live in a stub-owned data store populated with cards keyed by CMS reference before the stub runs (a MongoDB collection populated by hand in the implementation), with no provisioning operation and no startup seeding; an unknown CMS reference returns HTTP 404 Not Found. Added REQ-CMS-010 and REQ-CMS-005 AC3.
- [x] What is the CMS stub's own interface — operations, paths, and request/response shapes — and what are the card status values? Appendix D's "Suggested Endpoints" describe the backend service, not the stub. (affects REQ-CMS-006, REQ-CMS-007) — answered 2026-12-20: the stub exposes HTTP endpoints mirroring Appendix D's suggested endpoints, keyed by CMS reference — GET /cards/{ref}, POST /cards/{ref}/lock, POST /cards/{ref}/unlock, PUT /cards/{ref}/controls with { online, overseas, atm, perTransactionLimit }; card status values are LOCKED and UNLOCKED. Added REQ-CMS-011; REQ-CMS-007 statement and AC3 updated.
- [x] How is a Philippine peso limit amount represented (whole pesos vs. centavos, precision), and what validation does the stub apply to submitted control values? (affects REQ-CMS-007, REQ-CMS-008) — answered 2026-12-20: non-negative decimal peso amounts with up to two decimal places (centavos); negative, non-numeric, or more-than-two-decimal values are rejected with an error and change nothing; amounts are handled with BigDecimal in the implementation. REQ-CMS-008 statement and criteria updated.
- [x] What fields does the Card entity hold, and how are the app card ID and customer ID represented? (affects REQ-CMS-007, REQ-CMS-012, REQ-CMS-013) — answered 2026-12-20; revised 2026-12-20: the Card entity holds its CMS card reference as key, the app's card ID, the owning customer's ID, status (LOCKED or UNLOCKED), the online, overseas, and ATM toggles, and the per-transaction limit; the at-most-one pending change (the modified fields' submitted new values plus the acceptance instant) is held separately from the Card record, not as Card fields; added REQ-CMS-012 and REQ-CMS-013 and updated Scope.
- [x] Is the customer-to-card relationship stored on the card, on a customer record, or both? (affects REQ-CMS-012) — answered 2026-12-20: the owning customer ID on the card is the single authority; a customer collection with a card ID array is not required by the spec and is at most an implementation detail; REQ-CMS-012 carries ownership on the card only.
- [x] Does `GET /cards/{ref}` return the app card ID and owning customer ID alongside status and controls? (affects REQ-CMS-011, REQ-CMS-012) — answered 2026-12-20: yes — the response carries the CMS card reference, app card ID, owning customer ID, status, and controls; REQ-CMS-012 AC1 states the response shape.
- [x] After a pending change takes effect, for how long do its modified fields report APPLIED? (affects REQ-CMS-004, REQ-CMS-013) — answered 2026-12-20: until a new change is accepted for that card and replaces the pending change record; REQ-CMS-013 AC3 states it.
- [x] Are there other entity relationships in the spec for the CMS stub to model? (affects REQ-CMS-012) — answered 2026-12-20: no — the spec states only customer-to-card ownership and the two card identifiers; Virtual Card details (card number, expiry, CVV) and Installment Conversion purchases are out of scope, and accounts are mentioned without any stated card relationship.
