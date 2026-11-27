package parking.model;

import java.time.LocalDate;

public class MonthlyPass implements Pass {
    private final LocalDate from, to;
    public MonthlyPass(LocalDate from) { this.from = from; this.to = from.plusMonths(1).minusDays(1); }
    @Override public boolean isValidOn(LocalDate d) { return !d.isBefore(from) && !d.isAfter(to); }
    @Override public String toString() { return "MonthlyPass[" + from + ".." + to + "]"; }
}
