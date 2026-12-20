# STR-001-001 — CMS stub behavior

- Story: As the backend service, I want a self-contained CMS stub that serves pre-populated cards keyed by CMS card reference and simulates CMS call latency, timeouts, and delayed status and control changes, so that the backend's card features can be built and tested against realistic CMS behavior without real bank systems.
- Requirements: REQ-CMS-001, REQ-CMS-002, REQ-CMS-003, REQ-CMS-004, REQ-CMS-005, REQ-CMS-006, REQ-CMS-007, REQ-CMS-008, REQ-CMS-009, REQ-CMS-010, REQ-CMS-011, REQ-CMS-012, REQ-CMS-013 (from REQ-001-cms-stub.md, workspace requirements home)
- Created: 2026-12-20
- Status: draft
- Dependencies: None — independent: the backend service calls the stub's own HTTP endpoints against its own pre-populated store and can observe every criterion with no other story from this run delivered

## Description

The backend service gets a self-contained CMS stub that acts as the system of record for the cards it holds: cards live in a stub-owned store populated before the stub runs and keyed by CMS card reference, each carrying its app card ID, owning customer ID, status, spending controls, and per-transaction limit in Philippine pesos. Reads answer from that store; status and control changes are accepted immediately, reported field by field as PENDING, and take effect after a fixed configured delay as APPLIED, while a new change submitted for a card with a pending change is rejected. Every answered call takes 1–3 seconds and exactly every tenth call times out with no response, with no real bank systems involved.

## Acceptance criteria

### REQ-CMS-001 — Call latency of 1 to 3 seconds

- [ ] AC1: Given the CMS stub is running, when it receives a call that it answers, then the response is returned no earlier than 1 second and no later than 3 seconds after the call is received.

### REQ-CMS-002 — Timeouts with no response

- [ ] AC2: Given the CMS stub is running, when calls are made in sequence, then every tenth call (the 10th, 20th, and so on) times out and every other call receives a response.
- [ ] AC3: Given a call is one that the stub times out, when it is received, then the stub waits 1–3 seconds and sends no response, and the call stays unanswered until the caller's HTTP client times out.

### REQ-CMS-003 — Immediate acceptance, delayed effect

- [ ] AC4: Given a card the CMS stub holds and no change pending on that card, when a status or control change is submitted, then the stub accepts the change as part of that call without waiting for the change to take effect.
- [ ] AC5: Given the stub is configured with a change-effect delay of D seconds, where D is no more than 60, when a status or control change is accepted, then the change takes effect D seconds after acceptance and the stub reports it as APPLIED.
- [ ] AC6: Given a card that still has a status or control change pending, when another status or control change is submitted for that card, then the stub rejects the new change with an error and the pending change continues unchanged.

### REQ-CMS-004 — PENDING then APPLIED reporting

- [ ] AC7: Given an accepted change that has not yet taken effect, when the stub reports the affected card's status or controls, then each field the change modifies returns the submitted new value marked PENDING and every unchanged field is unaffected.
- [ ] AC8: Given an accepted change that has taken effect, when the stub reports the affected card's status or controls, then each field the change modifies returns the new value marked APPLIED.

### REQ-CMS-005 — Card identity by CMS reference

- [ ] AC9: Given a card the CMS stub holds under a CMS reference, when a call refers to the card by that CMS reference, then the stub resolves it to that card.
- [ ] AC10: Given a call supplies only an app card ID that is not a CMS reference, when the stub processes the call, then it does not resolve, return, or change any card through that ID.
- [ ] AC11: Given a call refers to a CMS reference the stub does not hold, when the stub processes the call, then it returns HTTP 404 Not Found and changes nothing.

### REQ-CMS-006 — System of record for card status, controls, and limits

- [ ] AC12: Given a card the CMS stub holds, when the stub receives a read call for that card, then it returns the card's current status and controls.
- [ ] AC13: Given a card the CMS stub holds, when a read occurs after a change to that card takes effect, then the stub returns the updated value.

### REQ-CMS-007 — Card status and spending controls held per card

- [ ] AC14: Given a card the CMS stub holds, when the stub returns the card's status and controls, then they include the card's status, the online, overseas, and ATM toggles, and the per-transaction limit.
- [ ] AC15: Given the card's status, any of the online, overseas, and ATM toggles, or the per-transaction limit is changed and the change takes effect, when the stub returns the card's status and controls, then they carry the updated value.
- [ ] AC16: Given a card the CMS stub holds, when the stub returns the card's status, then the status is LOCKED or UNLOCKED.

### REQ-CMS-008 — Per-transaction limits in Philippine pesos

- [ ] AC17: Given a card whose per-transaction limit is a peso amount, when the stub returns the card's controls, then the per-transaction limit equals that amount in Philippine pesos with up to two decimal places.
- [ ] AC18: Given a controls change submits a per-transaction limit that is negative, non-numeric, or has more than two decimal places, when the stub processes the change, then the stub rejects the change with an error and the card's controls are unchanged.

### REQ-CMS-009 — No real bank systems

- [ ] AC19: Given the CMS stub runs in an environment with no real bank systems available, when it receives calls, then it answers them using only the data it holds itself.

### REQ-CMS-010 — Cards come from a pre-populated store

- [ ] AC20: Given a data store populated before the stub runs with cards keyed by CMS reference, when the stub handles reads and changes, then it uses exactly those cards and no others.
- [ ] AC21: Given the running CMS stub, when a caller attempts to add a card through the stub, then no provisioning operation exists and the set of cards is unchanged.

### REQ-CMS-011 — Stub HTTP interface mirroring Appendix D

- [ ] AC22: Given a card the CMS stub holds under a CMS reference, when the caller sends `GET /cards/{ref}`, then the stub returns that card's status and current controls.
- [ ] AC23: Given a card the CMS stub holds under a CMS reference, when the caller sends `POST /cards/{ref}/lock` or `POST /cards/{ref}/unlock`, then the stub accepts the status change and reports it per REQ-CMS-003 and REQ-CMS-004.
- [ ] AC24: Given a card the CMS stub holds under a CMS reference, when the caller sends `PUT /cards/{ref}/controls` with `online`, `overseas`, `atm`, and `perTransactionLimit`, then the stub accepts the control change and reports it per REQ-CMS-003 and REQ-CMS-004.

### REQ-CMS-012 — Card identity and ownership fields

- [ ] AC25: Given a card the CMS stub holds, when the stub returns the card from `GET /cards/{ref}`, then the response carries the card's CMS card reference, the app's card ID, the owning customer's ID, its status, and its controls.
- [ ] AC26: Given a customer who owns several cards, when each of those cards is returned from `GET /cards/{ref}`, then each carries that customer's ID and no card carries more than one customer ID.
- [ ] AC27: Given a card the stub holds under an app card ID, when a call addresses the card only by that app card ID, then the stub does not resolve, return, or change the card (REQ-CMS-005).

### REQ-CMS-013 — Pending change held per card

- [ ] AC28: Given a card with no pending change, when a status or control change is accepted, then the card holds one pending change carrying the submitted new value of each field the change modifies and the acceptance instant.
- [ ] AC29: Given a card holding a pending change that has not yet taken effect, when the stub returns the card, then each field the change modifies returns its submitted new value marked PENDING and every other field is unaffected.
- [ ] AC30: Given a card whose pending change has taken effect, when the stub returns the card before a new change is accepted, then each field that change modified returns its submitted new value marked APPLIED, and it is replaced only when a new change is accepted for that card.

## Out of scope

- The backend service's endpoints (Appendix D "Suggested Endpoints") — wc.bank.backend.
- Customer authentication — requests arrive with an authenticated customer ID.
- The Virtual Card and Installment Conversion features (Appendix A), including card number, expiry, and CVV.
- Card transaction processing and any UI.

## Open Questions

None.
