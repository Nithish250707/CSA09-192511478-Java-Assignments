# Task 1 – Understand the Problem and Identify the Objects (K4)

## 1.1 Inputs and outputs

| Inputs the system receives | Outputs it must produce |
|---|---|
| Vehicle registration number (e.g. `TN01AB1111`) at the entry gate | A parking ticket with a unique ticket number |
| Vehicle category (two-wheeler, car, EV) | The allocated floor and slot number |
| Driver category (student, staff, visitor) and pass details if any | Entry time recorded on the ticket |
| Entry time (gate clock) and exit time | Parking fee at exit (0 for a valid monthly pass) |
| Whether an EV used a charging slot and how many kWh | Charging fee, billed separately |
| Facility configuration (floors × slots per floor) | "Facility full" message when no suitable slot is free |
| | Daily collection total and current occupancy |

## 1.2 Nouns → candidate classes, verbs → methods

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

## 1.3 Business rules every valid operation must satisfy

1. A slot holds at most one vehicle at a time.
2. A vehicle (registration number) can hold at most one active ticket – a duplicate entry is rejected.
3. Ticket numbers are unique and are never reused, even after the ticket is closed and even across gates.
4. A slot is only released by a valid exit; releasing an invalid or already free slot is rejected.
5. Exit time must not be before entry time; duration is never negative.
6. Every started hour is billed in full (130 min → 3 hours).
7. Staff and students with a pass valid on the exit date pay 0; visitors pay the full fee.
8. EV charging is billed separately per kWh, and only for vehicles that are `Chargeable`.
9. If no suitable slot is free, no ticket is issued and the vehicle is told the facility is full.

## 1.4 Assumptions

* Slots are numbered from 0 inside each floor; floors are numbered from 0 (ground).
* Any slot can take any vehicle type in the core model (Task 3 code); separate charging slots are an extension.
* Rates: two-wheeler Rs 10/h, car Rs 30/h, EV Rs 30/h + Rs 12 per kWh (taken from the Task 8 code).
* Time is taken from the gate clock as `LocalDateTime`; tests pass explicit times so results are repeatable.
* The pass check uses the exit date.
* One facility object per physical facility; ticket numbering is campus-wide (see Task 5).

## Alternative Concept and Complexity Analysis – objects vs parallel String arrays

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
