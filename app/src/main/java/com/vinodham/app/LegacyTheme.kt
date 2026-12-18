package com.vinodham.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Night = Color(0xFF0E0414)
val SurfaceDark = Color(0xFF1A0B26)
val SurfaceRaised = Color(0xFF2A1440)
val Aqua = Color(0xFFFFB800)
val Gold = Color(0xFFFFC94D)
val Muted = Color(0xFFB9A9C9)

@Composable
fun NavChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(color = if (active) Aqua else SurfaceRaised, shape = RoundedCornerShape(30.dp), modifier = Modifier.clickable { onClick() }) {
        Text(label, color = if (active) Night else Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), fontWeight = FontWeight.Bold)
    }
}
