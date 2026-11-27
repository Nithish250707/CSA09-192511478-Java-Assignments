package parking.model;

import java.time.LocalDateTime;

/** NEW category: double the car rate for hours starting 09:00-16:59, car rate otherwise. */
public final class DeliveryVan extends Vehicle {
    private static final double CAR_RATE = 30;
    private static final PricingRule RULE = new PeakHourRule(CAR_RATE, 2.0, 9, 17);
    public DeliveryVan(String regNo) { super(regNo); }
    @Override protected double ratePerHour() { return CAR_RATE; }
    @Override public String category() { return "DeliveryVan"; }
    @Override public double calculateFee(LocalDateTime in, LocalDateTime out) { return RULE.fee(in, out); }
}
