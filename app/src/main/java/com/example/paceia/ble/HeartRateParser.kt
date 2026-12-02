package com.example.paceia.ble

import java.util.UUID

object BleConstants {
    /** Heart Rate Service 0x180D (UUID completo Bluetooth SIG). */
    val HR_SERVICE: UUID = UUID.fromString("0000180D-0000-1000-8000-00805F9B34FB")

    /** Heart Rate Measurement 0x2A37. */
    val HR_MEASUREMENT: UUID = UUID.fromString("00002A37-0000-1000-8000-00805F9B34FB")

    /** Client Characteristic Configuration Descriptor 0x2902. */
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
    val rrIntervalsMs: List<Int>
) {
    /** Calidad estimada: sin contacto de piel, valor atípico, o correcto. */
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

/**
 * Interpreta la característica Heart Rate Measurement (0x2A37) según el estándar:
 * flags[0]=formato 8/16 bits, flags[1]=contacto detectado, flags[2]=contacto soportado,
 * flags[3]=energía gastada (uint16), flags[4]=intervalos RR (uint16, unidades de 1/1024 s).
 */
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

/** Validación de un pulso introducido a mano. */
object ManualHr {
    const val MIN = 30
    const val MAX = 250

    sealed class Result {
        data class Valid(val bpm: Int) : Result()
        data class Invalid(val message: String) : Result()
    }

    fun validate(text: String): Result {
        val v = text.trim().toIntOrNull() ?: return Result.Invalid("Introduce un número entero de BPM.")
        if (v < MIN || v > MAX) return Result.Invalid("El pulso debe estar entre $MIN y $MAX BPM.")
        return Result.Valid(v)
    }
}

/** Comparación banda vs. manual en reposo. Criterio de aceptación: diferencia <= 5 BPM. */
object AccuracyComparison {
    const val TOLERANCE_BPM = 5

    data class Outcome(val differenceBpm: Int, val withinTolerance: Boolean)

    fun evaluate(bandBpm: Int, manualBpm: Int): Outcome {
        val diff = kotlin.math.abs(bandBpm - manualBpm)
        return Outcome(diff, diff <= TOLERANCE_BPM)
    }
}
