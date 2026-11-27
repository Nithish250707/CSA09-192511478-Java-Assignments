package parking.model;

import java.time.LocalDateTime;

/** NEW: each started hour is billed at baseRate, or baseRate x multiplier if the hour starts in [peakFrom, peakTo). */
public class PeakHourRule implements PricingRule {
    private final double baseRate, multiplier;
    private final int peakFrom, peakTo;
    public PeakHourRule(double baseRate, double multiplier, int peakFrom, int peakTo) {
        this.baseRate = baseRate; this.multiplier = multiplier; this.peakFrom = peakFrom; this.peakTo = peakTo;
    }
    @Override public double fee(LocalDateTime in, LocalDateTime out) {
        if (out.isBefore(in)) throw new IllegalArgumentException("negative duration");
        double total = 0;
        for (LocalDateTime h = in; h.isBefore(out); h = h.plusHours(1)) {
            int hour = h.getHour();
            boolean peak = hour >= peakFrom && hour < peakTo;
            total += peak ? baseRate * multiplier : baseRate;
        }
        return total;
    }
}
