# Task 3 – Design the Control Logic (K4)

> **Pseudocode convention.** The PDF refers to the *SIMATS Engineering – Standard for Algorithmic Pseudocode*, but the standard itself is not included in it. I used this format throughout: `ALGORITHM` name, `INPUT`, `OUTPUT`, `BEGIN … END`, numbered steps, upper-case keywords (`IF … THEN … ELSE … END IF`, `FOR … DO … END FOR`, `WHILE … DO … END WHILE`, `RETURN`), `←` for assignment, and one action per step.

## 3.1 Searching for a free slot, and when the search stops

The facility is a jagged array `slots[f][s]`. The search runs floor by floor (outer loop) and slot by slot (inner loop), starting from floor 0. Drivers are sent to the lowest floor first, which keeps upper floors empty and short. The search **stops at the first free slot**: the method `return`s `{f, s}` immediately. It does not use `break`, because `break` would only leave the inner loop and the outer loop would carry on. If both loops finish, every slot was occupied and the method returns `null`.

## 3.2 Fee slabs

| Slab | Two-wheeler | Car / EV |
|---|---|---|
| First (started) hour | Rs 10 | Rs 30 |
| Each additional started hour | Rs 10 | Rs 30 |
| Daily maximum per started 24 h | Rs 80 (8 h) | Rs 240 (8 h) |

The per-type tariff is chosen with a `switch` on the vehicle type (in the final OOP design this becomes an overridden `ratePerHour()`, Task 7). The slabs themselves are a short `if–else` chain: `minutes == 0`, `hours == 1`, otherwise first + additional, then `if (part > dailyMax)` to apply the cap.

## 3.3 Use of break, continue and return

* `return` inside the inner loop of `allocate` ends **both** loops as soon as a slot is found, so no further slots are read.
* `return 0` at the top of the fee method when `minutes == 0`. This is a guard that skips all slab arithmetic.
* `continue` in the alternative `FreeStackFacility.allocate` skips a floor whose free-counter is 0, without looking at any of its slots.
* `break` would be the right choice in a variant that has to do more work after the loop (e.g. log the search). In that case `break` out of a labelled outer loop (`search: for …`) is used.

## 3.4 When no suitable slot is free

`allocate` returns `null` and **no ticket is created and no counter changes**. The caller (the gate) shows "Facility full", and the vehicle is not allowed in. Returning `null` (and not throwing an exception) was chosen because a full car park is a normal, expected condition. In the full system (Task 11) the service turns this into a clear message.

## 3.5 Pseudocode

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

## 3.6 Complete the Code – `ParkingFacility.java`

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

## Alternative Concept and Complexity Analysis – free-slot counter + stack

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
