# Task 8 – Apply Polymorphism (K4)

## 8.1 Compile-time polymorphism (overloading)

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

## 8.2 One array of `Vehicle` references holding different types (upcasting)

```java
Vehicle[] parked = { new TwoWheeler("TN01A1"), new Car("TN02B2"), new ElectricCar("TN03C3") };
```

Every subclass object *is a* `Vehicle`, so the reference is implicitly **upcast** when it is stored. The array stores references only; the objects keep their real class, as `getClass().getSimpleName()` shows in the output.

## 8.3 Dynamic method dispatch – traced call

Call: `v.calculateFee(130)` with `v = parked[2]`.

| Step | What happens |
|---|---|
| Declared (static) type | `Vehicle` – the compiler checks that `Vehicle` has `calculateFee(int)` and emits `invokevirtual Vehicle.calculateFee(I)D` |
| Actual (runtime) object | `ElectricCar` |
| Method executed for `calculateFee` | `ElectricCar` does not override it, nor does `Car`, so `Vehicle.calculateFee` runs |
| Inside it, `ratePerHour()` | dispatched again on `this` (an `ElectricCar`): the JVM looks in the vtable of `ElectricCar`, finds the entry inherited from **`Car.ratePerHour()` → 30** |
| Result | `(130 + 59) / 60 = 3` hours × 30 = 90.0 |
| Then | `v instanceof Chargeable c` is true → `c.chargingFee(10)` = 120 → total **210.0** |

## 8.4 Complete the Code – `FeeDemo.java`

Only TODO 1–3 were filled in; everything else, including `main()`, is unchanged.

| | TwoWheeler | Car | ElectricCar | last line |
|---|---|---|---|---|
| Expected | Rs 30.0 | Rs 90.0 | Rs 210.0 | true |
| **Actual** | Rs 30.0 | Rs 90.0 | Rs 210.0 | true |

Hand check: 130 min → ceil(130/60) = 3 hours. TwoWheeler 3 × 10 = 30; Car 3 × 30 = 90; EV 3 × 30 + 10 kWh × 12 = 90 + 120 = 210.

### Why the last line prints `true`, and whether that is right

`new Car("TN02B2").equals(new ElectricCar("TN02B2"))` runs `Vehicle.equals`. That method only checks `o instanceof Vehicle` (an `ElectricCar` is a `Vehicle`) and compares `regNo`. The plates are equal, so the result is `true`. The class of the object is not compared.

**Is it correct for this system? Yes.** A registration number identifies one physical vehicle. If a car and an "electric car" arrive with the same plate, the system must treat it as the same vehicle (a duplicate entry or a mis-classified vehicle) and must not give it a second slot. Equality by plate is the business rule. The `instanceof` form is also *symmetric* here, because no subclass overrides `equals`. If a subclass added fields to `equals`, symmetry would break, and `getClass() != o.getClass()` would then be needed.

## 8.5 Why this design avoids long if–else chains

The fee code is written once against `Vehicle`. Each class carries its own `ratePerHour()`. The loop in `main` never asks "what type are you?" for the fee; it asks only "can you charge?" (`Chargeable`), which is a capability. Adding `DeliveryVan` requires no change to the loop.

## Alternative Concept and Complexity Analysis – `instanceof` checks and casting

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
