# Task 4 – Design Classes, Objects and Constructors (K4)

## 4.1 Fields and methods of each class

| Class | Fields (all `private`) | Methods |
|---|---|---|
| `Vehicle` (abstract) | `final String regNo` | `getRegNo()`, `ratePerHour()` (abstract), `calculateFee(int)`, `equals/hashCode/toString` |
| `TwoWheeler`, `Car` | – (inherit `regNo`) | override `ratePerHour()` |
| `ElectricCar` | – | `chargingFee(int kWh)` |
| `ParkingTicket` | `final long ticketNo`, `final String regNo`, `final int floor, slot`, `final LocalDateTime entryTime`, `boolean duplicate`, `static long nextNumber` | getters, `toString()`, `static issue(...)` |
| `ParkingLot` | `final String[][] slots`, `Map<String, ParkingTicket> active` | `enter(...)`, `exit(...)`, `occupancy()` |
| `User` → `Student/Staff/Visitor` | `id`, `name`, `Pass pass` | `hasValidPass(date)` |
| `MonthlyPass` | `LocalDate from, to` | `isValidOn(date)` |

## 4.2 Constructors and when each is used (`ParkingTicket.java`)

| Constructor | Used when |
|---|---|
| `ParkingTicket(regNo, floor, slot, entryTime)` – parameterised | Normal entry; also tests, which pass a fixed time so results are repeatable |
| `ParkingTicket(regNo, floor, slot)` – **overloaded** | The live gate, where entry time is "now" |
| `ParkingTicket(ParkingTicket original)` – **copy constructor** | Re-issuing a lost ticket |
| `private ParkingTicket(ticketNo, …, duplicate)` | The single chained target; validation lives only here |

There is deliberately **no public default constructor**. A ticket without a vehicle, slot and time has no meaning, and allowing one would create objects in an invalid state.

## 4.3 `this` and constructor chaining

* `this.regNo = regNo` resolves the clash between the parameter and the field.
* `this(...)` as the first statement chains each public constructor to the private canonical one: overloaded → parameterised → private.
* Result: the four validation checks (regNo not blank, floor/slot ≥ 0, time not null) appear **once**. Without chaining they would be copied into three constructors and could drift apart. The output shows the chained check in action: `Rejected by constructor: regNo required`.

## 4.4 Is a copy constructor needed?

Yes, for the **duplicate ticket**. A driver who loses a ticket must get a ticket with the *same* ticket number and *same entry time*. Otherwise the fee would restart from the re-issue time (revenue loss), or a new number would break the "one active ticket per vehicle" rule. The copy constructor:

* copies all fields, including the original `ticketNo` (it does **not** call `nextNumber++`);
* marks the copy as `duplicate = true` so it can be printed as "DUPLICATE";
* creates a *new* object, so the original record is not modified.

Real output: `Ticket#1[... DUPLICATE]` has the same number as `Ticket#1[...]`, and `a == dup` is `false`.

A shallow copy is enough here. Every field is either a primitive or an immutable object (`String`, `LocalDateTime`), so the two tickets cannot affect each other through shared references.

## 4.5 Objects in memory – references, stack and heap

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

## Alternative Concept and Complexity Analysis – setters or static factories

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
