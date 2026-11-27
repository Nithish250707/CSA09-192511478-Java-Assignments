# Task 6 – Design Challenge: Campus Event Registration Desktop Application (K5)

> The brief says MySQL. As agreed for this submission, the application runs on the **H2** embedded database in `MODE=MySQL` (`lib/h2-2.2.224.jar`), so it works without a server. `schema.sql` is written in MySQL syntax, and switching to MySQL needs only a different JDBC URL and driver jar.

## Stage 1 – Interpret the problem

| | |
|---|---|
| **Users** | (1) Students, or a volunteer at the desk registering on a student's behalf; (2) cultural-committee members, who view, filter and export registrations |
| **Screens** | (1) Registration form; (2) Registrations table with an event filter and paging; plus dialogs/messages (validation error, duplicate, export done, about) |
| **Data** | `event(event_id, title, event_date, capacity)`; `registration(reg_id, student_reg_no, student_name, department, email, event_id, registered_at)` |
| **Rules** | a register number is exactly 9 digits; the name is letters only; a department and an event must be selected; the e-mail must be valid; **a student cannot register twice for the same event**; the window stays responsive while data loads |

**Testable requirements:**

* **R1:** submitting a valid form adds exactly one row and shows a green "Registered … for …" message.
* **R2:** each invalid field (reg no ≠ 9 digits, digits in the name, bad e-mail, no department, no event) shows a specific red message, and **no row is added**.
* **R3:** registering the same register number for the same event again (even with surrounding spaces) is rejected with "Duplicate …", and the row count is unchanged. The same student may still register for a *different* event.
* **R4:** choosing an event in the filter shows only that event's registrations, with a correct count.
* **R5:** Export writes a CSV containing exactly the filtered rows.
* **R6:** no database call runs on the event-dispatch thread. The table loads one page (50 rows) at a time through `SwingWorker`, `LIMIT` and `OFFSET`.

## Stage 2 – Screens and event flow

```
┌──────────────── Cultural Committee – Event Registrations ────────────────┐
│ File  View                                                               │  JMenuBar
│ ├ Export CSV...      ├ Register Student   (Cmd/Ctrl+1)                   │
│ └ Exit               └ View Registrations (Cmd/Ctrl+2)                   │
├──────────────────────────────────────────────────────────────────────────┤
│ Screen 1 – "Register a student"            │ Screen 2 – Registrations     │
│  Register No [_________]                   │  Filter by event: [All ▾]    │
│  Name        [_________________]           │  ┌─#─┬─Reg No─┬─Name─┬─...─┐ │
│  Department  [CSE ▾]                       │  │   JTable (one page)     │ │
│  E-mail      [_________________]           │  └─────────────────────────┘ │
│  Event       [Coding Marathon ▾]           │  [< Prev] [Next >] Page 1 of 3│
│  [Register]  <green/red message>           │                              │
└──────────────────────────────────────────────────────────────────────────┘
```

```
 start ──► loadEvents (SwingWorker) ──► Screen 1 (form)
 Screen 1 ──Register──► validate ──invalid──► red message (stay on Screen 1)
                          │valid
                          ▼
                   SwingWorker: duplicate check + INSERT ──dup──► red "Duplicate …"
                          │ok
                          ▼
                   green "Registered …"
 View ▸ View Registrations ──► Screen 2 ──► loadPage(filter, page 0) (SwingWorker)
 Screen 2 ──filter change / Prev / Next──► loadPage(...)
 File ▸ Export CSV ──► write all filtered pages ──► "Exported N rows"
 View ▸ Register Student ──► Screen 1          File ▸ Exit ──► dispose()
```

The two screens are cards in a `CardLayout` inside one `JFrame`, and they are switched from the menu.

## Stage 3 – Critical design decisions

| Concern | Where it happens | Why there |
|---|---|---|
| **Input validation** | `RegistrationService.validate()` (service layer) | One place, testable without Swing, reusable by a future web form. The UI only displays the message |
| **Duplicate checking** | (1) `dao.exists()` in the service gives a friendly early message; (2) **`UNIQUE (student_reg_no, event_id)`** in the database is the final guarantee. The service maps SQLState `23xxx` to `DuplicateRegistrationException` | A check-then-insert in Java alone has a race: two desks could both pass `exists()`. The unique constraint makes the database reject the second insert atomically |
| **Database access** | only `RegistrationDao` contains SQL; every statement is a `PreparedStatement` in try-with-resources | no SQL injection, no leaked connections, SQL kept in one class |
| **Off the EDT** | `loadEvents`, `onRegister` and `loadPage` each run their JDBC work in `SwingWorker.doInBackground()`, and update Swing components only in `done()` (back on the EDT). The Register button is disabled while saving | the window keeps painting and responding; double-clicking Register cannot double-submit |
| **Large lists** | the table shows **one page of 50** (`LIMIT ? OFFSET ?`); Prev/Next and the filter load another page | constant memory and load time, whatever the table size (see the analysis below) |

## Stage 4 – Classes and handlers

```mermaid
classDiagram
    direction LR
    class RegistrationFrame {
        <<UI - reg.ui>>
        +JMenuBar File/View
        -JTextField regNo, name, email
        -JComboBox dept, event, filter
        -JTable table
        -onRegister() -loadPage() -export(Path)
    }
    class RegistrationService {
        <<service - reg.service>>
        +validate(...) throws ValidationException
        +register(...) throws ValidationException, DuplicateRegistrationException, SQLException
        +page(eventId, size, pageNo) List~Registration~
        +count(eventId) int
    }
    class RegistrationDao {
        <<data access - reg.dao, JDBC>>
        +exists(regNo, eventId) boolean
        +insert(...)
        +page(eventId, limit, offset) List~Registration~
        +count(eventId) int
        +events() List~Event~
    }
    class Registration { <<record>> }
    class Event { <<record>> }
    RegistrationFrame --> RegistrationService
    RegistrationService --> RegistrationDao
    RegistrationDao ..> Registration
    RegistrationDao ..> Event
    RegistrationDao ..> "JDBC / H2 (MySQL mode)" : PreparedStatement
```

```
ALGORITHM OnRegister                          // ActionEvent from Register button (or Enter in e-mail)
BEGIN
1.  disable Register; show "Saving..."
2.  read regNo, name, dept, email, event FROM the form        // on the EDT
3.  START SwingWorker:
4.      doInBackground:                                       // worker thread
5.          TRY service.register(regNo, name, dept, email, event)
6.              → validate (throws ValidationException)
7.              → IF dao.exists(regNo, event) THEN throw DuplicateRegistrationException
8.              → dao.insert(...) ; IF SQLState starts "23" THEN throw DuplicateRegistrationException
9.              RETURN "OK: Registered ..."
10.         CATCH ValidationException e  → RETURN "ERR: Invalid input – " + e.message
11.         CATCH DuplicateRegistrationException e → RETURN "ERR: Duplicate – " + e.message
12.         CATCH any other → RETURN "ERR: Database error – please retry"
13.     done:                                                 // back on the EDT
14.         show the message (green if OK, red otherwise); enable Register
END

ALGORITHM OnFilterChanged                     // ActionEvent from the filter JComboBox
BEGIN
1.  pageNo ← 0
2.  eventId ← (selected item is an Event) ? its id : 0        // 0 = all events
3.  show "Loading..."
4.  START SwingWorker:
5.      doInBackground: rows ← dao.page(eventId, 50, pageNo × 50); total ← dao.count(eventId)
6.      done: clear the table model; add rows; show "Page p of ⌈total/50⌉ – total registration(s)";
7.            enable Prev IF pageNo > 0; enable Next IF more pages remain
END
```

## Stage 5 – Implementation and demonstration

The code is in `src/reg/{model,dao,service,ui,app}` and the schema in `schema.sql`. The demo drives the real window: it fills the fields and clicks the buttons through the components' own APIs (`doClick()`), waits for each `SwingWorker`, and records the on-screen message and the database row count.

**Test results** (real output, `output.txt`):

| # | Case | Input | Message shown | Rows in DB |
|---|---|---|---|---|
| 1 | normal | 192511478, Nithish G → Coding Marathon | Registered 192511478 for Coding Marathon | 1 |
| 2 | normal | 192511479, Priya R → Battle of Bands | Registered 192511479 for Battle of Bands | 2 |
| 3 | normal – same student, *different* event | 192511478 → Battle of Bands | Registered 192511478 for Battle of Bands | 3 |
| 4 | invalid | reg no `19251147` (8 digits) | Invalid input – Register number must be exactly 9 digits | 3 |
| 5 | invalid | name `R2D2` | Invalid input – Name must contain letters only | 3 |
| 6 | invalid | e-mail `kavya-at-simats` | Invalid input – Enter a valid e-mail address | 3 |
| 7 | invalid | no event selected | Invalid input – Select an event | 3 |
| 8 | invalid | no department | Invalid input – Select a department | 3 |
| 9 | **duplicate** | 192511478 → Coding Marathon again | Duplicate – 192511478 is already registered for Coding Marathon | **3** |
| 10 | **duplicate** | `" 192511479 "` (spaces) → Battle of Bands | Duplicate – 192511479 is already registered for Battle of Bands | **3** |

After 120 more rows were bulk-inserted, the filter "Coding Marathon" showed `Page 1 of 1 – 31 registration(s)` with 31 rows on screen, and Export wrote `registrations_export.csv` with 31 rows. Requirements R1–R6 are met.

| Screenshot (real screen captures) | Demonstrates |
|---|---|
| `screenshots/1_normal_registration.png` | R1: green confirmation |
| `screenshots/2_invalid_email.png` | R2: specific red validation message |
| `screenshots/3_duplicate_rejected.png` | R3: duplicate rejected |
| `screenshots/4_table_all_events_page1.png` | JTable with paging ("Page 1 of 3") and the menu bar |
| `screenshots/5_filter_coding_marathon.png` | R4: filtered table (31 registrations) |

## Alternative Concept and Complexity Analysis – load everything vs one page at a time

```java
// Alternative: load all rows into the JTable at once
List<Registration> all = dao.page(0, Integer.MAX_VALUE, 0);
for (Registration r : all) model.addRow(...);

// Implemented: one page in a SwingWorker
new SwingWorker<>() { doInBackground() { return dao.page(eventId, 50, pageNo * 50); } done() { fill model } }.execute();
```

**Measured with 100,000 registrations** (H2 in-memory, second run):

| | Rows put in the model | Load time | Memory allocated |
|---|---|---|---|
| Load all | 100,000 | **62.7 ms** | **30.3 MB** |
| One page (OFFSET 50,000) | 50 | 35.1 ms | 10.9 MB (temporary, from the database's sort; only 50 rows are kept) |
| First page (OFFSET 0) | 50 | 35.5 ms | – |

| | Load all | Paged (LIMIT/OFFSET) |
|---|---|---|
| Loading time | O(n) to transfer, wrap and add n rows. Measured 63 ms on an in-memory DB; over a network to MySQL, transferring 100,000 rows takes seconds | O(page) transfer. The database may still do O(n) work for `ORDER BY … OFFSET` (H2 sorted the join here, hence ~35 ms even for page 1). An index on the sort key, or *keyset* paging (`WHERE reg_id > lastId LIMIT 50`), makes it O(log n + page) |
| Memory held by the GUI | **O(n)**: ~30 MB for 100k rows (Object[] per row + Strings), growing linearly; 1M rows ≈ 300 MB | **O(page)**: 50 rows, constant |
| Responsiveness | on the EDT, a 63 ms – several-second freeze (the window cannot repaint). Even in a `SwingWorker`, adding 100k rows to the model fires 100k table events on the EDT | the worker fetches 50 rows; the EDT only adds 50, which is instantaneous; Prev/Next/filter feel immediate |

**Decision:** paging in a `SwingWorker`, as implemented. With a large table, the next improvement would be keyset pagination on the indexed `reg_id`.
