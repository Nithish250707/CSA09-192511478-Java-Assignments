# CSA09 – Programming in Java – Assignment 4 Report

## Cover Page

| | |
|---|---|
| **GitHub Repository Link** | https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4 |
| Name | Nithish G |
| Register Number | 192511478 |
| Programme | B.E. Computer Science and Engineering, SIMATS Engineering, Chennai |
| Course | Programming in Java (CSA0921; printed as CSA09 in the assignment) |
| Assignment | 4 – CO4: Event-Driven GUI Design (AWT/Swing, GUI–JDBC) |

---

## Contents

- [Task 1 – GUI Design Review: Diagnose and Repair a Poor Event-Handling Design (K4)](#task-1--gui-design-review-diagnose-and-repair-a-poor-event-handling-design-k4)
- [Task 2 – From Requirement to Event-Driven Design: Hospital Outpatient Appointment Desk (K4)](#task-2--from-requirement-to-event-driven-design-hospital-outpatient-appointment-desk-k4)
- [Task 3 – From Sketch to Layout: Campus Library Search Screen (K4)](#task-3--from-sketch-to-layout-campus-library-search-screen-k4)
- [Task 4 – Event-Handling Forensics: the Drawing Pad (K4)](#task-4--event-handling-forensics-the-drawing-pad-k4)
- [Task 5 – Same Screen, Different Event-Handling Styles (K5)](#task-5--same-screen-different-event-handling-styles-k5)
- [Task 6 – Design Challenge: Campus Event Registration Desktop Application (K5)](#task-6--design-challenge-campus-event-registration-desktop-application-k5)

All program outputs quoted below are copied from the `output.txt` file in each task folder, produced by actually running the code (see README for commands).

---

<!-- folder: Task01 -->
## Task 1 – GUI Design Review: Diagnose and Repair a Poor Event-Handling Design (K4)

### Task 1.1 – Diagnose the design

The given code (`original/FeeWindow.java`) does not even compile. Real `javac` output:

* first `cannot find symbol URL / USER / PWD`;
* with those constants supplied (`original2/`), four more errors: `unreported exception SQLException` ×3 and `unreported exception InterruptedException`.

Beyond those compile errors, the design has the following deficiencies:

| # | Deficiency | What the user experiences / what can go wrong |
|---|---|---|
| 1 | **No separation of interface and logic.** Parsing, JDBC, the bank wait and console output all sit inside `actionPerformed` of the window | Nothing can be tested without clicking a window. Changing the database or the bank means editing the GUI class, and the same rules cannot be reused from a web or mobile front-end |
| 2 | **`e.getActionCommand() == "Pay"`** compares String *references*, not contents | It happens to work only while the literal "Pay" is interned on both sides. After localisation (`new Button(bundle.getString("pay"))`) or `setActionCommand(new String("Pay"))`, a Pay click falls into the `else` and **clears the form** |
| 3 | **Every other button goes to the `else` branch** | "Receipt" also clears the form, and the Receipt feature does not exist at all |
| 4 | **No validation of input.** `Double.parseDouble(amount.getText())` on empty or "abc" text | `NumberFormatException` on the event-dispatch thread: nothing happens on screen and a stack trace appears on the console. Negative amounts or 10.555 are accepted. A blank register number is stored |
| 5 | **Database work and `Thread.sleep(3000)` on the event-dispatch thread (EDT)** | The EDT also paints the window, so for 3 s or more the window **freezes**: buttons don't respond and the window does not repaint ("Not Responding"). Impatient users click Pay again, and the clicks are queued, so **duplicate payments** follow |
| 6 | **SQL built by string concatenation** | SQL injection: a register number such as `x', 0); DROP TABLE fees;--` changes the statement. Quotes in input break it, and `double` loses paisa precision |
| 7 | **No feedback to the user** – only `System.out.println("Paid")` | The user sees nothing in the window: no success, no failure, no receipt number. They cannot tell whether they were charged |
| 8 | **Connection never closed**, and `Statement` never closed | One leaked connection per payment; the database eventually refuses connections |
| 9 | **Window cannot be closed** – no `WindowListener`, and `Frame` ignores the close button by default | The user must kill the program, which can happen mid-payment |
| 10 | **Checked exceptions not handled** (`SQLException`, `InterruptedException`) | The code does not compile. Wrapping it in a blind `try/catch` would swallow failures, so the user would think they had paid |
| 11 | Components are never added to the frame and there is no layout | An empty window, even if it compiled |

### Task 1.2 – Repaired design (`src/`)

```mermaid
classDiagram
    class FeeWindow {
        <<JFrame - UI only>>
        -JTextField regNo, amount
        -JButton pay, clear, receipt
        -JLabel status
        -onPay() -onReceipt()
    }
    class FeeService {
        +validate(regNo, amountText) String
        +pay(regNo, amountText) Result
        +receipt(receiptNo) String
    }
    class BankGateway { <<interface>> +confirm(regNo, amount) boolean }
    class Result { <<record>> ok message receiptNo }
    FeeWindow --> FeeService : uses
    FeeService --> BankGateway : uses
    FeeService ..> Result
```

* **`FeeWindow`** (Swing) *only* collects input and shows results. Each button has **its own listener** (a lambda), so there is no action-command comparison. Pressing Enter in the amount field also pays.
* **`FeeService`** does validation, payment and receipts:
  * validation returns a message;
  * amounts are `BigDecimal`;
  * JDBC uses `PreparedStatement` inside try-with-resources;
  * failures are translated into a user-readable `Result`.
* **`BankGateway`** is an interface. The real bank and a test fake are interchangeable.

The rewritten event handling:

```java
pay.addActionListener(e -> onPay());
amount.addActionListener(e -> onPay());
clear.addActionListener(e -> { regNo.setText(""); amount.setText(""); status.setText("Cleared."); });
receipt.addActionListener(e -> onReceipt());

private void onPay() {
    String err = service.validate(regNo.getText(), amount.getText());   // instant, on the EDT
    if (err != null) { status.setText("Error: " + err); return; }
    pay.setEnabled(false);                                              // prevents double payment
    status.setText("Contacting bank... please wait");
    new SwingWorker<FeeService.Result, Void>() {
        protected FeeService.Result doInBackground() { return service.pay(regNo.getText(), amount.getText()); } // worker thread
        protected void done() { ...show result, enable Receipt, re-enable Pay... }                              // EDT
    }.execute();
}
```

The window uses `DISPOSE_ON_CLOSE`, so it closes properly, and every database call opens and closes its own connection.

### Evidence (real run, `output.txt` and `screenshots/`)

**Service tests run without any window:**

| Register no. | Amount | Result |
|---|---|---|
| 192511478 | 45000 | OK – Paid Rs 45000 |
| (blank) | 100 | REJECTED – Register number is required |
| 19251 | 100 | REJECTED – must be 9 digits |
| 192511478 | abc | REJECTED – Amount must be a number |
| 192511478 | −5 | REJECTED – Amount must be positive |
| 192511478 | 10.555 | REJECTED – at most 2 decimals |
| `192511478'); DROP TABLE fees;--` | 100 | REJECTED – must be 9 digits (and it would be harmless anyway, as a bound parameter) |
| 192511478 | 300000 | REJECTED – Bank declined |

Only 1 row was stored for 192511478, which is correct.

**Responsiveness:** `EDT responded 2.0 ms after Pay was clicked (bank call takes 1500 ms in the background)`. The original design would have blocked the EDT for 3,000 ms.

| Screenshot | Requirement it demonstrates |
|---|---|
| `screenshots/1_invalid_amount.png` | invalid input is rejected with a clear message in the window |
| `screenshots/2_payment_in_progress.png` | Pay disabled and "Contacting bank..." shown while the window stays live |
| `screenshots/3_payment_success.png` | success message with the receipt number; Receipt button enabled |
| `screenshots/4_receipt.png` | the Receipt button works (receipt #, reg no, amount, time) |

### Task 1.3 – Design defence (≤ 100 words)

All rules now live in `FeeService`, a plain class with no GUI dependency. Validation and payment are tested by direct method calls: eight cases ran in milliseconds without opening a window. The bank sits behind the `BankGateway` interface, so tests use a fake bank and a real database can be swapped without touching the UI. The window only wires buttons to service calls, so a layout change cannot break a business rule. Slow work runs in a `SwingWorker`, so the UI stays responsive. Each button has its own small handler, which can be changed independently. *(91 words)*

### Alternative Concept and Complexity Analysis – one listener with an if–else chain vs a listener per button

```java
// (a) one listener, k buttons:
public void actionPerformed(ActionEvent e) {
    String cmd = e.getActionCommand();
    if ("Pay".equals(cmd)) onPay();
    else if ("Clear".equals(cmd)) onClear();
    else if ("Receipt".equals(cmd)) onReceipt();
    ...                                   // up to k string comparisons
}
// (b) one listener object per button (implemented):
pay.addActionListener(e -> onPay());
// (c) Swing Action shared by a button, a menu item and a key binding:
Action payAction = new AbstractAction("Pay") { public void actionPerformed(ActionEvent e) { onPay(); } };
payButton.setAction(payAction); payMenuItem.setAction(payAction);
```

| | One listener + if–else | Listener per button / Action |
|---|---|---|
| Time to dispatch one event, k buttons | **O(k)** string comparisons in the worst case (the last branch); each `equals` is O(length of command) | **O(1)**: Swing calls the button's own listener directly |
| Space | 1 listener object | k listener objects (each a small lambda or inner-class instance, ~16–24 B): O(k) |
| Robustness | a typo or a renamed caption silently falls into the wrong branch (this is exactly how Receipt ended up clearing the form) | the compiler links each button to its method; nothing depends on captions |
| Change | every new button means editing the shared method | add one line per new button |

For k = 3 buttons the time difference is nanoseconds. The real benefit of per-button listeners is correctness and maintainability, and the cost is a few dozen bytes per button. An `Action` additionally keeps the enabled state and caption in sync between a button and a menu item.

*Source code and raw output: [`Task01/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4/Task01)*

---

<!-- folder: Task02 -->
## Task 2 – From Requirement to Event-Driven Design: Hospital Outpatient Appointment Desk (K4)

The design was implemented in Swing (`src/AppointmentDesk.java`), so that the trace in 2.4 is a *real* trace. Every handler logs itself, and `DeskDemo` drives the window.

### Task 2.1 – Event model

| Event source (component) | Event object | Listener interface (method) | Action taken |
|---|---|---|---|
| Department `JList` | `ListSelectionEvent` | `ListSelectionListener.valueChanged` | refresh the doctor combo box from the department → doctors map (handler a) |
| Doctor `JComboBox` | `ItemEvent` | `ItemListener.itemStateChanged` | record the selected doctor (could load that doctor's free slots) |
| Time-slot `JComboBox` | `ItemEvent` | `ItemListener.itemStateChanged` | record the chosen slot |
| Patient-ID `JTextField` (its `Document`) | `DocumentEvent` | `DocumentListener.insertUpdate/removeUpdate` | mark "booking in progress" when the receptionist starts typing |
| Book `JButton` | `ActionEvent` | `ActionListener.actionPerformed` | validate and book (handler b); show confirmation or error |
| Clear `JButton` | `ActionEvent` | `ActionListener.actionPerformed` | clear the fields and the "in progress" flag |
| The `JFrame` | `WindowEvent` | `WindowListener.windowOpened` | (log) the window is shown for the first time |
| The `JFrame` | `WindowEvent` | `WindowListener.windowClosing` | if a booking is in progress, ask for confirmation; dispose only on "Yes" |
| The `JFrame` | `WindowEvent` | `WindowListener.windowClosed` | release resources (DB connection pool, etc.) |
| The `JFrame` | `WindowEvent` | `windowActivated` / `windowDeactivated` / `windowIconified` / `windowDeiconified` | not needed for the requirement (logged only) |

### Task 2.2 – Component hierarchy (containment tree)

```
JFrame "Outpatient Appointment Desk"                (javax.swing.JFrame, BorderLayout content pane)
├── WEST:   JPanel deptPanel  [BorderLayout, TitledBorder "Department"]
│           └── JList<String> departments
├── CENTER: JPanel form       [GridLayout 4×2, TitledBorder "New appointment"]
│           ├── JLabel "Patient ID"     ├── JTextField patientId
│           ├── JLabel "Doctor"         ├── JComboBox<String> doctor
│           ├── JLabel "Time slot"      ├── JComboBox<String> slot
│           └── JPanel buttons [FlowLayout]
│                 ├── JButton "Book"
│                 └── JButton "Clear"
└── SOUTH:  JLabel message   (confirmation / error)
(+ JOptionPane confirm dialog, created on demand from windowClosing)
```

### Task 2.3 – Handler logic (pseudocode)

```
ALGORITHM RefreshDoctorList                     // on ListSelectionEvent from departments
INPUT : selected department dept; map doctorsByDept (loaded once at start-up)
BEGIN
1.  IF event.isAdjusting THEN RETURN END IF     // ignore intermediate events while the mouse is dragged
2.  dept ← departments.selectedValue
3.  model ← NEW empty list model
4.  IF dept ≠ NULL THEN
5.      FOR each d IN doctorsByDept[dept] DO  ADD d TO model  END FOR
6.  END IF
7.  doctor.setModel(model)                      // old doctor selection is cleared
8.  doctor.enabled ← (model.size > 0)
9.  message ← model.size + " doctor(s) in " + dept
END

ALGORITHM ValidateAndBook                       // on ActionEvent from Book
BEGIN
1.  id ← TRIM(patientId.text)
2.  IF id DOES NOT MATCH "P" followed by 6 digits THEN SHOW "Error: patient ID must look like P123456"; RETURN END IF
3.  IF no department selected THEN SHOW "Error: select a department"; RETURN END IF
4.  IF no doctor selected     THEN SHOW "Error: select a doctor"; RETURN END IF
5.  IF no slot selected       THEN SHOW "Error: select a time slot"; RETURN END IF
6.  // in the full system: call AppointmentService.book(id, doctor, slot) in a SwingWorker;
7.  //   the service rejects a slot that is already taken (unique key doctor+date+slot)
8.  SHOW "Confirmed: " + id + " with " + doctor + " at " + slot
9.  bookingInProgress ← FALSE
END
```

### Task 2.4 – Traced event sequence, open to close (real output)

```
[trace] constructor finished; setVisible(true)
[trace] windowOpened                                   <- first time the window is shown
[trace] valueChanged(ListSelectionEvent) -> refreshDoctors   (Orthopaedics selected)
[trace] actionPerformed(ActionEvent) Book              (patient id "12345" -> error shown)
[trace] valueChanged(ListSelectionEvent) -> refreshDoctors   (Cardiology)
[trace] itemStateChanged(ItemEvent) doctor=Dr. Iyer
[trace] actionPerformed(ActionEvent) Book              (P204518 -> confirmed)
[trace] windowClosing (bookingInProgress=true)         (new ID typed, then close clicked)
[trace]   confirm dialog: 'Booking in progress - close anyway?' -> No
[trace]   -> user chose to stay; window kept open
[trace] windowClosing (bookingInProgress=true)
[trace]   confirm dialog: 'Booking in progress - close anyway?' -> Yes
[trace]   -> confirmed, dispose()
[trace] windowClosed                                   <- after dispose()
```

Notes:

* In an interactive session, `windowActivated` follows `windowOpened` (and `windowDeactivated` comes before closing). They did not appear here because the demo ran as a background process while the Mac screen was locked, so the window never received OS focus.
* The close requests were sent as real `WINDOW_CLOSING` events. The confirm dialog's answer was injected (`confirmClose`) so the "No" and "Yes" paths could both run unattended.

**Comparison with the applet life cycle:**

| Applet method | Desktop-window equivalent in this trace |
|---|---|
| `init()` – once, set up components | the `AppointmentDesk` constructor |
| `start()` – page becomes visible / resumes | `setVisible(true)` → `windowOpened`, then `windowActivated` / `windowDeiconified` |
| `paint(Graphics)` – each repaint | Swing's `paintComponent` of each component (triggered by `repaint()`) |
| `stop()` – page hidden / navigated away | `windowIconified` / `windowDeactivated` |
| `destroy()` – applet unloaded | `windowClosing` → `dispose()` → `windowClosed` |

The key difference is control:

* The **browser** called the applet's methods, and the applet could not refuse to be destroyed.
* A desktop window receives `windowClosing` as a *request* and can veto it, as this design does when a booking is in progress.
* Applets are deprecated (removed from browsers and from JDK 17+ tooling), so this desktop model is the one in current use.

**Screenshots:**

| File | Demonstrates |
|---|---|
| `screenshots/1_doctors_for_orthopaedics.png` | handler (a): the doctors shown depend on the department |
| `screenshots/2_invalid_patient_id.png` | validation error shown in the window |
| `screenshots/3_booking_confirmed.png` | a valid booking is confirmed |

They were rendered off-screen from the live component tree because the screen was locked during the run (see the README).

### Alternative Concept and Complexity Analysis – query the database on every department change

```java
// Alternative: on every valueChanged
try (PreparedStatement q = con.prepareStatement("SELECT name FROM doctor WHERE dept = ?")) {
    q.setString(1, dept);
    ... fill the combo box from the ResultSet ...
}
// Implemented: load once at start-up
Map<String, List<String>> doctorsByDept = ...one "SELECT dept, name FROM doctor" grouped into a map...;
doctor.setModel(new DefaultComboBoxModel<>(doctorsByDept.get(dept).toArray(new String[0])));
```

**Measured** (H2 in-memory database, index on `dept`, d = 40 departments, m = 2,000 doctors, 10,000 department changes):

| | Time per department change | Start-up cost | Memory |
|---|---|---|---|
| Query the DB each time | **16.1 µs** (in-memory DB; a networked MySQL adds ~0.2–1 ms of round trip per change, plus a possible freeze if run on the EDT) | none | O(m/d) per query result, discarded |
| Map loaded once | **1.03 µs** (hash lookup + copy of m/d names into the combo model) | 0.4 ms once | **O(d + m)**: d map entries + m name references, ≈ 100 KB here |

Big-O:

* per-query: O(log m + m/d) for each change (index seek + the rows of one department), plus network latency;
* map: O(1) lookup + O(m/d) to fill the combo box, with O(m) memory held for the life of the window.

**Decision:** load once. The doctor list is small and changes rarely. For freshness, reload the map on a timer or on a "Refresh" menu item, in a `SwingWorker`. Query per change only if the data were large or changed every minute.

*Source code and raw output: [`Task02/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4/Task02)*

---

<!-- folder: Task03 -->
## Task 3 – From Sketch to Layout: Campus Library Search Screen (K4)

### Task 3.1 – Layout managers chosen, and why (against the resizing requirement)

The requirement: when the window is resized, the **results area must grow**, while the **search row and buttons keep their size**.

| Container | Layout manager | Justification |
|---|---|---|
| `JFrame` content pane | **BorderLayout** | NORTH and SOUTH get their *preferred height* only; CENTER receives **all** extra width and height. Putting the results in CENTER gives "results grow, others don't" with no code at all |
| `top` (title + search row) | **BorderLayout** | The title goes in NORTH and the search row in CENTER. The whole panel sits in the frame's NORTH, so its height stays fixed |
| `searchRow` | **FlowLayout(LEFT)** | Lays the text field, the category combo (the Swing equivalent of the AWT `Choice`) and the Search button out at their **preferred sizes**, left to right. Widening the window adds empty space on the right instead of stretching the button |
| `centre` | **CardLayout** | Two cards in the same space: the results list (in a `JScrollPane`) and a "No matching items" message. `cards.show()` switches between them. The card panel fills CENTER, so whichever card is visible grows |
| `bottom` (buttons + status) | **BorderLayout** | Buttons in CENTER, status message in SOUTH; it sits in the frame's SOUTH, so its height stays fixed |
| `buttonRow` | **FlowLayout(CENTER)** | Prev / Next / Reserve keep their preferred sizes and stay centred |

**GridLayout was rejected** for the button and search rows: it would stretch every cell to an equal share of the width, so the buttons would grow, which violates the requirement.

### Task 3.2 – Nested container structure

```
JFrame "Library Search"                         BorderLayout
├── NORTH  top : JPanel                         BorderLayout
│          ├── NORTH  title : JLabel (bold, centred)
│          └── CENTER searchRow : JPanel        FlowLayout(LEFT)
│                     ├── JLabel "Find:"
│                     ├── JTextField query (22 cols)
│                     ├── JComboBox category  (≈ AWT Choice)
│                     └── JButton "Search"
├── CENTER centre : JPanel                      CardLayout   ← the only region that grows
│          ├── card "results" : JScrollPane → JTextArea results
│          └── card "empty"   : JLabel "No matching items."
└── SOUTH  bottom : JPanel                      BorderLayout
           ├── CENTER buttonRow : JPanel        FlowLayout(CENTER)
           │          ├── JButton "Prev"  ├── JButton "Next"  └── JButton "Reserve"
           └── SOUTH  status : JLabel
```

### Task 3.3 – Implementation

The screen is in `src/LibrarySearch.java` (Swing). Search fills the results card, and an empty query switches to the "empty" card. Enter in the query field also searches.

### Task 3.4 – Resizing behaviour at three window sizes

Region bounds were measured programmatically in pixels (`output.txt`), and screenshots were saved at each size:

| Window | Search row | Results (centre) | Search button | Reserve button | Screenshot |
|---|---|---|---|---|---|
| 520 × 360 | 520 × **39** | 520 × 216 | 85 × 29 at (5, **59**) ⚠ | 92 × **29** | `screenshots/nested_520x360.png` |
| 760 × 520 | 760 × **39** | 760 × **376** | 85 × **29** at (457, 27) | 92 × **29** | `screenshots/nested_760x520.png` |
| 1000 × 700 | 1000 × **39** | 1000 × **556** | 85 × **29** at (457, 27) | 92 × **29** | `screenshots/nested_1000x700.png` |

* **Results area: as designed.** It grew from 216 → 376 → 556 px high and 520 → 1000 px wide. All extra space went to CENTER.
* **Buttons: as designed.** Search and Reserve stayed at 85 × 29 and 92 × 29 at every size. The button row and the status line kept their heights (only their positions moved down).
* **Search row: as designed at 760 and 1000 px, but a defect at 520 px.** The row keeps its 39 px height, but at 520 px wide the row's preferred width (~545 px) no longer fits. FlowLayout **wrapped the Search button onto a second line** (y = 59), which lies outside the 39 px the BorderLayout NORTH region gives the row. The button is clipped and **invisible**, as the 520 × 360 screenshot shows (no Search button).
* **Fix applied and verified:** `setMinimumSize(searchRow.preferredWidth + 20, 300)`. Requesting 520 × 360 afterwards gave **567 × 360**, with the Search button visible at (457, 27) (`screenshots/nested_min_size_fix.png`).
* `screenshots/nested_empty_card.png` shows the CardLayout switching to the "No matching items." card.

The screen was locked during the automated run, so the PNGs were rendered from the live component tree with `printAll()` (no OS title bar). The geometry is the real on-screen layout.

### Alternative Concept and Complexity Analysis – GridBagLayout or absolute positioning

Both alternatives are implemented in `src/AlternativeLayouts.java`:

```java
// GridBagLayout: one panel, a constraint per component; only the results cell has weight
c.gridy = 2; c.gridwidth = 6; c.weightx = 1; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
p.add(new JScrollPane(results), c);        // every other cell: weightx = weighty = 0, fill = NONE

// Absolute positioning: setLayout(null) + setBounds for every component
JScrollPane sp = new JScrollPane(results); sp.setBounds(10, 65, 440, 180);
```

**Resizing behaviour at 1000 × 700:**

* **GridBagLayout** (`screenshots/gridbag_1000x700.png`) behaves correctly: the weighted results cell takes the extra space, and the other rows keep their preferred size. It is also the most flexible option (alignment across rows, column spans). The price is long, error-prone constraint code. In my version, forgetting `c.weighty = 0` on a later row made that row grow too, and the constraints object being reused is a classic source of bugs.
* **Null layout** (`screenshots/nulllayout_1000x700.png`): nothing moves or grows. The results box stays 440 × 180 in the top-left corner and the rest of the window is empty. It also breaks with a different font, look-and-feel or DPI setting (text gets clipped), and every new component means recalculating coordinates by hand.

**Measured** (20,000 × `invalidate()` + `validate()` of the whole frame at 1000 × 700, after warm-up):

| Design | Layout time per pass | Containers with children | Total components |
|---|---|---|---|
| Nested Border/Flow/Card | **2.67 µs** | 9 | 22 |
| Single GridBagLayout | 8.20 µs | 5 | 17 |
| Null layout (`setBounds`) | 2.12 µs | 4 | 16 |

| | Layout computation time | Space (container objects) |
|---|---|---|
| Nested simple layouts | O(n): each container lays out only its own children, using cheap rules (preferred sizes, one CENTER) | O(n) components + **more panels** (here 5 extra `JPanel`s) |
| GridBagLayout | O(n) cells, but each pass builds row/column min/preferred/weight arrays and distributes extra space by weight: the largest constant (3× slower here) | fewest panels; one constraints object per component |
| Null layout | O(n) with almost nothing to compute (bounds are fixed) – fastest, but nothing resizes | fewest objects |

All three take microseconds, far below one frame (16 ms), so speed is not the deciding factor. **Decision:** the nested BorderLayout/FlowLayout/CardLayout design meets the resizing requirement with the simplest code, at the cost of a few extra panel objects. GridBagLayout is kept for complex form grids. Null layout is unsuitable for a resizable window.

*Source code and raw output: [`Task03/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4/Task03)*

---

<!-- folder: Task04 -->
## Task 4 – Event-Handling Forensics: the Drawing Pad (K4)

### Task 4.1 – Locate the defect

```java
addMouseListener(new MouseAdapter() {
    public void mouseclicked(MouseEvent e) { ... }     // lower-case 'c'
});
```

* **Why the click is never handled.** `MouseListener` declares `mouseClicked` with a **capital C**. `MouseAdapter` implements it with an *empty* body. `mouseclicked` (lower-case c) is therefore a **new, unrelated method** that nobody calls. When AWT delivers a `MOUSE_CLICKED` event, it calls `mouseClicked`, which runs the adapter's empty version. The anonymous class compiles without complaint, because adding a method is legal and an adapter does not force any method to be implemented.
* **Why the label never changes.** Even inside the misspelled method, nothing ever calls `status.setText(...)`. Only `count` is incremented. So two defects keep the label at "Clicks: 0": the handler never runs, and if it did run, it still would not update the label.

**Evidence** (`buggy/DrawPad.java`, the given code; three real `MOUSE_CLICKED` events were dispatched to the frame):

```
After 3 dispatched MOUSE_CLICKED events: count = 0, label = 'Clicks: 0'
```

### Task 4.2 – A failing interaction after the first defect is fixed

With `mouseClicked` spelled correctly and the label updated, but still drawing with `getGraphics()` (`getgraphics/DrawPad.java`):

1. Click 5 times on the pad. Five dots appear and the label shows "Clicks: 5".
2. **Minimise** the window (yellow button), then **restore** it from the Dock.
3. The label still says "Clicks: 5", but **all the dots are gone**. Dragging another window across the pad, or resizing it, erases dots in the same way.

Real run:

```
After 5 clicks: count = 5, label = 'Clicks: 5', points stored = 0 (none kept)
  windowIconified
  windowDeiconified -> the OS asks the window to repaint itself
paint() calls after minimise/restore + screenshot: 3 - each one repaints only the background, so the dots are gone
```

`screenshots/getgraphics_after_restore.png` shows the restored window: an empty pad.

**Why it happens.**

* `getGraphics()` draws **directly onto the window's current pixels, once**. The program keeps no record of what it drew.
* AWT and the OS do not keep a window's contents when it is hidden, minimised or covered. When the window must be shown again, they send a repaint request, and AWT calls **`paint(Graphics)`** to *re-create* the pixels.
* The default `paint()` only knows how to draw the background and the child components (the label), so the dots are not redrawn.

Anything that should survive must be part of the component's **state** and drawn in `paint()`.

### Task 4.3 – Repaired program (Complete the Code, `src/DrawPad.java`)

```java
// TODO 1
@Override public void mouseClicked(MouseEvent e) {
    points.add(e.getPoint());                   // 1. remember the click (state)
    status.setText("Clicks: " + points.size()); // 2. update the label
    repaint();                                  // 3. ask AWT to call paint() soon
}
// TODO 2
@Override public void paint(Graphics g) {
    for (Point p : points) g.fillOval(p.x - 3, p.y - 3, 6, 6);   // 6×6, centred on the click
}
```

The rest of the given class, including `main()`, is unchanged. `DrawPadDemo` dispatched 6 clicks, then minimised and restored the window:

| Screenshot | What it shows |
|---|---|
| `screenshots/drawpad_before_minimise.png` | 6 dots at the click positions |
| `screenshots/drawpad_after_restore.png` | the **same 6 dots** after `ICONIFIED → NORMAL`; label `'Clicks: 6'` (printed in `output.txt`) |

The screen was locked during the run, so the images were rendered by calling the frame's own `paint()` off-screen. That is the same method AWT calls after a restore, so they are a faithful test of "survives repainting". The AWT `Label` peer is not drawn by off-screen rendering, which is why its text is checked from the program output instead.

### Task 4.4 – How `@Override` would have exposed the first defect

`@Override` asks the compiler to *verify* that the method really overrides or implements a supertype method. Both variants were compiled:

| Variant | `javac` result |
|---|---|
| `@Override` **removed**, `mouseclicked` misspelled (`negative/WithoutOverride.java`) | compiles with **no error and no warning**; the bug is silent |
| `@Override` **kept**, `mouseclicked` misspelled (`negative/WithOverride.java`) | `error: method does not override or implement a method from a supertype` |

With the annotation, the misspelling becomes a **compile-time error** pointing at the exact line, so it can never reach a user. Prevention rule: always write `@Override` on every listener and adapter method, and on every overridden method, such as `paint`.

### Alternative Concept and Complexity Analysis – off-screen `BufferedImage`

```java
private final BufferedImage canvas = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
public void mouseClicked(MouseEvent e) {
    Graphics2D g = canvas.createGraphics();
    g.fillOval(e.getX() - 3, e.getY() - 3, 6, 6);   // draw ONCE into the image
    g.dispose();
    status.setText("Clicks: " + (++count));
    repaint();
}
public void paint(Graphics g) { g.drawImage(canvas, 0, 0, null); }   // copy the whole image
```

**Measured** (mean of 200 repaints after warm-up, on a 400 × 300 surface):

| n clicks | Redraw n stored points | Copy one image | Memory: point list | Memory: image |
|---|---|---|---|---|
| 100 | 95.6 µs | 57.7 µs | ~3 KB | 468 KB |
| 1,000 | 708.0 µs | 66.2 µs | ~39 KB | 468 KB |
| 10,000 | 6,948.0 µs | 102.5 µs | ~390 KB | 468 KB |
| 100,000 | **70,815.8 µs** (71 ms – slower than a 60 fps frame) | **64.8 µs** | ~3,906 KB | 468 KB |

| | Stored points + redraw | Off-screen image |
|---|---|---|
| Time per repaint | **O(n)**: grows linearly (×10 points ≈ ×10 time) | **O(W·H)**: constant for a fixed window, ≈ 60–100 µs regardless of n |
| Time per click | O(1) append | O(1) (one oval drawn into the image) |
| Space | **O(n)**: ~40 B per `Point` + list slot | **O(W·H)**: 4 B per pixel, fixed at 468 KB |
| Strengths | resolution-independent; points can be edited, undone, saved or scaled; tiny for few clicks | constant repaint time for any number of strokes |
| Weaknesses | repaint becomes visibly slow beyond ~10,000 points | resizing needs a new image; undo/redo means keeping history anyway; memory is used even for 1 click |

Break-even here is at about 100 points. Below that the point list is smaller and almost as fast; above it the image wins on repaint time. Beyond ~12,000 points the image also uses less memory. For a simple dot pad the stored-points design is fine. A painting application with thousands of strokes would use an image, often *together with* a stroke list for undo.

*Source code and raw output: [`Task04/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4/Task04)*

---

<!-- folder: Task05 -->
## Task 5 – Same Screen, Different Event-Handling Styles (K5)

### Complete the Code – `complete/Converter.java` (lambda style)

```java
// TODO 1 – ONE lambda listener for both triggers
ActionListener onConvert = e -> convert();
convertButton.addActionListener(onConvert);
amount.addActionListener(onConvert);          // JTextField fires ActionEvent on Enter

// TODO 2
try {
    double inr = Double.parseDouble(amount.getText().trim());
    String cur = (String) target.getSelectedItem();
    result.setText(String.format("%.2f %s", inr * rate(cur), cur));
} catch (NumberFormatException e) {
    result.setText("Invalid amount");
}
pack();
```

`main()` and the rest of the class are unchanged. `ConverterDriver` operates the window through reflection, so the class itself is untouched. Real results:

| Input | Trigger | Result label | Screenshot |
|---|---|---|---|
| `2500` INR → USD | Enter in the amount field | `30.00 USD` (2500 × 0.012) ✔ | `screenshots/complete_valid_conversion.png` |
| `25OO` (letter O) | Convert button | `Invalid amount` ✔ | `screenshots/complete_invalid_amount.png` |

The driver also confirmed that exactly **1** listener object is shared by the button and the field.

### Task 5.1 – Four implementations (`v1/`)

All four have the same screen (amount, From/To `JComboBox`, Convert button, result label), and close with a **`WindowAdapter`** (`windowClosing → dispose()`).

| Style | Code |
|---|---|
| (a) frame implements `ActionListener` | `class ConverterA extends JFrame implements ActionListener` · `convert.addActionListener(this)` · `public void actionPerformed(ActionEvent e) { result.setText(compute()); }` |
| (b) named inner class | `class ConvertHandler implements ActionListener { … }` · `convert.addActionListener(new ConvertHandler())` |
| (c) anonymous inner class | `convert.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { … } })` |
| (d) lambda | `convert.addActionListener(e -> result.setText(compute()))` |

Real output: all four convert 100 INR to `1.20 USD` on a click. Pressing Enter does nothing yet (the original requirement). Each registers 1 listener object.

### Task 5.2 – Changed requirement: Enter also converts, and the result appears in a dialog (`v2/`)

All five versions (including the shared-Action alternative E) opened the **"Conversion result"** dialog when Enter was pressed in the amount field (`dialog … shown: true`). See `screenshots/v2_ConverterE_dialog.png`.

**Change effort**, measured with `diff v1/ConverterX.java v2/ConverterX.java` (lines removed + added):

| Style | Lines changed | What had to change |
|---|---|---|
| (a) frame implements | **7** | register `this` on the field too, *and* `actionPerformed` must now tell the sources apart (`e.getSource() == convert \|\| e.getSource() == amount`), because the frame is the listener for everything; add the dialog |
| (b) named inner class | **8** | keep the handler in a variable, register it twice, add the dialog. `ConverterB.this` is needed to reach the frame as the dialog parent |
| (c) anonymous inner class | **10** | the anonymous object cannot be registered twice unless it is first stored in a variable, so the whole block had to be restructured; `ConverterC.this` for the parent |
| (d) lambda | **4** | store the lambda in a variable, register it on the field, and extend its body with the dialog |

### Task 5.3 – Comparing the styles

| Criterion | (a) frame implements | (b) named inner | (c) anonymous inner | (d) lambda |
|---|---|---|---|---|
| Readability | poor once there are several sources: one `actionPerformed` holds an if-chain on `getSource()` | good: the handler has a name and its own place | handler at the point of registration, but 5 lines of boilerplate | **best**: one line beside the component it serves |
| Access to the frame's fields | direct (it *is* the frame) | direct (an inner class holds `Outer.this`) | direct, plus effectively-final locals | direct, plus effectively-final locals; `this` is the frame |
| Reuse of the handler | none: the frame is the handler for everything | **good**: `new ConvertHandler()` anywhere in the class | only if stored in a variable | only if stored in a variable (or as a method reference) |
| Ease of change (measured) | 7 lines, and a source-dispatch condition had to be added | 8 lines | 10 lines | **4 lines** |
| Hidden costs | exposes `actionPerformed` as a public method of the frame; a new button can accidentally trigger the wrong branch | one extra named class | one extra `.class` file per listener | none (a synthetic class created at runtime) |

**For a large application:**

* Use **lambdas, or method references (`this::convert`), that call small named methods** for simple per-component reactions.
* Use **`javax.swing.Action` objects** for commands that have several triggers (button + menu + shortcut) or that need enabling and disabling.

The logic itself belongs in service classes, as in Task 1. Style (a) does not scale: every new component makes the shared `actionPerformed` longer and more fragile.

### Alternative Concept and Complexity Analysis – method reference, or one shared `Action`

```java
// Method reference: same object count as a lambda, but the handler is a named, testable method
convertButton.addActionListener(this::convert);    // convert(ActionEvent) or a wrapper
amount.addActionListener(this::convert);           // NOTE: each this::convert creates a NEW listener object

// Shared Action (v2/ConverterE): one object drives every trigger
Action convertAction = new AbstractAction("Convert") { public void actionPerformed(ActionEvent e) { ... } };
convert.setAction(convertAction);                  // button
amount.setAction(convertAction);                   // Enter key
menuItem = new JMenuItem(convertAction);           // Tools ▸ Convert
menuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_K, menuShortcutMask));   // Cmd/Ctrl+K
```

| Approach | Listener objects for t triggers | Work to add trigger t + 1 | Notes |
|---|---|---|---|
| (a) frame implements | 1 (the frame) | register `this` + edit the if-chain: O(t) branches | the dispatch condition grows with t |
| (b) named inner class | 1 if stored and shared, else t | 1 line | |
| (c) anonymous inner class | 1 if stored, else t (t extra classes if written inline) | 1 line, but often a restructure | |
| (d) lambda | 1 if stored (measured: 1) | 1 line | |
| method reference `this::convert` | **t** (each evaluation creates a new object), O(t) space, ~16 B each | 1 line | cannot be removed later unless the same reference is kept |
| shared `Action` | **1** for button, field, menu item and key (measured: 1) | **1 line** (`setAction` / `new JMenuItem(action)`) | also shares the caption, icon, tooltip and **enabled state**: `convertAction.setEnabled(false)` greys out every trigger at once |

Dispatch time is O(1) per event for all of them, since Swing calls the registered listener directly; only style (a) adds O(t) source comparisons. Space is O(1)–O(t) small objects, a few bytes each, so the deciding factors are change effort and consistency. The shared `Action` scales best as triggers are added.

*Source code and raw output: [`Task05/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4/Task05)*

---

<!-- folder: Task06 -->
## Task 6 – Design Challenge: Campus Event Registration Desktop Application (K5)

> The brief says MySQL. As agreed for this submission, the application runs on the **H2** embedded database in `MODE=MySQL` (`lib/h2-2.2.224.jar`), so it works without a server. `schema.sql` is written in MySQL syntax, and switching to MySQL needs only a different JDBC URL and driver jar.

### Stage 1 – Interpret the problem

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

### Stage 2 – Screens and event flow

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

### Stage 3 – Critical design decisions

| Concern | Where it happens | Why there |
|---|---|---|
| **Input validation** | `RegistrationService.validate()` (service layer) | One place, testable without Swing, reusable by a future web form. The UI only displays the message |
| **Duplicate checking** | (1) `dao.exists()` in the service gives a friendly early message; (2) **`UNIQUE (student_reg_no, event_id)`** in the database is the final guarantee. The service maps SQLState `23xxx` to `DuplicateRegistrationException` | A check-then-insert in Java alone has a race: two desks could both pass `exists()`. The unique constraint makes the database reject the second insert atomically |
| **Database access** | only `RegistrationDao` contains SQL; every statement is a `PreparedStatement` in try-with-resources | no SQL injection, no leaked connections, SQL kept in one class |
| **Off the EDT** | `loadEvents`, `onRegister` and `loadPage` each run their JDBC work in `SwingWorker.doInBackground()`, and update Swing components only in `done()` (back on the EDT). The Register button is disabled while saving | the window keeps painting and responding; double-clicking Register cannot double-submit |
| **Large lists** | the table shows **one page of 50** (`LIMIT ? OFFSET ?`); Prev/Next and the filter load another page | constant memory and load time, whatever the table size (see the analysis below) |

### Stage 4 – Classes and handlers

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

### Stage 5 – Implementation and demonstration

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

### Alternative Concept and Complexity Analysis – load everything vs one page at a time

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

*Source code and raw output: [`Task06/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment4/Task06)*
