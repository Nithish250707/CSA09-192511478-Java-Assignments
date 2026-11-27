# Task 11 – Implement, Test and Defend the Design (K5)

## 11.1 The implementation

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

## 11.2 Test table (real output: `output.txt`, 25 / 25 passed)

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

## 11.3 How well the design follows the four principles

* **Encapsulation:** every field is private. `ParkingTicket`'s constructor and `close()` are package-private, so only `ParkingLot` can issue or close a ticket. `ParkingLot.closedTickets()` returns an unmodifiable copy.
* **Inheritance:** `Car → ElectricCar` reuses the car rate and the billing algorithm; the user types share `isFeeExempt`.
* **Polymorphism:** `ParkingLot.exit` calls `v.calculateFee(in, out)` and `u.isFeeExempt(date)` without knowing the concrete types. `Visitor` overrides `isFeeExempt` to always return `false`. There is not a single `if (type == …)` in the service layer.
* **Abstraction:** `Vehicle`/`User` are abstract; `Chargeable` and `Pass` are interfaces.

**A limitation found by testing (I4):** `ParkingLot.release(floor, slot)` is `public`. Test I4 released slot (0,0) *while `KA01A0001` still held an active ticket*. The slot became free and could be given to a second vehicle, so the rule "a slot holds one vehicle" could be broken from outside. The fix is to make `release` private and free slots only through `exit()`. It stays public here only because the Task 3 contract requires a public `release(int, int)`. Two more limitations: the static ticket counter restarts at 1 when the program restarts (it is not persisted), and `double` is used for money (safe here because all rates are whole rupees).

**Recommendation (based on the evidence):** retain the design. All 25 tests pass, including every boundary and invalid case. The hand-calculated day matches to the rupee, and adding a type needs only a subclass. Before deployment, `release` must be made non-public.

## Alternative Concept and Complexity Analysis – array vs `ArrayList` vs `HashMap` for active tickets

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
