import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Task A1 text design, implemented: 7 fields, RFC-4180 quoting, damaged lines skipped and counted. */
public class BusPassFileStore {
    static final String HEADER = "pass_id,reg_no,name,route,stop,valid_until,amount";
    private final Path file;
    private final List<String> problems = new ArrayList<>();
    public BusPassFileStore(Path file) { this.file = file; }
    public List<String> problems() { return problems; }

    static String quote(String s) { return (s.contains(",") || s.contains("\"") || s.contains("\n")) ? "\"" + s.replace("\"", "\"\"") + "\"" : s; }

    /** Splits one CSV line honouring quotes; returns null if quotes are unbalanced. */
    static List<String> parse(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder(); boolean inQ = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQ) {
                if (c == '"') { if (i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; } else inQ = false; }
                else cur.append(c);
            } else if (c == '"') inQ = true;
            else if (c == ',') { out.add(cur.toString()); cur.setLength(0); }
            else cur.append(c);
        }
        if (inQ) return null;
        out.add(cur.toString());
        return out;
    }

    /** Converts fields to a pass, or returns null (and records why) for a damaged line. */
    BusPass toPass(String line, int lineNo) {
        List<String> f = parse(line);
        if (f == null) { problems.add("line " + lineNo + ": unbalanced quote"); return null; }
        if (f.size() != 7) { problems.add("line " + lineNo + ": expected 7 fields, found " + f.size() + " -> '" + line + "'"); return null; }
        try {
            return new BusPass(Integer.parseInt(f.get(0).trim()), f.get(1), f.get(2), Integer.parseInt(f.get(3).trim()), f.get(4),
                    LocalDate.parse(f.get(5).trim()), new BigDecimal(f.get(6).trim()));
        } catch (RuntimeException e) {
            problems.add("line " + lineNo + ": " + e.getClass().getSimpleName() + " -> '" + line + "'");
            return null;
        }
    }

    public void add(BusPass p) throws IOException {
        boolean fresh = !Files.exists(file) || Files.size(file) == 0;
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            if (fresh) { w.write(HEADER); w.newLine(); }
            w.write(String.join(",", String.valueOf(p.passId()), p.regNo(), quote(p.name()), String.valueOf(p.route()), quote(p.stop()),
                    p.validUntil().toString(), p.amount().toPlainString()));
            w.newLine();
        }
    }

    public Optional<BusPass> find(int passId) throws IOException {
        if (!Files.exists(file)) { problems.add("file missing: " + file); return Optional.empty(); }
        try (BufferedReader r = Files.newBufferedReader(file)) {
            String line; int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                if (n == 1 && line.equals(HEADER)) continue;
                if (line.isBlank()) { problems.add("line " + n + ": empty"); continue; }
                BusPass p = toPass(line, n);
                if (p != null && p.passId() == passId) return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public List<BusPass> listByRoute(int route) throws IOException {
        List<BusPass> out = new ArrayList<>();
        if (!Files.exists(file)) { problems.add("file missing: " + file); return out; }
        try (BufferedReader r = Files.newBufferedReader(file)) {
            String line; int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                if (n == 1 && line.equals(HEADER)) continue;
                if (line.isBlank()) { problems.add("line " + n + ": empty"); continue; }
                BusPass p = toPass(line, n);
                if (p != null && p.route() == route) out.add(p);
            }
        }
        return out;
    }
}
