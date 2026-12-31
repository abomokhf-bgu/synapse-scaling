import java.io.*;

public class ScalingReportTest {
    private static final String HEADER = "workers,median_seconds,batches,tasks\n";

    static BufferedReader input(String text) {
        return new BufferedReader(new StringReader(text));
    }

    static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    static void rejects(String data) throws IOException {
        try {
            ScalingReport.readRuns(input(HEADER + data));
            throw new AssertionError("Accepted invalid input: " + data);
        } catch (IllegalArgumentException expected) {
            // The parser must reject incomplete or incomparable runs.
        }
    }

    public static void main(String[] args) throws IOException {
        var runs = ScalingReport.readRuns(input(HEADER + "8,6,8,64\n4,4,8,32\n1,8,8,8\n"));
        check(runs.get(0).workers() == 1, "Baseline should come first");
        check(runs.get(1).speedup(runs.get(0)) == 2, "Unexpected speedup");
        check(runs.get(1).efficiency(runs.get(0)) == 0.5, "Unexpected efficiency");
        check(ScalingReport.report(runs).endsWith("4 workers"), "Should find the fastest run");
        rejects("2,6,10,20");
        rejects("1,5,10,10\n1,4,10,10");
        rejects("1,5,10,10\n2,4,8,16");
        rejects("1,0,1,2");
        rejects("1,NaN,1,2");
        rejects("1,6,8,3");
        String trace = "batch,epoch,step,kernel,target,task,worker,first,last,start_ns,end_ns\n"
            + "1,1,1,A,B,0,0,0,1,5,10\n1,1,1,A,B,1,1,2,3,6,12\n2,1,1,C,D,0,0,0,0,13,14\n"
            + "worker,fatigue,time_used_ns,time_idle_ns\n0,99,8,7\n";
        long[] counts = ScalingReport.countTrace(input(trace));
        check(counts[0] == 2 && counts[1] == 3, "Summary rows counted as tasks");
        System.out.println("All checks passed.");
    }
}
