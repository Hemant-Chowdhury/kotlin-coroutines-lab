package org.example.coroutines

import kotlinx.atomicfu.locks.ReentrantLock
import kotlinx.atomicfu.locks.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ChannelIterator
import kotlinx.coroutines.channels.ChannelResult
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.selects.SelectClause1
import kotlinx.coroutines.selects.SelectClause2
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException


/**
 * Naive implementation of BufferedChannel, it SUSPENDS sender in case of bufferOverflow,
 * no other bufferOverflow functionality is supported for simplicity.
 * Implemented just to experiment and compare the performance with the actual implementation.
 */
class BufferedChannel<T>(
    /** Buffer capacity */
    private val capacity: Int,
) : Channel<T> {

    val lock = ReentrantLock()
    val receiveQueue = ArrayDeque<Continuation<T>>()
    val sendQueue = ArrayDeque<Pair<T, Continuation<Unit>>>()
    val buffer = ArrayDeque<T>()
    val closedForSend = AtomicBoolean(false)
    val closedForReceive = AtomicBoolean(false)


    @DelicateCoroutinesApi
    override val isClosedForSend: Boolean
        get() = closedForSend.get()

    override fun close(cause: Throwable?): Boolean {
        return closedForSend.compareAndSet(false, true)
    }

    override suspend fun send(element: T) {
        if(closedForSend.get()) throw Exception("Channel is closed for send")
        suspendCancellableCoroutine { sendContinuation ->
            lock.withLock {
                /**
                 * If receiveQueue is not empty that means that there are no element available for the receiver, not even in the buffer.
                 * Send the element directly to the receiver.
                 */
                if (receiveQueue.isNotEmpty()) {
                    val recvContinuation = receiveQueue.removeFirst()
                    recvContinuation.resume(element)
                    sendContinuation.resume(Unit)
                    return@suspendCancellableCoroutine
                }
                /**
                 * if buffer is not full, we can add the element in the buffer
                 */
                if (buffer.size < capacity) {
                    buffer.add(element)
                    sendContinuation.resume(Unit)
                    return@suspendCancellableCoroutine
                }
                /**
                 * if receiver is not available and even the buffer is full, we need to suspend the sender.
                 */
                sendQueue.add(element to sendContinuation)
            }
        }
    }

    override suspend fun receive(): T = suspendCancellableCoroutine { recvContinuation ->
        if(closedForReceive.get()) {
            recvContinuation.resumeWithException(Exception("Channel is closed for receive"))
            return@suspendCancellableCoroutine
        }

        lock.withLock {
            /**
             * If send is buffered already then take the buffered element first and then move fill the buffer is any sender is suspended
             */
            if (buffer.isNotEmpty()) {
                val currentElement = buffer.removeFirst()
                if (sendQueue.isNotEmpty()) {
                    val (element, sendContinuation) = sendQueue.removeFirst()
                    sendContinuation.resume(Unit)
                    buffer.add(element)
                }
                recvContinuation.resume(currentElement)
                return@suspendCancellableCoroutine
            }
            /**
             * Process the suspended senders directly and pass it to receive
             */
            if(sendQueue.isNotEmpty()) {
                val (element, sendContinuation) = sendQueue.removeFirst()
                sendContinuation.resume(Unit)
                recvContinuation.resume(element)
                return@suspendCancellableCoroutine
            }
            /**
             * No senders available, suspend the receiver
             */
            receiveQueue.add(recvContinuation)
        }
    }

    override fun invokeOnClose(handler: (cause: Throwable?) -> Unit) {

    }


    override fun trySend(element: T): ChannelResult<Unit> {
        TODO("Not yet implemented")
    }

    @DelicateCoroutinesApi
    override val isClosedForReceive: Boolean
        get() = closedForReceive.get()

    @ExperimentalCoroutinesApi
    override val isEmpty: Boolean get() {
        if(closedForReceive.get()) return false
        return lock.withLock {
            buffer.isEmpty() && sendQueue.isEmpty()
        }
    }

    override fun cancel(cause: CancellationException?) {
        cancel(cause as Throwable?)
    }

    override fun cancel(cause: Throwable?): Boolean {
        val exception = cause ?: CancellationException("Channel was cancelled")
        lock.withLock {
            receiveQueue.forEach { it.resumeWithException(exception) }
            receiveQueue.clear()
            sendQueue.forEach { it.second.resumeWithException(exception) }
            sendQueue.clear()
            buffer.clear()
        }
        closedForReceive.set(true)
        return close(cause)
    }

    override fun iterator(): ChannelIterator<T> {
        TODO("Not yet implemented")
    }

    override suspend fun receiveCatching(): ChannelResult<T> {
        TODO("Not yet implemented")
    }

    override fun tryReceive(): ChannelResult<T> {
        TODO("Not yet implemented")
    }

    override val onSend: SelectClause2<T, SendChannel<T>>
        get() = TODO("Not yet implemented")
    override val onReceive: SelectClause1<T>
        get() = TODO("Not yet implemented")
    override val onReceiveCatching: SelectClause1<ChannelResult<T>>
        get() = TODO("Not yet implemented")
}