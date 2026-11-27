# Task 9 – Introduce Abstraction (K4)

## 9.1 Which class is abstract, and which methods

`Vehicle` is **abstract**. A "vehicle" with no category cannot be billed, so `new Vehicle("X")` must not compile, and it does not (`Vehicle is abstract; cannot be instantiated`).

* `abstract double ratePerHour()` – the *how* is different for every category and has no sensible default.
* `calculateFee(int)` is **concrete** – the *what* (every started hour × rate) is shared. It is a template method that calls the abstract step.
* `getRegNo()` and the validating constructor are concrete and shared.

`User` is also abstract (`Student`, `Staff` and `Visitor` are the real kinds of user).

## 9.2 Which capabilities are interfaces

| Interface | Meaning | Implemented by |
|---|---|---|
| `Chargeable` | "can be charged per kWh" | `ElectricCar` (later `EBike`) |
| `Payable` | "has an amount due given a base fee and a date" | `User` subclasses |
| `Pass` | "is valid on a date" | `MonthlyPass` (Task 12 adds `DayPass`) |

## 9.3 Why abstract class in one place and interface in another

* **`Vehicle` = abstract class.** All vehicles share **state** (`regNo`), a **constructor** that validates it, and an implemented algorithm (`calculateFee`). An interface cannot hold instance fields or constructors. "Is-a vehicle" is also the *one* primary identity of a class, which matches Java's single class inheritance.
* **`Chargeable` = interface.** Charging is a *capability* that cuts across the hierarchy. An electric car, an e-bike and even a future electric bus can charge, but they have different parents. A class can implement many interfaces but extend only one class, so a capability has to be an interface.

## 9.4 Multiple behaviours through interfaces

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

## 9.5 Where default and static interface methods help

* `default String chargingReceipt(int kWh)` builds the receipt text **once** from `chargingFee()`. Every `Chargeable` class gets it for free, and an old implementing class does not break when the method is added to the interface.
* `static boolean isValidReading(int kWh)` is a helper that belongs to the concept of charging but needs no object. It is called as `Chargeable.isValidReading(kWh)` and rejects `-5`.
* `RATE_PER_KWH` is an interface constant (implicitly `public static final`).

## Alternative Concept and Complexity Analysis – swap them: `Vehicle` interface, `Chargeable` abstract class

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
