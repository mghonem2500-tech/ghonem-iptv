package com.ghonem.iptv.dns

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import kotlin.concurrent.thread

/**
 * A DNS-only VPN.
 *
 * The tunnel carries nothing but the two resolver addresses, so ordinary traffic never
 * goes through it. Queries that arrive on the tunnel are forwarded out of a protected
 * socket and the answers are written back, which is the same shape as Cloudflare's app.
 *
 * If anything in here fails, the service stops itself: a half-working tunnel would take
 * the phone's name resolution down with it, and stopping hands DNS back to the system.
 */
class FastDnsVpnService : VpnService() {

    private var tunnel: ParcelFileDescriptor? = null
    private var worker: Thread? = null

    @Volatile
    private var running = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_STICKY
        startForegroundQuietly()
        if (!openTunnel()) {
            // Another VPN may already own the only tunnel, or consent was revoked.
            // Either way the switch must go back to off and say so.
            com.ghonem.iptv.data.Store(this).saveFastDnsFailure()
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        worker = thread(name = "fast-dns", isDaemon = true) { pump() }
        return START_STICKY
    }

    private fun openTunnel(): Boolean {
        return try {
            val builder = Builder()
                .setSession(SESSION)
                .setMtu(1500)
                .addAddress(LOCAL_ADDRESS, 32)
                .addDnsServer(PRIMARY)
                .addDnsServer(SECONDARY)
                .addRoute(PRIMARY, 32)
                .addRoute(SECONDARY, 32)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            tunnel = builder.establish()
            tunnel != null
        } catch (e: Exception) {
            Log.w(TAG, "tunnel refused: " + e.message)
            false
        }
    }

    /** A DNS-only VPN still has to show the system's VPN notification while it runs. */
    private fun startForegroundQuietly() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL, SESSION, NotificationManager.IMPORTANCE_LOW)
                )
            }
            val notification: Notification = Notification.Builder(this, CHANNEL)
                .setContentTitle(SESSION)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setOngoing(true)
                .build()
            startForeground(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.w(TAG, "foreground refused: " + e.message)
        }
    }

    private fun pump() {
        val input = tunnel ?: return
        val source = FileInputStream(input.fileDescriptor)
        val sink = FileOutputStream(input.fileDescriptor)
        val buffer = ByteArray(32767)
        val socket = DatagramSocket()
        try {
            protect(socket)
        } catch (e: Exception) {
            Log.w(TAG, "protect failed: " + e.message)
            stopSelf()
            return
        }
        socket.soTimeout = READ_TIMEOUT_MS
        while (running) {
            val read = try {
                source.read(buffer)
            } catch (e: Exception) {
                break
            }
            if (read <= 0) continue
            val answer = try {
                forward(buffer, read, socket)
            } catch (e: Exception) {
                Log.w(TAG, "query dropped: " + e.message)
                null
            } ?: continue
            try {
                sink.write(answer)
            } catch (e: Exception) {
                break
            }
        }
        try {
            socket.close()
        } catch (e: Exception) {
            // nothing to do
        }
    }

    /** Turns one tunnelled DNS packet into the same query sent for real, then the reply back. */
    private fun forward(packet: ByteArray, length: Int, socket: DatagramSocket): ByteArray? {
        if (length < 28) return null
        if ((packet[0].toInt() shr 4) != 4) return null
        if (packet[9].toInt() != 17) return null
        val ipHeader = (packet[0].toInt() and 0x0f) * 4
        if (length < ipHeader + 8) return null
        val totalLength = ((packet[2].toInt() and 0xff) shl 8) or (packet[3].toInt() and 0xff)
        if (totalLength > length || totalLength <= ipHeader + 8) return null
        val sourceIp = packet.copyOfRange(12, 16)
        val destIp = packet.copyOfRange(16, 20)
        val sourcePort = ((packet[ipHeader].toInt() and 0xff) shl 8) or (packet[ipHeader + 1].toInt() and 0xff)
        val destPort = ((packet[ipHeader + 2].toInt() and 0xff) shl 8) or (packet[ipHeader + 3].toInt() and 0xff)
        val payload = packet.copyOfRange(ipHeader + 8, totalLength)
        if (payload.isEmpty()) return null

        val address = InetAddress.getByAddress(destIp)
        val request = DatagramPacket(payload, payload.size, InetSocketAddress(address, destPort))
        socket.send(request)

        val replyBuffer = ByteArray(4096)
        val reply = DatagramPacket(replyBuffer, replyBuffer.size)
        socket.receive(reply)

        return buildReply(
            sourceIp = destIp,
            destIp = sourceIp,
            sourcePort = destPort,
            destPort = sourcePort,
            payload = replyBuffer.copyOfRange(0, reply.length)
        )
    }

    private fun buildReply(
        sourceIp: ByteArray,
        destIp: ByteArray,
        sourcePort: Int,
        destPort: Int,
        payload: ByteArray
    ): ByteArray {
        val udpLength = 8 + payload.size
        val totalLength = 20 + udpLength
        val packet = ByteArray(totalLength)
        packet[0] = 0x45
        packet[1] = 0
        packet[2] = ((totalLength shr 8) and 0xff).toByte()
        packet[3] = (totalLength and 0xff).toByte()
        packet[4] = 0
        packet[5] = 0
        packet[6] = 0x40
        packet[7] = 0
        packet[8] = 64
        packet[9] = 17
        packet[10] = 0
        packet[11] = 0
        System.arraycopy(sourceIp, 0, packet, 12, 4)
        System.arraycopy(destIp, 0, packet, 16, 4)
        val headerChecksum = checksum(packet, 0, 20)
        packet[10] = ((headerChecksum shr 8) and 0xff).toByte()
        packet[11] = (headerChecksum and 0xff).toByte()
        packet[20] = ((sourcePort shr 8) and 0xff).toByte()
        packet[21] = (sourcePort and 0xff).toByte()
        packet[22] = ((destPort shr 8) and 0xff).toByte()
        packet[23] = (destPort and 0xff).toByte()
        packet[24] = ((udpLength shr 8) and 0xff).toByte()
        packet[25] = (udpLength and 0xff).toByte()
        packet[26] = 0
        packet[27] = 0
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }

    private fun checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var index = offset
        var remaining = length
        while (remaining > 1) {
            sum += ((data[index].toInt() and 0xff) shl 8) or (data[index + 1].toInt() and 0xff)
            index += 2
            remaining -= 2
        }
        if (remaining == 1) sum += (data[index].toInt() and 0xff) shl 8
        while ((sum shr 16) != 0) sum = (sum and 0xffff) + (sum shr 16)
        return sum.inv() and 0xffff
    }

    override fun onDestroy() {
        running = false
        worker?.interrupt()
        worker = null
        try {
            tunnel?.close()
        } catch (e: Exception) {
            // nothing to do
        }
        tunnel = null
        super.onDestroy()
    }

    override fun onRevoke() {
        onDestroy()
        super.onRevoke()
    }

    companion object {
        const val SESSION = "DNS سريع"
        private const val TAG = "GhonemIPTV"
        private const val CHANNEL = "fast_dns"
        private const val NOTIFICATION_ID = 4711
        private const val PRIMARY = "1.1.1.1"
        private const val SECONDARY = "1.0.0.1"
        private const val LOCAL_ADDRESS = "10.111.222.1"
        private const val READ_TIMEOUT_MS = 4000

        fun start(context: Context) {
            val intent = Intent(context, FastDnsVpnService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FastDnsVpnService::class.java))
        }

        /** The system's consent screen, or null when consent is already on file. */
        fun consentIntent(context: Context): Intent? = VpnService.prepare(context)
    }
}
