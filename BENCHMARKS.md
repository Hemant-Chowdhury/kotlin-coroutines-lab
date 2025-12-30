# BufferedChannel Benchmarks

This project includes comprehensive benchmarks comparing the custom `BufferedChannel` implementation with the official `kotlinx.coroutines.channels.Channel`.

## Setup

The benchmarks use **kotlinx-benchmark** (version 0.4.13) with JMH backend.

**Configuration:**
- Kotlin version: 2.1.0
- Warmup iterations: 3
- Benchmark iterations: 5
- Iteration time: 1 second
- JMH version: 1.37


## Running Benchmarks

### Run All Benchmarks
```bash
./gradlew benchmark
```


## Scalability Benchmarks `ScalabilityBenchmark`

Benchmarks channel scalability across varying thread counts (1-128), comparing throughput of custom lock-based BufferedChannel vs official lock-free Channel.

### Methodology

To evaluate performance, we use the classic **producer-consumer workload**: multiple coroutines share the same channel and apply a series of `send(e)` and `receive()` operations to it.

**Key Design Decisions:**

- **Equal Producers and Consumers**: We use the same number of producer and consumer coroutines. The total number of coroutines equals the number of threads specified via `@Param`.

- **Throughput Measurement**: We measure the time it takes to transfer 100,000 elements and calculate system throughput in operations per millisecond.

- **Simulated Work**: Between channel operations, we simulate CPU work by consuming 100 non-contended loop cycles on average. This decreases artificial contention on the channel and better simulates real-world usage patterns.

- **Buffer Size**: We chose **64** as the standard buffer capacity, a common choice in performance literature that balances throughput while fitting within typical CPU L1 cache line patterns.

- **Thread Management**: Benchmarks use explicit thread pools (`Executors.newFixedThreadPool`) to ensure true parallelism rather than event-loop-based execution.

**Thread Counts Tested**: 1, 2, 4, 8, 16, 32, 64, 128



## Other Benchmark Scenarios

**Benchmark Classes:**
- `CustomBufferedChannelBenchmark` - Benchmarks for custom lock-based BufferedChannel
- `OfficialBufferedChannelBenchmark` - Benchmarks for official kotlinx.coroutines Channel

The following scenarios are benchmarked for both implementations:

### 1. **Single Producer, Single Consumer**
- Buffer capacity: 100
- Messages: 10,000
- Tests basic channel throughput

### 2. **Multiple Producers, Multiple Consumers**
- Producers: 4, Consumers: 4
- Buffer capacity: 100
- Messages: 2,500 per producer (10,000 total)
- Tests concurrent access patterns

### 3. **Rendezvous Channel (Zero Capacity)**
- Buffer capacity: 0
- Messages: 5,000
- Tests direct handoff performance

### 4. **High Contention**
- Producers: 8, Consumers: 8
- Buffer capacity: 10 (small buffer)
- Messages: 1,250 per producer (10,000 total)
- Tests performance under high contention

### 5. **Large Buffer**
- Buffer capacity: 1,000
- Messages: 10,000
- Tests behavior with minimal blocking
