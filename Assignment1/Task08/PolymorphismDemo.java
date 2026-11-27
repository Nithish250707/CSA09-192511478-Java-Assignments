import java.time.Duration;
import java.time.LocalTime;

/** Task 08 - compile-time polymorphism (overloading) and a dispatch-vs-instanceof comparison.
 *  Uses the Vehicle hierarchy from FeeDemo.java unchanged. */
public class PolymorphismDemo {

    static class FeeMeter {
        double calculateFee(Vehicle v, int minutes) {                       // (1) minutes
            System.out.println("  -> overload (Vehicle, int) selected");
            return v.calculateFee(minutes);
        }
        double calculateFee(Vehicle v, LocalTime in, LocalTime out) {       // (2) clock times
            System.out.println("  -> overload (Vehicle, LocalTime, LocalTime) selected");
            return calculateFee(v, (int) Duration.between(in, out).toMinutes());
        }
        double calculateFee(Vehicle v, long millis) {                        // (3) widening target
            System.out.println("  -> overload (Vehicle, long) selected");
            return calculateFee(v, (int) (millis / 60000));
        }
    }

    // Alternative: instanceof chain instead of dynamic dispatch
    static double feeByInstanceof(Vehicle v, int minutes) {
        int h = (minutes + 59) / 60;
        if (v instanceof ElectricCar) return h * 30.0;    // most specific first!
        else if (v instanceof Car) return h * 30.0;
        else if (v instanceof TwoWheeler) return h * 10.0;
        throw new IllegalArgumentException("unknown type " + v.getClass());
    }

    public static void main(String[] args) {
        FeeMeter m = new FeeMeter();
        Vehicle v = new ElectricCar("TN03C3");     // declared type Vehicle, actual type ElectricCar
        System.out.println("calculateFee(v, 130):");
        System.out.println("  fee = " + m.calculateFee(v, 130));
        System.out.println("calculateFee(v, 09:00, 11:10):");
        System.out.println("  fee = " + m.calculateFee(v, LocalTime.of(9, 0), LocalTime.of(11, 10)));
        System.out.println("calculateFee(v, 7_800_000L):");
        System.out.println("  fee = " + m.calculateFee(v, 7_800_000L));
        short s = 130;
        System.out.println("calculateFee(v, (short)130)  [short widens to int, the closest match]:");
        System.out.println("  fee = " + m.calculateFee(v, s));

        System.out.println();
        System.out.println("Dynamic dispatch trace: declared type = " + "Vehicle"
                + ", actual object = " + v.getClass().getSimpleName()
                + ", ratePerHour() executed from = Car (inherited by ElectricCar)");

        Vehicle[] mix = { new TwoWheeler("A"), new Car("B"), new ElectricCar("C") };
        int n = 20_000_000; double sink = 0;
        for (int r = 0; r < 3; r++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) sink += mix[i % 3].calculateFee(i & 255);
            long t1 = System.nanoTime();
            for (int i = 0; i < n; i++) sink += feeByInstanceof(mix[i % 3], i & 255);
            long t2 = System.nanoTime();
            if (r > 0) System.out.printf("round %d: dynamic dispatch %.2f ns/call | instanceof chain (k=3) %.2f ns/call%n",
                    r, (t1 - t0) / (double) n, (t2 - t1) / (double) n);
        }
        if (sink < 0) System.out.println(sink);
    }
}
