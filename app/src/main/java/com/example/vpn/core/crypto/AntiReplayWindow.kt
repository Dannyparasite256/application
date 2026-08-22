package com.example.vpn.core.crypto

/**
 * Sliding Bitmask Anti-Replay Protection Window (RFC 4303 / RFC 6479 standard).
 *
 * Tracks packet sequence numbers in a sliding 128-packet window.
 * Rejects duplicate sequence numbers and outdated packets to prevent replay attacks.
 */
class AntiReplayWindow(val windowSize: Int = 128) {

    private var maxSeq: Long = 0
    // 2 x 64-bit words representing a 128-bit bitmap
    private var bitmapHigh: Long = 0
    private var bitmapLow: Long = 0
    private val lock = Any()

    /**
     * Checks whether sequence number is valid (not replayed and not too old).
     * If valid, updates the window state atomically.
     *
     * @param seq Monotonically increasing packet sequence number
     * @return true if packet is accepted, false if replayed or too old
     */
    fun checkAndAdvance(seq: Long): Boolean {
        synchronized(lock) {
            if (seq <= 0) return false

            // First packet received
            if (maxSeq == 0L) {
                maxSeq = seq
                bitmapLow = 1L
                return true
            }

            val diff = seq - maxSeq

            if (diff > 0) {
                // Packet is newer than the highest seen so far
                if (diff >= windowSize) {
                    // Jumped way ahead: clear entire bitmap
                    bitmapHigh = 0L
                    bitmapLow = 1L
                } else {
                    shiftLeft(diff.toInt())
                    bitmapLow = bitmapLow or 1L
                }
                maxSeq = seq
                return true
            } else {
                // Packet is older than maxSeq or duplicate
                val index = (-diff).toInt()
                if (index >= windowSize) {
                    // Out of window (too old)
                    return false
                }

                // Check if already seen in bitmask
                if (isBitSet(index)) {
                    return false // Replayed packet
                }

                // Mark bit as seen
                setBit(index)
                return true
            }
        }
    }

    private fun isBitSet(index: Int): Boolean {
        return if (index < 64) {
            (bitmapLow and (1L shl index)) != 0L
        } else {
            (bitmapHigh and (1L shl (index - 64))) != 0L
        }
    }

    private fun setBit(index: Int) {
        if (index < 64) {
            bitmapLow = bitmapLow or (1L shl index)
        } else {
            bitmapHigh = bitmapHigh or (1L shl (index - 64))
        }
    }

    private fun shiftLeft(shift: Int) {
        if (shift <= 0) return
        if (shift >= 128) {
            bitmapHigh = 0L
            bitmapLow = 0L
        } else if (shift >= 64) {
            val s = shift - 64
            bitmapHigh = bitmapLow shl s
            bitmapLow = 0L
        } else {
            bitmapHigh = (bitmapHigh shl shift) or (bitmapLow ushr (64 - shift))
            bitmapLow = bitmapLow shl shift
        }
    }

    fun reset() {
        synchronized(lock) {
            maxSeq = 0L
            bitmapHigh = 0L
            bitmapLow = 0L
        }
    }

    val highestSequence: Long
        get() = synchronized(lock) { maxSeq }
}
