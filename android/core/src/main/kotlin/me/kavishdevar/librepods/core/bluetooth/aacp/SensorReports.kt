package me.kavishdevar.librepods.core.bluetooth.aacp

import android.util.Log
import me.kavishdevar.librepods.core.bluetooth.aacp.rtbuddy.proto.SensorDataWX

/**
 * Maps device-announced sensor service numbers and decodes heart rate reports.
 *
 * Firmware announces its sensor services (RequestAllDescriptors reply). A service is only trusted
 * when its HID descriptor dictionary exactly matches a known layout. Once a heart rate descriptor
 * was seen, only that service number is accepted; before that, the legacy numbers 19/20/84 are.
 * Tracks `logType` (heartRateStream) so primary-bud handovers re-subscribe cleanly (PR #1065).
 */
internal class SensorReports {
    data class HeartRate(val bpm: Int, val confidence: Int)
    data class Batch(val mappingChanged: Boolean, val heartRate: HeartRate?)

    var motionService: Int? = null
        private set
    var heartRateService: Int? = null
        private set
    var heartRateStream: Int = 0
        private set
    private var heartDescriptorSeen = false
    private var lastDescriptorSequence: Int? = null

    fun receive(data: SensorDataWX): Batch {
        val discovered = discover(data)
        val ackMoved = trackStartAck(data)
        val sample = heartRate(data)
        return Batch(discovered || ackMoved, sample)
    }

    private fun discover(data: SensorDataWX): Boolean {
        if (data.logType !in setOf(1, 3) || data.sensorDescriptorCount !in 1..96) return false
        val announced = data.sensorDescriptorList.mapNotNull { descriptor ->
            val service = descriptor.serviceValue.takeIf { it in 1..127 } ?: return false
            val parsed = SensorDescriptorLayout.parse(descriptor.sensorDescriptor.toByteArray())
            Log.i(TAG, "descriptor service=$service logType=${data.logType} kind=$parsed")
            parsed?.let { service to it }
        }
        // seq restarting at 1 means the buds re-announced from scratch: drop the old mapping.
        val restart = data.seq == 1 && (lastDescriptorSequence ?: 0) > 1
        if (announced.any { item -> announced.any {
                (item.first == it.first) != (item.second == it.second) } }) return false
        var motion = if (restart) null else motionService
        var heart = if (restart) null else heartRateService
        var announcedHeart = false
        for ((service, kind) in announced) when (kind) {
            SensorDescriptorLayout.Kind.MOTION -> { if (heart == service) return false; motion = service }
            SensorDescriptorLayout.Kind.HEART_RATE -> {
                if (motion == service) return false
                heart = service
                announcedHeart = true
            }
        }
        var streamChanged = false
        if (announcedHeart && data.logType != 0) {
            val previousStream = heartRateStream
            heartRateStream = data.logType
            if (previousStream != 0 && previousStream != data.logType) {
                streamChanged = true
            }
        } else if (restart && !announcedHeart) {
            heartRateStream = 0
        }
        val changed = restart || streamChanged || motion != motionService || heart != heartRateService
        motionService = motion
        heartRateService = heart
        heartDescriptorSeen = heartDescriptorSeen || heart != null
        lastDescriptorSequence = data.seq
        return changed
    }

    private fun trackStartAck(data: SensorDataWX): Boolean {
        if (!data.hasStartAck() || data.logType == 0) return false
        val service = data.startAck.serviceValue
        val isHr = if (heartRateService != null) {
            service == heartRateService
        } else {
            !heartDescriptorSeen && service in LEGACY_SERVICES && service != motionService
        }
        if (!isHr) return false
        if (heartRateStream == 0) {
            heartRateStream = data.logType
            return false
        }
        if (heartRateStream != data.logType) {
            heartRateStream = data.logType
            return true
        }
        return false
    }

    private fun heartRate(data: SensorDataWX): HeartRate? {
        if (data.logType !in setOf(1, 3) || !data.hasCommand()) return null
        val service = data.command.serviceValue
        if (heartRateService != null) {
            if (service != heartRateService) return null
        } else if (heartDescriptorSeen || service !in LEGACY_SERVICES || service == motionService) return null
        if (data.logType != 0) {
            if (heartRateStream == 0) heartRateStream = data.logType
            else if (heartRateStream != data.logType) return null
        }
        val bytes = data.command.payload.toByteArray()
        if (bytes.size != 18) {
            Log.d(TAG, "Ignoring HR payload: service=$service logType=${data.logType} size=${bytes.size}")
            return null
        }
        val bpm = bytes[1].toInt() and 255
        val confidence = bytes[2].toInt() and 255
        val tail = bytes.copyOfRange(15, 18)
        val tailMatches = HEART_TAILS.any { it.indices.all { index -> it[index] == tail[index] } }
        if (bpm !in 30..220 || confidence < 0x80 || !tailMatches) {
            val tailHex = tail.joinToString("") { "%02x".format(it) }
            Log.d(TAG, "Rejected HR payload: service=$service logType=${data.logType} confidence=$confidence tail=$tailHex")
            return null
        }
        return HeartRate(bpm, confidence)
    }

    companion object {
        private const val TAG = "SensorReports"
        /** HEARTRATE, HEARTRATEv2 and HEARTRATE_COMMAND before firmware announces its own numbers. */
        val LEGACY_SERVICES = setOf(19, 20, 84)
        private val HEART_TAILS = listOf("100000", "100080", "200000", "208000", "200280", "208280")
            .map { tail -> tail.chunked(2).map { it.toInt(16).toByte() }.toByteArray() }
    }
}
