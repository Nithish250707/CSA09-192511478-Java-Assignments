/**
 * Task 03 - fee computation with slabs: first hour, each additional started hour,
 * and a daily maximum per started 24-hour block.
 */
public class SlabFee {

    enum Type { TWO_WHEELER, CAR, EV }

    /** Returns {firstHour, additionalHour, dailyMax} in rupees for a type. */
    static int[] tariff(Type t) {
        switch (t) {
            case TWO_WHEELER: return new int[]{10, 10, 80};
            case CAR:         return new int[]{30, 30, 240};
            case EV:          return new int[]{30, 30, 240};
            default:          throw new IllegalArgumentException("Unknown type " + t);
        }
    }

    static int fee(Type t, int minutes) {
        if (minutes < 0) throw new IllegalArgumentException("negative duration");
        if (minutes == 0) return 0;                      // nothing to bill, stop early
        int[] tr = tariff(t);
        int fullDays = minutes / (24 * 60);
        int rest = minutes % (24 * 60);
        int total = fullDays * tr[2];                    // each complete day at the daily maximum
        if (rest == 0) return total;
        int hours = (rest + 59) / 60;                    // started hours in the last part-day
        int part;
        if (hours == 1) part = tr[0];
        else part = tr[0] + (hours - 1) * tr[1];
        if (part > tr[2]) part = tr[2];                  // daily maximum cap
        return total + part;
    }

    public static void main(String[] args) {
        int[] tests = {0, 1, 60, 61, 130, 480, 600, 1440, 1500};
        System.out.printf("%-8s %-12s %-6s%n", "minutes", "TWO_WHEELER", "CAR");
        for (int m : tests)
            System.out.printf("%-8d %-12d %-6d%n", m, fee(Type.TWO_WHEELER, m), fee(Type.CAR, m));
    }
}
