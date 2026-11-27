# Task 2 – From Requirement to Event-Driven Design: Hospital Outpatient Appointment Desk (K4)

The design was implemented in Swing (`src/AppointmentDesk.java`), so that the trace in 2.4 is a *real* trace. Every handler logs itself, and `DeskDemo` drives the window.

## Task 2.1 – Event model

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

## Task 2.2 – Component hierarchy (containment tree)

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

## Task 2.3 – Handler logic (pseudocode)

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

## Task 2.4 – Traced event sequence, open to close (real output)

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

## Alternative Concept and Complexity Analysis – query the database on every department change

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
