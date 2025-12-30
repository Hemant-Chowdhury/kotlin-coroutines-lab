package benchmarks

import kotlinx.benchmark.*
import kotlinx.coroutines.*
import org.openjdk.jmh.annotations.State
import org.openjdk.jmh.annotations.Scope
import org.example.coroutines.BufferedChannel

/**
 * Benchmark for custom BufferedChannel implementation.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(BenchmarkTimeUnit.MILLISECONDS)
open class CustomBufferedChannelBenchmark {

    @Benchmark
    fun singleProducerSingleConsumer(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 100)
        val count = 10_000
        var received = 0

        val producer = launch {
            repeat(count) {
                channel.send(it)
            }
        }

        val consumer = launch {
            repeat(count) {
                channel.receive()
                received++
            }
        }

        producer.join()
        consumer.join()
        received
    }

    @Benchmark
    fun multipleProducersConsumers(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 100)
        val producers = 4
        val consumers = 4
        val countPerProducer = 2_500
        var received = 0

        val producerJobs = List(producers) {
            launch {
                repeat(countPerProducer) { i ->
                    channel.send(i)
                }
            }
        }

        val consumerJobs = List(consumers) {
            launch {
                repeat(countPerProducer) {
                    channel.receive()
                    received++
                }
            }
        }

        producerJobs.joinAll()
        consumerJobs.joinAll()
        received
    }

    @Benchmark
    fun rendezvousChannel(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 0) // Zero capacity = rendezvous
        val count = 5_000
        var received = 0

        val producer = launch {
            repeat(count) {
                channel.send(it)
            }
        }

        val consumer = launch {
            repeat(count) {
                channel.receive()
                received++
            }
        }

        producer.join()
        consumer.join()
        received
    }

    @Benchmark
    fun highContention(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 10) // Small buffer, high contention
        val producers = 8
        val consumers = 8
        val countPerProducer = 1_250
        var received = 0

        val producerJobs = List(producers) {
            launch {
                repeat(countPerProducer) { i ->
                    channel.send(i)
                }
            }
        }

        val consumerJobs = List(consumers) {
            launch {
                repeat(countPerProducer) {
                    channel.receive()
                    received++
                }
            }
        }

        producerJobs.joinAll()
        consumerJobs.joinAll()
        received
    }

    @Benchmark
    fun largeBuffer(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 1000) // Large buffer
        val count = 10_000
        var received = 0

        val producer = launch {
            repeat(count) {
                channel.send(it)
            }
        }

        val consumer = launch {
            repeat(count) {
                channel.receive()
                received++
            }
        }

        producer.join()
        consumer.join()
        received
    }

    @Benchmark
    fun smallBuffer(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 10)
        val count = 10_000
        var received = 0

        val producer = launch {
            repeat(count) {
                channel.send(it)
            }
        }

        val consumer = launch {
            repeat(count) {
                channel.receive()
                received++
            }
        }

        producer.join()
        consumer.join()
        received
    }

    @Benchmark
    fun mediumBuffer(): Int = runBlocking {
        val channel = BufferedChannel<Int>(capacity = 50)
        val count = 10_000
        var received = 0

        val producer = launch {
            repeat(count) {
                channel.send(it)
            }
        }

        val consumer = launch {
            repeat(count) {
                channel.receive()
                received++
            }
        }

        producer.join()
        consumer.join()
        received
    }
}