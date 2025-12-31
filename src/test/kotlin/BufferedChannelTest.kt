import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.example.coroutines.BufferedChannel
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BufferedChannelTest {

    @Test
    fun `test basic send and receive`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)

        launch {
            channel.send(1)
            channel.send(2)
        }

        val result1 = channel.receive()
        val result2 = channel.receive()

        assertEquals(1, result1)
        assertEquals(2, result2)
    }

    @Test
    fun `test buffering behavior - send does not suspend when buffer has space`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 3)

        // `send` should not suspend
        channel.send(1)
        channel.send(2)
        channel.send(3)

        assertEquals(1, channel.receive())
        assertEquals(2, channel.receive())
        assertEquals(3, channel.receive())
    }

    @Test
    fun `test sender suspends when buffer is full`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)
        var senderCompleted = false

        // Fill the buffer
        channel.send(1)
        channel.send(2)

        // This send should suspend
        val senderJob = launch {
            channel.send(3)
            senderCompleted = true
        }

        yield() // Give sender a chance to run
        assertFalse(senderCompleted, "Sender should be suspended")

        // Receive to make space
        assertEquals(1, channel.receive())

        senderJob.join()
        assertTrue(senderCompleted, "Sender should have completed")

        // Verify the suspended send went through
        assertEquals(2, channel.receive())
        assertEquals(3, channel.receive())
    }

    @Test
    fun `test direct handoff when receiver is waiting`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)
        var received = 0

        // Start receiver first
        val receiverJob = launch {
            received = channel.receive()
        }

        yield() // Let receiver suspend

        // Send directly to waiting receiver
        channel.send(42)

        receiverJob.join()
        assertEquals(42, received)
    }

    @Test
    fun `test multiple senders and receivers`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)
        val results = mutableListOf<Int>()

        // Launch multiple senders
        repeat(5) { i ->
            launch {
                channel.send(i)
            }
        }

        // Launch multiple receivers
        repeat(5) {
            launch {
                results.add(channel.receive())
            }
        }

        // Wait for all to complete
        yield()
        delay(100)

        assertEquals(5, results.size)
        assertEquals(listOf(0, 1, 2, 3, 4), results)
    }

    @Test
    fun `test sender cancellation`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 1)

        // Fill the buffer
        channel.send(1)

        // This sender will suspend
        val senderJob = launch {
            try {
                channel.send(2)
            } catch (e: CancellationException) {
                // Expected when job is cancelled
            }
        }

        yield() // Let sender suspend

        // Cancel the sender
        senderJob.cancel()
        senderJob.join()

        // Receive the buffered element
        assertEquals(1, channel.receive())
    }

    @Test
    fun `test channel close prevents further sends`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)

        channel.send(1)
        channel.close()

        assertTrue(channel.isClosedForSend)

        assertThrows<Exception> {
            channel.send(2)
        }
    }

    @Test
    fun `test channel cancel cancels all the suspended operations`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 1)

        // Fill buffer
        channel.send(1)

        // Suspend a sender
        val senderJob = launch {
            try {
                channel.send(2)
            } catch (e: CancellationException) {
                // Expected
            }
        }

        // Suspend a receiver (after emptying buffer)
        channel.receive()

        val receiverJob = launch {
            try {
                channel.receive()
            } catch (e: Exception) {
                // Expected
            }
        }

        yield() // Let both suspend

        // Cancel the channel
        channel.cancel(null as CancellationException?)

        // Both should complete (with exceptions)
        senderJob.join()
        receiverJob.join()

        assertTrue(channel.isClosedForSend)
        assertTrue(channel.isClosedForReceive)
    }

    @Test
    fun `test isEmpty property`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)

        assertTrue(channel.isEmpty)

        channel.send(1)
        assertFalse(channel.isEmpty)

        channel.send(2)
        assertFalse(channel.isEmpty)

        channel.receive()
        assertFalse(channel.isEmpty)

        channel.receive()
        assertTrue(channel.isEmpty)
    }

    @Test
    fun `test queued sender resumes when space available`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)

        // Fill buffer
        channel.send(1)
        channel.send(2)

        // Suspend two senders
        val sender1 = launch { channel.send(3) }
        val sender2 = launch { channel.send(4) }

        yield()

        // Make space for one
        assertEquals(1, channel.receive())
        yield()

        // One sender should complete and refill buffer
        assertEquals(2, channel.receive())
        assertEquals(3, channel.receive())

        // Make space for the last sender
        yield()
        assertEquals(4, channel.receive())

        sender1.join()
        sender2.join()
    }

    @Test
    fun `test receive from closed channel throws exception`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 2)

        channel.close()
        channel.cancel(null as CancellationException?)

        assertThrows<Exception> {
            channel.receive()
        }
    }

    @Test
    fun `test zero capacity channel - rendezvous`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 0)
        var received = 0

        // Start receiver
        val receiverJob = launch {
            received = channel.receive()
        }

        yield()

        // Send should complete via direct handoff
        channel.send(99)

        receiverJob.join()
        assertEquals(99, received)
    }

    @Test
    fun `test 0 buffer send from different threads`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 0)
        val dispatcher1 = Executors.newFixedThreadPool(1).asCoroutineDispatcher()
        val dispatcher2 = Executors.newFixedThreadPool(1).asCoroutineDispatcher()

        launch(dispatcher1) {
            channel.send(1)
        }
        launch(dispatcher2) {
            channel.send(2)
        }

        val result1 = channel.receive()
        val result2 = channel.receive()

        assertEquals(1, result1)
        assertEquals(2, result2)
    }

    @Test
    fun `test stress test with many concurrent operations`() = runTest {
        val channel = BufferedChannel<Int>(capacity = 5)
        val sendCount = 1000
        val receivedValues = mutableListOf<Int>()

        // Launch many senders
        val senders = List(sendCount) { i ->
            launch {
                channel.send(i)
            }
        }

        // Launch many receivers
        val receivers = List(sendCount) {
            launch {
                val value = channel.receive()
                synchronized(receivedValues) {
                    receivedValues.add(value)
                }
            }
        }

        // Wait for all to complete
        senders.joinAll()
        receivers.joinAll()

        assertEquals(sendCount, receivedValues.size)
        assertEquals((0 until sendCount).toList().sorted(), receivedValues.sorted())
    }
}