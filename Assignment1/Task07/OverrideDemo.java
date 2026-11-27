import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Task 07 - overriding calculateFee(), final, and Object-class overrides. */
abstract class Vehicle {
    public static final int MINUTES_PER_HOUR = 60;      // final constant
    private final String regNo;                          // final field: identity never changes
    protected Vehicle(String regNo) { this.regNo = Objects.requireNonNull(regNo).toUpperCase(); }
    public final String getRegNo() { return regNo; }     // final method: no subclass may change identity
    protected abstract double ratePerHour();
    protected final int billableHours(int minutes) {     // final: the rounding rule is fixed for all types
        if (minutes < 0) throw new IllegalArgumentException("negative minutes");
        return (minutes + MINUTES_PER_HOUR - 1) / MINUTES_PER_HOUR;
    }
    public double calculateFee(int minutes) { return billableHours(minutes) * ratePerHour(); }
    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vehicle)) return false;
        return regNo.equals(((Vehicle) o).regNo);
    }
    @Override public int hashCode() { return regNo.hashCode(); }
    @Override public String toString() { return getClass().getSimpleName() + "[" + regNo + "]"; }
}
class TwoWheeler extends Vehicle {
    TwoWheeler(String r) { super(r); }
    @Override protected double ratePerHour() { return 10; }
}
class Car extends Vehicle {
    Car(String r) { super(r); }
    @Override protected double ratePerHour() { return 30; }
}
/** final class: nothing may extend the flat-fee bike and change its rule. */
final class EBike extends Vehicle {
    EBike(String r) { super(r); }
    @Override protected double ratePerHour() { return 0; }
    @Override public double calculateFee(int minutes) { return minutes == 0 ? 0 : 20; } // flat Rs 20
}

public class OverrideDemo {
    // Alternative: one method with a switch on a type code
    static double feeBySwitch(int typeCode, int minutes) {
        int h = (minutes + 59) / 60;
        switch (typeCode) {
            case 0: return h * 10;
            case 1: return h * 30;
            case 2: return minutes == 0 ? 0 : 20;
            case 3: return h * 60;
            case 4: return h * 15;
            case 5: return h * 45;
            case 6: return h * 5;
            case 7: return h * 25;
            default: throw new IllegalArgumentException();
        }
    }

    public static void main(String[] args) {
        Vehicle[] vs = { new TwoWheeler("tn01a1"), new Car("TN02B2"), new EBike("TN09E9") };
        for (Vehicle v : vs) System.out.println(v + " fee for 130 min = Rs " + v.calculateFee(130));

        Set<Vehicle> parked = new HashSet<>();
        parked.add(new Car("TN02B2"));
        parked.add(new Car("tn02b2"));            // same registration typed in lower case
        parked.add(new TwoWheeler("TN01A1"));
        System.out.println("HashSet size after adding TN02B2 twice (different case) + TN01A1: " + parked.size());
        System.out.println("contains(new Car(\"TN02B2\")) = " + parked.contains(new Car("TN02B2")));

        // Timing: virtual dispatch vs switch, 8 types
        int n = 20_000_000;
        Vehicle[] mix = { new TwoWheeler("A"), new Car("B"), new EBike("C") };
        int[] codes = {0, 1, 2};
        double sink = 0;
        for (int r = 0; r < 3; r++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) sink += mix[i % 3].calculateFee(i & 255);
            long t1 = System.nanoTime();
            for (int i = 0; i < n; i++) sink += feeBySwitch(codes[i % 3], i & 255);
            long t2 = System.nanoTime();
            if (r > 0) System.out.printf("round %d: overriding %.2f ns/call | switch %.2f ns/call%n", r, (t1 - t0) / (double) n, (t2 - t1) / (double) n);
        }
        if (sink < 0) System.out.println(sink);
    }
}
