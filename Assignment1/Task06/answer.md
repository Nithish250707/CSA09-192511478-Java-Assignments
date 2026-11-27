# Task 6 – Design the Inheritance Hierarchy (K4)

## 6.1 Superclass, subclasses and type of inheritance

* **Vehicles:** `Vehicle` (abstract) → `TwoWheeler`, `Car`; and `Car` → `ElectricCar`.
  * `Vehicle → TwoWheeler` and `Vehicle → Car` together form **hierarchical** inheritance (one parent, several children).
  * `Vehicle → Car → ElectricCar` is **multilevel** inheritance. An electric car *is a* car (same size, same slot, same hourly rate) that can additionally charge.
  * Each single extends clause is **single** inheritance. Java does not allow multiple class inheritance, so the extra EV capability comes from the interface `Chargeable` (Task 9).
* **Users:** `User` (abstract: id, name, pass) → `Student`, `Staff`, `Visitor`. This is hierarchical. Students and staff may hold a `MonthlyPass`; a visitor normally pays (Task 12 adds a day pass).

## 6.2 What is inherited and what is added

| Class | Inherits | Adds / overrides |
|---|---|---|
| `Vehicle` | `Object` (`equals`, `hashCode`, `toString`) | `regNo`, `category`, `getRegNo()`, `calculateFee()`, abstract `ratePerHour()`, `describe()` |
| `TwoWheeler` | all of `Vehicle` | `ratePerHour()` = 10 |
| `Car` | all of `Vehicle` | `ratePerHour()` = 30, a chained constructor |
| `ElectricCar` | all of `Car` (rate 30, `calculateFee`) | `batteryKWh`, `chargingFee(kWh)`; overrides `describe()` and calls `super.describe()` |

`regNo` is `private` in `Vehicle`. Subclasses inherit the *field*, but they can only reach it through `getRegNo()`, which keeps validation in one place.

## 6.3 Uses of `super`

* **Constructor:** `super(regNo, category)` must be the first statement of `Car` and `ElectricCar`; it initialises the inherited private fields.
* **Method:** `ElectricCar.describe()` returns `super.describe() + " + Rs 12/kWh ..."`, so it extends the parent's text instead of duplicating it.
* **Field:** `super.category` can be read from a subclass because the field is `protected`. It is not shadowed here, so plain `category` already refers to it. Fields with the same name are deliberately not redeclared, to avoid hiding.

## 6.4 Traced constructor execution order for `new ElectricCar("TN03C3", 40)`

Real output (`output.txt`):

```
2. main: about to call new ElectricCar(...)
1. static init: Vehicle class loaded
1b. static init: Car class loaded
1c. static init: ElectricCar class loaded
3. instance init block: Vehicle
4. Vehicle(String,String) constructor body, regNo=TN03C3
5. instance init block: Car
6. Car(String,String) constructor body
7. instance init block: ElectricCar
8. ElectricCar constructor body, battery=40
```

Explanation:

1. On first use, the classes are loaded **superclass first**, and each static block runs once.
2. `ElectricCar(...)` is called, and its first statement `super(...)` passes control to `Car(String,String)`, which calls `super(...)` → `Vehicle(...)`, which implicitly calls `Object()`.
3. Construction then **unwinds top-down**. For each level the instance initialisers run first, then the constructor body: Vehicle → Car → ElectricCar.
4. With `new Car("TN02B2")`, `Car(String)` uses `this(...)` to chain to `Car(String,String)`. The body of the chaining constructor (`6b`) runs **last**.

Static blocks did not run again for the second object, which shows they are per class, not per object.

## 6.5 UML class diagram

```mermaid
classDiagram
    class Vehicle {
        <<abstract>>
        -String regNo
        #String category
        +getRegNo() String
        #ratePerHour()* double
        +calculateFee(int minutes) double
        +describe() String
    }
    class TwoWheeler { #ratePerHour() double }
    class Car { #ratePerHour() double }
    class ElectricCar {
        -int batteryKWh
        +chargingFee(int kWh) double
        +describe() String
    }
    class Chargeable { <<interface>> +chargingFee(int kWh) double }
    class User { <<abstract>> -String id -String name -Pass pass +hasValidPass(LocalDate) boolean }
    class Student
    class Staff
    class Visitor
    Vehicle <|-- TwoWheeler
    Vehicle <|-- Car
    Car <|-- ElectricCar
    Chargeable <|.. ElectricCar
    User <|-- Student
    User <|-- Staff
    User <|-- Visitor
```

ASCII version (for printing):

```
                 <<abstract>> Vehicle
                 -regNo  #category
                 +calculateFee(int)  #ratePerHour()*
                 /                 \
         TwoWheeler                Car             <<interface>> Chargeable
         rate 10                   rate 30               +chargingFee(int)
                                     |                         .
                                 ElectricCar  . . . . . . . . .   (implements)
                                 -batteryKWh  +chargingFee(int)

                 <<abstract>> User (id, name, pass)
                 /          |          \
            Student       Staff       Visitor
```

## Alternative Concept and Complexity Analysis – composition (`Vehicle` has-a `VehicleType`)

```java
final class VehicleType { final String name; final double rate; }
final class ComposedVehicle {
    final String regNo; final VehicleType type;
    double calculateFee(int minutes) { return ((minutes + 59) / 60) * type.rate; }
}
VehicleType VAN = new VehicleType("Van", 60);   // new type = new data, no new class
```

Output: `Composition: Van fee 130 min = 180.0`.

| Criterion | Inheritance (`Car is-a Vehicle`) | Composition (`Vehicle has-a VehicleType`) |
|---|---|---|
| Add a type that differs only by **rate** | Write a new subclass, recompile | Add one `VehicleType` object, possibly read from a config file at runtime. **No code change.** |
| Add a type with different **behaviour** (flat fee e-bike, time-of-day van) | New subclass overriding `calculateFee` – natural | `VehicleType` must also hold behaviour (a strategy object / lambda), otherwise `if` statements creep back in |
| Extra capability (charging) | `implements Chargeable` – checked by the compiler | flag `canCharge` in the type, checked at runtime |
| Time to compute a fee | O(1): one virtual call (`ratePerHour()`) | O(1): one field read via the `type` reference |
| Space per vehicle object | header + `regNo` (+ category) reference | header + `regNo` + **one extra `type` reference** (4–8 B); the `VehicleType` objects are shared, so O(k) for k types, not O(n) |

Both are O(1) per fee and O(n) space; composition costs one extra reference per vehicle. **Decision:** keep inheritance for types whose *behaviour* differs (EV charging, e-bike flat fee, van peak pricing). Use composition (a shared rate/pricing object) for the *numbers*, so rates can change without new classes. Task 12 combines the two by introducing a `PricingRule`.
