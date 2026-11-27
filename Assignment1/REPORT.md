# CSA09 – Programming in Java – Assignment 1 Report

## Cover Page

| | |
|---|---|
| **GitHub Repository Link** | https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1 |
| Name | Nithish G |
| Register Number | 192511478 |
| Programme | B.E. Computer Science and Engineering, SIMATS Engineering, Chennai |
| Course | Programming in Java (CSA0921; printed as CSA09 in the assignment) |
| Assignment | 1 – Campus Smart-Parking System (CO1: Java fundamentals and OOP) |

---

## Contents

- [Task 1 – Understand the Problem and Identify the Objects (K4)](#task-1--understand-the-problem-and-identify-the-objects-k4)
- [Task 2 – Choose the Data Representation (K4)](#task-2--choose-the-data-representation-k4)
- [Task 3 – Design the Control Logic (K4)](#task-3--design-the-control-logic-k4)
- [Task 4 – Design Classes, Objects and Constructors (K4)](#task-4--design-classes-objects-and-constructors-k4)
- [Task 5 – Apply static Members and the Object Life Cycle (K4)](#task-5--apply-static-members-and-the-object-life-cycle-k4)
- [Task 6 – Design the Inheritance Hierarchy (K4)](#task-6--design-the-inheritance-hierarchy-k4)
- [Task 7 – Override and Specialise Behaviour (K4)](#task-7--override-and-specialise-behaviour-k4)
- [Task 8 – Apply Polymorphism (K4)](#task-8--apply-polymorphism-k4)
- [Task 9 – Introduce Abstraction (K4)](#task-9--introduce-abstraction-k4)
- [Task 10 – Enforce Encapsulation through Packages and Access Modifiers (K4)](#task-10--enforce-encapsulation-through-packages-and-access-modifiers-k4)
- [Task 11 – Implement, Test and Defend the Design (K5)](#task-11--implement-test-and-defend-the-design-k5)
- [Task 12 – Day-4 Design Challenge: Re-evaluate and Adapt the Design (K5)](#task-12--day-4-design-challenge-re-evaluate-and-adapt-the-design-k5)

All program outputs quoted below are copied from the `output.txt` file in each task folder, produced by actually running the code (see README for commands).

---

<!-- folder: Task01 -->
## Task 1 – Understand the Problem and Identify the Objects (K4)

### 1.1 Inputs and outputs

| Inputs the system receives | Outputs it must produce |
|---|---|
| Vehicle registration number (e.g. `TN01AB1111`) at the entry gate | A parking ticket with a unique ticket number |
| Vehicle category (two-wheeler, car, EV) | The allocated floor and slot number |
| Driver category (student, staff, visitor) and pass details if any | Entry time recorded on the ticket |
| Entry time (gate clock) and exit time | Parking fee at exit (0 for a valid monthly pass) |
| Whether an EV used a charging slot and how many kWh | Charging fee, billed separately |
| Facility configuration (floors × slots per floor) | "Facility full" message when no suitable slot is free |
| | Daily collection total and current occupancy |

### 1.2 Nouns → candidate classes, verbs → methods

From the scenario text: *facility, floor, slot, vehicle, two-wheeler, car, electric vehicle, charging slot, ticket, ticket number, entry time, fee, vehicle type, duration, staff, student, visitor, monthly pass*.

Verbs: *enter, allocate, issue (ticket), record (time), leave, release (slot), compute (fee), charge*.

| Candidate class | Why it is needed (justification) | Responsibilities (methods) |
|---|---|---|
| `ParkingFacility` / `ParkingLot` | The only object that sees all floors at once, so only it can decide which slot is "first free" and guarantee that a slot is never given to two vehicles. | `allocate(vehicle)`, `release(floor, slot)`, `occupancy()`, `findTicket(regNo)` |
| `Slot` (or a cell of the slot array) | A slot has its own state (free / occupied, normal / charging) and its own identity (floor, number). Modelled as an array cell in the core, as a class where a charging flag is needed. | `isFree()`, `occupy(regNo)`, `free()` |
| `Vehicle` (abstract) | Every vehicle has a registration number, and fee behaviour differs by type. Putting the regNo and the fee rule in the vehicle avoids type-testing everywhere. | `getRegNo()`, `ratePerHour()`, `calculateFee(minutes)` |
| `TwoWheeler`, `Car`, `ElectricCar` | Each has a different hourly rate; the EV additionally has charging. Separate subclasses let a new type be added without editing old ones. | override `ratePerHour()`; `ElectricCar` adds `chargingFee(kWh)` |
| `Chargeable` (interface) | "Can be charged" is a capability, not a kind of vehicle – a future e-bike could also charge. | `chargingFee(kWh)` |
| `ParkingTicket` | The ticket is the record that links a vehicle, a slot and an entry time; it must outlive the allocation call and be looked up at exit. | `getTicketNo()`, `getEntryTime()`, `close(exitTime)` |
| `User` → `Student`, `Staff`, `Visitor` | Whether a fee is charged depends on the *driver*, not the vehicle. Keeping this separate stops the vehicle classes from knowing about passes. | `hasValidPass(date)` |
| `MonthlyPass` (implements `Pass`) | A pass has a validity period that must be checked at exit. | `isValidOn(date)` |
| `FeeCalculator` / billing service | Combines vehicle fee + charging fee + pass rule in one place, so the business rule "pass holders park free" exists only once. | `fee(ticket, exitTime)` |

Nouns that were **rejected** as classes: *entry time* and *duration* (plain `LocalDateTime` / `int` minutes are enough), *ticket number* (a `long` field), *fee* (a `double` value), *floor* (a row of the slot array – it has no behaviour of its own).

### 1.3 Business rules every valid operation must satisfy

1. A slot holds at most one vehicle at a time.
2. A vehicle (registration number) can hold at most one active ticket – a duplicate entry is rejected.
3. Ticket numbers are unique and are never reused, even after the ticket is closed and even across gates.
4. A slot is only released by a valid exit; releasing an invalid or already free slot is rejected.
5. Exit time must not be before entry time; duration is never negative.
6. Every started hour is billed in full (130 min → 3 hours).
7. Staff and students with a pass valid on the exit date pay 0; visitors pay the full fee.
8. EV charging is billed separately per kWh, and only for vehicles that are `Chargeable`.
9. If no suitable slot is free, no ticket is issued and the vehicle is told the facility is full.

### 1.4 Assumptions

* Slots are numbered from 0 inside each floor; floors are numbered from 0 (ground).
* Any slot can take any vehicle type in the core model (Task 3 code); separate charging slots are an extension.
* Rates: two-wheeler Rs 10/h, car Rs 30/h, EV Rs 30/h + Rs 12 per kWh (taken from the Task 8 code).
* Time is taken from the gate clock as `LocalDateTime`; tests pass explicit times so results are repeatable.
* The pass check uses the exit date.
* One facility object per physical facility; ticket numbering is campus-wide (see Task 5).

### Alternative Concept and Complexity Analysis – objects vs parallel String arrays

**Parallel-array design:**

```
String[] regNo     = new String[CAP];
String[] type      = new String[CAP];
String[] entryTime = new String[CAP];
int count = 0;

ALGORITHM FindVehicle(key)
1. FOR i ← 0 TO count-1 DO
2.    IF regNo[i] = key THEN RETURN i
3. END FOR
4. RETURN -1
```

Every operation must keep index `i` in step across all arrays. A fee calculation becomes `if (type[i].equals("CAR")) ...`, and the entry time must be parsed from a String each time.

**Measured** (`ObjectsVsParallelArrays.java`, 2,000 random look-ups, 5-run average, see `output.txt`):

| n vehicles | objects (µs/query) | parallel arrays (µs/query) |
|---|---|---|
| 1,000 | 3.70 | 2.97 |
| 10,000 | 7.70 | 6.04 |
| 100,000 | 68.98 | 51.05 |

Both designs grow linearly (×10 data → roughly ×9 time from 10k to 100k). The parallel array is about 25–35 % faster because it reads `regNo[i]` directly, while the object design has to dereference `vs[i]` first and then `.regNo`. That is a constant factor. The Big-O is the same.

| Criterion | Object design | Parallel arrays |
|---|---|---|
| Search by regNo | O(n) | O(n) |
| Space per vehicle | 1 array reference + object header (~12–16 B) + 3 field references, plus the Strings | 3 array references plus the Strings (no object header) |
| Adding an attribute | 1 field + 1 constructor parameter; all methods that take a `Vehicle` keep compiling | 1 new array, and **every** insert/remove/shift/sort must be edited to move 4 arrays together. If one is missed the rows silently go out of step |
| Type safety | `type` can be a class / enum, checked by the compiler | Any String accepted (`"car"`, `"CAR "`) |
| Behaviour | fee method lives with the data (polymorphism) | `if/else` on `type[i]` everywhere |

**Conclusion:** the object design costs a few bytes of header per vehicle and is about 25–35 % slower in this micro-benchmark. In return it keeps each record consistent, is type-checked, and is extended by adding one field. Search is O(n) in both. The real fix for search speed is a `HashMap<String, ParkingTicket>` (O(1) average, Task 11), and that map also needs objects as values.

*Source code and raw output: [`Task01/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task01)*

---

<!-- folder: Task02 -->
## Task 2 – Choose the Data Representation (K4)

### 2.1 Data type for each field

| Field | Type chosen | Reason |
|---|---|---|
| Floor number, slot number | `int` | Small non-negative whole numbers used directly as array indices. Java array indices are `int`. |
| Vehicle (registration) number | `String` | Alphanumeric (`TN01AB1111`) with leading letters, never used in arithmetic. `String` is immutable, so it is safe as a `HashMap` key and in `equals()/hashCode()`. |
| Vehicle type | class hierarchy (`Car`, `TwoWheeler`, …), not a String | A String like `"car"` vs `"CAR"` is not checked by the compiler. A subclass is checked, and it carries its own rate. |
| Entry / exit time | `java.time.LocalDateTime` | Immutable and has date + time, so overnight stays work. `Duration.between()` gives minutes without manual arithmetic. A `String "09:30"` would have to be parsed again on every fee calculation. |
| Duration | `int` minutes (computed from `long` returned by `Duration.toMinutes()`) | One year is 525,600 minutes, far below `Integer.MAX_VALUE`. Minutes are exact (no fractional hours). |
| Billable hours | `int` | Always a whole number because every started hour is charged. |
| Fee | `double` rupees in the API (the given code returns `double`), computed from **integer hours × integer rate** | All rates are whole rupees, so `hours * rate` is exact in a double. For sums of paise a `long` of paise (or `BigDecimal`) is safer – see the precision test below. |
| Ticket number | `long` (static counter) | Never reused, so it must not overflow in the life of the system. `long` gives 9.2 × 10¹⁸ numbers. |
| kWh charged | `int` | Meter reports whole kWh in the scenario; Rs 12 × int is exact. |

### 2.2 Representing floors and slots

**Choice: a jagged array `String[][] slots`, where `slots[f]` has its own length.**

* The problem grows from 1×20 → 3×50 → 5×100, and Task 12 states that floors will have *different* numbers of slots. A rectangular `String[5][100]` would either waste cells or be unable to hold a floor larger than 100.
* `slots[f][s]` reads naturally as "floor f, slot s"; `slots[f].length` is the size of that floor, so loops cannot run past the end of a short floor.
* `null` means free, and the value is the registration number of the parked vehicle, which is all the allocation logic needs.

A 1-D array would be chosen only if the facility were truly rectangular; an `ArrayList<String[]>` only if floors were added/removed at run time.

### 2.3 Where casting / conversion happens, and the precision risk

| Conversion | Where | Risk |
|---|---|---|
| minutes → hours | fee calculation | `int / int` truncates: 130/60 = 2, losing the started third hour |
| `long` → `int` | `Duration.toMinutes()` returns `long` | Narrowing cast overflows if the value is huge (shown with milliseconds below) |
| `int` → `double` | `hours * ratePerHour()` | Widening, safe for these magnitudes |
| `double` sums | adding many fractional fees | binary floating point cannot represent 0.1 exactly |

### Example where the fee goes wrong (real output, `output.txt`)

Input file `input.txt` holds durations in minutes and is read with a `Scanner` (`java DataRepresentation < input.txt`).

| minutes | `(m/60)*rate` | `(double)(m/60)*rate` | `(int)(m/60.0)*rate` | **correct `((m+59)/60)*rate`** |
|---|---|---|---|---|
| 45 | 0.0 | 0.0 | 0.0 | **30.0** |
| 61 | 30.0 | 30.0 | 30.0 | **60.0** |
| 119 | 30.0 | 30.0 | 30.0 | **60.0** |
| 130 | 60.0 | 60.0 | 60.0 | **90.0** |

* `(double)(m/60)` looks safe but the cast is applied **after** the integer division has already thrown away the remainder.
* `(int)(m/60.0)` divides correctly and then truncates 2.17 back to 2.
* A 45-minute visitor would park **free** under all three wrong versions.

**How the design avoids it:** billable hours are computed only with integers as `(minutes + 59) / 60`. This is the ceiling of minutes/60 for non-negative minutes, needs no floating point, and has no rounding ambiguity. Widening to `double` happens once, at the final multiplication by the rate.

Other observed risks:

* `0.1` added 10 times as a `double` = `0.9999999999999999` (`== 1.0` is **false**). The same total in `long` paise is exactly 100 paise. If fractional tariffs are introduced, money should be stored as `long` paise.
* A 30-day stay in milliseconds (2,592,000,000) cast to `int` becomes **−1,702,967,296**. This is why the duration is converted to *minutes* while still a `long`, and validated before narrowing.

### 2.4 Reading input

* **Interactive gate console:** `Scanner(System.in)` with `hasNextInt()` / `nextLine()`, so a mistyped value can be detected and re-asked instead of crashing with `InputMismatchException`.
* **Configuration (floors × slots):** command-line arguments, e.g. `java ParkingApp 40 60 80 100 120`, parsed with `Integer.parseInt` inside a try/catch. The facility layout is fixed when the program starts.
* The Task 2 demo reads a file of durations through standard-input redirection, which also makes the run repeatable.

### Alternative Concept and Complexity Analysis – jagged vs 1-D index vs `ArrayList<String[]>`

```
Jagged:           slot(f, s) = slots[f][s]
1-D padded:       slot(f, s) = flat[f * MAX_SLOTS + s]          (MAX_SLOTS = widest floor)
1-D packed:       offset[f] = sum of sizes of floors 0..f-1     (pre-computed once)
                  slot(f, s) = flat[offset[f] + s]
ArrayList<String[]>: slot(f, s) = list.get(f)[s]
```

When floors have **different** sizes, `index = floor × slotsPerFloor + slot` is no longer valid because there is no single `slotsPerFloor`. Either every floor is padded to the widest floor (wasted cells), or a prefix-sum `offset[]` array has to be kept. Bounds checks must also use the real size of floor *f* (`size[f]`), not the array length, otherwise a slot on a short floor can be "found" inside the padding.

Measured (5 million random look-ups, floors [40, 60, 80, 100, 120], second run after warm-up):

| Representation | Locate time (measured) | Big-O locate | Cells allocated (space) |
|---|---|---|---|
| Jagged `String[f][]` | 2.35 ns | O(1) – two array dereferences | 400 = ΣSᵢ (+ F row headers) |
| 1-D padded `f*MAX+s` | 1.76 ns | O(1) – one multiply, one dereference | 600 = F × max(Sᵢ) (**50 % wasted** here) |
| 1-D packed `offset[f]+s` | 1.98 ns | O(1) – one extra array read | 400 + F offsets |
| `ArrayList<String[]>` | 2.76 ns | O(1) – method call + bounds check + 2 dereferences | 400 + list object + backing `Object[]` |

All four are O(1). The differences are below 1 ns per access, which does not matter next to any real gate operation. Space is O(ΣSᵢ) for jagged, packed and list, but O(F·maxS) for the padded array. **Decision:** keep the jagged array. It is just as fast in practice, wastes no cells when floors differ, and is the simplest to read and bounds-check. `ArrayList<String[]>` is only worth it if floors are added or removed while the program runs.

*Source code and raw output: [`Task02/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task02)*

---

<!-- folder: Task03 -->
## Task 3 – Design the Control Logic (K4)

> **Pseudocode convention.** The PDF refers to the *SIMATS Engineering – Standard for Algorithmic Pseudocode*, but the standard itself is not included in it. I used this format throughout: `ALGORITHM` name, `INPUT`, `OUTPUT`, `BEGIN … END`, numbered steps, upper-case keywords (`IF … THEN … ELSE … END IF`, `FOR … DO … END FOR`, `WHILE … DO … END WHILE`, `RETURN`), `←` for assignment, and one action per step.

### 3.1 Searching for a free slot, and when the search stops

The facility is a jagged array `slots[f][s]`. The search runs floor by floor (outer loop) and slot by slot (inner loop), starting from floor 0. Drivers are sent to the lowest floor first, which keeps upper floors empty and short. The search **stops at the first free slot**: the method `return`s `{f, s}` immediately. It does not use `break`, because `break` would only leave the inner loop and the outer loop would carry on. If both loops finish, every slot was occupied and the method returns `null`.

### 3.2 Fee slabs

| Slab | Two-wheeler | Car / EV |
|---|---|---|
| First (started) hour | Rs 10 | Rs 30 |
| Each additional started hour | Rs 10 | Rs 30 |
| Daily maximum per started 24 h | Rs 80 (8 h) | Rs 240 (8 h) |

The per-type tariff is chosen with a `switch` on the vehicle type (in the final OOP design this becomes an overridden `ratePerHour()`, Task 7). The slabs themselves are a short `if–else` chain: `minutes == 0`, `hours == 1`, otherwise first + additional, then `if (part > dailyMax)` to apply the cap.

### 3.3 Use of break, continue and return

* `return` inside the inner loop of `allocate` ends **both** loops as soon as a slot is found, so no further slots are read.
* `return 0` at the top of the fee method when `minutes == 0`. This is a guard that skips all slab arithmetic.
* `continue` in the alternative `FreeStackFacility.allocate` skips a floor whose free-counter is 0, without looking at any of its slots.
* `break` would be the right choice in a variant that has to do more work after the loop (e.g. log the search). In that case `break` out of a labelled outer loop (`search: for …`) is used.

### 3.4 When no suitable slot is free

`allocate` returns `null` and **no ticket is created and no counter changes**. The caller (the gate) shows "Facility full", and the vehicle is not allowed in. Returning `null` (and not throwing an exception) was chosen because a full car park is a normal, expected condition. In the full system (Task 11) the service turns this into a clear message.

### 3.5 Pseudocode

```
ALGORITHM AllocateSlot
INPUT : slots[0..F-1][ ]  (jagged array, null = free), vehicleNo
OUTPUT: pair (floor, slot) of the allocated slot, or NULL if full
BEGIN
1.  FOR f ← 0 TO F-1 DO
2.      FOR s ← 0 TO length(slots[f]) - 1 DO
3.          IF slots[f][s] = NULL THEN
4.              slots[f][s] ← vehicleNo
5.              RETURN (f, s)                // stops both loops
6.          END IF
7.      END FOR
8.  END FOR
9.  RETURN NULL                              // every slot occupied
END
```

```
ALGORITHM ReleaseSlot
INPUT : slots, floor, slot
OUTPUT: TRUE if a vehicle was removed, otherwise FALSE
BEGIN
1.  IF floor < 0 OR floor ≥ F THEN RETURN FALSE END IF
2.  IF slot < 0 OR slot ≥ length(slots[floor]) THEN RETURN FALSE END IF
3.  IF slots[floor][slot] = NULL THEN RETURN FALSE END IF     // already free
4.  slots[floor][slot] ← NULL
5.  RETURN TRUE
END
```

```
ALGORITHM ComputeFee
INPUT : type, minutes (integer ≥ 0)
OUTPUT: fee in rupees
BEGIN
1.  IF minutes < 0 THEN RAISE "invalid duration" END IF
2.  IF minutes = 0 THEN RETURN 0 END IF
3.  SWITCH type
4.      CASE TWO_WHEELER : first ← 10, extra ← 10, dayMax ← 80
5.      CASE CAR, EV     : first ← 30, extra ← 30, dayMax ← 240
6.      DEFAULT          : RAISE "unknown type"
7.  END SWITCH
8.  fullDays ← minutes DIV 1440
9.  rest     ← minutes MOD 1440
10. total    ← fullDays × dayMax
11. IF rest = 0 THEN RETURN total END IF
12. hours ← (rest + 59) DIV 60                 // ceiling, integer only
13. IF hours = 1 THEN part ← first
14. ELSE part ← first + (hours - 1) × extra
15. END IF
16. IF part > dayMax THEN part ← dayMax END IF
17. RETURN total + part
END
```

### 3.6 Complete the Code – `ParkingFacility.java`

The given class was copied unchanged; only TODO 1 and TODO 2 were filled in, and `main()` is untouched.

**Actual output** (`output.txt`):

```
[0, 0]
[0, 1]
[1, 0]
null
true false false
[0, 1]
```

This **matches the expected output exactly.** Trace: the three vehicles fill (0,0), (0,1) and (1,0); the 4th gets `null` (full); `release(0,1)` frees a slot → `true`; releasing it again → `false` (already free); `release(5,0)` → `false` (floor 5 does not exist, no exception); the 4th vehicle then gets the freed slot (0,1).

`SlabFee` output, checked by hand: 61 min car = 2 started hours = 30 + 30 = **60**; 600 min car = 10 h = 300, capped at **240**; 1500 min car = 1 full day (240) + 60 min (30) = **270**.

### Alternative Concept and Complexity Analysis – free-slot counter + stack

```
ALGORITHM AllocateWithFreeStack
INPUT : freeCount[0..F-1], freeStack[0..F-1], slots, vehicleNo
BEGIN
1.  FOR f ← 0 TO F-1 DO
2.      IF freeCount[f] = 0 THEN CONTINUE END IF      // skip full floor in O(1)
3.      s ← POP(freeStack[f])
4.      slots[f][s] ← vehicleNo
5.      freeCount[f] ← freeCount[f] - 1
6.      RETURN (f, s)
7.  END FOR
8.  RETURN NULL
END

ALGORITHM ReleaseWithFreeStack
1.  validate floor, slot and occupancy (as before)
2.  slots[floor][slot] ← NULL
3.  PUSH(freeStack[floor], slot)
4.  freeCount[floor] ← freeCount[floor] + 1
5.  RETURN TRUE
```

| Operation | Scanning (original) | Counter + free stack |
|---|---|---|
| `allocate()` worst case | O(F × S) – reads every occupied slot | O(F) – one counter check per floor, then O(1) pop |
| `allocate()` best case | O(1) | O(1) |
| `release()` | O(1) | O(1) (plus a push) |
| Extra space | O(1) | O(F) counters + O(F × S) stack entries |
| Allocation order | always lowest free slot | the most recently freed slot (LIFO) – not always the lowest number |

**Measured** (`FreeStackFacility.main`, facility full except the last slot, i.e. the worst case for scanning; 200,000 allocate + release pairs, average of 5 runs):

| Layout | Scan (ns/op) | Free-stack (ns/op) |
|---|---|---|
| 1 × 20 | 7.4 | 9.2 |
| 3 × 50 | 29.4 | 14.6 |
| 5 × 100 | 80.9 | 7.9 |

The scan cost grows with F × S (20 → 150 → 500 cells, so 7 → 29 → 81 ns). The stack cost stays flat at about 8–15 ns. For 1 × 20 the scan is actually *faster*, because 20 array reads cost less than the `ArrayDeque` push/pop and `Integer` boxing. **Decision:** at 5 × 100 slots even the worst-case scan is under 0.1 µs, far below the time a barrier takes to open. The simple scan is therefore kept for the core model, which also guarantees "lowest free slot first". The free-stack design is the right choice only if the facility grows to thousands of slots per floor or allocation runs in a tight loop.

*Source code and raw output: [`Task03/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task03)*

---

<!-- folder: Task04 -->
## Task 4 – Design Classes, Objects and Constructors (K4)

### 4.1 Fields and methods of each class

| Class | Fields (all `private`) | Methods |
|---|---|---|
| `Vehicle` (abstract) | `final String regNo` | `getRegNo()`, `ratePerHour()` (abstract), `calculateFee(int)`, `equals/hashCode/toString` |
| `TwoWheeler`, `Car` | – (inherit `regNo`) | override `ratePerHour()` |
| `ElectricCar` | – | `chargingFee(int kWh)` |
| `ParkingTicket` | `final long ticketNo`, `final String regNo`, `final int floor, slot`, `final LocalDateTime entryTime`, `boolean duplicate`, `static long nextNumber` | getters, `toString()`, `static issue(...)` |
| `ParkingLot` | `final String[][] slots`, `Map<String, ParkingTicket> active` | `enter(...)`, `exit(...)`, `occupancy()` |
| `User` → `Student/Staff/Visitor` | `id`, `name`, `Pass pass` | `hasValidPass(date)` |
| `MonthlyPass` | `LocalDate from, to` | `isValidOn(date)` |

### 4.2 Constructors and when each is used (`ParkingTicket.java`)

| Constructor | Used when |
|---|---|
| `ParkingTicket(regNo, floor, slot, entryTime)` – parameterised | Normal entry; also tests, which pass a fixed time so results are repeatable |
| `ParkingTicket(regNo, floor, slot)` – **overloaded** | The live gate, where entry time is "now" |
| `ParkingTicket(ParkingTicket original)` – **copy constructor** | Re-issuing a lost ticket |
| `private ParkingTicket(ticketNo, …, duplicate)` | The single chained target; validation lives only here |

There is deliberately **no public default constructor**. A ticket without a vehicle, slot and time has no meaning, and allowing one would create objects in an invalid state.

### 4.3 `this` and constructor chaining

* `this.regNo = regNo` resolves the clash between the parameter and the field.
* `this(...)` as the first statement chains each public constructor to the private canonical one: overloaded → parameterised → private.
* Result: the four validation checks (regNo not blank, floor/slot ≥ 0, time not null) appear **once**. Without chaining they would be copied into three constructors and could drift apart. The output shows the chained check in action: `Rejected by constructor: regNo required`.

### 4.4 Is a copy constructor needed?

Yes, for the **duplicate ticket**. A driver who loses a ticket must get a ticket with the *same* ticket number and *same entry time*. Otherwise the fee would restart from the re-issue time (revenue loss), or a new number would break the "one active ticket per vehicle" rule. The copy constructor:

* copies all fields, including the original `ticketNo` (it does **not** call `nextNumber++`);
* marks the copy as `duplicate = true` so it can be printed as "DUPLICATE";
* creates a *new* object, so the original record is not modified.

Real output: `Ticket#1[... DUPLICATE]` has the same number as `Ticket#1[...]`, and `a == dup` is `false`.

A shallow copy is enough here. Every field is either a primitive or an immutable object (`String`, `LocalDateTime`), so the two tickets cannot affect each other through shared references.

### 4.5 Objects in memory – references, stack and heap

```
STACK (main's frame)                 HEAP
+-----------+                        +-----------------------------------+
| a    ref -+----------------------->| ParkingTicket #1 (ticketNo=1, ...)|
| ref  ref -+----------------------->|    regNo ---> "TN01AB1111" String |
| dup  ref -+---------+              +-----------------------------------+
| t    ref -+--+      +------------->| ParkingTicket #1 copy (duplicate) |
+-----------+  |                     +-----------------------------------+
               +-------------------->| LocalDateTime 2026-11-27T09:00    |  (shared, immutable)
                                     +-----------------------------------+
static nextNumber  -> stored with the class (metaspace / class statics), one copy only
```

* `new` allocates the object on the heap and returns a reference. The local variables `a`, `ref` and `dup` live in the stack frame of `main`.
* `ParkingTicket ref = a;` copies the **reference**, not the object (`ref == a` → `true`).
* `new ParkingTicket(a)` creates a second heap object (`a == dup` → `false`).

### Alternative Concept and Complexity Analysis – setters or static factories

**(a) Default constructor + setters** (`MutableTicket.java`):

```java
MutableTicket m = new MutableTicket();
m.setRegNo("TN04GH4444");   // floor, slot and time forgotten
```

Real output: `Setter-built ticket complete? false -> MutableTicket#0[TN04GH4444 F-1-S-1 null]`. The object exists in an **invalid, half-built state**, and nothing stops the program from using it. Fields cannot be `final`, so the ticket can also be changed after it is issued (e.g. `setEntryTime` to reduce the fee). Validity can only be checked later with something like `isComplete()`, and every caller has to remember to do that.

**(b) Static factory** `ParkingTicket.issue(regNo, floor, slot, time)`: it calls the same validating constructor, so it gives the **same guarantee**. It also has a name (`issue`, `duplicateOf`), can return a cached or subclass instance, and could reject a duplicate regNo before any object is created.

| Approach | Valid-object guarantee | Time to create n tickets | Space for n tickets |
|---|---|---|---|
| Overloaded constructors + chaining | Yes – checked once, before the reference escapes; fields `final` | O(n) | O(n) |
| Default constructor + setters | No – invalid window between `new` and the last setter; mutable | O(n) (k setter calls per object, still constant) | O(n) |
| Static factory | Yes (delegates to constructor) | O(n) | O(n) (+ O(1) if instances are cached) |

**Measured** (`ConstructorDemo`, n = 1,000,000, objects stored in an array so the JIT cannot remove them):

| Round | constructor chain | default + setters | static factory |
|---|---|---|---|
| 1 | 9.2 ns/obj | 18.0 ns/obj | 4.0 ns/obj |
| 2 | 9.4 ns/obj | 9.3 ns/obj | 8.7 ns/obj |
| 3 | 6.1 ns/obj | 5.2 ns/obj | 5.8 ns/obj |

After warm-up all three cost the same within noise (5–9 ns per object). The JIT inlines the chained `this(...)` calls and the setter calls, and round-to-round variation (mostly garbage collection) is larger than any difference between the approaches. An earlier run *without* the array showed 0.0–0.6 ns/object, because escape analysis removed the allocation entirely. That is why the array is needed for a fair test. **Conclusion:** the approaches differ in *correctness*, not in speed. Constructor chaining (optionally behind a static factory) is the right choice for `ParkingTicket`.

*Source code and raw output: [`Task04/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task04)*

---

<!-- folder: Task05 -->
## Task 5 – Apply static Members and the Object Life Cycle (K4)

### 5.1 Where static variables are needed

| Member | static? | Why an instance variable would be wrong |
|---|---|---|
| `nextTicket` (ticket counter) | **static** | The rule is "a ticket number is never reused" *campus-wide*. An instance counter restarts at 1 for every facility object. Real output: `North: 1, 2 | South: 1, 2  <-- DUPLICATE ticket numbers`. |
| `totalOccupancy` | **static** | Security and the dashboard need one number for the whole campus, not one per gate object. |
| `MAX_FLOORS`, rates per type | `static final` | Constants are the same for every object, so storing a copy in each object wastes memory and risks inconsistent values. |
| `regNo`, `entryTime`, `slots[][]` | instance | These differ per vehicle or facility, so making them static would make all objects share one value (a serious bug). |

### 5.2 Static methods and the static block

* `static int occupancy()` uses only static data, so it can be called as `Facility.occupancy()` without any facility object.
* Static utility methods with no object state, such as `billableHours(int minutes)`, are also natural candidates.
* The **static block** runs exactly once, when the class is first loaded. It initialises the counter start value and `MAX_FLOORS`. In a real system it would load the starting ticket number from a file, so numbers carry on across restarts. The output shows it runs *after* `main started` and only when `Facility` is first used: class loading is lazy.

### 5.3 Life cycle of a `ParkingTicket` after the vehicle leaves

1. **Created** at entry by `new`, and referenced from the active-ticket map and from local variables.
2. **In use** while the vehicle is parked. At exit it is read to compute the fee.
3. **Closed:** the service removes it from the active map (or copies it into a day log for the collection report).
4. **Unreachable:** once no live reference remains (map entry removed, local variable out of scope or set to `null`), it is *eligible* for garbage collection. The JVM decides *when* to collect it; `System.gc()` is only a request.
5. **Collected:** the memory is reclaimed. Java has no destructor; `finalize()` is deprecated.

Evidence: a `WeakReference` watched ticket `c`. After `north.exit(); c = null;` and a few GC requests, `ticket reachable? false`. The object had become eligible and was collected. If the ticket is kept in the day log, it remains reachable until the end-of-day report is produced.

### 5.4 How objects are passed and returned

Java passes **the value of the reference**. `issueTicket(Facility f, String regNo)` receives a copy of the reference to the *same* facility, so `f.issue()` changes the shared counter and occupancy. The method then *returns* a reference to a new `Ticket` created on the heap. `tryToReplace(Ticket t)` reassigns its local copy `t`, which does not affect the caller: `a is still T1000(TN01AA0001)`. Methods can change an object's state through the reference, but they cannot change which object the caller's variable points to.

### Alternative Concept and Complexity Analysis – counter as an instance variable

**Case 1: instance counter, two facilities (north, south).** Each object starts at 1, so ticket 1 is issued at both gates. Looking up "ticket 1" at exit is ambiguous, and the "never reused" rule is broken (demonstrated above).

Possible solutions if the counter must stay per object:

* (a) **Prefix the number with the gate**, e.g. `N-1`, `S-1`. The ticket id becomes a composite `(facilityId, localNo)`, which is unique.
* (b) **Number ranges**: north issues 1, 3, 5, …; south issues 2, 4, 6, … (`next += k`). This works only while k is fixed.
* (c) **Inject one shared `TicketNumberGenerator` object** into both facilities. This is effectively a static counter, made explicit and testable. Its `next()` must be `synchronized` (or use `AtomicLong`) when the gates run on separate threads.

**Case 2: static counter.** One counter for the class, unique automatically.

| Design | Space for the counter with k facility objects | Space for n tickets | Uniqueness |
|---|---|---|---|
| static counter | O(1) – one `long` (8 B), regardless of k | O(n) | guaranteed |
| instance counter | O(k) – 8 B per facility | O(n) | **broken** without a prefix |
| instance counter + gate prefix | O(k) | O(n) (each ticket stores facilityId too, +4 B) | guaranteed |
| injected shared generator | O(1) generator + O(k) references | O(n) | guaranteed |

Issuing a number is O(1) in every design. **Decision:** a static counter, or a single shared generator object, is correct. A per-facility counter is only acceptable together with a facility prefix in the ticket id.

*Source code and raw output: [`Task05/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task05)*

---

<!-- folder: Task06 -->
## Task 6 – Design the Inheritance Hierarchy (K4)

### 6.1 Superclass, subclasses and type of inheritance

* **Vehicles:** `Vehicle` (abstract) → `TwoWheeler`, `Car`; and `Car` → `ElectricCar`.
  * `Vehicle → TwoWheeler` and `Vehicle → Car` together form **hierarchical** inheritance (one parent, several children).
  * `Vehicle → Car → ElectricCar` is **multilevel** inheritance. An electric car *is a* car (same size, same slot, same hourly rate) that can additionally charge.
  * Each single extends clause is **single** inheritance. Java does not allow multiple class inheritance, so the extra EV capability comes from the interface `Chargeable` (Task 9).
* **Users:** `User` (abstract: id, name, pass) → `Student`, `Staff`, `Visitor`. This is hierarchical. Students and staff may hold a `MonthlyPass`; a visitor normally pays (Task 12 adds a day pass).

### 6.2 What is inherited and what is added

| Class | Inherits | Adds / overrides |
|---|---|---|
| `Vehicle` | `Object` (`equals`, `hashCode`, `toString`) | `regNo`, `category`, `getRegNo()`, `calculateFee()`, abstract `ratePerHour()`, `describe()` |
| `TwoWheeler` | all of `Vehicle` | `ratePerHour()` = 10 |
| `Car` | all of `Vehicle` | `ratePerHour()` = 30, a chained constructor |
| `ElectricCar` | all of `Car` (rate 30, `calculateFee`) | `batteryKWh`, `chargingFee(kWh)`; overrides `describe()` and calls `super.describe()` |

`regNo` is `private` in `Vehicle`. Subclasses inherit the *field*, but they can only reach it through `getRegNo()`, which keeps validation in one place.

### 6.3 Uses of `super`

* **Constructor:** `super(regNo, category)` must be the first statement of `Car` and `ElectricCar`; it initialises the inherited private fields.
* **Method:** `ElectricCar.describe()` returns `super.describe() + " + Rs 12/kWh ..."`, so it extends the parent's text instead of duplicating it.
* **Field:** `super.category` can be read from a subclass because the field is `protected`. It is not shadowed here, so plain `category` already refers to it. Fields with the same name are deliberately not redeclared, to avoid hiding.

### 6.4 Traced constructor execution order for `new ElectricCar("TN03C3", 40)`

Real output (`output.txt`):

```
2. main: about to call new ElectricCar(...)
1. static init: Vehicle class loaded
1b. static init: Car class loaded
1c. static init: ElectricCar class loaded
3. instance init block: Vehicle
4. Vehicle(String,String) constructor body, regNo=TN03C3
5. instance init block: Car
6. Car(String,String) constructor body
7. instance init block: ElectricCar
8. ElectricCar constructor body, battery=40
```

Explanation:

1. On first use, the classes are loaded **superclass first**, and each static block runs once.
2. `ElectricCar(...)` is called, and its first statement `super(...)` passes control to `Car(String,String)`, which calls `super(...)` → `Vehicle(...)`, which implicitly calls `Object()`.
3. Construction then **unwinds top-down**. For each level the instance initialisers run first, then the constructor body: Vehicle → Car → ElectricCar.
4. With `new Car("TN02B2")`, `Car(String)` uses `this(...)` to chain to `Car(String,String)`. The body of the chaining constructor (`6b`) runs **last**.

Static blocks did not run again for the second object, which shows they are per class, not per object.

### 6.5 UML class diagram

```mermaid
classDiagram
    class Vehicle {
        <<abstract>>
        -String regNo
        #String category
        +getRegNo() String
        #ratePerHour()* double
        +calculateFee(int minutes) double
        +describe() String
    }
    class TwoWheeler { #ratePerHour() double }
    class Car { #ratePerHour() double }
    class ElectricCar {
        -int batteryKWh
        +chargingFee(int kWh) double
        +describe() String
    }
    class Chargeable { <<interface>> +chargingFee(int kWh) double }
    class User { <<abstract>> -String id -String name -Pass pass +hasValidPass(LocalDate) boolean }
    class Student
    class Staff
    class Visitor
    Vehicle <|-- TwoWheeler
    Vehicle <|-- Car
    Car <|-- ElectricCar
    Chargeable <|.. ElectricCar
    User <|-- Student
    User <|-- Staff
    User <|-- Visitor
```

ASCII version (for printing):

```
                 <<abstract>> Vehicle
                 -regNo  #category
                 +calculateFee(int)  #ratePerHour()*
                 /                 \
         TwoWheeler                Car             <<interface>> Chargeable
         rate 10                   rate 30               +chargingFee(int)
                                     |                         .
                                 ElectricCar  . . . . . . . . .   (implements)
                                 -batteryKWh  +chargingFee(int)

                 <<abstract>> User (id, name, pass)
                 /          |          \
            Student       Staff       Visitor
```

### Alternative Concept and Complexity Analysis – composition (`Vehicle` has-a `VehicleType`)

```java
final class VehicleType { final String name; final double rate; }
final class ComposedVehicle {
    final String regNo; final VehicleType type;
    double calculateFee(int minutes) { return ((minutes + 59) / 60) * type.rate; }
}
VehicleType VAN = new VehicleType("Van", 60);   // new type = new data, no new class
```

Output: `Composition: Van fee 130 min = 180.0`.

| Criterion | Inheritance (`Car is-a Vehicle`) | Composition (`Vehicle has-a VehicleType`) |
|---|---|---|
| Add a type that differs only by **rate** | Write a new subclass, recompile | Add one `VehicleType` object, possibly read from a config file at runtime. **No code change.** |
| Add a type with different **behaviour** (flat fee e-bike, time-of-day van) | New subclass overriding `calculateFee` – natural | `VehicleType` must also hold behaviour (a strategy object / lambda), otherwise `if` statements creep back in |
| Extra capability (charging) | `implements Chargeable` – checked by the compiler | flag `canCharge` in the type, checked at runtime |
| Time to compute a fee | O(1): one virtual call (`ratePerHour()`) | O(1): one field read via the `type` reference |
| Space per vehicle object | header + `regNo` (+ category) reference | header + `regNo` + **one extra `type` reference** (4–8 B); the `VehicleType` objects are shared, so O(k) for k types, not O(n) |

Both are O(1) per fee and O(n) space; composition costs one extra reference per vehicle. **Decision:** keep inheritance for types whose *behaviour* differs (EV charging, e-bike flat fee, van peak pricing). Use composition (a shared rate/pricing object) for the *numbers*, so rates can change without new classes. Task 12 combines the two by introducing a `PricingRule`.

*Source code and raw output: [`Task06/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task06)*

---

<!-- folder: Task07 -->
## Task 7 – Override and Specialise Behaviour (K4)

### 7.1 Which methods are overridden and why

| Method | Overridden in | Why the subclass version is needed |
|---|---|---|
| `ratePerHour()` (abstract in `Vehicle`) | `TwoWheeler` (10), `Car` (30) | The rate is the *only* thing that differs, so the common rounding/billing algorithm stays in `Vehicle.calculateFee()` (template method). |
| `calculateFee(int)` | `EBike` (flat Rs 20) | The *rule itself* differs. A per-hour rate cannot express a flat fee, so the whole method is replaced. |
| `toString()` | `Vehicle` | Prints `Car[TN02B2]` instead of `Car@1b6d3586` in tickets and logs. |
| `equals(Object)` / `hashCode()` | `Vehicle` | Two objects for the same registration must be treated as **one vehicle** (duplicate-entry rule). |

Output: `TwoWheeler 30.0`, `Car 90.0`, `EBike 20.0` for the same 130 minutes. One call, three different behaviours.

### 7.2 `@Override` and the rules of overriding

* **Signature:** the method name and parameter types must be identical. `calculatefee(int)` or `calculateFee(long)` would be a *new* method (an overload), not an override. `@Override` makes the compiler reject such a mistake (`method does not override or implement a method from a supertype`).
* **Return type:** the same type, or a covariant subtype for reference types (e.g. `Vehicle copy()` may be overridden to return `Car`).
* **Access:** it cannot be more restrictive. `protected ratePerHour()` may become `public`, but not `private`.
* **Exceptions:** an override may not throw new or broader *checked* exceptions.
* `static`, `private` and `final` methods are not overridden (static ones are *hidden*).

### 7.3 Where `final` is used and why

| Element | `final` use | Reason |
|---|---|---|
| Variable | `private final String regNo`, `static final int MINUTES_PER_HOUR` | Identity and constants must never change after construction; this also makes `hashCode()` stable while the object is in a `HashSet`. |
| Method | `final getRegNo()`, `final billableHours()` | No subclass may change the identity or the "every started hour" rounding rule. Those are business rules, not variation points. |
| Class | `final class EBike` | The flat-fee rule is complete; extending it (e.g. adding an hourly part) would silently break the flat-fee promise. |

`final` is **not** used on `calculateFee()` because `EBike` (and later `DeliveryVan`) must override it.

### 7.4 `toString()`, `equals()` and `hashCode()`

```java
@Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof Vehicle)) return false;
    return regNo.equals(((Vehicle) o).regNo);
}
@Override public int hashCode() { return regNo.hashCode(); }
```

* The constructor normalises `regNo` to upper case, so `"tn02b2"` and `"TN02B2"` are the same vehicle.
* `hashCode()` uses exactly the field that `equals()` uses. Equal objects therefore have equal hash codes, which is the contract.
* Real output: adding `Car("TN02B2")`, `Car("tn02b2")` and `TwoWheeler("TN01A1")` to a `HashSet` gives **size 2**, and `contains(new Car("TN02B2"))` is `true`. Without `hashCode()` the two cars would land in different buckets and both would be stored (Assignment 2, Q3 investigates this further).
* `instanceof` (not `getClass() ==`) means a `Car` and an `ElectricCar` with the same plate are equal. This is discussed in Task 8.

### Alternative Concept and Complexity Analysis – one `calculateFee()` with a `switch`

```java
static double feeBySwitch(int typeCode, int minutes) {
    int h = (minutes + 59) / 60;
    switch (typeCode) {
        case 0: return h * 10;           // two-wheeler
        case 1: return h * 30;           // car
        case 2: return minutes == 0 ? 0 : 20;   // e-bike flat
        ...
        default: throw new IllegalArgumentException();
    }
}
```

**Measured** (`OverrideDemo`, 20 million calls mixing 3 types, after warm-up):

| Round | Overriding (virtual call) | switch on type code |
|---|---|---|
| 1 | 2.22 ns/call | 1.09 ns/call |
| 2 | 2.21 ns/call | 1.09 ns/call |

| Criterion | Overriding | Single method + switch |
|---|---|---|
| Time per fee, k types | O(1) – one vtable lookup (megamorphic call here, ≈ 1 ns extra) | O(1) – a dense `switch` compiles to a jump table (`tableswitch`), and a `String` switch hashes first; still O(1). An `if–else` chain would be O(k). |
| Classes changed to add type k+1 | **0 existing classes**; 1 new subclass | The switch method **plus every other switch on the same type code** (fee, charging, display, validation …) – easy to miss one, and the `default` only fails at runtime |
| Compiler help | forgetting `ratePerHour()` in the new subclass is a compile error | forgetting a `case` compiles fine |

The switch is about 1 ns faster per call. A gate processes perhaps one vehicle every few seconds, so 1 ns is irrelevant. What matters is that adding a type touches 0 old classes instead of n switch statements. **Decision:** overriding.

*Source code and raw output: [`Task07/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task07)*

---

<!-- folder: Task08 -->
## Task 8 – Apply Polymorphism (K4)

### 8.1 Compile-time polymorphism (overloading)

`PolymorphismDemo.FeeMeter` has three overloads:

```java
double calculateFee(Vehicle v, int minutes)
double calculateFee(Vehicle v, LocalTime in, LocalTime out)
double calculateFee(Vehicle v, long millis)
```

The **compiler** picks the overload from the *static types of the arguments*, in three phases: (1) an exact match or widening primitive conversion, (2) boxing/unboxing, (3) varargs. Within a phase it takes the most specific candidate. Real output:

* `calculateFee(v, 130)`: `int` literal → `(Vehicle, int)`.
* `calculateFee(v, 09:00, 11:10)`: 3 arguments → `(Vehicle, LocalTime, LocalTime)`, which converts to minutes and calls the int version.
* `calculateFee(v, 7_800_000L)`: a `long` cannot narrow to `int` → `(Vehicle, long)`.
* `calculateFee(v, (short)130)`: `short` can widen to both `int` and `long`. `int` is more specific → `(Vehicle, int)`.

The choice is fixed in the `.class` file at compile time, before the program runs.

### 8.2 One array of `Vehicle` references holding different types (upcasting)

```java
Vehicle[] parked = { new TwoWheeler("TN01A1"), new Car("TN02B2"), new ElectricCar("TN03C3") };
```

Every subclass object *is a* `Vehicle`, so the reference is implicitly **upcast** when it is stored. The array stores references only; the objects keep their real class, as `getClass().getSimpleName()` shows in the output.

### 8.3 Dynamic method dispatch – traced call

Call: `v.calculateFee(130)` with `v = parked[2]`.

| Step | What happens |
|---|---|
| Declared (static) type | `Vehicle` – the compiler checks that `Vehicle` has `calculateFee(int)` and emits `invokevirtual Vehicle.calculateFee(I)D` |
| Actual (runtime) object | `ElectricCar` |
| Method executed for `calculateFee` | `ElectricCar` does not override it, nor does `Car`, so `Vehicle.calculateFee` runs |
| Inside it, `ratePerHour()` | dispatched again on `this` (an `ElectricCar`): the JVM looks in the vtable of `ElectricCar`, finds the entry inherited from **`Car.ratePerHour()` → 30** |
| Result | `(130 + 59) / 60 = 3` hours × 30 = 90.0 |
| Then | `v instanceof Chargeable c` is true → `c.chargingFee(10)` = 120 → total **210.0** |

### 8.4 Complete the Code – `FeeDemo.java`

Only TODO 1–3 were filled in; everything else, including `main()`, is unchanged.

| | TwoWheeler | Car | ElectricCar | last line |
|---|---|---|---|---|
| Expected | Rs 30.0 | Rs 90.0 | Rs 210.0 | true |
| **Actual** | Rs 30.0 | Rs 90.0 | Rs 210.0 | true |

Hand check: 130 min → ceil(130/60) = 3 hours. TwoWheeler 3 × 10 = 30; Car 3 × 30 = 90; EV 3 × 30 + 10 kWh × 12 = 90 + 120 = 210.

### Why the last line prints `true`, and whether that is right

`new Car("TN02B2").equals(new ElectricCar("TN02B2"))` runs `Vehicle.equals`. That method only checks `o instanceof Vehicle` (an `ElectricCar` is a `Vehicle`) and compares `regNo`. The plates are equal, so the result is `true`. The class of the object is not compared.

**Is it correct for this system? Yes.** A registration number identifies one physical vehicle. If a car and an "electric car" arrive with the same plate, the system must treat it as the same vehicle (a duplicate entry or a mis-classified vehicle) and must not give it a second slot. Equality by plate is the business rule. The `instanceof` form is also *symmetric* here, because no subclass overrides `equals`. If a subclass added fields to `equals`, symmetry would break, and `getClass() != o.getClass()` would then be needed.

### 8.5 Why this design avoids long if–else chains

The fee code is written once against `Vehicle`. Each class carries its own `ratePerHour()`. The loop in `main` never asks "what type are you?" for the fee; it asks only "can you charge?" (`Chargeable`), which is a capability. Adding `DeliveryVan` requires no change to the loop.

### Alternative Concept and Complexity Analysis – `instanceof` checks and casting

```java
static double feeByInstanceof(Vehicle v, int minutes) {
    int h = (minutes + 59) / 60;
    if (v instanceof ElectricCar) return h * 30.0;      // must test the most specific first
    else if (v instanceof Car)     return h * 30.0;
    else if (v instanceof TwoWheeler) return h * 10.0;
    throw new IllegalArgumentException("unknown type " + v.getClass());
}
```

**Measured** (20 million calls, 3 types mixed, after warm-up):

| Round | dynamic dispatch | instanceof chain (k = 3) |
|---|---|---|
| 1 | 2.34 ns/call | 1.37 ns/call |
| 2 | 2.41 ns/call | 1.35 ns/call |

| | Dynamic dispatch | instanceof chain |
|---|---|---|
| Time per call, k types | O(1) – one vtable lookup, independent of k | O(k) – up to k type checks (the JIT makes each check cheap, so for k = 3 it is still faster in absolute terms) |
| Code size | 1 override (1–3 lines) per type | 1 branch per type **in every method that varies** (fee, charging, display…), so it grows as k × m |
| Ordering bugs | none | testing `Car` before `ElectricCar` silently gives the EV the wrong branch |
| Maintenance | add a subclass; no existing class edited | edit every chain; a missed one is only found at runtime (`IllegalArgumentException`) |

At k = 3 the instanceof chain is about 1 ns faster in this benchmark, but its cost grows linearly with k and every new type means editing existing code. Dynamic dispatch stays O(1). **Decision:** dynamic dispatch.

*Source code and raw output: [`Task08/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task08)*

---

<!-- folder: Task09 -->
## Task 9 – Introduce Abstraction (K4)

### 9.1 Which class is abstract, and which methods

`Vehicle` is **abstract**. A "vehicle" with no category cannot be billed, so `new Vehicle("X")` must not compile, and it does not (`Vehicle is abstract; cannot be instantiated`).

* `abstract double ratePerHour()` – the *how* is different for every category and has no sensible default.
* `calculateFee(int)` is **concrete** – the *what* (every started hour × rate) is shared. It is a template method that calls the abstract step.
* `getRegNo()` and the validating constructor are concrete and shared.

`User` is also abstract (`Student`, `Staff` and `Visitor` are the real kinds of user).

### 9.2 Which capabilities are interfaces

| Interface | Meaning | Implemented by |
|---|---|---|
| `Chargeable` | "can be charged per kWh" | `ElectricCar` (later `EBike`) |
| `Payable` | "has an amount due given a base fee and a date" | `User` subclasses |
| `Pass` | "is valid on a date" | `MonthlyPass` (Task 12 adds `DayPass`) |

### 9.3 Why abstract class in one place and interface in another

* **`Vehicle` = abstract class.** All vehicles share **state** (`regNo`), a **constructor** that validates it, and an implemented algorithm (`calculateFee`). An interface cannot hold instance fields or constructors. "Is-a vehicle" is also the *one* primary identity of a class, which matches Java's single class inheritance.
* **`Chargeable` = interface.** Charging is a *capability* that cuts across the hierarchy. An electric car, an e-bike and even a future electric bus can charge, but they have different parents. A class can implement many interfaces but extend only one class, so a capability has to be an interface.

### 9.4 Multiple behaviours through interfaces

`class ElectricCar extends Car implements Chargeable`: the class *is a* `Car` (inherits rate 30 and `calculateFee`) and *can do* `Chargeable`. Adding `implements Chargeable, Reservable` would give it a third behaviour without any new superclass. `User implements Payable` means every user type must answer `amountDue`.

Real output:

```
Charging: 10 kWh x Rs 12.0 = Rs 120.0
EV, 130 min: parking Rs 90.0, charging Rs 120.0
Student with valid monthly pass pays Rs 120.0      <- parking free, charging billed separately
Student on 2026-12-05 (pass expired) pays Rs 210.0
Visitor pays Rs 210.0
Rejected: bad meter reading -5
```

### 9.5 Where default and static interface methods help

* `default String chargingReceipt(int kWh)` builds the receipt text **once** from `chargingFee()`. Every `Chargeable` class gets it for free, and an old implementing class does not break when the method is added to the interface.
* `static boolean isValidReading(int kWh)` is a helper that belongs to the concept of charging but needs no object. It is called as `Chargeable.isValidReading(kWh)` and rejects `-5`.
* `RATE_PER_KWH` is an interface constant (implicitly `public static final`).

### Alternative Concept and Complexity Analysis – swap them: `Vehicle` interface, `Chargeable` abstract class

```java
interface Vehicle {
    String getRegNo();                          // every class must store regNo itself
    double ratePerHour();
    default double calculateFee(int minutes) {  // behaviour can still be shared
        return ((minutes + 59) / 60) * ratePerHour();
    }
}
abstract class Chargeable {                     // now uses up the single superclass slot
    protected abstract double chargingFee(int kWh);
}
class ElectricCar extends Chargeable implements Vehicle {   // can NO LONGER extend Car
    private final String regNo;                 // duplicated in every implementing class
    ElectricCar(String r) { if (r == null) throw ...; regNo = r; }   // validation duplicated too
    public String getRegNo() { return regNo; }
    public double ratePerHour() { return 30; }  // Car's rate copied, not inherited
    ...
}
```

What can **no longer be expressed**:

| Lost | Effect |
|---|---|
| A constructor in `Vehicle` | `regNo` validation must be repeated in every vehicle class |
| State in `Vehicle` | the `regNo` field and `getRegNo()` are re-implemented k times. `equals/hashCode` cannot be defaulted in an interface (Object methods may not be default methods) |
| Multiple inheritance of type | `ElectricCar` must spend its one `extends` on `Chargeable`, so it can't extend `Car` and inherit the car rate. It also can't become `Reservable` if that were also an abstract class |
| `protected`/`private` members | interface members are public (private interface methods exist only as helpers) |

| | Original | Swapped |
|---|---|---|
| Time per `calculateFee()` call | O(1) `invokevirtual` | O(1) `invokeinterface` (itable lookup; the JIT inlines both when monomorphic, so in practice there is no measurable difference) |
| Space per object | header + `regNo` | the same (header + `regNo`, declared in each class instead of once) – O(1), unchanged |
| Code size for k vehicle types | O(1) shared code + k small subclasses | O(k) duplicated fields, constructors and `equals` |

Time and space are the same either way. The swapped version loses constructors, shared state and the free `extends` slot, and duplicates code. **Decision:** keep `Vehicle` abstract and `Chargeable` an interface.

*Source code and raw output: [`Task09/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task09)*

---

<!-- folder: Task10 -->
## Task 10 – Enforce Encapsulation through Packages and Access Modifiers (K4)

### 10.1 Package structure

```
src/parking/
├── model/      Slot, SlotMap, Stay        – domain objects and their invariants
│               (full system, Task 11: Vehicle hierarchy, User hierarchy, Pass, Chargeable)
├── service/    PublicStay (the "bad" alternative)
│               (Task 11: ParkingLot, ParkingTicket, ParkingException – business operations)
└── app/        EncapsulationDemo          – entry points / test drivers only
```

* `model` knows nothing about `service` or `app`.
* `service` uses `model`.
* `app` uses both.

Dependencies point one way, so the model can be tested on its own. The package is also an *access boundary*: package-private members are visible only inside `parking.model`.

### 10.2 Access modifier for each member and why

| Member | Modifier | Reason |
|---|---|---|
| `Slot.floor`, `Slot.number` | `private final` | Identity of a slot; validated once in the constructor, never changed |
| `Slot.occupant` | `private` | Only the occupancy rules may change it; a direct write could put two vehicles in one slot |
| `Slot.getFloor()/isFree()/getOccupant()` | `public` | Read-only access for any layer (display, reports) |
| `Slot.occupy()/free()` | **package-private** (no modifier) | Only `SlotMap` (same package), which knows the facility-wide rules, may change occupancy. Even the service layer must go through `SlotMap.park/leave` |
| `Stay.minutes` | `private` + validating setter | Rejects negative and absurd durations |
| `Stay.note` | `protected` | Subclasses (e.g. a valet stay) may annotate it; other classes may not |
| `SlotMap`, `Slot`, `Stay` classes | `public` | Used from other packages |
| `Vehicle.ratePerHour()` (Task 11) | `protected` | Needed by subclasses, not a public API |

**Proof that the compiler enforces it** (`negative/BadAccess.java`, compiled on purpose; real `javac` output in `output.txt`):

```
negative/BadAccess.java:6: error: occupant has private access in Slot
negative/BadAccess.java:7: error: occupy(String) is not public in Slot; cannot be accessed from outside package
2 errors
```

### 10.3 Getters and setters that validate

```java
public void setMinutes(int minutes) {
    if (minutes < 0) throw new IllegalArgumentException("duration cannot be negative: " + minutes);
    if (minutes > 30 * 24 * 60) throw new IllegalArgumentException("stay longer than 30 days: " + minutes);
    this.minutes = minutes;
}
```

Real output: `setMinutes(-15) -> rejected`, `setMinutes(99999) -> rejected`, `new Slot(7, 0, 5, 100) -> rejected: invalid floor 7`. After the rejections, `stay.getMinutes() still = 130`, so **the object state stays valid**. `SlotMap.leave(9, 9)` returns `false` instead of throwing `ArrayIndexOutOfBoundsException`. `Slot` has *no* setters for floor or number at all: the safest setter is one that does not exist.

### 10.4 Wrapper classes, autoboxing and their risks

* Wrappers are used where collections need objects: `Map<String, Integer>` for per-type counts, `ArrayDeque<Integer>` for the free-slot stack (Task 3), and `Integer` for an "optional slot number" that may be `null`.
* **Risk 1 – `==` on `Integer`.** Real output: `Integer 100 == 100 : true` but `Integer 1000 == 1000 : false`. Autoboxing caches only −128…127, so comparing slot numbers or counts with `==` works in small tests and fails in a 5 × 100 facility. Always use `equals()` or unbox to `int`.
* **Risk 2 – unboxing `null`.** `int x = missingSlot;` throws `NullPointerException`.
* **Risk 3 – hidden allocations** in hot loops (boxing every slot number). This is minor at this scale.

### Alternative Concept and Complexity Analysis – public fields, validation in the caller

```java
public class PublicStay { public int minutes; }
// every caller must remember:
if (m < 0 || m > 43200) throw new IllegalArgumentException(...);
p.minutes = m;
```

What can go wrong (real output: `PublicStay.minutes = -15 (invalid state stored silently)`):

* A single caller that forgets the check stores a negative duration, which later produces a **negative fee** (a refund to the visitor) or a wrong collection total.
* The rule (0…30 days) is copied into every caller. When the limit changes, every copy has to be found and updated.
* The class can never change its representation (e.g. store `Duration` instead of `int`), because callers depend on the field directly.
* There is no single place to set a breakpoint or a log when the value changes.

| | Private field + validating setter | Public field + caller validation |
|---|---|---|
| Time per update (measured, 50 M updates) | 0.33–0.38 ns | 0.23 ns |
| Big-O per update | O(1) (two comparisons) | O(1) – if the caller remembers to validate, the same O(1) checks are done |
| Places where the check is written | **1** (the setter) | **c**, one for every caller that writes the field (gate UI, import job, admin screen, tests …) |
| Risk of an invalid state | none – rejected before assignment | grows with c |

The setter costs about 0.1 ns more per update, which is negligible. It turns c copies of the check into 1. **Decision:** private fields with validating setters (or no setters at all).

*Source code and raw output: [`Task10/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task10)*

---

<!-- folder: Task11 -->
## Task 11 – Implement, Test and Defend the Design (K5)

### 11.1 The implementation

```
src/parking/model    Vehicle (abstract), TwoWheeler, Car, ElectricCar, Chargeable,
                     VehicleFactory, User (abstract), Student, Staff, Visitor, Pass, MonthlyPass
src/parking/service  ParkingLot, ParkingTicket, ParkingException
src/parking/app      ParkingTests (test table), TicketLookupBench (alternative concept)
```

Fee rules implemented in `Vehicle.calculateFee`:

* Every started hour is billed in full.
* Each 24-hour block is capped at 8 hours × rate (car Rs 240, two-wheeler Rs 80).
* A valid monthly pass makes **parking** free for students and staff; **charging** is always billed separately at Rs 12/kWh.
* Visitors always pay.

Compile and run: `bash run.sh` (or `javac -d out $(find src -name "*.java") && java -cp out parking.app.ParkingTests`).

### 11.2 Test table (real output: `output.txt`, 25 / 25 passed)

| ID | Category | Test | Expected | Actual | Result |
|---|---|---|---|---|---|
| N1 | normal | Car visitor enters empty lot | F0-S0 | F0-S0 | PASS |
| N2 | normal | Car visitor exits after 130 min | 90.0 | 90.0 | PASS |
| N3 | normal | Two-wheeler student with pass, 9 h | 0.0 | 0.0 | PASS |
| N4 | normal | EV visitor 45 min + 15 kWh | 210.0 | 210.0 | PASS |
| N5 | normal | Car staff with pass, 9 h | 0.0 | 0.0 | PASS |
| N6 | boundary | Two-wheeler visitor exactly 60 min | 10.0 | 10.0 | PASS |
| N7 | boundary | Car visitor zero minutes | 0.0 | 0.0 | PASS |
| N8 | normal | EV staff with pass, 3 h + 8 kWh | 96.0 | 96.0 | PASS |
| N9 | scenario | Day collection vs hand total | 406.0 | 406.0 | PASS |
| B1 | boundary | Last free slot in {2,1} lot | F1-S0 | F1-S0 | PASS |
| B2 | boundary | Vehicle after the last slot | facility full | facility full | PASS |
| B3 | boundary | Car 61 min (one minute past a slab) | 60.0 | 60.0 | PASS |
| B4 | boundary | Car 480 min = exactly the daily cap | 240.0 | 240.0 | PASS |
| B5 | boundary | Car 600 min stays at the cap | 240.0 | 240.0 | PASS |
| B6 | boundary | Car 1500 min = 1 day + 1 h | 270.0 | 270.0 | PASS |
| B7 | boundary | Monthly pass expired (5 Dec) | 90.0 | 90.0 | PASS |
| I1 | invalid | Unknown vehicle type `TRUCK` | IllegalArgumentException | IllegalArgumentException | PASS |
| I2 | invalid | Duplicate regNo (lower-case `ka01a0001`) | duplicate entry | duplicate entry | PASS |
| I3 | invalid | Release invalid slot (5,0) | false | false | PASS |
| I4 | invalid | Release the same slot twice | true false | true false | PASS |
| I5 | invalid | Exit time before entry time | exit before entry | exit before entry | PASS |
| I6 | invalid | Exit of a vehicle never parked | no active ticket | no active ticket | PASS |
| I7 | invalid | Petrol car asks for charging | cannot use a charging slot | same | PASS |
| I8 | invalid | Registration `TN 01` | invalid registration number | same | PASS |
| I9 | invalid | `calculateFee(-5)` | negative duration | same | PASS |

### Hand-calculated day scenario (N1–N9)

| # | Vehicle / user | In → Out | Hours | Parking | Charging | Total |
|---|---|---|---|---|---|---|
| 1 | Car, visitor | 09:00 → 11:10 (130 min) | 3 | 3 × 30 = 90 | – | 90 |
| 2 | Two-wheeler, student + pass | 08:00 → 17:00 | 9 → cap 8 | free | – | 0 |
| 3 | EV, visitor | 10:00 → 10:45 | 1 | 30 | 15 × 12 = 180 | 210 |
| 4 | Car, staff + pass | 09:00 → 18:00 | 9 → cap 8 | free | – | 0 |
| 5 | Two-wheeler, visitor | 12:00 → 13:00 | 1 | 10 | – | 10 |
| 6 | Car, visitor | 14:00 → 14:00 | 0 | 0 | – | 0 |
| 7 | EV, staff + pass | 15:00 → 18:00 | 3 | free | 8 × 12 = 96 | 96 |
| | | | | | **Hand total** | **406** |

Program output: `getCollection()` = **406.0**, which matches.

### 11.3 How well the design follows the four principles

* **Encapsulation:** every field is private. `ParkingTicket`'s constructor and `close()` are package-private, so only `ParkingLot` can issue or close a ticket. `ParkingLot.closedTickets()` returns an unmodifiable copy.
* **Inheritance:** `Car → ElectricCar` reuses the car rate and the billing algorithm; the user types share `isFeeExempt`.
* **Polymorphism:** `ParkingLot.exit` calls `v.calculateFee(in, out)` and `u.isFeeExempt(date)` without knowing the concrete types. `Visitor` overrides `isFeeExempt` to always return `false`. There is not a single `if (type == …)` in the service layer.
* **Abstraction:** `Vehicle`/`User` are abstract; `Chargeable` and `Pass` are interfaces.

**A limitation found by testing (I4):** `ParkingLot.release(floor, slot)` is `public`. Test I4 released slot (0,0) *while `KA01A0001` still held an active ticket*. The slot became free and could be given to a second vehicle, so the rule "a slot holds one vehicle" could be broken from outside. The fix is to make `release` private and free slots only through `exit()`. It stays public here only because the Task 3 contract requires a public `release(int, int)`. Two more limitations: the static ticket counter restarts at 1 when the program restarts (it is not persisted), and `double` is used for money (safe here because all rates are whole rupees).

**Recommendation (based on the evidence):** retain the design. All 25 tests pass, including every boundary and invalid case. The hand-calculated day matches to the rupee, and adding a type needs only a subclass. Before deployment, `release` must be made non-public.

### Alternative Concept and Complexity Analysis – array vs `ArrayList` vs `HashMap` for active tickets

```
Array / ArrayList exit:                 HashMap exit (implemented in ParkingLot):
FOR i ← 0 TO n-1 DO                     t ← active.get(regNo)          // hash → bucket → equals
   IF tickets[i].regNo = regNo THEN     IF t = NULL THEN error
      t ← tickets[i]; BREAK             active.remove(regNo)
END FOR                                 
remove: shift elements left  O(n)
```

**Measured** (`TicketLookupBench`, 10,000 random exits, 3-run average after warm-up):

| n parked | array (ns/find) | ArrayList (ns/find) | HashMap (ns/find) | array of refs | HashMap (measured heap) |
|---|---|---|---|---|---|
| 1,000 | 1,153 | 509 | 5.6 | 3 KB | 39 KB |
| 10,000 | 7,997 | 6,663 | 9.9 | 39 KB | 376 KB |
| 100,000 | 79,103 | 60,965 | 19.8 | 390 KB | 5,173 KB |

| Structure | Find on exit | Remove on exit | Space for n vehicles |
|---|---|---|---|
| `Ticket[]` | O(n) – grows ×10 per ×10 n (8.0 → 79 µs) | O(n) shift, or leave a `null` hole | O(n) – 4 B per reference |
| `ArrayList<Ticket>` | O(n) – same linear scan; the 1,000 row is noisy (first-run JIT effects) | O(n) `remove(i)` shifts with `System.arraycopy` | O(n) – plus up to 50 % spare capacity |
| `HashMap<String, Ticket>` | **O(1) average** – 5.6 → 19.8 ns; the slow growth comes from CPU cache misses, not from more comparisons | O(1) | O(n) – about 50 B per entry (node object + table slot); measured ≈ 13× the bare reference array |

At 100,000 vehicles the map is about **4,000× faster** per exit (19.8 ns vs 79 µs) and uses about 5 MB more memory. For a 500-slot facility the array scan would still take only a few µs, but the map also gives O(1) duplicate detection on entry (test I2). **Decision:** `HashMap<String, ParkingTicket>`, as implemented.

*Source code and raw output: [`Task11/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task11)*

---

<!-- folder: Task12 -->
## Task 12 – Day-4 Design Challenge: Re-evaluate and Adapt the Design (K5)

Changed requirement:

* **E-bikes** pay a flat fee.
* **Delivery vans** pay double the car rate between 09:00 and 17:00.
* **Visitors** may buy a **one-day pass**.
* The facility grows from 3 to **5 floors with a different number of slots on each floor**.

`Task12/src` started as an exact copy of `Task11/src`, so `diff -rq` measures exactly what had to change (shown in `output.txt`).

### A. Impact Analysis

| What changed | Affected in the original design | Why |
|---|---|---|
| New category e-bike, flat fee | `Vehicle` hierarchy (new subclass), `VehicleFactory` (new type code) | The fee is not "hours × rate", so overriding `ratePerHour()` is not enough; the whole fee method must be replaced |
| New category van, time-of-day pricing | `Vehicle` hierarchy, `VehicleFactory` | The fee depends on *when* each hour starts, not just the duration in minutes. The minutes-only `calculateFee(int)` cannot express it, so the van needs the `calculateFee(in, out)` overload |
| Visitor one-day pass | `Visitor` (it hard-coded `isFeeExempt = false`), `Pass` (new implementation), revenue reporting | A visitor could previously never be exempt |
| 5 floors, different sizes | `ParkingLot.slots` | A rectangular `String[5][100]` would waste slots on small floors or fail for floors bigger than 100. The **jagged** array `String[f][]` from Task 2 already gives each floor its own length |

Classes that would have to be **modified rather than extended**:

* `Visitor` – its override hard-codes "never exempt".
* `VehicleFactory` – the `switch` lists every type code.

Everything else is extension.

### B. Evaluation of the Original Design

* **Can new vehicle types be added only by writing new subclasses?** Mostly yes. `EBike` and `DeliveryVan` are new subclasses. `ParkingLot.exit()` already calls the overloaded `v.calculateFee(entryTime, exitTime)` (added in Task 8/11), so the van can override the time-based version **without touching `Vehicle` or `ParkingLot`**. The one exception is the type-code `switch` in `VehicleFactory`, which must gain two `case`s.
* **Are the pricing rules spread across many classes?** In the original design the rule "every started hour × rate, capped at 8 h/day" lives in one place (`Vehicle.calculateFee`), and each subclass supplies only a rate. The new rules (flat fee, peak multiplier) are not rate changes, though. Putting them as `if`s in `Vehicle` would spread type-specific logic into the base class. They need their own abstraction.
* **Can existing tested classes stay unchanged?** Yes for `Vehicle`, `TwoWheeler`, `Car`, `ElectricCar`, `User`, `Student`, `Staff`, `Pass`, `MonthlyPass`, `ParkingLot`, `ParkingTicket` and `ParkingException`. Evidence: the unchanged Task 11 suite still passes **25/25** against the Task 12 code.

**Verdict:** the original design is sound but lacks a pricing abstraction and has one hard-coded rule in `Visitor`, so **MODIFY** it (do not redesign).

### C. Adaptation – revised class structure

```mermaid
classDiagram
    class PricingRule { <<interface>> +fee(LocalDateTime in, LocalDateTime out) double }
    class FlatFeeRule { -double amount }
    class PeakHourRule { -double baseRate -double multiplier -int peakFrom -int peakTo }
    PricingRule <|.. FlatFeeRule
    PricingRule <|.. PeakHourRule
    class Vehicle { <<abstract>> +calculateFee(int) +calculateFee(LocalDateTime, LocalDateTime) }
    Vehicle <|-- TwoWheeler
    Vehicle <|-- Car
    Car <|-- ElectricCar
    Vehicle <|-- EBike
    Vehicle <|-- DeliveryVan
    EBike --> FlatFeeRule : uses
    DeliveryVan --> PeakHourRule : uses
    class Pass { <<interface>> +isValidOn(LocalDate) boolean }
    Pass <|.. MonthlyPass
    Pass <|.. DayPass
    class Visitor { +Visitor(name) +Visitor(name, DayPass) }
    User <|-- Visitor
    Visitor --> DayPass
    class PassCounter { +sell(LocalDate) DayPass +getSales() double }
    PassCounter ..> DayPass : creates
    class ParkingLot { -String[][] slots  // jagged: 40,60,80,100,120 }
```

What changed:

1. **`PricingRule` interface** (new) with `FlatFeeRule(20)` and `PeakHourRule(30, ×2, 09–17)`. A rule is now an object. A third rule (weekend discount) is a new class, and a vehicle uses whichever rule it needs. This is composition, used for *behaviour*, on top of the existing inheritance.
2. **`EBike`** (new, `final`) overrides both `calculateFee` overloads to use `FlatFeeRule`. It is *not* `Chargeable`, so test C15 confirms it is refused a charging slot. The scenario says e-bikes are "charged a flat fee"; I read this as a parking fee, not EV charging.
3. **`DeliveryVan`** (new, `final`) overrides `calculateFee(in, out)` with `PeakHourRule`. Each started hour is billed at Rs 60 if it *starts* between 09:00 and 16:59, otherwise at Rs 30. Assumption: there is no daily cap for commercial vans.
4. **`DayPass implements Pass`** (new). It is valid only on its date; price Rs 100. **`PassCounter`** (new) sells passes and keeps pass revenue separate from parking fees.
5. **`Visitor`** (modified) gains a `Visitor(name, DayPass)` constructor and drops its "always false" override. It now inherits `User.isFeeExempt`, which checks the pass.
6. **`VehicleFactory`** (modified): two new `case`s, `EBIKE` and `VAN`.
7. **5 floors:** `new ParkingLot(new int[]{40, 60, 80, 100, 120})`. **No code change**; capacity = 400 (test C1), and the 400th vehicle lands in F4-S119 (test C13).

### D. Evidence-Based Defence

**Classes that had to change** (`diff -rq Task11/src Task12/src`, real output):

```
Files .../VehicleFactory.java ... differ
Files .../Visitor.java ... differ
Only in src/parking/model: DayPass.java, DeliveryVan.java, EBike.java,
                           FlatFeeRule.java, PeakHourRule.java, PricingRule.java
Only in src/parking/service: PassCounter.java
Only in src/parking/app: ChangeTests.java
```

* **2 of 17 existing classes modified** (both by additions only: two `case` lines and one constructor).
* **8 new classes**, including the test driver.
* `Vehicle`, `ParkingLot`, `ParkingTicket` and the other existing vehicle and user classes were not touched.

**Test results for the new categories** (`ChangeTests`, 15/15 PASS):

| ID | Case | Expected | Actual |
|---|---|---|---|
| C2/C3/C4 | E-bike 130 min / 10 h / 0 min | 20 / 20 / 0 | 20 / 20 / 0 |
| C5 | Van 08:00–10:00 (30 off-peak + 60 peak) | 90 | 90 |
| C6 | Van 09:00–17:00 (8 × 60) | 480 | 480 |
| C7 | Van 16:30–18:00 (hour starting 16:30 is peak, 17:30 is not) | 90 | 90 |
| C8 | Van 18:00–19:00 | 30 | 30 |
| C9/C10 | Day-pass visitor same day / next day | 0 / 90 | 0 / 90 |
| C11 | Pass sales | 1 sold, Rs 100 | 1 sold, Rs 100 |
| C12 | Existing EV fee unchanged | 210 | 210 |
| C13 | 5-floor lot, last slot | F4-S119 | F4-S119 |
| C14/C15 | Unknown `BUS`; e-bike charging | rejected | rejected |

Regression: the Task 11 suite gives `Passed 25 / 25` on the modified code. Collection check: 20 + 90 + 0 + 90 + 210 = **410** parking + 100 pass sales, which matches the printed `Rs 410.0 + Rs 100.0`.

**Ease of adding a further type in future:** for example, an electric bus that charges at peak rates is `class ElectricBus extends Vehicle implements Chargeable` using a `PeakHourRule(50, 2, 9, 17)`. That is 1 new class + 1 `case` in the factory. A brand-new rule shape is 1 new `PricingRule` class.

**Trade-offs:**

* Two fee mechanisms now co-exist: the inherited "rate × hours" template for old types and `PricingRule` objects for the new ones. Moving the old types onto rules (`PerHourRule`) would unify them, but it would edit 3 tested classes for no functional gain. It is deferred.
* `PeakHourRule` loops once per started hour, O(h). That is negligible for a stay of a few days, but O(1) arithmetic would be needed for month-long stays.
* The factory `switch` still has to be edited for every new type. A `Map<String, Function<String, Vehicle>>` registry would remove even that, at the cost of losing the compile-time list of types.

**Final decision: MODIFY.** The changes touched 2 of 17 classes, only by adding code. All old tests still pass and all 15 new ones pass. The design now has an explicit extension point for pricing rules. A full redesign would put already-tested classes at risk and has no evidence-based advantage.

*Source code and raw output: [`Task12/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment1/Task12)*
