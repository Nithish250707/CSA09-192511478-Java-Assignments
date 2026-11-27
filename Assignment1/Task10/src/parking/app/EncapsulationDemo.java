package parking.app;

import parking.model.Slot;
import parking.model.SlotMap;
import parking.model.Stay;
import parking.service.PublicStay;

public class EncapsulationDemo {
    static void check(String label, Runnable r) {
        try { r.run(); System.out.println(label + " -> accepted"); }
        catch (RuntimeException e) { System.out.println(label + " -> rejected: " + e.getMessage()); }
    }

    public static void main(String[] args) {
        SlotMap map = new SlotMap(new int[]{2, 1});
        Slot a = map.park("TN01AB1111");
        System.out.println("Parked at " + a + ", free? " + a.isFree());
        System.out.println("leave(0,0) = " + map.leave(0, 0) + ", leave(0,0) again = " + map.leave(0, 0)
                + ", leave(9,9) = " + map.leave(9, 9));

        Stay stay = new Stay();
        check("setMinutes(130)", () -> stay.setMinutes(130));
        check("setMinutes(-15)", () -> stay.setMinutes(-15));
        check("setMinutes(99999)", () -> stay.setMinutes(99_999));
        check("new Slot(7, 0, 5, 100)", () -> new Slot(7, 0, 5, 100));
        System.out.println("stay.getMinutes() still = " + stay.getMinutes());

        PublicStay p = new PublicStay();
        p.minutes = -15;                                    // nothing stops this
        System.out.println("PublicStay.minutes = " + p.minutes + "  (invalid state stored silently)");

        // Wrapper classes and autoboxing
        Integer s1 = 100, s2 = 100, b1 = 1000, b2 = 1000;
        System.out.println("Integer 100 == 100   : " + (s1 == s2) + "  (cached -128..127)");
        System.out.println("Integer 1000 == 1000 : " + (b1 == b2) + "  (different objects!)");
        System.out.println("Integer 1000 equals  : " + b1.equals(b2));
        Integer missingSlot = null;
        try { int x = missingSlot; System.out.println(x); }
        catch (NullPointerException e) { System.out.println("Unboxing null Integer -> NullPointerException"); }

        // Cost of validation per update
        int n = 50_000_000; long sink = 0;
        for (int r = 0; r < 3; r++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) { stay.setMinutes(i & 1023); sink += stay.getMinutes(); }
            long t1 = System.nanoTime();
            for (int i = 0; i < n; i++) { p.minutes = i & 1023; sink += p.minutes; }
            long t2 = System.nanoTime();
            if (r > 0) System.out.printf("round %d: validated setter %.2f ns/update | public field %.2f ns/update%n",
                    r, (t1 - t0) / (double) n, (t2 - t1) / (double) n);
        }
        if (sink < 0) System.out.println(sink);
    }
}
