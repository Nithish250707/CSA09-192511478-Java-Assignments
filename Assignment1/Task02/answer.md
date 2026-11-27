# Task 2 – Choose the Data Representation (K4)

## 2.1 Data type for each field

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

## 2.2 Representing floors and slots

**Choice: a jagged array `String[][] slots`, where `slots[f]` has its own length.**

* The problem grows from 1×20 → 3×50 → 5×100, and Task 12 states that floors will have *different* numbers of slots. A rectangular `String[5][100]` would either waste cells or be unable to hold a floor larger than 100.
* `slots[f][s]` reads naturally as "floor f, slot s"; `slots[f].length` is the size of that floor, so loops cannot run past the end of a short floor.
* `null` means free, and the value is the registration number of the parked vehicle, which is all the allocation logic needs.

A 1-D array would be chosen only if the facility were truly rectangular; an `ArrayList<String[]>` only if floors were added/removed at run time.

## 2.3 Where casting / conversion happens, and the precision risk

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

## 2.4 Reading input

* **Interactive gate console:** `Scanner(System.in)` with `hasNextInt()` / `nextLine()`, so a mistyped value can be detected and re-asked instead of crashing with `InputMismatchException`.
* **Configuration (floors × slots):** command-line arguments, e.g. `java ParkingApp 40 60 80 100 120`, parsed with `Integer.parseInt` inside a try/catch. The facility layout is fixed when the program starts.
* The Task 2 demo reads a file of durations through standard-input redirection, which also makes the run repeatable.

## Alternative Concept and Complexity Analysis – jagged vs 1-D index vs `ArrayList<String[]>`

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
