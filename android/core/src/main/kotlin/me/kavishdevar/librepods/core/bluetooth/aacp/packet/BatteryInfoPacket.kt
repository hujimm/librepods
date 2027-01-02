package me.kavishdevar.librepods.core.bluetooth.aacp.packet

import me.kavishdevar.librepods.core.bluetooth.aacp.types.MessageOpcode
import me.kavishdevar.librepods.core.bluetooth.aacp.types.Opcode
import me.kavishdevar.librepods.core.devices.Battery
import me.kavishdevar.librepods.core.devices.BatteryComponent
import me.kavishdevar.librepods.core.devices.BatterySource
import me.kavishdevar.librepods.core.devices.BatteryStatus
import me.kavishdevar.librepods.core.devices.PacketDestination

data class BatteryInfoPacket(
    val batteries: Set<Battery>,
    override val payload: ByteArray,
): AACPPacket {
    override val destination: PacketDestination = PacketDestination.HOST

    override val type: AACPPacketType = AACPPacketType.MESSAGE
    override val service: Byte = 0x04

    override val opcode: Opcode = MessageOpcode.BATTERY_INFO

    internal fun mergeWith(previous: Set<Battery>, cacheDisconnected: Boolean): Set<Battery> {
        val known = previous.associateBy { it.component }
        val result = if (cacheDisconnected) known.toMutableMap() else mutableMapOf()
        for (reading in batteries) {
            val old = known[reading.component]
            result[reading.component] = when {
                // A missing level can still carry a new status, e.g. 0xff while charging.
                cacheDisconnected && old != null &&
                    (reading.status == BatteryStatus.DISCONNECTED || reading.level !in 0..100) ->
                    old.copy(status = reading.status)
                reading.status == BatteryStatus.DISCONNECTED && reading.level == 0 -> continue
                reading.level !in 0..100 -> continue
                else -> reading
            }
        }
        return result.values.toSet()
    }

    companion object {
        fun parse(
            packet: ByteArray,
        ): BatteryInfoPacket {
            require(packet.size >= 7) { "Missing battery count" }
            val batteryCount = packet[6].toInt() and 0xFF
            val entrySize = 5
            require(batteryCount > 0 && packet.size >= 7 + batteryCount * entrySize) {
                "Invalid battery report: $batteryCount entries in ${packet.size} bytes"
            }

            val payload = packet.sliceArray(6 until packet.size)
            val batteries = mutableSetOf<Battery>()
            for (i in 0 until batteryCount) {
                val offset = 1 + i * entrySize
                val componentByte = payload[offset]
                val component = BatteryComponent.fromAirPodsByte(componentByte)
                val levelByte = payload[offset + 2]
                val level = levelByte.toInt() and 0xFF
                val statusByte = payload[offset + 3]
                val status = BatteryStatus.fromAirPodsByteOrNull(statusByte)
                if (status != null) {
                    batteries.add(Battery(component, level, status, BatterySource.AACP, System.currentTimeMillis()))
                }
            }
            require(batteries.isNotEmpty()) { "No supported battery readings" }

            return BatteryInfoPacket(batteries, payload)
        }
    }
}
