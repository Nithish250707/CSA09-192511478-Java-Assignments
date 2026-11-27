package parking.model;

import java.time.LocalDateTime;

/** NEW: a pricing rule is an object, so new rules do not require editing Vehicle. */
public interface PricingRule {
    double fee(LocalDateTime in, LocalDateTime out);
}
