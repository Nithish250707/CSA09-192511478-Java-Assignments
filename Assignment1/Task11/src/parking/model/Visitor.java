package parking.model;

import java.time.LocalDate;

/** Visitors always pay the full fee. */
public class Visitor extends User {
    public Visitor(String name) { super("VIS", name, null); }
    @Override public boolean isFeeExempt(LocalDate date) { return false; }
}
