# Task 12 – Day-4 Design Challenge: Re-evaluate and Adapt the Design (K5)

Changed requirement:

* **E-bikes** pay a flat fee.
* **Delivery vans** pay double the car rate between 09:00 and 17:00.
* **Visitors** may buy a **one-day pass**.
* The facility grows from 3 to **5 floors with a different number of slots on each floor**.

`Task12/src` started as an exact copy of `Task11/src`, so `diff -rq` measures exactly what had to change (shown in `output.txt`).

## A. Impact Analysis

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

## B. Evaluation of the Original Design

* **Can new vehicle types be added only by writing new subclasses?** Mostly yes. `EBike` and `DeliveryVan` are new subclasses. `ParkingLot.exit()` already calls the overloaded `v.calculateFee(entryTime, exitTime)` (added in Task 8/11), so the van can override the time-based version **without touching `Vehicle` or `ParkingLot`**. The one exception is the type-code `switch` in `VehicleFactory`, which must gain two `case`s.
* **Are the pricing rules spread across many classes?** In the original design the rule "every started hour × rate, capped at 8 h/day" lives in one place (`Vehicle.calculateFee`), and each subclass supplies only a rate. The new rules (flat fee, peak multiplier) are not rate changes, though. Putting them as `if`s in `Vehicle` would spread type-specific logic into the base class. They need their own abstraction.
* **Can existing tested classes stay unchanged?** Yes for `Vehicle`, `TwoWheeler`, `Car`, `ElectricCar`, `User`, `Student`, `Staff`, `Pass`, `MonthlyPass`, `ParkingLot`, `ParkingTicket` and `ParkingException`. Evidence: the unchanged Task 11 suite still passes **25/25** against the Task 12 code.

**Verdict:** the original design is sound but lacks a pricing abstraction and has one hard-coded rule in `Visitor`, so **MODIFY** it (do not redesign).

## C. Adaptation – revised class structure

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

## D. Evidence-Based Defence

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
