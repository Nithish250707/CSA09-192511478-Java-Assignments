package parking.model;

import java.time.LocalDateTime;

/** NEW: one flat amount for any non-zero stay. */
public class FlatFeeRule implements PricingRule {
    private final double amount;
    public FlatFeeRule(double amount) { this.amount = amount; }
    @Override public double fee(LocalDateTime in, LocalDateTime out) {
        if (out.isBefore(in)) throw new IllegalArgumentException("negative duration");
        return out.equals(in) ? 0 : amount;
    }
}
