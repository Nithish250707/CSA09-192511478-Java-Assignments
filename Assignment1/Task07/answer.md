# Task 7 – Override and Specialise Behaviour (K4)

## 7.1 Which methods are overridden and why

| Method | Overridden in | Why the subclass version is needed |
|---|---|---|
| `ratePerHour()` (abstract in `Vehicle`) | `TwoWheeler` (10), `Car` (30) | The rate is the *only* thing that differs, so the common rounding/billing algorithm stays in `Vehicle.calculateFee()` (template method). |
| `calculateFee(int)` | `EBike` (flat Rs 20) | The *rule itself* differs. A per-hour rate cannot express a flat fee, so the whole method is replaced. |
| `toString()` | `Vehicle` | Prints `Car[TN02B2]` instead of `Car@1b6d3586` in tickets and logs. |
| `equals(Object)` / `hashCode()` | `Vehicle` | Two objects for the same registration must be treated as **one vehicle** (duplicate-entry rule). |

Output: `TwoWheeler 30.0`, `Car 90.0`, `EBike 20.0` for the same 130 minutes. One call, three different behaviours.

## 7.2 `@Override` and the rules of overriding

* **Signature:** the method name and parameter types must be identical. `calculatefee(int)` or `calculateFee(long)` would be a *new* method (an overload), not an override. `@Override` makes the compiler reject such a mistake (`method does not override or implement a method from a supertype`).
* **Return type:** the same type, or a covariant subtype for reference types (e.g. `Vehicle copy()` may be overridden to return `Car`).
* **Access:** it cannot be more restrictive. `protected ratePerHour()` may become `public`, but not `private`.
* **Exceptions:** an override may not throw new or broader *checked* exceptions.
* `static`, `private` and `final` methods are not overridden (static ones are *hidden*).

## 7.3 Where `final` is used and why

| Element | `final` use | Reason |
|---|---|---|
| Variable | `private final String regNo`, `static final int MINUTES_PER_HOUR` | Identity and constants must never change after construction; this also makes `hashCode()` stable while the object is in a `HashSet`. |
| Method | `final getRegNo()`, `final billableHours()` | No subclass may change the identity or the "every started hour" rounding rule. Those are business rules, not variation points. |
| Class | `final class EBike` | The flat-fee rule is complete; extending it (e.g. adding an hourly part) would silently break the flat-fee promise. |

`final` is **not** used on `calculateFee()` because `EBike` (and later `DeliveryVan`) must override it.

## 7.4 `toString()`, `equals()` and `hashCode()`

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

## Alternative Concept and Complexity Analysis – one `calculateFee()` with a `switch`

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
