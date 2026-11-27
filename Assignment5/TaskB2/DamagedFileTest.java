import java.nio.file.Path;

/** Task B2 - the B1 file store against a deliberately damaged pass file. */
public class DamagedFileTest {
    public static void main(String[] args) throws Exception {
        BusPassFileStore s = new BusPassFileStore(Path.of("damaged_passes.csv"));
        System.out.println("listByRoute(2) -> " + s.listByRoute(2).stream().map(p -> p.passId() + " " + p.name()).toList());
        System.out.println("find(100008)   -> " + s.find(100008).map(p -> "found, amount " + p.amount()).orElse("not found"));
        System.out.println("find(100003)   -> " + s.find(100003).map(p -> "found").orElse("not found (damaged)"));
        System.out.println("Problems reported:");
        s.problems().stream().distinct().forEach(p -> System.out.println("  " + p));
    }
}
