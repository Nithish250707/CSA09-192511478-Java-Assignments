# Task 10 – Enforce Encapsulation through Packages and Access Modifiers (K4)

## 10.1 Package structure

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

## 10.2 Access modifier for each member and why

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

## 10.3 Getters and setters that validate

```java
public void setMinutes(int minutes) {
    if (minutes < 0) throw new IllegalArgumentException("duration cannot be negative: " + minutes);
    if (minutes > 30 * 24 * 60) throw new IllegalArgumentException("stay longer than 30 days: " + minutes);
    this.minutes = minutes;
}
```

Real output: `setMinutes(-15) -> rejected`, `setMinutes(99999) -> rejected`, `new Slot(7, 0, 5, 100) -> rejected: invalid floor 7`. After the rejections, `stay.getMinutes() still = 130`, so **the object state stays valid**. `SlotMap.leave(9, 9)` returns `false` instead of throwing `ArrayIndexOutOfBoundsException`. `Slot` has *no* setters for floor or number at all: the safest setter is one that does not exist.

## 10.4 Wrapper classes, autoboxing and their risks

* Wrappers are used where collections need objects: `Map<String, Integer>` for per-type counts, `ArrayDeque<Integer>` for the free-slot stack (Task 3), and `Integer` for an "optional slot number" that may be `null`.
* **Risk 1 – `==` on `Integer`.** Real output: `Integer 100 == 100 : true` but `Integer 1000 == 1000 : false`. Autoboxing caches only −128…127, so comparing slot numbers or counts with `==` works in small tests and fails in a 5 × 100 facility. Always use `equals()` or unbox to `int`.
* **Risk 2 – unboxing `null`.** `int x = missingSlot;` throws `NullPointerException`.
* **Risk 3 – hidden allocations** in hot loops (boxing every slot number). This is minor at this scale.

## Alternative Concept and Complexity Analysis – public fields, validation in the caller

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
