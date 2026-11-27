# CSA09 – Assignment 1: Campus Smart-Parking System (CO1)

| | |
|---|---|
| **Name** | Nithish G |
| **Register Number** | 192511478 |
| **Programme** | B.E. Computer Science and Engineering, SIMATS Engineering, Chennai |
| **Course** | Programming in Java – CSA0921 (printed as CSA09 in the assignment) |
| **Assignment** | 1 – Design, Implement and Validate an Object-Oriented Model for a Campus Smart-Parking System |
| **Java version** | `java version "21.0.12.1" 2026-08-18 LTS` (Java HotSpot 64-Bit Server VM, build 21.0.12.1+1-LTS-4) |
| **Report** | [REPORT.md](REPORT.md) – all written answers in task order |

## Repository layout

Each `TaskNN/` folder has:

* the Java source,
* any input file,
* `output.txt` – the real console output from running the program on my machine (macOS, JDK 21),
* `answer.md` – the written analysis, pseudocode, complexity tables and design discussion,
* `run.sh` – the exact compile + run commands used to produce `output.txt`.

`bash run_all.sh` re-runs every task. Because these are console programs, `output.txt` is the output evidence in place of screenshots.

## Compile and run each program

All commands are run from the repository root. They need only a JDK (no external libraries).

| Task | Compile | Run |
|---|---|---|
| 01 | `cd Task01 && javac -d out *.java` | `java -cp out ObjectsVsParallelArrays` |
| 02 | `cd Task02 && javac -d out *.java` | `java -cp out DataRepresentation < input.txt` |
| 03 | `cd Task03 && javac -d out *.java` | `java -cp out ParkingFacility` · `java -cp out SlabFee` · `java -cp out FreeStackFacility` |
| 04 | `cd Task04 && javac -d out *.java` | `java -cp out ConstructorDemo` |
| 05 | `cd Task05 && javac -d out *.java` | `java -cp out StaticDemo` |
| 06 | `cd Task06 && javac -d out *.java` | `java -cp out InheritanceTrace` |
| 07 | `cd Task07 && javac -d out *.java` | `java -cp out OverrideDemo` |
| 08 | `cd Task08 && javac -d out *.java` | `java -cp out FeeDemo` · `java -cp out PolymorphismDemo` |
| 09 | `cd Task09 && javac -d out *.java` | `java -cp out AbstractionDemo` |
| 10 | `cd Task10 && javac -d out $(find src -name "*.java")` | `java -cp out parking.app.EncapsulationDemo` (and `javac -cp out -d out negative/BadAccess.java`, which is meant to fail) |
| 11 | `cd Task11 && javac -d out $(find src -name "*.java")` | `java -cp out parking.app.ParkingTests` · `java -cp out parking.app.TicketLookupBench` |
| 12 | `cd Task12 && javac -d out $(find src -name "*.java")` | `java -cp out parking.app.ChangeTests` · `java -cp out parking.app.ParkingTests` |

## Result of each task

| Task | Result |
|---|---|
| 01 – Problem analysis | Candidate classes, responsibilities, 9 business rules and assumptions. Experiment: linear search over parallel String arrays is about 25–35 % faster than over objects (both O(n)), but every new attribute needs one more array kept in step. |
| 02 – Data representation | Data types justified. Real demo: `(m/60)*rate` charges a 45-min stay Rs 0 and 130 min Rs 60; the integer ceiling `(m+59)/60` gives Rs 30 and Rs 90. 0.1 × 10 ≠ 1.0 in `double`. Jagged array chosen: all representations are O(1) to locate a slot, but a padded 1-D array wasted 50 % of cells. |
| 03 – Control logic | Pseudocode for allocate, release and slab fee. **Completed `ParkingFacility` matches the expected output exactly.** The free-stack alternative is 10× faster at 5×100 in the worst case (7.9 vs 80.9 ns), but slower at 1×20. |
| 04 – Constructors | Overloaded + chained constructors, private canonical constructor, copy constructor for duplicate tickets. Setter-built objects were caught in an invalid state; creation cost is the same (~5–9 ns/object) for all three styles. |
| 05 – static members | The instance counter gave duplicate ticket numbers at the north and south gates; the static counter gave unique ones. Static block, pass-by-value of references, and GC eligibility shown with a `WeakReference`. |
| 06 – Inheritance | Hierarchical + multilevel hierarchy, UML, traced constructor order (static blocks super→sub, then init block + body per level). Composition alternative compared. |
| 07 – Overriding | `@Override`, `final` variable/method/class, `equals/hashCode/toString`: HashSet size 2 for the same plate typed in different case. Switch alternative is ~1 ns faster but needs edits to every switch for each new type. |
| 08 – Polymorphism | **Completed `FeeDemo` matches the expected output (30 / 90 / 210 / true).** Overload resolution traced; dynamic dispatch traced; instanceof-chain alternative measured. |
| 09 – Abstraction | Abstract `Vehicle`; `Chargeable`, `Payable`, `Pass` interfaces with default and static methods; a pass holder pays only the charging fee. |
| 10 – Encapsulation | `parking.model/service/app` packages. Compiler rejects private and package-private access (real `javac` errors). Validated setters reject −15 and 99,999 min; `Integer 1000 == 1000` is false. |
| 11 – Implementation & testing | Full packaged system; **25/25 tests pass**. The hand-calculated day total of Rs 406 equals the program total. HashMap exit lookup is 19.8 ns vs 79 µs for an array at 100,000 vehicles. One limitation found (public `release`). |
| 12 – Design challenge | Decision **MODIFY**: 2 of 17 classes changed (additions only), 8 new classes (`PricingRule`, `FlatFeeRule`, `PeakHourRule`, `EBike`, `DeliveryVan`, `DayPass`, `PassCounter`, tests). 15/15 new tests and 25/25 old tests pass. |

## Assumptions and notes

* **Pseudocode standard:** the PDF refers to the "SIMATS Engineering – Standard for Algorithmic Pseudocode" but does not include it. I used a consistent format: `ALGORITHM / INPUT / OUTPUT / BEGIN … END`, numbered steps, upper-case keywords, `←` for assignment. It is described at the top of Task 3.
* **Tariff (my assumption, the PDF gives no figures):**
  * Two-wheeler Rs 10/h, car Rs 30/h, EV Rs 30/h + Rs 12/kWh (taken from the Task 8 code).
  * Every started hour is billed; each 24 h block is capped at 8 hours.
  * E-bike flat Rs 20; van Rs 60/h for hours starting 09:00–16:59, otherwise Rs 30/h, with no cap.
  * Day pass Rs 100.
* A valid pass makes **parking** free; **EV charging** is still billed, because the scenario says charging is "charged separately".
* Timing numbers are from one machine (Apple Silicon Mac, JDK 21). They are averages over repeated runs after a warm-up round, and absolute values will differ on other hardware.
* "Complete the Code" programs (`Task03/ParkingFacility.java`, `Task08/FeeDemo.java`) were copied from the PDF unchanged except for the TODO bodies.
