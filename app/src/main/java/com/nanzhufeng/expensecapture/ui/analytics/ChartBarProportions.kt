package com.nanzhufeng.expensecapture.ui.analytics

/** Length is relative to the maximum amount, with no artificial minimum. */
internal fun chartBarFraction(value: Double, maximum: Double): Float {
    if (!value.isFinite() || !maximum.isFinite() || value <= 0.0 || maximum <= 0.0) return 0f
    return (value / maximum).toFloat().coerceIn(0f, 1f)
}
