package com.kosic.app.backend.dsp

import java.nio.ByteBuffer

/**
 * Kotlin JNI bridge to `rust-core`'s zero-GC native DSP engine (`librust_core.so`).
 * Safely reports [isAvailable] = false if the native library is absent, allowing
 * automatic fallback to the Kotlin DSP implementation.
 */
object RustAudioBridge {

    val isAvailable: Boolean = runCatching {
        System.loadLibrary("rust_core")
        true
    }.getOrDefault(false)

    @JvmStatic
    external fun nativeCreateDsp(): Long

    @JvmStatic
    external fun nativeDestroyDsp(handle: Long)

    @JvmStatic
    external fun nativeConfigure(handle: Long, sampleRate: Int, channels: Int)

    @JvmStatic
    external fun nativeFlush(handle: Long)

    @JvmStatic
    external fun nativeUpdateEq(
        handle: Long,
        enabled: Int,
        preampDb: Float,
        bandsDb: FloatArray,
        bassDb: Float,
        trebleDb: Float,
        balance: Float,
        limiterEnabled: Int,
    )

    @JvmStatic
    external fun nativeUpdateTransition(
        handle: Long,
        bassCut: Float,
        bassCrossoverHz: Float,
        filterSweep: Float,
    )

    @JvmStatic
    external fun nativeProcessPcm16(
        handle: Long,
        directBuffer: ByteBuffer,
        byteCount: Int,
    ): Float

    @JvmStatic
    external fun nativeProcessPcmFloat(
        handle: Long,
        directBuffer: ByteBuffer,
        byteCount: Int,
    ): Float
}
