package parking.model;

import java.time.LocalDate;

public abstract class User {
    private final String id, name;
    protected final Pass pass;
    protected User(String id, String name, Pass pass) { this.id = id; this.name = name; this.pass = pass; }
    public String getId() { return id; }
    public String getName() { return name; }
    /** True if parking (not charging) is free on this date. */
    public boolean isFeeExempt(LocalDate date) { return pass != null && pass.isValidOn(date); }
}
