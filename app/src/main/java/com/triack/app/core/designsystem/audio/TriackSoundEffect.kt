package com.triack.app.core.designsystem.audio

import androidx.compose.runtime.Immutable

@Immutable
enum class SoundProfile(val label: String) {
    CRYSTAL("Crystal Glass"),
    MECHANICAL("Tactile Key"),
    AMBIENT("Warm Felt"),
    SILENT("Muted"),
    ;

    companion object {
        fun fromNameOrDefault(name: String?): SoundProfile =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CRYSTAL
    }
}

enum class TriackSoundEffect(val baseGainMultiplier: Float) {
    CLICK(0.55f),
    TAB_TICK(0.45f),
    STEP(0.42f),
    TOGGLE_ON(0.65f),
    TOGGLE_OFF(0.58f),
    COMPLETE(0.88f),
    SHEET_OPEN(0.52f),
    REJECT(0.62f),
}
