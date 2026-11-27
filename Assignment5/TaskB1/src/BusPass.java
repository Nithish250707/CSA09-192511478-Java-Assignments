import java.math.BigDecimal;
import java.time.LocalDate;

public record BusPass(int passId, String regNo, String name, int route, String stop, LocalDate validUntil, BigDecimal amount) { }
