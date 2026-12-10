package com.example.ui.stories

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

data class BobiFilterPreset(
    val name: String,
    val matrix: ColorMatrix?
)

val BobiStoryFilters: List<BobiFilterPreset> = listOf(
    BobiFilterPreset("Original", null),
    BobiFilterPreset("Bright", ColorMatrix(floatArrayOf(
        1.15f, 0f, 0f, 0f, 18f,
        0f, 1.15f, 0f, 0f, 18f,
        0f, 0f, 1.15f, 0f, 18f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Warm Coffee", ColorMatrix(floatArrayOf(
        1.18f, 0.08f, 0f, 0f, 14f,
        0.04f, 1.05f, 0f, 0f, 6f,
        0f, 0f, 0.85f, 0f, -8f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Cool", ColorMatrix(floatArrayOf(
        0.92f, 0f, 0.05f, 0f, 0f,
        0f, 1.02f, 0.06f, 0f, 4f,
        0f, 0.05f, 1.22f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("B&W", ColorMatrix().apply { setToSaturation(0f) }),
    BobiFilterPreset("Vintage", ColorMatrix(floatArrayOf(
        0.9f, 0.25f, 0.1f, 0f, 10f,
        0.1f, 0.85f, 0.1f, 0f, 8f,
        0.05f, 0.15f, 0.65f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Neon", ColorMatrix(floatArrayOf(
        1.35f, -0.1f, 0.1f, 0f, 5f,
        -0.05f, 1.3f, 0.1f, 0f, 10f,
        0.1f, 0f, 1.4f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Hazy", ColorMatrix(floatArrayOf(
        0.9f, 0.05f, 0.05f, 0f, 28f,
        0.05f, 0.9f, 0.05f, 0f, 28f,
        0.05f, 0.05f, 0.9f, 0f, 28f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Dark Espresso", ColorMatrix(floatArrayOf(
        0.82f, 0.05f, 0f, 0f, -12f,
        0.02f, 0.72f, 0f, 0f, -14f,
        0f, 0f, 0.62f, 0f, -18f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Milk Latte", ColorMatrix(floatArrayOf(
        1.08f, 0.12f, 0.06f, 0f, 22f,
        0.06f, 1.04f, 0.04f, 0f, 18f,
        0.02f, 0.04f, 0.92f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Golden Hour", ColorMatrix(floatArrayOf(
        1.25f, 0.12f, 0f, 0f, 16f,
        0.06f, 1.12f, 0f, 0f, 8f,
        0f, 0f, 0.78f, 0f, -6f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Peach", ColorMatrix(floatArrayOf(
        1.15f, 0.1f, 0.05f, 0f, 18f,
        0.05f, 1.02f, 0.05f, 0f, 10f,
        0.02f, 0.05f, 0.98f, 0f, 8f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Mocha", ColorMatrix(floatArrayOf(
        0.95f, 0.15f, 0.05f, 0f, -5f,
        0.08f, 0.88f, 0.05f, 0f, -8f,
        0.02f, 0.05f, 0.76f, 0f, -10f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Sepia", ColorMatrix(floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Fade", ColorMatrix(floatArrayOf(
        0.85f, 0f, 0f, 0f, 24f,
        0f, 0.85f, 0f, 0f, 24f,
        0f, 0f, 0.85f, 0f, 24f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Crisp", ColorMatrix(floatArrayOf(
        1.25f, 0f, 0f, 0f, -15f,
        0f, 1.25f, 0f, 0f, -15f,
        0f, 0f, 1.25f, 0f, -15f,
        0f, 0f, 0f, 1f, 0f
    ))),
    BobiFilterPreset("Velvet", ColorMatrix(floatArrayOf(
        1.05f, 0.04f, 0.08f, 0f, 6f,
        0f, 0.96f, 0.05f, 0f, 4f,
        0.04f, 0f, 1.08f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f
    )))
)

fun colorFilterForName(name: String): ColorFilter? {
    val preset = BobiStoryFilters.firstOrNull { it.name == name } ?: return null
    return preset.matrix?.let { ColorFilter.colorMatrix(it) }
}
