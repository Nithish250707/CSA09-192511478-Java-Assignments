import java.time.LocalDate;

/** Task 09 - abstract class for WHAT a vehicle is, interfaces for capabilities. */
interface Chargeable {
    double RATE_PER_KWH = 12;                                  // implicitly public static final
    double chargingFee(int kWh);
    default String chargingReceipt(int kWh) {                  // default method: shared behaviour
        return kWh + " kWh x Rs " + RATE_PER_KWH + " = Rs " + chargingFee(kWh);
    }
    static boolean isValidReading(int kWh) { return kWh >= 0 && kWh <= 200; }   // static helper
}

interface Payable {
    double amountDue(double baseFee, LocalDate date);
}

interface Pass {
    boolean isValidOn(LocalDate date);
}

abstract class Vehicle {
    private final String regNo;                                // state - impossible in an interface
    protected Vehicle(String regNo) {                          // constructor - impossible in an interface
        if (regNo == null || regNo.isBlank()) throw new IllegalArgumentException("regNo");
        this.regNo = regNo;
    }
    public String getRegNo() { return regNo; }
    protected abstract double ratePerHour();                   // the HOW is left to subclasses
    public double calculateFee(int minutes) { return ((minutes + 59) / 60) * ratePerHour(); }
}

class Car extends Vehicle {
    Car(String r) { super(r); }
    @Override protected double ratePerHour() { return 30; }
}

/** One class, several behaviours: is-a Car, can-do Chargeable. */
class ElectricCar extends Car implements Chargeable {
    ElectricCar(String r) { super(r); }
    @Override public double chargingFee(int kWh) {
        if (!Chargeable.isValidReading(kWh)) throw new IllegalArgumentException("bad meter reading " + kWh);
        return kWh * RATE_PER_KWH;
    }
}

class MonthlyPass implements Pass {
    private final LocalDate from, to;
    MonthlyPass(LocalDate from) { this.from = from; this.to = from.plusMonths(1).minusDays(1); }
    @Override public boolean isValidOn(LocalDate d) { return !d.isBefore(from) && !d.isAfter(to); }
}

abstract class User implements Payable {
    protected final String name; protected final Pass pass;
    User(String name, Pass pass) { this.name = name; this.pass = pass; }
}
class Student extends User {
    Student(String n, Pass p) { super(n, p); }
    @Override public double amountDue(double fee, LocalDate d) { return pass != null && pass.isValidOn(d) ? 0 : fee; }
}
class Visitor extends User {
    Visitor(String n) { super(n, null); }
    @Override public double amountDue(double fee, LocalDate d) { return fee; }
}

public class AbstractionDemo {
    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 11, 27);
        Vehicle ev = new ElectricCar("TN03C3");
        double parking = ev.calculateFee(130);
        double charging = 0;
        if (ev instanceof Chargeable c) {                 // charging is billed separately
            System.out.println("Charging: " + c.chargingReceipt(10));
            charging = c.chargingFee(10);
        }
        Payable student = new Student("Arun", new MonthlyPass(LocalDate.of(2026, 11, 1)));
        Payable visitor = new Visitor("Guest");
        System.out.println("EV, 130 min: parking Rs " + parking + ", charging Rs " + charging);
        System.out.println("Student with valid monthly pass pays Rs " + (student.amountDue(parking, today) + charging));
        System.out.println("Student on 2026-12-05 (pass expired) pays Rs " + (student.amountDue(parking, LocalDate.of(2026, 12, 5)) + charging));
        System.out.println("Visitor pays Rs " + (visitor.amountDue(parking, today) + charging));
        try { ((Chargeable) ev).chargingFee(-5); }
        catch (IllegalArgumentException e) { System.out.println("Rejected: " + e.getMessage()); }
        // new Vehicle("X");  // compile error: Vehicle is abstract; cannot be instantiated
    }
}
