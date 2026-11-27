package parking.model;

import java.time.LocalDateTime;

/** NEW category: e-bikes pay a flat Rs 20 per visit. */
public final class EBike extends Vehicle {
    private static final PricingRule RULE = new FlatFeeRule(20);
    public EBike(String regNo) { super(regNo); }
    @Override protected double ratePerHour() { return 0; }
    @Override public String category() { return "EBike"; }
    @Override public double calculateFee(int minutes) {
        LocalDateTime t = LocalDateTime.of(2000, 1, 1, 0, 0);
        return RULE.fee(t, t.plusMinutes(minutes));
    }
    @Override public double calculateFee(LocalDateTime in, LocalDateTime out) { return RULE.fee(in, out); }
}
