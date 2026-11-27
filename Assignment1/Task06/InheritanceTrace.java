/** Task 06 - inheritance hierarchy with a traced constructor execution order. */
abstract class Vehicle {
    private final String regNo;
    protected final String category;
    static { System.out.println("1. static init: Vehicle class loaded"); }
    { System.out.println("3. instance init block: Vehicle"); }
    protected Vehicle(String regNo, String category) {
        System.out.println("4. Vehicle(String,String) constructor body, regNo=" + regNo);
        this.regNo = regNo; this.category = category;
    }
    public String getRegNo() { return regNo; }
    protected abstract double ratePerHour();
    public double calculateFee(int minutes) { return ((minutes + 59) / 60) * ratePerHour(); }
    public String describe() { return category + " " + regNo + " @ Rs " + ratePerHour() + "/h"; }
}

class Car extends Vehicle {
    static { System.out.println("1b. static init: Car class loaded"); }
    { System.out.println("5. instance init block: Car"); }
    Car(String regNo) { this(regNo, "Car"); System.out.println("6b. Car(String) body (after chaining)"); }
    protected Car(String regNo, String category) {
        super(regNo, category);                  // must be the first statement
        System.out.println("6. Car(String,String) constructor body");
    }
    @Override protected double ratePerHour() { return 30; }
}

class ElectricCar extends Car {
    private final int batteryKWh;
    static { System.out.println("1c. static init: ElectricCar class loaded"); }
    { System.out.println("7. instance init block: ElectricCar"); }
    ElectricCar(String regNo, int batteryKWh) {
        super(regNo, "ElectricCar");
        System.out.println("8. ElectricCar constructor body, battery=" + batteryKWh);
        this.batteryKWh = batteryKWh;
    }
    double chargingFee(int kWh) { return kWh * 12; }
    @Override public String describe() { return super.describe() + " + Rs 12/kWh (battery " + batteryKWh + " kWh)"; }
}

class TwoWheeler extends Vehicle {
    TwoWheeler(String regNo) { super(regNo, "TwoWheeler"); }
    @Override protected double ratePerHour() { return 10; }
}

/** Composition alternative: one Vehicle class that HAS-A VehicleType. */
final class VehicleType {
    final String name; final double rate;
    VehicleType(String name, double rate) { this.name = name; this.rate = rate; }
}
final class ComposedVehicle {
    final String regNo; final VehicleType type;
    ComposedVehicle(String regNo, VehicleType type) { this.regNo = regNo; this.type = type; }
    double calculateFee(int minutes) { return ((minutes + 59) / 60) * type.rate; }
}

public class InheritanceTrace {
    public static void main(String[] args) {
        System.out.println("2. main: about to call new ElectricCar(...)");
        ElectricCar ev = new ElectricCar("TN03C3", 40);
        System.out.println("--- object ready: " + ev.describe());
        System.out.println();
        System.out.println("new Car(\"TN02B2\") (constructor chaining inside Car):");
        Car c = new Car("TN02B2");
        System.out.println("--- " + c.describe());
        System.out.println("Fee 130 min: EV " + ev.calculateFee(130) + ", Car " + c.calculateFee(130)
                + ", TwoWheeler " + new TwoWheeler("TN01A1").calculateFee(130));
        System.out.println();
        VehicleType VAN = new VehicleType("Van", 60);              // a new type = new data, no new class
        ComposedVehicle v = new ComposedVehicle("TN05V5", VAN);
        System.out.println("Composition: " + v.type.name + " fee 130 min = " + v.calculateFee(130));
    }
}
