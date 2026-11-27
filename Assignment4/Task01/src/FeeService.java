import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Application logic: validation + payment. Knows nothing about windows or buttons. */
public class FeeService {
    /** Result of a payment attempt, shown by the UI as-is. */
    public record Result(boolean ok, String message, long receiptNo) { }

    /** The bank is behind an interface so tests can use a fake one. */
    public interface BankGateway { boolean confirm(String regNo, BigDecimal amount) throws InterruptedException; }

    private final String url;
    private final BankGateway bank;

    public FeeService(String jdbcUrl, BankGateway bank) throws SQLException {
        this.url = jdbcUrl; this.bank = bank;
        try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS fees(receipt_no IDENTITY PRIMARY KEY, reg_no VARCHAR(9) NOT NULL, amount DECIMAL(10,2) NOT NULL, paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    /** Pure validation - returns an error message or null. */
    public String validate(String regNo, String amountText) {
        if (regNo == null || regNo.isBlank()) return "Register number is required";
        if (!regNo.trim().matches("\\d{9}")) return "Register number must be 9 digits";
        if (amountText == null || amountText.isBlank()) return "Amount is required";
        BigDecimal a;
        try { a = new BigDecimal(amountText.trim()); } catch (NumberFormatException e) { return "Amount must be a number"; }
        if (a.signum() <= 0) return "Amount must be positive";
        if (a.scale() > 2) return "Amount can have at most 2 decimals";
        if (a.compareTo(new BigDecimal("500000")) > 0) return "Amount exceeds Rs 5,00,000 limit";
        return null;
    }

    /** Validates, asks the bank, and records the payment. Slow - must NOT run on the EDT. */
    public Result pay(String regNo, String amountText) {
        String err = validate(regNo, amountText);
        if (err != null) return new Result(false, err, -1);
        BigDecimal amount = new BigDecimal(amountText.trim());
        try {
            if (!bank.confirm(regNo.trim(), amount)) return new Result(false, "Bank declined the payment", -1);
            try (Connection c = DriverManager.getConnection(url);
                 PreparedStatement ps = c.prepareStatement("INSERT INTO fees(reg_no, amount) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, regNo.trim());
                ps.setBigDecimal(2, amount);
                ps.executeUpdate();
                try (ResultSet k = ps.getGeneratedKeys()) { k.next(); return new Result(true, "Paid Rs " + amount + " for " + regNo.trim(), k.getLong(1)); }
            }
        } catch (SQLException e) {
            return new Result(false, "Could not save payment (" + e.getSQLState() + "); you were not charged twice - please retry", -1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(false, "Payment cancelled", -1);
        }
    }

    /** Receipt text for a stored payment. */
    public String receipt(long receiptNo) throws SQLException {
        try (Connection c = DriverManager.getConnection(url);
             PreparedStatement ps = c.prepareStatement("SELECT reg_no, amount, paid_at FROM fees WHERE receipt_no = ?")) {
            ps.setLong(1, receiptNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return "No receipt " + receiptNo;
                return "RECEIPT #" + receiptNo + "  Reg " + rs.getString(1) + "  Rs " + rs.getBigDecimal(2) + "  " + rs.getTimestamp(3).toLocalDateTime().withNano(0);
            }
        }
    }

    public int count(String regNo) throws SQLException {
        try (Connection c = DriverManager.getConnection(url);
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM fees WHERE reg_no = ?")) {
            ps.setString(1, regNo);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }
}
