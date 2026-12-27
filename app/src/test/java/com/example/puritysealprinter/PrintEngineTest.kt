package com.example.puritysealprinter

import com.example.puritysealprinter.escpos.JobBuilder
import com.example.puritysealprinter.escpos.OutputMode
import com.example.puritysealprinter.escpos.Presets
import com.example.puritysealprinter.escpos.PrintJob
import com.example.puritysealprinter.escpos.PrinterProfile
import com.example.puritysealprinter.format.MonoBitmap
import com.example.puritysealprinter.format.PreparedDocument
import com.example.puritysealprinter.print.PrintEngine
import com.example.puritysealprinter.print.PrintState
import com.example.puritysealprinter.print.PrinterTransport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * The job machinery against a transport that only records. This shows what the
 * app sends and when it stops sending; it says nothing about how a physical
 * printer treats what it has already received.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PrintEngineTest {
    private class Recorder(var onWrite: (Recorder) -> Unit = {}) : PrinterTransport {
        val bytes = ByteArrayOutputStream()
        val sizes = ArrayList<Int>()
        var closed = false

        override fun write(data: ByteArray, offset: Int, length: Int) {
            if (closed) throw IOException("closed")
            sizes += length
            bytes.write(data, offset, length)
            onWrite(this)
        }

        override fun close() {
            closed = true
        }
    }

    private val profile = PrinterProfile(autoFeedMm = 10, feedRateMmS = 40, leadMm = 3)

    private fun job(rows: Int = 2400, documents: Int = 1): PrintJob {
        val image = MonoBitmap(384, rows, ByteArray(48 * rows) { 0x55 })
        val prepared = PreparedDocument(
            OutputMode.RASTER, image, emptyList(), rows, List(rows / 24) { (it + 1) * 24 }, 100, emptyList(),
        )
        return JobBuilder.print("t", List(documents) { prepared }, profile)
    }

    private fun TestScope.engine(): PrintEngine {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return PrintEngine(this, dispatcher, dispatcher, { testScheduler.currentTime })
    }

    private fun PrintJob.allBytes() = ByteArrayOutputStream().also { out -> steps.forEach { out.write(it.bytes) } }
        .toByteArray()

    @Test
    fun aJobSendsEveryByteInSmallWritesAtThePrintersPace() = runTest {
        val engine = engine()
        val transport = Recorder()
        val job = job()
        assertTrue(engine.start("t", "a", transport, false) { job })
        advanceUntilIdle()

        assertArrayEquals(job.allBytes(), transport.bytes.toByteArray())
        assertTrue(transport.sizes.all { it <= profile.chunkBytes })
        assertTrue(engine.state.value is PrintState.Completed)
        // 2480 rows at 320 rows a second.
        assertEquals(7_750.0, testScheduler.currentTime.toDouble(), 120.0)
    }

    @Test
    fun onlyALittlePaperIsEverQueuedAhead() = runTest {
        val engine = engine()
        val transport = Recorder()
        engine.start("t", "a", transport, false) { job() }
        advanceTimeBy(2_000)
        // 2 s is 640 rows; the lead is 24 rows plus the band in hand. A band is 1160 bytes.
        val rows = transport.bytes.size() / 1160 * 24
        assertTrue("sent $rows rows", rows in 640..700)
        engine.stop()
        advanceUntilIdle()
    }

    @Test
    fun stopEndsTransmissionAtOnceAndSendsNothingElse() = runTest {
        val engine = engine()
        val transport = Recorder()
        engine.start("t", "a", transport, false) { job() }
        advanceTimeBy(1_000)
        val sent = transport.bytes.size()
        assertTrue(sent > 0)

        engine.stop()
        assertTrue(engine.state.value is PrintState.Cancelling)
        advanceUntilIdle()

        assertEquals(sent, transport.bytes.size())
        val state = engine.state.value
        assertTrue("$state", state is PrintState.Cancelled)
        assertFalse(transport.closed)
        assertFalse((state as PrintState.Cancelled).connectionClosed)
    }

    @Test
    fun stopCancelsAWholeBatch() = runTest {
        val engine = engine()
        val transport = Recorder()
        val batch = job(480, documents = 5)
        engine.start("t", "a", transport, false) { batch }
        advanceTimeBy(2_000)
        engine.stop()
        advanceUntilIdle()
        assertTrue(transport.bytes.size() < batch.totalBytes / 2)
        assertTrue(engine.state.value is PrintState.Cancelled)
    }

    @Test
    fun stopDuringPreparationSendsNothing() = runTest {
        val engine = engine()
        val transport = Recorder()
        engine.start("t", "a", transport, false) { check ->
            engine.stop()
            check()
            job()
        }
        advanceUntilIdle()
        assertEquals(0, transport.bytes.size())
        assertTrue(engine.state.value is PrintState.Cancelled)
    }

    @Test
    fun stopBeforeTheJobHasStartedStillEndsAsCancelled() = runTest {
        val engine = engine()
        val transport = Recorder()
        engine.start("t", "a", transport, false) { job() }
        engine.stop()
        advanceUntilIdle()
        assertEquals(0, transport.bytes.size())
        assertTrue(engine.state.value is PrintState.Cancelled)
    }

    @Test
    fun aCommandCutShortIsPaddedOutAtTheNextJob() = runTest {
        val engine = engine()
        var writes = 0
        // Stop after the first 256 bytes of the first 1160-byte band.
        val transport = Recorder { if (++writes == 2) engine.stop() }
        engine.start("t", "a", transport, false) { job() }
        advanceUntilIdle()
        val band = 8 + 48 * 24
        assertEquals(2 + 256, transport.bytes.size())

        val next = Recorder()
        val second = job(24)
        engine.start("t", "a", next, false) { second }
        advanceUntilIdle()
        val sent = next.bytes.toByteArray()
        val owed = band - 256
        assertArrayEquals(ByteArray(owed), sent.copyOf(owed))
        assertArrayEquals(second.allBytes(), sent.copyOfRange(owed, sent.size))
    }

    @Test
    fun disconnectOnStopClosesTheLink() = runTest {
        val engine = engine()
        val transport = Recorder()
        engine.start("t", "a", transport, true) { job() }
        advanceTimeBy(500)
        engine.stop()
        advanceUntilIdle()
        assertTrue(transport.closed)
        assertTrue((engine.state.value as PrintState.Cancelled).connectionClosed)
    }

    @Test
    fun aLostConnectionFailsTheJobWithoutRetrying() = runTest {
        val engine = engine()
        var writes = 0
        val transport = Recorder { if (++writes == 4) throw IOException("broken pipe") }
        var builds = 0
        engine.start("t", "a", transport, false) { builds++; job() }
        advanceUntilIdle()
        assertTrue(engine.state.value is PrintState.Failed)
        assertTrue(transport.closed)
        assertEquals(4, writes)
        assertEquals(1, builds)
    }

    @Test
    fun aSecondJobIsRefusedWhileOneRuns() = runTest {
        val engine = engine()
        assertTrue(engine.start("t", "a", Recorder(), false) { job() })
        runCurrent()
        assertFalse(engine.start("u", "a", Recorder(), false) { job() })
        engine.stop()
        advanceUntilIdle()
    }

    @Test
    fun aYhkSealIsOneCommandButStillPacedAndStoppable() = runTest {
        val engine = engine()
        val transport = Recorder()
        val image = MonoBitmap(384, 2400, ByteArray(48 * 2400) { 0x55 })
        val prepared = PreparedDocument(
            OutputMode.RASTER, image, emptyList(), 2400, List(60) { (it + 1) * 40 }, 100, emptyList(),
        )
        val yhk = Presets.byId("yhk").profile
        val job = JobBuilder.print("t", listOf(prepared), yhk)
        // ESC @, density 12, one raster command, then the feed and the closing line feeds.
        assertArrayEquals(byteArrayOf(0x1B, 0x40), job.steps[0].bytes)
        assertArrayEquals(byteArrayOf(0x1D, 0x49, 0xF0.toByte(), 12), job.steps[1].bytes)
        assertEquals(8 + 48 * 2400, job.steps[2].bytes.size)

        engine.start("t", "a", transport, false) { job }
        advanceTimeBy(2_700)
        // 25 mm/s is 200 rows a second; only a little more than two seconds' worth may have gone.
        val rows = transport.bytes.size() / 48
        assertTrue("sent $rows rows", rows in 380..520)
        engine.stop()
        advanceUntilIdle()
        assertEquals(rows, transport.bytes.size() / 48)
        val lines = (engine.state.value as PrintState.Cancelled).progress.linesSent
        assertTrue("$lines lines for $rows rows", lines in rows / 40 - 1..rows / 40)
        assertTrue(engine.owedBytes("a") > 0)
    }
}
