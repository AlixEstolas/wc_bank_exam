# Console UI & Test Data Guide

How to use and manually test the two PowerShell helper scripts at the repository root:

| Script | What it does |
| --- | --- |
| `test-data.ps1` | Creates sample users (each with 3 random cards) and lists existing users. |
| `console-ui.ps1` | Interactive console client to view a user's cards, lock/unlock, edit controls, view transactions, convert installments, view loans, and request virtual cards. |

Both scripts are plain Windows PowerShell (5.1+) menu programs with no external dependencies. They talk to the
Backend at `http://localhost:8089` — the `$BackendBase` variable at the top of each script. If you change the
Backend's host port, update `$BackendBase` in **both** scripts.

See also [README.md](../README.md) for starting the services with Docker.

---

## 1. Before you start

### 1.1 Start the services

From the repository root:

```powershell
docker compose up --build -d
docker compose ps
```

Wait until `mongo-ai-native-exam-instance`, `cms`, `transactions`, `virtual-card`, and `backend` are up (the first
build takes a few minutes). The scripts use:

- Backend: `http://localhost:8089`
- CMS: `http://localhost:8067`
- Transactions: `http://localhost:8070`
- Virtual card: `http://localhost:8072`
- MongoDB: `mongodb://localhost:27017/local`

Data persists in the `mongo_data` volume between restarts. To start from a clean database:

```powershell
docker compose down -v
docker compose up -d
```

### 1.2 Launch the scripts

Either right-click the `.ps1` file and choose **Run with PowerShell**, or from the repository root:

```powershell
powershell -ExecutionPolicy Bypass -File .\test-data.ps1
powershell -ExecutionPolicy Bypass -File .\console-ui.ps1
```

User IDs come from `test-data.ps1`: create users with `[1]` (each result line is `Name (userId)`) or list existing
users with `[2]` (`userId  username`), then paste the userId into `console-ui.ps1`. You can run the two scripts side by
side in two terminals.

### 1.3 What the test data looks like

`POST /test/user` (used by `test-data.ps1`) creates one user with:

- A 6-character `userId` and a random name (Nordic or Chinese name from a fixed list).
- **3 cards**, each created by the CMS with a random type (`credit` or `debit`, 50/50 per card) and a random
  per-transaction limit in the 1,000–100,000 range (2 decimals).
- All controls start disabled: `lock = false`, `online = false`, `overseas = false`, `atm = false`.

Because types are random, a user may have zero credit cards — create another user if you need a credit card to
test installments. The card page title shows the type: `Card <number> (Credit)` or `Card <number> (Debit)`.

### 1.4 Timing and pending behaviour (why tests sometimes "lag")

The CMS deliberately behaves like a slow legacy system, and the UI is built around that:

- **Every card fetch or change request to the CMS is delayed 1–4 seconds** (random): card GET, lock, unlock, and
  controls. The Backend's read timeout is 4 seconds, so any call that rolls a 4-second delay exceeds it — expect a
  timeout on roughly 1 in 4 CMS-dependent requests, not as a rare edge case. A timed-out call returns
  `408 Request Timeout`. The Backend retries `GET /cards/{cardId}` once on timeout (card page), but the other calls
  do not retry. The transactions service also calls the CMS with a 4-second timeout, which surfaces as a `503`.
  Retrying the action is the normal workflow in this app.
- **Accepted changes are applied asynchronously.** Lock, unlock, and control edits return `202 Accepted`
  immediately, then the CMS applies them after a random 10–60 seconds. Until then the card still shows its old
  values, and the CMS exposes the in-flight values in response headers.
- **The card page renders those pending headers in yellow**: e.g. `Locked: False (pending - new value: true)` or
  `Online: True (pending - new value: false)`.
- **Only one change at a time per card.** While a change is pending (cache lives up to 65 seconds), any other
  lock/unlock/edit for that card returns `409 Conflict`, which the UI shows as
  `A previous change is still pending for this card - please try again later.`

### 1.5 Virtual card service note

The **Request virtual card** action (`[v]`) calls the Backend, which forwards to the virtual card service at
`app.virtual-card.base-url` (overridable with `APP_VIRTUAL_CARD_BASE_URL`). The bundled `docker-compose.yml` starts
the `virtual-card` service (built from `wc_virtual_card_service`, host port 8072) and sets the Backend's
`APP_VIRTUAL_CARD_BASE_URL` to `http://virtual-card:8072`, so under plain `docker compose up` the flow works as
described in section 3.8. If that service is stopped or unreachable, the Backend cannot confirm the request and
reports the failed connection as either `408` or `500`, depending on how the connection fails: right after the
`virtual-card` container is stopped the Backend usually hits its 3-second connect timeout and the console shows the
yellow `Request timed out - couldn't confirm the virtual card. Please try again.` notice; when the connection is
refused or the hostname no longer resolves it shows red `Backend returned 500: ...`. Retrying `v` after
`docker compose start virtual-card` succeeds.

---

## 2. Using `test-data.ps1`

### 2.1 Main menu

```text
=== WC Bank Test Data ===
  [1] Create users
  [2] List users
  [0] Quit
Choose an option
```

Anything other than `1`, `2`, or `0` shows a yellow `Invalid option.` notice and redraws the menu.

### 2.2 `[1]` Create users

1. Asks `How many users to create? (blank to go back)`.
2. Enter a whole number >= 1. `0`, negative numbers, non-numbers, and decimals show yellow `Invalid number.` and
   re-prompt. Blank returns to the main menu.
3. For each user it calls `POST /test/user` (progress line: `Creating user i of N...`, followed by a lookup of the
   new user so the display label is `Name (userId)`).
4. Result screen lists each created user as `  Name (userId)` under `Created N user(s):`.

Failure during creation stops the loop and lists what was already created:

- Backend down: `Created X of Y users, then: Could not reach backend at http://localhost:8089.`
- Timeout: `Created X of Y users, then: Request timed out - couldn't confirm the user was created.`
- Any other status: `Created X of Y users, then: Backend returned <code>: <message>`

Press Enter to go back.

> User IDs for `console-ui.ps1` come from `test-data.ps1` — the **6-character ID** from `Name (userId)` in the `[1]`
> result, or `userId` from the `[2]` user list. It is the ID, not the name.

### 2.3 `[2]` List users

Calls `GET /user` and shows:

```text
Users (N):
  <userId>  <username>
```

If there are no users: `(no users yet)`. Errors are shown as a notice back on the main menu: red for
`Could not reach backend at http://localhost:8089.` or other non-200 statuses, yellow for
`Request timed out - please try again.` Press Enter to go back.

### 2.4 Test checklist — `test-data.ps1`

| ID | Steps | Expected result |
| --- | --- | --- |
| TD-01 | Start the stack, run `test-data.ps1`, choose `[1]`, enter `1`, press Enter on the result screen. | `Creating user 1 of 1...`, then `Created 1 user(s):` with one `  Name (userId)` line (userId is 6 chars). Pressing Enter returns to the main menu. |
| TD-02 | Choose `[1]`, enter `3`. | Three labels, each with a different userId. Progress shows `Creating user 1 of 3...` through `3 of 3`. |
| TD-03 | Choose `[2]`. | `Users (N):` lists every created user as `  userId  username`, matching TD-01/TD-02. |
| TD-04 | Choose `[1]`, try `0`, `-2`, `abc`, then leave the count blank. | Each invalid entry shows yellow `Invalid number.` and re-prompts. Blank returns to the main menu with no users created. |
| TD-05 | On the main menu, type `9` (or any unknown key). | Yellow `Invalid option.` notice, menu stays. |
| TD-06 | Run `docker compose stop backend`, then try `[1]` with count `1`. Then `docker compose start backend` and retry. | Yellow `Created 0 of 1 users, then: Could not reach backend at http://localhost:8089.` After the backend is back, creating a user succeeds. |
| TD-07 | Create 2 users, run `docker compose down` then `docker compose up -d` (no `-v`), and list users. | Both users are still listed (MongoDB volume persists). `down -v` would remove them. |
| TD-08 | Create several users and open each in `console-ui.ps1`. | Every user owns exactly 3 cards; each card is `(Credit)` or `(Debit)` and has `Locked/Online/Overseas/ATM` all `False` and a limit between 1,000 and 100,000. |

---

## 3. Using `console-ui.ps1`

### 3.1 Main menu

```text
=== WC Bank Console ===
  [1] View a user's cards
  [2] Clear screen
  [0] Quit
Choose an option
```

- `[1]` opens the user lookup.
- `[2]` clears the screen and redraws the menu (nothing else changes).
- `[0]` clears the screen and prints `Bye.`
- Any other input shows yellow `Invalid option.`

### 3.2 `[1]` View a user's cards

Asks `Enter user ID`. The user ID is obtained from `test-data.ps1`: `[1] Create users` prints `Name (userId)` and
`[2] List users` shows `userId  username`. Enter the ID (not the name).

- **Blank** -> yellow `No user ID entered.` back on the main menu.
- **Unknown ID** (or an ID whose backend record is missing) -> yellow `User '<id>' not found.` back on the main menu.
- **`408`** -> yellow `Request timed out - please try again.` and the script immediately re-prompts `Enter user ID`.
- **Backend unreachable** -> red `Could not reach backend at http://localhost:8089.` back on the main menu.
- **Other status** -> red `Backend returned <code>: <message>` back on the main menu.
- **Success** ->
  ```text
  User: Name (userId)
  Cards owned (3):
    1. <card number>
    2. <card number>
    3. <card number>
  ```
  Enter a number `1..N` to open that card, or leave blank to go back to the main menu. Invalid input shows yellow
  `Invalid selection.` and redraws the list.

If the user owns no cards, the screen shows `  (no cards owned)` and waits for Enter. Note that every user created
by `test-data.ps1` gets 3 cards, so this empty state only appears if the data is altered directly in MongoDB.

### 3.3 Card page

Selecting a card loads `GET /cards/{cardId}` (takes 1–4 s because of the CMS delay) and shows:

```text
Card <cardId> (Credit|Debit)
  Locked:                False
  Online:                False
  Overseas:              False
  ATM:                   False
  Per-transaction limit: 12345.67

  [e] Edit controls
  [l] Lock this card            <- becomes "Unlock this card" when the stored card is locked
  [t] Transactions
  [i] Installment loans
  [v] Request virtual card
  [b] Back
Choose an action
```

- For a **virtual card** (one with a parent), the header also shows:
  ```text
    Cardholder name:       <UPPERCASE NAME>
    Expiry:                MM/yy
    Parent card:           <card number>
  ```
- Values with a pending change are printed in yellow as `(pending - new value: <value>)` (or `(pending)` when the
  header has no value), e.g. `Locked: False (pending - new value: true)`.
- Actions accept the single letter or the full word: `e`/`edit`, `l`/`lock`/`unlock`, `t`/`transactions`,
  `i`/`loans`, `v`/`virtual`/`virtual-card`, `b`/`back` (blank also goes back). Invalid input shows yellow
  `Invalid option.`
- If loading the card fails: `404` -> yellow `Card '<cardId>' not found.`; `408` -> yellow
  `Request timed out - please try again.`; unreachable -> red `Could not reach backend at http://localhost:8089.`;
  other -> red `Backend returned <code>: <message>`. In all cases you return to the card list with the notice shown
  at the top.

### 3.4 `[e]` Edit controls

```text
Edit controls - card <cardId>
  Online:                False
  Overseas:              False
  ATM:                   False
  Per-transaction limit: 12345.67
  [o] Toggle Online
  [v] Toggle Overseas
  [a] Toggle ATM
  [l] Set per-transaction limit
  [s] Save changes
  [c] Cancel
Choose an option
```

- Toggling a field flips it locally and appends yellow ` (Modified)` to that line. Toggling it back removes the
  marker. Nothing is sent to the Backend until you save.
- `[l]` asks `New per-transaction limit (blank to keep)`. Validation:
  - Format must match digits with at most 2 decimals (`^\d+(\.\d{1,2})?$`), using a dot as decimal separator.
    Anything else (letters, commas, three decimals) shows yellow
    `Invalid amount. Enter a number with up to 2 decimal places.`
  - Value must be between `100` and `1000000` inclusive; otherwise yellow
    `Limit must be between 100 and 1000000.`
  - Blank keeps the current value and exits the limit prompt.
- `[s]` with nothing changed (all values equal to the original) shows yellow `No changes to save.` and returns to
  the card page.
- `[s]` with changes sends only the changed fields to `PUT /cards/{cardId}/controls`:
  - `202` -> white `Control changes accepted (pending - will apply shortly).` The card page reloads and shows the old
    stored values with yellow pending labels on the changed fields only.
  - `409` -> yellow `A previous change is still pending for this card - please try again later.` and returns to the
    card list.
  - `408` -> yellow `Request timed out - couldn't confirm the control changes. Please try again.` and reloads the
    card page.
  - `404` -> yellow `Card '<cardId>' not found.` and returns to the card list.
  - Unreachable -> red `Could not reach backend...` and you stay in the editor with your local edits.
  - Other -> red `Backend returned <code>: <message>` and you stay in the editor.
- `[c]` returns to the card page without saving.

### 3.5 `[l]` Lock / unlock

Sends `POST /cards/{cardId}/lock` or `/unlock` depending on the stored `lock` value:

- `202` -> white `Lock request accepted (pending - will apply shortly).` (or `Unlock ...`) and the card page reloads.
  The stored value is unchanged, and the `Locked` line shows the pending new value in yellow — e.g.
  `Locked: False (pending - new value: true)`.
- `409` -> yellow `A previous change is still pending for this card - please try again later.` and the card page
  reloads.
- `408` -> yellow `Request timed out - couldn't confirm the <operation>. Please try again.` and the card page reloads.
- `404` -> yellow `Card '<cardId>' not found.` and the card page reloads.
- Unreachable -> red `Could not reach backend at http://localhost:8089.` and you stay on the card page.
- Other -> red `Backend returned <code>: <message>` and you stay on the card page.

Leave and re-open the card after the delay to see the applied value; the pending suffix disappears once the CMS
completes the save.

### 3.6 `[t]` Transactions and installments

Loads `GET /cards/{cardId}/fake-transactions` and shows the newest-first list:

```text
Transactions - card <cardId>
   1. 2026-12-19 14:05  Shopee PH        Shopping     PHP 1,234.50
   2. 2026-12-18 09:12  Jollibee         Food         PHP 450.00 (Installment - 3 months)
```

- Format: `#. yyyy-MM-dd HH:mm  Merchant  Category  PHP amount` (local time, amounts with 2 decimals and comma
  thousands). Transactions already on a plan get a yellow ` (Installment - N months)` suffix.
- Transactions are generated lazily **once per card**: 5–15 random entries from a fixed merchant list, amounts from
  PHP 50.00 to PHP 50,000.00, dates spread over the last ~90 days. Later visits show the same list.
- Blank returns to the card page; invalid input shows yellow `Invalid selection.`
- After picking a transaction:
  - **Debit card** -> yellow `Installment conversion is only available for credit cards.` and you stay on the list.
  - **Already on a plan** -> yellow `This transaction is already on an installment plan (N months).` and you stay on
    the list.
  - **Credit card, not yet converted** -> opens installment options:
    ```text
    Installment options - transaction <transactionId>
      Merchant: <merchant>
      Amount:   PHP <amount>

       1.  3 months - 1.50% monthly interest - PHP <x>/month
       2.  6 months - 2.00% monthly interest - PHP <x>/month
       3.  9 months - 2.50% monthly interest - PHP <x>/month
       4. 12 months - 3.00% monthly interest - PHP <x>/month
    ```
    Terms and monthly rates are fixed (3/1.50, 6/2.00, 9/2.50, 12/3.00). Selecting one sends
    `POST .../installments` with `{ "termMonths": N }`:
    - `201`/`200` -> white `N-month installment plan created (PHP <x>/month).` The transaction list reloads and the
      row now carries the yellow `(Installment - N months)` suffix.
    - `409` -> yellow `This transaction can no longer be converted - it may already be on an installment plan.` and
      the list reloads.
    - `400` -> yellow `Invalid installment option.` and you stay on the options screen.
    - `404` -> yellow `Transaction '<transactionId>' not found.` and the list reloads.
    - `408` -> yellow `Request timed out - couldn't confirm the installment plan. Please try again.` and the list
      reloads.
    - Unreachable -> red `Could not reach backend...` and you stay on the options screen.
    - Other -> red `Backend returned <code>: <message>` and you stay on the options screen.
    - Blank on the options screen returns to the transaction list without changes.
- Load errors on entering the screen (`404`, `408`, unreachable, other) show their notice back on the card page.

### 3.7 `[i]` Installment loans

Loads `GET /cards/{cardId}/fake-loans`:

```text
Installment loans - card <cardId>
   1. 2026-12-20 10:30  Shopee PH        3 months  PHP 418.97/month  total PHP 1,256.90  (purchase PHP 1,234.50)
```

- Newest first, date in local time (`yyyy-MM-dd HH:mm`).
- With no loans: `  (no installment loans)`.
- Press Enter to return to the card page. Load errors (`404`, `408`, unreachable, other) show their notice back on
  the card page.

### 3.8 `[v]` Request virtual card

Sends `POST /user/{userId}/virtual-card` with `{ "parentCardId": "<selected card>" }`.

- **`201`/`200`**:
  ```text
  Virtual card created
    Card number:     <new card number>
    Cardholder name: <UPPERCASE NAME>
    Expiry:          MM/yy
    CVV:             <3 digits>
    Parent card:     <selected card number>
  ```
  Press Enter to return to the card list, which reloads automatically and now includes the new card. The virtual
  card has the same type and copied controls/limit as its parent. The CVV is shown **only here**; the virtual card
  page shows cardholder name, expiry, and parent card but never the CVV.
- `404` -> yellow `Could not request a virtual card - user or parent card not found.`
- `400` -> yellow `Invalid virtual card request.`
- `408` -> yellow `Request timed out - couldn't confirm the virtual card. Please try again.`
- Unreachable -> red `Could not reach backend at http://localhost:8089.`
- Other (including `500` if the `virtual-card` service is stopped or unreachable — see section 1.5) -> red
  `Backend returned <code>: <message>`. With the service stopped the console shows either this or the yellow `408`
  notice above, depending on how the Backend's connection attempt fails.

### 3.9 Notices and colours

| Colour | Meaning |
| --- | --- |
| White | Success / accepted (e.g. lock accepted, installment plan created, virtual card created). |
| Yellow | Validation errors, not found, timeouts, pending-change conflicts, pending/modified labels. |
| Red | Backend unreachable or an unexpected backend status. |

Notices are shown at the top of whichever screen is drawn next, then cleared.

### 3.10 Test checklist — `console-ui.ps1`

**Navigation and user lookup**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-01 | Main menu `[1]`, enter the 6-char userId from `test-data.ps1` (not the name). | `User: Name (userId)` and `Cards owned (3):` with 3 numbered card numbers. After a 1–4 s wait for the CMS. |
| UI-02 | `[1]`, enter `nope`. | Yellow `User 'nope' not found.` and the main menu with the notice at the top. |
| UI-03 | `[1]`, press Enter with an empty ID. | Yellow `No user ID entered.` and the main menu with the notice. |
| UI-04 | In the card list, enter `0`, `9`, `abc`; then leave blank. | Yellow `Invalid selection.` re-renders the list each time; blank returns to the main menu. |
| UI-05 | Main menu `[2]`, then `[0]`; also try an invalid key like `x`. | `[2]` redraws the menu with no other effect; `x` shows yellow `Invalid option.`; `[0]` clears the screen and prints `Bye.` |

**Card page**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-06 | From the card list, open a freshly created (non-virtual) card. | `Card <number> (Credit)` or `(Debit)`; `Locked`, `Online`, `Overseas`, `ATM` all `False`; `Per-transaction limit` between 1,000 and 100,000 with 2 decimals; no cardholder/expiry/parent lines; actions `e/l/t/i/v/b`. |
| UI-07 | On the card page type `x`, then press `b` (and separately, blank). | `x` shows yellow `Invalid option.` and stays; `b` and blank return to the card list. |

**Lock / unlock**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-08 | On a card that is not locked (and has no pending change), press `l`. | White `Lock request accepted (pending - will apply shortly).`; card reloads with yellow `Locked: False (pending - new value: true)`. Wait 10–60 s, go back and reopen the card: `Locked: True` with no pending suffix. |
| UI-09 | Immediately press `l` again while the lock is still pending. | Yellow `A previous change is still pending for this card - please try again later.` and the card reloads still showing the pending line. |
| UI-10 | Once the lock has applied, press `l` again. | Menu now shows `[l] Unlock this card`; white `Unlock request accepted (pending - will apply shortly).`; card reloads with yellow `Locked: True (pending - new value: false)`; after 10–60 s it shows `Locked: False`. |

**Edit controls**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-11 | Press `e`, then `o`, `v`, `a`. | Each value flips and gains a yellow ` (Modified)` marker. |
| UI-12 | Modify a toggle, then press `c`. | Returns to the card page; the card shows its original values and no pending labels. |
| UI-13 | Press `e`, then `s` without changing anything. | Card page shows yellow `No changes to save.` |
| UI-14 | Press `e` then `l`; try `abc`, `100.123`, `99`, `1000001`, `50.5`. Then enter `150.50` (or boundary `100` / `1000000`). | Each invalid entry shows the matching yellow validation message (`Invalid amount...` for format, `Limit must be between 100 and 1000000.` for range) and stays in the limit prompt. The valid value is accepted and marked `(Modified)`. Blank leaves the limit unchanged. |
| UI-15 | Toggle `o` and set a new limit, then press `s`. | White `Control changes accepted (pending - will apply shortly).` The reloaded card page shows old stored values with yellow pending labels on exactly the changed fields (e.g. `Online: False (pending - new value: true)`, `Per-transaction limit: <old> (pending - new value: <new>)`); unchanged fields have no pending suffix. After 10–60 s re-entering the card shows the new values with no pending suffix. |
| UI-16 | Start a second edit and save while a previous change is still pending. | Yellow `A previous change is still pending for this card - please try again later.` and you land on the card list with the notice at the top. |

**Transactions and installments**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-17 | Open a card and press `t`. | `Loading transactions...` then `Transactions - card <id>` with 5–15 rows, newest first, formatted `yyyy-MM-dd HH:mm  Merchant  Category  PHP x,xxx.xx`. Leaving and pressing `t` again shows the same list. |
| UI-18 | On a **Credit** card, select a transaction without an installment suffix. | `Installment options - transaction <id>` shows Merchant, Amount, and four options (3/1.50%, 6/2.00%, 9/2.50%, 12/3.00%) with a monthly payment each. Blank returns to the list unchanged. |
| UI-19 | On a **Debit** card, select any transaction. | Yellow `Installment conversion is only available for credit cards.` and you stay on the transaction list. |
| UI-20 | On a Credit card, choose an option (e.g. `1` for 3 months). | White `3-month installment plan created (PHP <x>/month).` The list reloads and that row now ends with yellow ` (Installment - 3 months)`. |
| UI-21 | Select that converted transaction again. | Yellow `This transaction is already on an installment plan (3 months).` and you stay on the list. |

**Installment loans**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-22 | Press `i` on a card with no converted transactions. | `Installment loans - card <id>` with `  (no installment loans)`; Enter returns to the card page. |
| UI-23 | Press `i` on a card after UI-20. | One line per loan, newest first: date (local time), merchant, `N months`, `PHP x/month`, `total PHP y`, `(purchase PHP z)`; the monthly payment and 3-month term match UI-20. |

**Virtual card**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-24 | On a card page, press `v` (the bundled compose stack includes the `virtual-card` service — see section 1.5). | `Requesting virtual card...` then `Virtual card created` with a new card number, uppercase cardholder name, `MM/yy` expiry, 3-digit CVV, and parent card. Enter returns to the card list, which now lists 4 cards including the new one. |
| UI-25 | Open the new virtual card. | Title `Card <number> (Credit|Debit)` matching the parent type; extra lines `Cardholder name`, `Expiry`, `Parent card`; controls and limit copied from the parent at creation time; CVV is not shown. |
| UI-26 | `docker compose stop virtual-card`, then press `v` on a card (then `docker compose start virtual-card` and retry). | Yellow `Request timed out - couldn't confirm the virtual card. Please try again.` (Backend `408`, usual right after stopping the service) or red `Backend returned 500: ...` (when the connection is refused or the hostname no longer resolves) while the service is down; the card page stays open. After restarting it, `v` succeeds as in UI-24. |

**Failure modes**

| ID | Steps | Expected result |
| --- | --- | --- |
| UI-27 | `docker compose stop backend`, then run `[1]` and enter a userId; also try `t`/`i`/`e`-save on a card if you had one open. | Red `Could not reach backend at http://localhost:8089.` shown at the top of the next screen (main menu, card list, or card page depending on where it failed). A failed editor save keeps you in the editor with your local edits. `docker compose start backend` restores normal behaviour. |
| UI-28 | Watch for `408` responses (they happen frequently — roughly 1 in 4 CMS-dependent calls — because CMS adds a random 1–4 s delay and the Backend timeout is 4 s). | Yellow `Request timed out - please try again.` (or the screen-specific timeout message such as `Request timed out - couldn't confirm the control changes. Please try again.`). Retrying the same action succeeds. On user lookup the script re-prompts the user ID immediately. |
| UI-29 | Watch for red `Backend returned 503: ...` on transactions/loans/options. | Frequent and transient (same 1-in-4 CMS lookup timeout, this time in the transactions service): the card-type lookup from the CMS times out. Re-open the screen to retry. |

---

## 4. Quick end-to-end smoke test (~5 minutes)

1. `docker compose up --build -d` and confirm all containers are up with `docker compose ps`.
2. Run `test-data.ps1` -> `[1]` -> create 2 users -> copy a userId from the output -> `[0]`.
3. Run `console-ui.ps1` -> `[1]` -> paste the userId -> open a **Credit** card (create more users if neither user has one).
4. Check UI-06 (fresh card values), then press `l` and confirm UI-08 (pending label, then applied value after 10–60 s).
5. Press `e`, toggle `Online`, set limit `150.50`, save (UI-15), and confirm the pending labels; while pending, also confirm UI-16 with a second save.
6. Once the pending change applies, press `t`, convert one transaction to 3 months (UI-18, UI-20, UI-21), then press `i` to see the loan (UI-23).
7. Press `v` on a card page to run the virtual card flow (UI-24, UI-25); to see the failure path (UI-26), `docker compose stop virtual-card` first and start it again afterwards.
8. Press `b` back to the list, then blank to leave, then `[0]` to quit.

---

## 5. Resetting test data and troubleshooting

| Symptom | Cause / fix |
| --- | --- |
| Red `Could not reach backend at http://localhost:8089.` | Backend container not running or not finished starting. Run `docker compose ps` and `docker compose logs -f backend`. |
| Yellow timeout message (frequent) | Expected: CMS adds a random 1–4 s per card call and the timeout is 4 s, so roughly 1 in 4 calls times out. Retry the action. |
| Yellow `A previous change is still pending...` text on save | A lock/unlock/edit is still applying (up to 60 s, cache expires at 65 s). Wait and retry. |
| Card page keeps showing `(pending - new value: ...)` | The CMS applies the change after a random 10–60 s. Leave and re-open the card after waiting. |
| Yellow `Request timed out - couldn't confirm the virtual card...` or red `Backend returned 500` on `[v]` | `virtual-card` service stopped or not reachable (section 1.5); the Backend reports the failed connection as `408` or `500` depending on how it fails. Run `docker compose start virtual-card` or check its logs. |
| Red `Backend returned 503` on transactions/loans | Transient CMS lookup timeout from the transactions service (same 1-in-4 timeout as above); re-open the screen. |
| Want a clean database | `docker compose down -v` then `docker compose up -d` (deletes all users, cards, transactions, loans, caches). |
| Changed the Backend host port | Update `$BackendBase` in both `console-ui.ps1` and `test-data.ps1`. |

---

## 6. Reference — what each screen calls

Every call goes through the Backend. `console-ui.ps1` always sends `X-Customer-Id: <looked-up userId>`; the
Backend only serves a card or user that belongs to that customer. Skips/ownership mismatches would be rejected
with `400` (missing header) or `404` (wrong customer), which the normal UI flow never triggers.

| Action | Backend request | UI handling of key statuses |
| --- | --- | --- |
| Create user (`test-data.ps1` `[1]`) | `POST /test/user` (no header) | `200` with `Here is your new user: <userId>` |
| List users (`test-data.ps1` `[2]`) | `GET /user` (no header) | `200` list of users |
| View user's cards | `GET /user/{userId}` | `200`, `404`, `408` |
| Card page | `GET /cards/{cardId}` | `200` (+ `pendingLock`, `pendingOnline`, `pendingOverseas`, `pendingAtm`, `pendingLimit` headers), `404`, `408` |
| Lock / unlock | `POST /cards/{cardId}/lock` or `/unlock` | `202` accepted, `409` pending, `408`, `404` |
| Save controls | `PUT /cards/{cardId}/controls` (changed fields only) | `202` accepted, `409` pending, `400`, `408`, `404` |
| Transactions | `GET /cards/{cardId}/fake-transactions` | `200`, `404`, `408`, `503` |
| Installment options | `GET /cards/{cardId}/fake-transactions/{transactionId}/installment-options` | `200`, `404`, `408`, `503` |
| Convert to installment | `POST /cards/{cardId}/fake-transactions/{transactionId}/installments` with `{ "termMonths": N }` | `201` created, `409` already converted / debit card, `400`, `404`, `408` |
| Installment loans | `GET /cards/{cardId}/fake-loans` | `200`, `404`, `408`, `503` |
| Request virtual card | `POST /user/{userId}/virtual-card` with `{ "parentCardId": "<cardId>" }` | `201` created, `400`, `404`, `408`, `500` if virtual card service unreachable |
