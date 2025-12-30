package benchmarks

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.example.coroutines.BufferedChannel
import org.openjdk.jmh.annotations.*
import org.openjdk.jmh.infra.Blackhole
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Benchmarks channel scalability across varying thread counts (1-128).
 * Compares throughput of custom lock-based BufferedChannel vs official lock-free Channel.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 2, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 2, timeUnit = TimeUnit.SECONDS)
@Fork(1)
open class ScalabilityBenchmark {

    /**
     * Varying threadPairs tests how the channel scales under contention.
     * We create N producers and N consumers.
     */
    @Param("1", "2", "4", "8", "16", "32", "64", "128")
    var threads: Int = 1

    private lateinit var executor: ExecutorService
    private lateinit var dispatcher: CoroutineDispatcher

    @Setup(Level.Trial)
    fun setup() {
        executor = Executors.newFixedThreadPool(threads)
        dispatcher = executor.asCoroutineDispatcher()
    }

    @TearDown(Level.Trial)
    fun tearDown() {
        executor.shutdown()
        executor.awaitTermination(5, TimeUnit.SECONDS)
    }

    /**
     * Mimics realtime work which keeps the cpu busy.
     * It prevents the benchmark from being purely about memory bus contention.
     */
    private fun performWork(bh: Blackhole) {
        repeat(WORK_CYCLES) {
            bh.consume(it)
        }
    }

    @Benchmark
    @OperationsPerInvocation(TOTAL_ELEMENTS)
    fun officialBufferedChannel(bh: Blackhole) = runBlocking {
        val channel = Channel<Int>(BUFFER_CAPACITY)
        val msgsPerPair = TOTAL_ELEMENTS / threads

        coroutineScope {
            repeat(threads) {
                // Producer
                launch(dispatcher) {
                    repeat(msgsPerPair) { i ->
                        performWork(bh)
                        channel.send(i)
                    }
                }
                // Consumer
                launch(dispatcher) {
                    repeat(msgsPerPair) {
                        val res = channel.receive()
                        performWork(bh)
                        bh.consume(res)
                    }
                }
            }
        }
    }

    @Benchmark
    @OperationsPerInvocation(TOTAL_ELEMENTS)
    fun customBufferedChannel(bh: Blackhole) = runBlocking {
        // Assuming BufferedChannel is your implementation's class name
        val channel = BufferedChannel<Int>(BUFFER_CAPACITY)
        val msgsPerPair = TOTAL_ELEMENTS / threads

        coroutineScope {
            repeat(threads) {
                launch(dispatcher) {
                    repeat(msgsPerPair) { i ->
                        performWork(bh)
                        channel.send(i)
                    }
                }
                launch(dispatcher) {
                    repeat(msgsPerPair) {
                        val res = channel.receive()
                        performWork(bh)
                        bh.consume(res)
                    }
                }
            }
        }
    }

    companion object {
        /**
         * The total workload for one benchmark method invocation.
         * Higher values increase the duration of a single invocation, which helps
         * average out the cost of starting/stopping the [coroutineScope].
         * 100,000 is a good balance between stability and benchmark runtime.
         */
        private const val TOTAL_ELEMENTS = 100_000

        /**
         * Internal capacity of the Channel buffer.
         * 64 is a standard choice in performance papers (like the Kotlin Coroutines
         * "BufferedChannel" paper) because it is large enough to allow throughput
         * but small enough to fit within typical CPU L1 cache line patterns.
         */
        private const val BUFFER_CAPACITY = 64

        /**
         * Simulated CPU "work" performed between channel operations.
         * This prevents the benchmark from becoming a pure "memory bus stress test."
         * 100 cycles allow threads to spend time on independent computation,
         * reducing artificial contention and better simulating real-world usage.
         */
        private const val WORK_CYCLES = 100
    }
}