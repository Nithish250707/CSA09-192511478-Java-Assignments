package parking.app;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.Callable;
import parking.model.*;
import parking.service.ParkingLot;
import parking.service.ParkingTicket;
import parking.service.PassCounter;

/** Tests for the Day-4 changed requirements. */
public class ChangeTests {
    static int pass = 0, fail = 0;
    static final LocalDate DAY = LocalDate.of(2026, 11, 27);
    static LocalDateTime at(int h, int m) { return DAY.atTime(h, m); }

    static void test(String id, String what, String expected, Callable<Object> body) {
        String actual;
        try { actual = String.valueOf(body.call()); }
        catch (Exception e) { actual = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        boolean ok = actual.equals(expected);
        if (ok) pass++; else fail++;
        System.out.printf("| %-4s | %-50s | %-40s | %-40s | %s |%n", id, what, expected, actual, ok ? "PASS" : "FAIL");
    }

    public static void main(String[] args) {
        int[] fiveFloors = {40, 60, 80, 100, 120};
        ParkingLot lot = new ParkingLot(fiveFloors);
        PassCounter counter = new PassCounter();
        User visitor = new Visitor("Guest");
        System.out.println("| ID   | Test                                               | Expected                                 | Actual                                   | Result |");
        System.out.println("|------|----------------------------------------------------|------------------------------------------|------------------------------------------|--------|");
        test("C1", "5 floors, different sizes: capacity", "400", lot::capacity);
        test("C2", "E-bike 130 min -> flat fee", "20.0", () -> { lot.enter(VehicleFactory.create("EBIKE", "TN20EB0001"), visitor, at(9, 0)); return lot.exit("TN20EB0001", at(11, 10), 0).getTotal(); });
        test("C3", "E-bike 10 h -> still flat fee", "20.0", () -> new EBike("TN20EB0002").calculateFee(at(8, 0), at(18, 0)));
        test("C4", "E-bike 0 min -> 0", "0.0", () -> new EBike("TN20EB0003").calculateFee(0));
        test("C5", "Van 08:00-10:00 (1 off-peak + 1 peak)", "90.0", () -> { lot.enter(VehicleFactory.create("VAN", "TN21DV0001"), visitor, at(8, 0)); return lot.exit("TN21DV0001", at(10, 0), 0).getTotal(); });
        test("C6", "Van 09:00-17:00 all peak (8 x 60)", "480.0", () -> new DeliveryVan("TN21DV0002").calculateFee(at(9, 0), at(17, 0)));
        test("C7", "Van 16:30-18:00 (peak hr + off-peak hr)", "90.0", () -> new DeliveryVan("TN21DV0003").calculateFee(at(16, 30), at(18, 0)));
        test("C8", "Van 18:00-19:00 off-peak = car rate", "30.0", () -> new DeliveryVan("TN21DV0004").calculateFee(at(18, 0), at(19, 0)));
        test("C9", "Visitor buys day pass, car 3 h same day", "0.0", () -> { DayPass p = counter.sell(DAY); lot.enter(new Car("TN22VP0001"), new Visitor("Asha", p), at(10, 0)); return lot.exit("TN22VP0001", at(13, 0), 0).getTotal(); });
        test("C10", "Day pass used next day -> pays", "90.0", () -> { DayPass p = new DayPass(DAY); lot.enter(new Car("TN22VP0002"), new Visitor("Asha", p), DAY.plusDays(1).atTime(10, 0)); return lot.exit("TN22VP0002", DAY.plusDays(1).atTime(12, 30), 0).getTotal(); });
        test("C11", "Pass sales recorded", "1 sold, Rs 100.0", () -> counter.getSold() + " sold, Rs " + counter.getSales());
        test("C12", "Old EV fee unchanged (130 min + 10 kWh)", "210.0", () -> { lot.enter(new ElectricCar("TN23EV0001"), visitor, at(9, 0)); return lot.exit("TN23EV0001", at(11, 10), 10).getTotal(); });
        test("C13", "Van in last slot of 5-floor lot", "F4-S119", () -> {
            ParkingLot full = new ParkingLot(fiveFloors);
            for (int i = 0; i < 399; i++) full.enter(new Car(String.format("KA%07d", i)), visitor, at(8, 0));
            ParkingTicket t = full.enter(new DeliveryVan("TN24DV0001"), visitor, at(8, 30));
            return "F" + t.getFloor() + "-S" + t.getSlot();
        });
        test("C14", "Unknown type still rejected", "IllegalArgumentException: unknown vehicle type: BUS", () -> VehicleFactory.create("BUS", "TN25BS0001"));
        test("C15", "E-bike cannot charge (not Chargeable)", "ParkingException: EBike[TN26EB0001] cannot use a charging slot", () -> { lot.enter(new EBike("TN26EB0001"), visitor, at(9, 0)); return lot.exit("TN26EB0001", at(10, 0), 3); });
        System.out.println();
        System.out.println("Passed " + pass + " / " + (pass + fail));
        System.out.println("Parking collection Rs " + lot.getCollection() + " + day-pass sales Rs " + counter.getSales());
    }
}
