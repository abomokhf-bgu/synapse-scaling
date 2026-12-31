# Synapse thread scaling

Four workers finished the training run in 19.9 seconds. Eight took 22.1. I wanted to see what changed when we doubled the thread count, so I compared the timing results with the scheduler logs.

A classmate and I built Synapse, a Java engine for training neural networks and running inference. This repository contains a standalone tool for analyzing its performance. The engine itself is a shared course project and stays private.

## What we measured

We ran the same digit recognition workload 20 times across four thread counts. All runs produced identical output, byte for byte. Times below are medians. Task counts come from one recorded trace per configuration.

| Workers | Median time | Speedup | Tasks | Tasks per batch |
| ---: | ---: | ---: | ---: | ---: |
| 1 | 45.96 s | 1.00x | 15,885 | 2.00 |
| 2 | 28.06 s | 1.64x | 31,665 | 3.98 |
| 4 | 19.89 s | 2.31x | 58,005 | 7.30 |
| 8 | 22.08 s | 2.08x | 110,385 | 13.88 |

Each trace covers 7,950 batches. Going from four workers to eight nearly doubled the number of tasks. Every batch still had to wait for its last task to finish. The extra handoffs are one possible explanation for the slowdown. Some runs overlapped with builds on the same machine, so the timings alone can't isolate the cause.

We ran the engine on an Intel Core i7-14650HX with OpenJDK 8 in Ubuntu under Docker and WSL2.

## Run the report

The analyzer uses JDK 17 or later and has no external dependencies.

```sh
java ScalingReport.java digits.csv
```

To compare your own timings, use the four columns in [digits.csv](digits.csv). Include one row per worker count and a single-worker baseline. Speedup is the baseline time divided by the measured time. Efficiency divides that speedup by the worker count.

If you have a Synapse task trace, `java ScalingReport.java --trace trace.csv` counts the batches and tasks, stopping at the worker summary. The trace format is a simple comma-separated log with one row per task. The test file includes a short example.

## Run the tests

```sh
javac ScalingReport.java ScalingReportTest.java
java ScalingReportTest
```

The tests check baseline selection, timing calculations, malformed input and the boundary between task records and worker totals.
