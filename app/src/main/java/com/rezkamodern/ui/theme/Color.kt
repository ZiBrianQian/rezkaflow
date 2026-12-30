package com.rezkamodern.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object RezkaColors {
    var Background by mutableStateOf(Color(0xFF0E1015))
        internal set
    var Surface by mutableStateOf(Color(0xFF171A21))
        internal set
    var SurfaceElevated by mutableStateOf(Color(0xFF202530))
        internal set
    var Border by mutableStateOf(Color(0xFF2A303D))
        internal set
    var AccentRed by mutableStateOf(Color(0xFFE53935))
        internal set
    var AccentRedDark by mutableStateOf(Color(0xFFB71C1C))
        internal set
    val TextPrimary = Color(0xFFF5F6FA)
    val TextSecondary = Color(0xFF9CA3B4)
    val Gold = Color(0xFFF5B400)
    val Success = Color(0xFF2EBD6B)
    val Warning = Color(0xFFF59E0B)
    val OverlayDark = Color(0xCC0A0C10)
    var PillBackground by mutableStateOf(Color(0xB80E1015))
        internal set
    var ShimmerBase by mutableStateOf(Color(0xFF1A1E27))
        internal set
    var ShimmerHighlight by mutableStateOf(Color(0xFF2A3140))
        internal set
}
