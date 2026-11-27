# CSA09 – Assignment 4: Event-Driven GUI Design (CO4)

| | |
|---|---|
| **Name** | Nithish G |
| **Register Number** | 192511478 |
| **Programme** | B.E. Computer Science and Engineering, SIMATS Engineering, Chennai |
| **Course** | Programming in Java – CSA0921 (printed as CSA09 in the assignment) |
| **Assignment** | 4 – CO4: event delegation, listeners/adapters, inner and anonymous classes, AWT/Swing, layouts, menus, dialogs, GUI–JDBC |
| **Java version** | `java version "21.0.12.1" 2026-08-18 LTS` (Java HotSpot 64-Bit Server VM, build 21.0.12.1+1-LTS-4) |
| **Database** | H2 2.2.224 (`lib/h2-2.2.224.jar`), in MySQL compatibility mode, instead of a MySQL server |
| **Report** | [REPORT.md](REPORT.md) – all written answers in task order |

## Repository layout

Each `TaskNN/` folder has:

* the Java source (`src/`, plus `original/`, `buggy/`, `v1/`, `v2/`, `complete/` and `negative/` where relevant);
* `screenshots/` (PNG evidence, each linked to a requirement in `answer.md`);
* `output.txt` – the real console output: event traces, test tables, compiler messages, measurements;
* `answer.md` and `run.sh`.

`Shot.java` (repository root) is the screenshot helper that every task uses. `Task06/schema.sql` is the SQL script for Task 6.

## Compile and run

Run from the repository root. Each task's `run.sh` compiles, runs, and writes `output.txt` and `screenshots/`. The GUI programs open real windows on the desktop for a few seconds and close them automatically.

| Task | Compile | Run |
|---|---|---|
| 01 | `cd Task01 && javac -d out -cp ../lib/h2-2.2.224.jar src/*.java ../Shot.java` | `java -cp out:../lib/h2-2.2.224.jar FeeDemo` (and `javac original/FeeWindow.java`, which is meant to fail) |
| 02 | `cd Task02 && javac -d out -cp ../lib/h2-2.2.224.jar src/*.java ../Shot.java` | `java -cp out:../lib/h2-2.2.224.jar DeskDemo` |
| 03 | `cd Task03 && javac -d out src/*.java ../Shot.java` | `java -cp out LayoutDemo` |
| 04 | `cd Task04 && javac -d out src/*.java ../Shot.java` | `java -cp out DrawPadDemo` · `java -cp out DrawPad` (interactive) · see `run.sh` for `buggy/`, `getgraphics/` and `negative/` |
| 05 | `cd Task05 && javac -d out/c complete/Converter.java src/ConverterDriver.java ../Shot.java` | `java -cp out/c Converter` (interactive) · `java -cp out/c ConverterDriver complete` · v1/v2: see `run.sh` |
| 06 | `cd Task06 && javac -d out -cp ../lib/h2-2.2.224.jar $(find src -name "*.java")` | `java -cp out:../lib/h2-2.2.224.jar reg.app.RegistrationDemo` |

On Windows, use `;` instead of `:` in `-cp`.

## Result of each task

| Task | Result |
|---|---|
| 01 – GUI design review | 11 deficiencies found (the given code fails to compile: missing symbols, then 4 unreported checked exceptions). Redesigned as a `FeeWindow` (UI only) + `FeeService` (validation, `PreparedStatement`, `BigDecimal`) + `BankGateway`, with the payment in a `SwingWorker`: the EDT responded in 2 ms while the bank call took 1.5 s. 8 service tests ran without a window. |
| 02 – Appointment desk | Event table, containment tree, pseudocode, and a real logged trace from `windowOpened` → list/item/action events → `windowClosing` (veto, then confirm) → `windowClosed`. Compared with the applet life cycle. A Map cache was 1.0 µs per department change vs 16.1 µs for a DB query. |
| 03 – Library search | Nested BorderLayout/FlowLayout/CardLayout. Measured at 3 sizes: the results area grew 216 → 556 px, buttons stayed 85×29 / 92×29. **Found a defect:** at 520 px the Search button wraps out of view; fixed with `setMinimumSize` and verified. GridBag 8.2 µs vs nested 2.7 µs vs null 2.1 µs per layout pass; the null layout does not resize. |
| 04 – DrawPad forensics | `mouseclicked` never runs (count stays 0). The `getGraphics()` dots vanish after minimise/restore. **Completed DrawPad** keeps 6 dots after a restore. `@Override` turns the typo into a compile error (real `javac` message). An off-screen image repaints in constant ~65 µs vs 71 ms for 100k stored points. |
| 05 – Converter styles | **Completed lambda `Converter`**: 2500 INR → `30.00 USD`; `25OO` → `Invalid amount`. Four styles + a shared `Action`. Enter + dialog change: lambda 4 lines, frame-implements 7, named inner 8, anonymous 10. |
| 06 – Registration app | Layered UI / service / DAO Swing + JDBC app with a JMenuBar, CardLayout screens, JTable paging via SwingWorker, and a `UNIQUE(student_reg_no, event_id)` constraint. 10 demo cases: 3 normal, 5 invalid, 2 duplicate all behaved correctly; filter and CSV export verified. Paging keeps the GUI at 50 rows vs 30 MB for loading 100k rows. |

## Notes and assumptions

* **Screenshots:** `Shot.java` first takes a real screen capture of the window (`java.awt.Robot`, read-only; no mouse or keyboard is moved). The GUIs are driven by sending events to the components (`doClick()`, `postActionEvent()`, `dispatchEvent(MouseEvent…)`). During part of the unattended run the Mac's screen was **locked**, and a locked screen captures as black. In that case `Shot` renders the window's live component tree off-screen with `printAll()` (the same paint code Swing uses on screen), drawn under a plain title strip. `output.txt` records which method produced every image:
  * **Task 01 and Task 06** are real screen captures.
  * **Tasks 02–05** were rendered off-screen.

  Re-running `run.sh` with the screen unlocked produces real captures for every task.
* **MySQL → H2:** the assignment asks for MySQL. H2 (MySQL mode) was used so that everything runs from the repository with no server. The SQL is standard and portable.
* **Applets** (Task 2.4) are compared conceptually only, since they are removed from current JDKs and browsers.
* **Task 3** uses Swing's `JComboBox` for the "category Choice" (the Swing equivalent of AWT `Choice`).
* **Pseudocode** follows the same `ALGORITHM / BEGIN … END` numbered format as Assignment 1. The SIMATS standard document itself was not provided.
* "Complete the Code" programs (`Task04/src/DrawPad.java`, `Task05/complete/Converter.java`) were changed only inside the TODOs.
