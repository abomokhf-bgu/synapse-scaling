import java.io.*;
import java.nio.file.*;
import java.util.*;

public class ScalingReport {
    record Run(int workers, double seconds, long batches, long tasks) {
        Run {
            if (workers < 1 || !Double.isFinite(seconds) || seconds <= 0 || batches < 1 || tasks < batches)
                throw new IllegalArgumentException("Invalid worker count, timing or task counts");
        }

        double speedup(Run baseline) { return baseline.seconds / seconds; }
        double efficiency(Run baseline) { return speedup(baseline) / workers; }
    }

    static List<Run> readRuns(BufferedReader in) throws IOException {
        if (!"workers,median_seconds,batches,tasks".equals(in.readLine()))
            throw new IllegalArgumentException("Expected workers,median_seconds,batches,tasks");
        var runs = new TreeMap<Integer, Run>();
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isBlank()) continue;
            String[] fields = line.trim().split(",", -1);
            if (fields.length != 4) throw new IllegalArgumentException("Bad row: " + line);
            Run run = new Run(Integer.parseInt(fields[0]), Double.parseDouble(fields[1]),
                              Long.parseLong(fields[2]), Long.parseLong(fields[3]));
            if (!runs.isEmpty() && run.batches != runs.firstEntry().getValue().batches)
                throw new IllegalArgumentException("Batch counts differ across runs");
            if (runs.putIfAbsent(run.workers, run) != null)
                throw new IllegalArgumentException("Duplicate worker count: " + run.workers);
        }
        if (!runs.containsKey(1)) throw new IllegalArgumentException("Missing one-worker baseline");
        return List.copyOf(runs.values());
    }

    // The log ends with worker totals. They aren't scheduled tasks.
    static long[] countTrace(BufferedReader in) throws IOException {
        String header = in.readLine();
        if (header == null || !header.startsWith("batch,") || !header.endsWith("start_ns,end_ns"))
            throw new IllegalArgumentException("Expected a Synapse task trace");
        Set<Long> batches = new HashSet<>();
        long tasks = 0;
        String row;
        while ((row = in.readLine()) != null && !row.startsWith("worker,")) {
            if (row.isBlank()) continue;
            String[] cells = row.split(",", -1);
            if (cells.length != 11) throw new IllegalArgumentException("Invalid trace row " + (tasks + 2));
            batches.add(Long.parseLong(cells[0]));
            tasks++;
        }
        if (tasks == 0) throw new IllegalArgumentException("Trace contains no tasks");
        return new long[]{batches.size(), tasks};
    }

    static String report(List<Run> runs) {
        Run base = runs.get(0);
        Run best = Collections.min(runs, Comparator.comparingDouble(Run::seconds));
        StringBuilder text = new StringBuilder("Workers  Median (s)  Speedup  Efficiency  Tasks/batch\n");
        for (Run r : runs) {
            text.append(String.format(Locale.ROOT, "%7d %11.3f %7.2fx %10.1f%% %12.2f%n",
                r.workers, r.seconds, r.speedup(base), 100 * r.efficiency(base), (double) r.tasks / r.batches));
        }
        return text + "Lowest median at " + best.workers + (best.workers == 1 ? " worker" : " workers");
    }

    public static void main(String[] args) {
        boolean trace = args.length == 2 && args[0].equals("--trace");
        if (!trace && args.length != 1) {
            System.err.println("Usage: java ScalingReport.java [--trace] file.csv");
            System.exit(2);
        }
        try (var in = Files.newBufferedReader(Path.of(args[args.length - 1]))) {
            if (trace) {
                long[] counts = countTrace(in);
                System.out.println("batches,tasks\n" + counts[0] + "," + counts[1]);
            } else {
                System.out.println(report(readRuns(in)));
            }
        } catch (IOException | IllegalArgumentException ex) {
            System.err.println(ex.getMessage());
            System.exit(1);
        }
    }
}
