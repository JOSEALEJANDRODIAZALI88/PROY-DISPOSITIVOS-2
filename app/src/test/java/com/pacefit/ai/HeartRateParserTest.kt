package com.pacefit.ai

import com.pacefit.ai.ble.AccuracyComparison
import com.pacefit.ai.ble.HeartRateParser
import com.pacefit.ai.ble.HrParse
import com.pacefit.ai.ble.ManualHr
import com.pacefit.ai.ble.Quality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartRateParserTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
    private fun ok(data: ByteArray) = (HeartRateParser.parse(data) as HrParse.Ok).measurement

    @Test
    fun format8bit() {
        val measurement = ok(bytes(0x00, 72))
        assertEquals(72, measurement.bpm)
        assertTrue(measurement.rrIntervalsMs.isEmpty())
        assertNull(measurement.energyExpendedKj)
    }

    @Test
    fun format16bitLittleEndian() {
        assertEquals(300, ok(bytes(0x01, 0x2C, 0x01)).bpm)
        assertEquals(256, ok(bytes(0x01, 0x00, 0x01)).bpm)
    }

    @Test
    fun valuesAbove127AreUnsigned() {
        assertEquals(200, ok(bytes(0x00, 200)).bpm)
    }

    @Test
    fun sensorContactFlags() {
        val noContact = ok(bytes(0x04, 70))
        assertTrue(noContact.sensorContactSupported)
        assertFalse(noContact.sensorContactDetected)
        assertEquals(Quality.NO_CONTACT, noContact.quality)
        val contact = ok(bytes(0x06, 70))
        assertTrue(contact.sensorContactDetected)
        assertEquals(Quality.OK, contact.quality)
    }

    @Test
    fun energyExpendedAndRr() {
        val measurement = ok(bytes(0x18, 60, 0x02, 0x01, 0x00, 0x04, 0x00, 0x02))
        assertEquals(60, measurement.bpm)
        assertEquals(258, measurement.energyExpendedKj)
        assertEquals(listOf(1000, 500), measurement.rrIntervalsMs)
    }

    @Test
    fun combined16bitEnergyRr() {
        val measurement = ok(bytes(0x19, 0x90, 0x00, 0x0A, 0x00, 0x00, 0x04))
        assertEquals(144, measurement.bpm)
        assertEquals(10, measurement.energyExpendedKj)
        assertEquals(listOf(1000), measurement.rrIntervalsMs)
    }

    @Test
    fun malformedPacketsNeverCrash() {
        assertTrue(HeartRateParser.parse(null) is HrParse.Malformed)
        assertTrue(HeartRateParser.parse(ByteArray(0)) is HrParse.Malformed)
        assertTrue(HeartRateParser.parse(bytes(0x00)) is HrParse.Malformed)
        assertTrue(HeartRateParser.parse(bytes(0x01, 0x40)) is HrParse.Malformed)
        assertTrue(HeartRateParser.parse(bytes(0x08, 60, 0x01)) is HrParse.Malformed)
        assertTrue(HeartRateParser.parse(bytes(0x10, 60, 0x00)) is HrParse.Malformed)
    }

    @Test
    fun atypicalValue() {
        assertEquals(Quality.ATYPICAL, ok(bytes(0x00, 10)).quality)
    }

    @Test
    fun manualValidation() {
        assertEquals(ManualHr.Result.Valid(72), ManualHr.validate(" 72 "))
        assertTrue(ManualHr.validate("abc") is ManualHr.Result.Invalid)
        assertTrue(ManualHr.validate("29") is ManualHr.Result.Invalid)
        assertTrue(ManualHr.validate("251") is ManualHr.Result.Invalid)
        assertTrue(ManualHr.validate("") is ManualHr.Result.Invalid)
    }

    @Test
    fun accuracyTolerance() {
        assertTrue(AccuracyComparison.evaluate(70, 75).withinTolerance)
        assertTrue(AccuracyComparison.evaluate(75, 70).withinTolerance)
        assertFalse(AccuracyComparison.evaluate(70, 76).withinTolerance)
        assertEquals(6, AccuracyComparison.evaluate(70, 76).differenceBpm)
    }
}
