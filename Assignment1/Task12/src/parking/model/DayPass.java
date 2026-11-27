package parking.model;

import java.time.LocalDate;

/** NEW: a visitor's one-day pass. */
public class DayPass implements Pass {
    public static final double PRICE = 100;
    private final LocalDate day;
    public DayPass(LocalDate day) { this.day = day; }
    @Override public boolean isValidOn(LocalDate d) { return day.equals(d); }
    @Override public String toString() { return "DayPass[" + day + "]"; }
}
