package parking.model;

import java.time.Duration;
import java.time.LocalDateTime;

public abstract class Vehicle {
    public static final int DAILY_CAP_HOURS = 8;     // a day never costs more than 8 hours
    private final String regNo;

    protected Vehicle(String regNo) {
        if (regNo == null || !regNo.trim().matches("[A-Za-z0-9]{4,12}"))
            throw new IllegalArgumentException("invalid registration number: " + regNo);
        this.regNo = regNo.trim().toUpperCase();
    }

    public final String getRegNo() { return regNo; }
    protected abstract double ratePerHour();
    public abstract String category();

    /** Every started hour is billed in full; each 24 h block is capped at DAILY_CAP_HOURS x rate. */
    public double calculateFee(int minutes) {
        if (minutes < 0) throw new IllegalArgumentException("negative duration: " + minutes);
        int days = minutes / 1440, rest = minutes % 1440;
        int hours = (rest + 59) / 60;
        int billable = days * DAILY_CAP_HOURS + Math.min(hours, DAILY_CAP_HOURS);
        return billable * ratePerHour();
    }

    /** Overload used by the facility: works from the actual entry and exit times. */
    public double calculateFee(LocalDateTime in, LocalDateTime out) {
        return calculateFee((int) Duration.between(in, out).toMinutes());
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof Vehicle && regNo.equals(((Vehicle) o).regNo);
    }
    @Override public int hashCode() { return regNo.hashCode(); }
    @Override public String toString() { return category() + "[" + regNo + "]"; }
}
