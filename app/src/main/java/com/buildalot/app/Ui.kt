package com.buildalot.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Gold = Color(0xFFFFD24A)
val Wood = Color(0xFF4A2E14)
val WoodLight = Color(0xFF7A5230)
val Grass = Color(0xFF3E7A3A)

@Composable
fun Sprite(id: Int, modifier: Modifier = Modifier, frame: Int = 0, scale: ContentScale = ContentScale.Fit, alpha: Float = 1f) {
    val b = Assets.img(id, frame) ?: return
    Image(b, null, modifier.alpha(alpha), contentScale = scale, filterQuality = FilterQuality.None)
}

@Composable
fun GText(t: String, size: TextUnit = 16.sp, color: Color = Color.White, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, bold: Boolean = true) {
    Text(t, modifier, color = color, fontSize = size, textAlign = align, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        style = TextStyle(shadow = Shadow(Color.Black, Offset(2f, 2f), 3f)))
}

@Composable
fun GButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip8().background(Brush.verticalGradient(if (enabled) listOf(Color(0xFF58B04A), Color(0xFF2E7A2A)) else listOf(Color(0xFF777777), Color(0xFF444444))))
            .border(BorderStroke(2.dp, Gold), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { GText(text, 17.sp, align = TextAlign.Center) }
}

private fun Modifier.clip8() = this.clip(RoundedCornerShape(10.dp))

/** Деревянная панель/диалог в стиле оригинала. */
@Composable
fun WoodPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.background(Brush.verticalGradient(listOf(WoodLight, Wood)), RoundedCornerShape(12.dp))
            .border(BorderStroke(3.dp, Gold), RoundedCornerShape(12.dp)).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, content = content
    )
}

fun money(v: Int): String = "%,d".format(v)
