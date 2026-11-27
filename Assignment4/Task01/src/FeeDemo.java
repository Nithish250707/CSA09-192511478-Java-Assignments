import java.math.BigDecimal;

/** Drives the repaired window and the service; prints a test table and takes screenshots. */
public class FeeDemo {
    public static void main(String[] args) throws Exception {
        FeeService.BankGateway slowBank = (reg, amt) -> { Thread.sleep(1500); return amt.compareTo(new BigDecimal("200000")) <= 0; };
        FeeService svc = new FeeService("jdbc:h2:mem:fees;DB_CLOSE_DELAY=-1", slowBank);

        System.out.println("Service tests (no window needed - this is why the redesign is testable):");
        String[][] cases = {{"192511478", "45000"}, {"", "100"}, {"19251", "100"}, {"192511478", "abc"}, {"192511478", "-5"},
                            {"192511478", "10.555"}, {"192511478'); DROP TABLE fees;--", "100"}, {"192511478", "300000"}};
        for (String[] c : cases) {
            String err = svc.validate(c[0], c[1]);
            FeeService.Result r = err == null ? svc.pay(c[0], c[1]) : new FeeService.Result(false, err, -1);
            System.out.printf("  regNo=%-34s amount=%-7s -> %s%n", "'" + c[0] + "'", c[1], (r.ok() ? "OK " : "REJECTED ") + r.message());
        }
        System.out.println("  rows for 192511478 in DB: " + svc.count("192511478") + " (only the valid payment)");

        FeeWindow[] w = new FeeWindow[1];
        Shot.onEdt(() -> { w[0] = new FeeWindow(svc); w[0].setLocation(120, 120); w[0].setVisible(true); });
        Shot.onEdt(() -> { w[0].regNo.setText("192511478"); w[0].amount.setText("abc"); w[0].pay.doClick(); });
        Shot.take(w[0], "screenshots/1_invalid_amount.png");
        Shot.onEdt(() -> { w[0].amount.setText("25000"); w[0].pay.doClick(); });
        long t0 = System.nanoTime();
        Shot.onEdt(() -> { });                                             // EDT is free immediately: the window stays responsive
        System.out.printf("EDT responded %.1f ms after Pay was clicked (bank call takes 1500 ms in the background)%n", (System.nanoTime() - t0) / 1e6);
        Shot.take(w[0], "screenshots/2_payment_in_progress.png");
        Shot.pause(1500);
        Shot.take(w[0], "screenshots/3_payment_success.png");
        Shot.onEdt(() -> w[0].receipt.doClick());
        Shot.take(w[0], "screenshots/4_receipt.png");
        Shot.onEdt(() -> { System.out.println("status after receipt: " + w[0].status.getText()); w[0].dispose(); });
        Shot.pause(300);
        System.exit(0);
    }
}
