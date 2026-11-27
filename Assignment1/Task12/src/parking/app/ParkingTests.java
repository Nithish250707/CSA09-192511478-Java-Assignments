package parking.app;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.Callable;
import parking.model.*;
import parking.service.ParkingLot;
import parking.service.ParkingTicket;

/** Test table: id | description | expected | actual | PASS/FAIL. */
public class ParkingTests {
    static int pass = 0, fail = 0;
    static final LocalDate DAY = LocalDate.of(2026, 11, 27);
    static LocalDateTime at(int h, int m) { return DAY.atTime(h, m); }

    static void test(String id, String what, String expected, Callable<Object> body) {
        String actual;
        try { actual = String.valueOf(body.call()); }
        catch (Exception e) { actual = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        boolean ok = actual.equals(expected);
        if (ok) pass++; else fail++;
        System.out.printf("| %-4s | %-52s | %-48s | %-48s | %s |%n", id, what, expected, actual, ok ? "PASS" : "FAIL");
    }

    public static void main(String[] args) {
        Pass nov = new MonthlyPass(LocalDate.of(2026, 11, 1));
        User visitor = new Visitor("Guest");
        User student = new Student("192511478", "Nithish", nov);
        User staff = new Staff("ST042", "Dr. Rao", nov);

        System.out.println("| ID   | Test                                                 | Expected                                         | Actual                                           | Result |");
        System.out.println("|------|------------------------------------------------------|--------------------------------------------------|--------------------------------------------------|--------|");

        // ---- Normal operation
        ParkingLot lot = new ParkingLot(new int[]{20, 50, 50});
        test("N1", "Car visitor enters first slot", "F0-S0", () -> { ParkingTicket t = lot.enter(new Car("TN10AA1001"), visitor, at(9, 0)); return "F" + t.getFloor() + "-S" + t.getSlot(); });
        test("N2", "Car visitor exits after 130 min", "90.0", () -> lot.exit("TN10AA1001", at(11, 10), 0).getTotal());
        test("N3", "Two-wheeler student w/ pass, 9 h", "0.0", () -> { lot.enter(new TwoWheeler("TN11BB2002"), student, at(8, 0)); return lot.exit("TN11BB2002", at(17, 0), 0).getTotal(); });
        test("N4", "EV visitor 45 min + 15 kWh", "210.0", () -> { lot.enter(new ElectricCar("TN12CC3003"), visitor, at(10, 0)); return lot.exit("TN12CC3003", at(10, 45), 15).getTotal(); });
        test("N5", "Car staff w/ pass, 9 h", "0.0", () -> { lot.enter(new Car("TN13DD4004"), staff, at(9, 0)); return lot.exit("TN13DD4004", at(18, 0), 0).getTotal(); });
        test("N6", "Two-wheeler visitor exactly 60 min (slab edge)", "10.0", () -> { lot.enter(new TwoWheeler("TN14EE5005"), visitor, at(12, 0)); return lot.exit("TN14EE5005", at(13, 0), 0).getTotal(); });
        test("N7", "Car visitor zero minutes", "0.0", () -> { lot.enter(new Car("TN15FF6006"), visitor, at(14, 0)); return lot.exit("TN15FF6006", at(14, 0), 0).getTotal(); });
        test("N8", "EV staff w/ pass, 3 h + 8 kWh (charging billed)", "96.0", () -> { lot.enter(new ElectricCar("TN16GG7007"), staff, at(15, 0)); return lot.exit("TN16GG7007", at(18, 0), 8).getTotal(); });
        test("N9", "Day collection = hand total 406", "406.0", lot::getCollection);

        // ---- Boundary cases
        ParkingLot small = new ParkingLot(new int[]{2, 1});
        test("B1", "Last free slot is (1,0)", "F1-S0", () -> { small.enter(new Car("KA01A0001"), visitor, at(9, 0)); small.enter(new Car("KA01A0002"), visitor, at(9, 0)); ParkingTicket t = small.enter(new Car("KA01A0003"), visitor, at(9, 0)); return "F" + t.getFloor() + "-S" + t.getSlot(); });
        test("B2", "Vehicle after last slot is rejected", "ParkingException: facility full - KA01A0004 not admitted", () -> small.enter(new Car("KA01A0004"), visitor, at(9, 5)));
        test("B3", "Car 61 min = 2 started hours", "60.0", () -> new Car("KA02B0001").calculateFee(61));
        test("B4", "Car 480 min = 8 h = daily cap", "240.0", () -> new Car("KA02B0002").calculateFee(480));
        test("B5", "Car 600 min stays at daily cap", "240.0", () -> new Car("KA02B0003").calculateFee(600));
        test("B6", "Car 1500 min = 1 day + 1 h", "270.0", () -> new Car("KA02B0004").calculateFee(1500));
        test("B7", "Monthly pass expired (Dec 5) -> pays", "90.0", () -> { ParkingLot l = new ParkingLot(new int[]{5}); l.enter(new Car("KA03C0001"), student, LocalDate.of(2026, 12, 5).atTime(9, 0)); return l.exit("KA03C0001", LocalDate.of(2026, 12, 5).atTime(11, 10), 0).getTotal(); });

        // ---- Invalid cases
        test("I1", "Unknown vehicle type TRUCK", "IllegalArgumentException: unknown vehicle type: TRUCK", () -> VehicleFactory.create("TRUCK", "TN99ZZ9999"));
        test("I2", "Duplicate registration (different case)", "ParkingException: duplicate entry: KA01A0001 is already parked", () -> small.enter(new TwoWheeler("ka01a0001"), visitor, at(10, 0)));
        test("I3", "Release invalid slot (5,0)", "false", () -> small.release(5, 0));
        test("I4", "Release slot twice", "true false", () -> { boolean a = small.release(0, 0); return a + " " + small.release(0, 0); });
        test("I5", "Exit time before entry", "ParkingException: exit before entry for KA01A0002", () -> small.exit("KA01A0002", at(8, 0), 0));
        test("I6", "Exit of vehicle never parked", "ParkingException: no active ticket for XX00X0000", () -> small.exit("XX00X0000", at(12, 0), 0));
        test("I7", "Charging requested by a petrol car", "ParkingException: Car[KA01A0002] cannot use a charging slot", () -> small.exit("KA01A0002", at(12, 0), 5));
        test("I8", "Invalid registration format", "IllegalArgumentException: invalid registration number: TN 01", () -> new Car("TN 01"));
        test("I9", "Negative duration to calculateFee", "IllegalArgumentException: negative duration: -5", () -> new Car("KA09X0001").calculateFee(-5));

        System.out.println();
        System.out.println("Passed " + pass + " / " + (pass + fail));
    }
}
