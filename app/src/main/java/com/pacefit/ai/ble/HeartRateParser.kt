package com.pacefit.ai.ble

import java.util.UUID

object BleConstants {
    val HR_SERVICE: UUID = UUID.fromString("0000180D-0000-1000-8000-00805F9B34FB")
    val HR_MEASUREMENT: UUID = UUID.fromString("00002A37-0000-1000-8000-00805F9B34FB")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
}

object Quality {
    const val OK = "OK"
    const val NO_CONTACT = "SIN_CONTACTO"
    const val ATYPICAL = "ATIPICO"
    const val MANUAL = "MANUAL"
    const val COMPARISON = "COMPARACION"
}

data class HeartRateMeasurement(
    val bpm: Int,
    val sensorContactSupported: Boolean,
    val sensorContactDetected: Boolean,
    val energyExpendedKj: Int?,
    val rrIntervalsMs: List<Int>,
) {
    val quality: String
        get() = when {
            sensorContactSupported && !sensorContactDetected -> Quality.NO_CONTACT
            bpm < 30 || bpm > 230 -> Quality.ATYPICAL
            else -> Quality.OK
        }
}

sealed class HrParse {
    data class Ok(val measurement: HeartRateMeasurement) : HrParse()
    data class Malformed(val reason: String) : HrParse()
}

object HeartRateParser {
    private fun u8(b: Byte): Int = b.toInt() and 0xFF

    fun parse(data: ByteArray?): HrParse {
        if (data == null || data.size < 2) return HrParse.Malformed("Paquete vacío o demasiado corto")
        val flags = u8(data[0])
        val is16 = (flags and 0x01) != 0
        val contactDetected = (flags and 0x02) != 0
        val contactSupported = (flags and 0x04) != 0
        val energyPresent = (flags and 0x08) != 0
        val rrPresent = (flags and 0x10) != 0

        var i = 1
        val hrBytes = if (is16) 2 else 1
        if (data.size < i + hrBytes) return HrParse.Malformed("Falta el valor de frecuencia cardíaca")
        val bpm = if (is16) u8(data[i]) or (u8(data[i + 1]) shl 8) else u8(data[i])
        i += hrBytes

        var energy: Int? = null
        if (energyPresent) {
            if (data.size < i + 2) return HrParse.Malformed("Falta la energía gastada")
            energy = u8(data[i]) or (u8(data[i + 1]) shl 8)
            i += 2
        }

        val rr = ArrayList<Int>()
        if (rrPresent) {
            if ((data.size - i) % 2 != 0) return HrParse.Malformed("Intervalos RR incompletos")
            while (i + 1 < data.size) {
                val raw = u8(data[i]) or (u8(data[i + 1]) shl 8)
                rr.add(raw * 1000 / 1024)
                i += 2
            }
        }
        return HrParse.Ok(HeartRateMeasurement(bpm, contactSupported, contactDetected, energy, rr))
    }
}

object ManualHr {
    const val MIN = 30
    const val MAX = 250

    sealed class Result {
        data class Valid(val bpm: Int) : Result()
        data class Invalid(val message: String) : Result()
    }

    fun validate(text: String): Result {
        val value = text.trim().toIntOrNull() ?: return Result.Invalid("Introduce un número entero de BPM.")
        if (value < MIN || value > MAX) return Result.Invalid("El pulso debe estar entre $MIN y $MAX BPM.")
        return Result.Valid(value)
    }
}

object AccuracyComparison {
    const val TOLERANCE_BPM = 5

    data class Outcome(val differenceBpm: Int, val withinTolerance: Boolean)

    fun evaluate(bandBpm: Int, manualBpm: Int): Outcome {
        val difference = kotlin.math.abs(bandBpm - manualBpm)
        return Outcome(difference, difference <= TOLERANCE_BPM)
    }
}
