import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.EOFException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Task A1 - supporting experiment for the record-layout design (the design itself is pseudocode in answer.md):
 * writes the same 8,000 passes as (a) delimited text, (b) DataOutputStream binary, (c) fixed-length
 * RandomAccessFile records, then compares file size and the time to find a pass by ID.
 */
public class FixedLengthDemo {
    static final int N = 8_000;
    // fixed-length layout (bytes): passId 4 (int) | regNo 9 | name 30 | route 2 (short) | stop 20 | validity 8 (long epochDay) | paise 8 (long) = 81
    static final int REC = 4 + 9 + 30 + 2 + 20 + 8 + 8;

    static String name(int i) { return i % 50 == 0 ? "Kumar, R. \"Ravi\"" : "Student " + i; }   // some names contain the delimiter
    static String esc(String s) { return s.contains(",") || s.contains("\"") ? "\"" + s.replace("\"", "\"\"") + "\"" : s; }
    static byte[] fixed(String s, int len) { byte[] out = new byte[len]; byte[] b = s.getBytes(StandardCharsets.UTF_8); System.arraycopy(b, 0, out, 0, Math.min(len, b.length)); return out; }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("data"); Files.createDirectories(dir);
        Path txt = dir.resolve("passes.csv"), bin = dir.resolve("passes.dat"), raf = dir.resolve("passes.raf");
        try (BufferedWriter w = new BufferedWriter(new FileWriter(txt.toFile()));
             DataOutputStream d = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(bin.toFile())));
             RandomAccessFile r = new RandomAccessFile(raf.toFile(), "rw")) {
            r.setLength(0);
            for (int i = 0; i < N; i++) {
                int id = 100000 + i; String reg = String.valueOf(192500000 + i); short route = (short) (1 + i % 40);
                String stop = "Stop-" + (i % 120); long day = 20_454 + i % 365; long paise = 450_000 + (i % 7) * 10_000;
                w.write(id + "," + reg + "," + esc(name(i)) + "," + route + "," + stop + "," + java.time.LocalDate.ofEpochDay(day) + "," + paise / 100 + "." + String.format("%02d", paise % 100));
                w.newLine();
                d.writeInt(id); d.writeUTF(reg); d.writeUTF(name(i)); d.writeShort(route); d.writeUTF(stop); d.writeLong(day); d.writeLong(paise);
                r.writeInt(id); r.write(fixed(reg, 9)); r.write(fixed(name(i), 30)); r.writeShort(route); r.write(fixed(stop, 20)); r.writeLong(day); r.writeLong(paise);
            }
        }
        System.out.printf("File sizes for %d passes: text %d B, DataOutputStream %d B, fixed-length RAF %d B (record = %d B)%n",
                N, Files.size(txt), Files.size(bin), Files.size(raf), REC);
        long usedBytes = 0;
        try (BufferedReader br = new BufferedReader(new FileReader(txt.toFile()))) { String l; while ((l = br.readLine()) != null) usedBytes += l.length() + 1; }
        System.out.printf("Padding wasted in RAF: %.1f%% of the file%n", 100.0 * (Files.size(raf) - usedBytes) / Files.size(raf));

        int[] targets = {100000, 104000, 107999};
        for (int rep = 0; rep < 3; rep++) {
            for (int target : targets) {
                long t0 = System.nanoTime(); String found = null;
                try (BufferedReader br = new BufferedReader(new FileReader(txt.toFile()))) {
                    String l; while ((l = br.readLine()) != null) if (l.startsWith(target + ",")) { found = l; break; }
                }
                long t1 = System.nanoTime(); int foundBin = -1;
                try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(bin.toFile())))) {
                    while (true) { int id = in.readInt(); in.readUTF(); in.readUTF(); in.readShort(); in.readUTF(); in.readLong(); in.readLong(); if (id == target) { foundBin = id; break; } }
                } catch (EOFException e) { }
                long t2 = System.nanoTime(); int foundRaf;
                try (RandomAccessFile r = new RandomAccessFile(raf.toFile(), "r")) {
                    r.seek((long) (target - 100000) * REC);              // record i at i x recordSize
                    foundRaf = r.readInt();
                }
                long t3 = System.nanoTime();
                if (rep == 2) System.out.printf("find %d: text scan %7.1f us | binary scan %7.1f us | RAF seek %5.1f us  (found %s / %d / %d)%n",
                        target, (t1 - t0) / 1e3, (t2 - t1) / 1e3, (t3 - t2) / 1e3, found != null, foundBin, foundRaf);
            }
        }
    }
}
