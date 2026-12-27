package com.example.puritysealprinter.print

import com.example.puritysealprinter.escpos.PrintJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** Bytes each printer is still waiting for because a command was cut short. */
interface OwedBytes {
    fun get(printerKey: String): Int
    fun set(printerKey: String, bytes: Int)

    class InMemory : OwedBytes {
        private val map = HashMap<String, Int>()
        override fun get(printerKey: String) = map[printerKey] ?: 0
        override fun set(printerKey: String, bytes: Int) {
            map[printerKey] = bytes
        }
    }
}

/** A byte pipe to a printer. */
interface PrinterTransport {
    /** May block while the printer holds the data back. */
    @Throws(IOException::class)
    fun write(data: ByteArray, offset: Int, length: Int)

    /** Safe from any thread, and unblocks a [write] in progress. */
    fun close()
}

data class PrintProgress(
    val title: String,
    val preparing: Boolean,
    val document: Int = 0,
    val documents: Int = 1,
    val linesSent: Int = 0,
    val totalLines: Int = 0,
    val fraction: Float = 0f,
    val secondsLeft: Int = 0,
    val feedOnly: Boolean = false,
)

sealed interface PrintState {
    data object Idle : PrintState
    data class Printing(val progress: PrintProgress) : PrintState
    data class Cancelling(val progress: PrintProgress) : PrintState
    data class Cancelled(val progress: PrintProgress, val connectionClosed: Boolean) : PrintState
    data class Completed(val progress: PrintProgress) : PrintState
    data class Failed(val message: String, val progress: PrintProgress) : PrintState

    val isActive: Boolean get() = this is Printing || this is Cancelling
}

/**
 * Sends one job at a time, in small writes, no faster than the printer can
 * turn them into paper. Both halves are what make [stop] mean something: there
 * is always a next write to withhold, and only a few millimetres are ever
 * queued beyond the print head.
 *
 * A cancelled or failed job is never resumed or retried.
 */
class PrintEngine(
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val render: CoroutineDispatcher = Dispatchers.Default,
    private val clockMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    /** How long a blocked write may hold up a STOP before the link is cut. */
    private val abortAfterMillis: Long = 600,
    /** Keeps [owedBytes] across a restart of the app, since the printer goes on waiting. */
    private val owed: OwedBytes = OwedBytes.InMemory(),
) {
    private class Ticket(val transport: PrinterTransport, val printerKey: String) {
        val cancelled = AtomicBoolean(false)
        val closed = AtomicBoolean(false)
        @Volatile var progress = PrintProgress("", preparing = true)
        @Volatile var disconnectOnStop = false
        @Volatile var failure: String? = null
        @Volatile var finished = false
        var job: Job? = null

        fun closeTransport() {
            if (closed.compareAndSet(false, true)) transport.close()
        }
    }

    private val _state = MutableStateFlow<PrintState>(PrintState.Idle)
    val state: StateFlow<PrintState> = _state

    private var current: Ticket? = null

    /**
     * Starts a job unless one is running. [build] runs off the main thread and
     * should call the check it is given between pieces of work.
     */
    @Synchronized
    fun start(
        title: String,
        printerKey: String,
        transport: PrinterTransport,
        disconnectOnStop: Boolean,
        feedOnly: Boolean = false,
        build: (checkCancelled: () -> Unit) -> PrintJob,
    ): Boolean {
        if (current != null) return false
        val ticket = Ticket(transport, printerKey)
        ticket.disconnectOnStop = disconnectOnStop
        ticket.progress = PrintProgress(title, preparing = true, feedOnly = feedOnly)
        current = ticket
        _state.value = PrintState.Printing(ticket.progress)

        val job = scope.launch(start = CoroutineStart.LAZY) { run(ticket, build) }
        ticket.job = job
        job.invokeOnCompletion { finish(ticket, it) }
        job.start()
        return true
    }

    /** Stops the running job, whole batch included. Returns at once. */
    fun stop() {
        val ticket: Ticket
        synchronized(this) {
            ticket = current ?: return
            if (!ticket.cancelled.compareAndSet(false, true)) return
            _state.value = PrintState.Cancelling(ticket.progress)
        }
        ticket.job?.cancel()
        // Closing can itself block, so it never happens on the caller's thread.
        scope.launch(io) {
            if (!ticket.disconnectOnStop) delay(abortAfterMillis)
            if (ticket.disconnectOnStop || !ticket.finished) ticket.closeTransport()
        }
    }

    /** Bytes of a stopped command the printer still expects; until they come it hears nothing else. */
    @Synchronized
    fun owedBytes(printerKey: String): Int = owed.get(printerKey)

    /** For printers that drop a half-sent command when the link is renewed. */
    @Synchronized
    fun forgetOwed(printerKey: String) = owed.set(printerKey, 0)

    fun dismissResult() {
        synchronized(this) {
            if (current == null) _state.value = PrintState.Idle
        }
    }

    private suspend fun run(ticket: Ticket, build: (() -> Unit) -> PrintJob) {
        val check = { if (ticket.cancelled.get()) throw CancellationException("stopped") }
        try {
            val job = withContext(render) { build(check) }
            check()
            withContext(io) { send(ticket, job, check) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (!ticket.cancelled.get()) {
                ticket.failure = "The connection to the printer failed. ${e.message.orEmpty()}".trim()
                ticket.closeTransport()
            }
        } catch (e: Exception) {
            if (!ticket.cancelled.get()) ticket.failure = e.message ?: e.javaClass.simpleName
        } catch (e: OutOfMemoryError) {
            ticket.failure = "The document is too large to prepare."
        }
    }

    private suspend fun send(ticket: Ticket, job: PrintJob, check: () -> Unit) {
        val profile = job.profile
        val dotsPerSecond = (profile.feedRateMmS * profile.dotsPerMm).toFloat()
        val leadMillis = (profile.leadMm * profile.dotsPerMm * 1000f / dotsPerSecond).toLong()
        ticket.progress = ticket.progress.copy(
            preparing = false,
            documents = job.documents,
            totalLines = job.totalLines,
            secondsLeft = job.estimatedSeconds.toInt(),
        )
        publish(ticket)

        // Finish off a command an earlier STOP interrupted, so this job is not swallowed by it.
        val due = synchronized(this) { owed.get(ticket.printerKey) }
        if (due > 0) {
            val zeros = ByteArray(due)
            var offset = 0
            while (offset < due) {
                check()
                val n = minOf(profile.chunkBytes, due - offset)
                ticket.transport.write(zeros, offset, n)
                offset += n
                setOwed(ticket.printerKey, due - offset)
            }
        }

        var printerDoneAt = clockMillis().toDouble()
        var dots = 0
        var linesBefore = 0
        var linesHere = 0
        var document = 0
        for (step in job.steps) {
            check()
            if (step.document != document) {
                linesBefore += linesHere
                linesHere = 0
                document = step.document
            }
            var offset = 0
            var paced = 0
            try {
                while (offset < step.bytes.size) {
                    check()
                    val n = minOf(profile.chunkBytes, step.bytes.size - offset)
                    ticket.transport.write(step.bytes, offset, n)
                    offset += n

                    // Paced write by write, since one command may be a whole seal.
                    val advanced = (step.advanceDots.toLong() * offset / step.bytes.size).toInt()
                    val moved = advanced - paced
                    paced = advanced
                    dots += moved
                    ticket.progress = ticket.progress.copy(
                        document = document,
                        linesSent = minOf(
                            linesBefore + if (offset == step.bytes.size && step.linesDone != Int.MAX_VALUE) {
                                maxOf(linesHere, step.linesDone)
                            } else linesHere + step.lineEnds.count { it <= advanced },
                            job.totalLines,
                        ),
                        fraction = if (job.totalDots == 0) 1f else dots.toFloat() / job.totalDots,
                        secondsLeft = ((job.totalDots - dots) / dotsPerSecond).toInt(),
                    )
                    publish(ticket)

                    if (moved > 0) {
                        // Restart the clock after any stall, or the backlog would be sent in a burst.
                        printerDoneAt = maxOf(printerDoneAt, clockMillis().toDouble()) + moved * 1000.0 / dotsPerSecond
                        val wait = (printerDoneAt - leadMillis - clockMillis()).toLong()
                        if (wait > 0) delay(wait)
                    }
                }
            } finally {
                if (offset < step.bytes.size && offset > 0) setOwed(ticket.printerKey, step.bytes.size - offset)
            }
            if (step.linesDone != Int.MAX_VALUE) linesHere = maxOf(linesHere, step.linesDone)
            if (step.pauseMillis > 0) delay(step.pauseMillis.toLong())
        }
        // The paper is still moving: stay stoppable until it should have finished.
        val tail = (printerDoneAt - clockMillis()).toLong()
        if (tail > 0) delay(tail)
    }

    @Synchronized
    private fun setOwed(key: String, bytes: Int) {
        owed.set(key, bytes)
    }

    @Synchronized
    private fun publish(ticket: Ticket) {
        if (current === ticket && !ticket.cancelled.get()) _state.value = PrintState.Printing(ticket.progress)
    }

    @Synchronized
    private fun finish(ticket: Ticket, cause: Throwable?) {
        ticket.finished = true
        if (current !== ticket) return
        current = null
        val failure = ticket.failure
        _state.value = when {
            ticket.cancelled.get() ->
                PrintState.Cancelled(ticket.progress, ticket.disconnectOnStop || ticket.closed.get())
            failure != null -> PrintState.Failed(failure, ticket.progress)
            cause != null -> PrintState.Failed(cause.message ?: "Printing stopped unexpectedly.", ticket.progress)
            else -> PrintState.Completed(ticket.progress.copy(fraction = 1f, secondsLeft = 0))
        }
    }
}
