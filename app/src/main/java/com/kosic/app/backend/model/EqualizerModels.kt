package com.kosic.app.backend.model

data class EqualizerConfig(
    val enabled: Boolean = false,
    val preampDb: Float = 0f,
    val bandGainsDb: List<Float> = List(10) { 0f },
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    val balance: Float = 0f,
    val limiterEnabled: Boolean = true,
    val presetName: String = "Flat",
)

data class EqualizerPreset(
    val id: String,
    val name: String,
    val preampDb: Float = 0f,
    val bandGainsDb: List<Float> = List(10) { 0f },
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    val isBuiltIn: Boolean = false,
)

object EqualizerDefaults {
    val BAND_FREQUENCIES_HZ: FloatArray = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f,
    )
    val BAND_LABELS: List<String> = listOf(
        "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K",
    )

    val builtInPresets: List<EqualizerPreset> = listOf(
        EqualizerPreset("flat", "Flat", 0f, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0f, 0f, true),
        EqualizerPreset("bass_boost", "Bass Boost", -1.5f, listOf(6.5f, 5.5f, 4.0f, 2.0f, 0.5f, 0f, 0f, 0.5f, 1.0f, 1.5f), 2.5f, 0f, true),
        EqualizerPreset("treble_boost", "Treble Boost", -1.0f, listOf(0f, 0f, 0f, 0f, 0.5f, 1.5f, 3.0f, 4.5f, 5.5f, 6.0f), 0f, 2.5f, true),
        EqualizerPreset("vocal", "Vocal", -0.5f, listOf(-2.0f, -1.5f, -0.5f, 1.5f, 3.5f, 4.5f, 3.5f, 1.5f, 0f, -1.0f), 0f, 0.5f, true),
        EqualizerPreset("rock", "Rock", -1.5f, listOf(4.5f, 3.5f, 2.0f, 0.5f, -1.0f, -0.5f, 1.5f, 3.5f, 4.5f, 4.0f), 1.0f, 1.0f, true),
        EqualizerPreset("pop", "Pop", -1.0f, listOf(-1.0f, 1.5f, 3.0f, 3.5f, 2.0f, 0f, -0.5f, 1.5f, 2.5f, 2.0f), 0.5f, 0.5f, true),
        EqualizerPreset("jazz", "Jazz", -0.5f, listOf(2.5f, 2.0f, 1.0f, 1.5f, -1.0f, -1.0f, 0.5f, 2.0f, 3.0f, 3.5f), 0.5f, 1.0f, true),
        EqualizerPreset("classical", "Classical", -0.5f, listOf(3.0f, 2.5f, 1.5f, 0.5f, -0.5f, -0.5f, 0f, 1.5f, 2.5f, 3.5f), 0f, 0.5f, true),
        EqualizerPreset("electronic", "Electronic", -2.0f, listOf(5.5f, 4.5f, 2.5f, 0f, -1.5f, 0.5f, 2.0f, 3.5f, 4.5f, 5.0f), 2.0f, 1.5f, true),
        EqualizerPreset("acoustic", "Acoustic", -0.5f, listOf(2.5f, 2.0f, 1.5f, 0.5f, 1.5f, 1.5f, 2.0f, 2.5f, 2.0f, 1.0f), 0.5f, 0.5f, true),
        EqualizerPreset("loudness", "Loudness", -2.0f, listOf(5.0f, 4.0f, 2.0f, 0f, -1.5f, -1.0f, 0.5f, 2.5f, 4.5f, 5.0f), 1.5f, 1.5f, true),
    )
}
