package tm.yyldyz.game

import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*

val GOLD = Color(0xFFFFE066)
val CYAN = Color(0xFF7EE0FF)

@Composable
fun SpacePage(scroll: Boolean = false, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(Color(0xFF05061A), Color(0xFF1B1450))))
        .safeDrawingPadding().padding(16.dp)
        .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
    horizontalAlignment = Alignment.CenterHorizontally, content = content
)

@Composable
fun Logo(size: Dp) {
    val t by rememberInfiniteTransition(label = "logo").animateFloat(
        0f, 2f * PI.toFloat(), infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "t"
    )
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 100f
        drawCircle(CYAN.copy(alpha = 0.12f + 0.06f * sin(t * 2)), 44 * u)
        drawCircle(CYAN.copy(alpha = 0.4f), 44 * u, style = Stroke(u))
        for (i in 0..2) {
            val a = t + i * 2.094f
            drawCircle(GOLD, 3 * u, center + Offset(cos(a) * 44 * u, sin(a) * 44 * u))
        }
        val lift = sin(t * 2) * 3 * u
        fun shape(c: Color, vararg p: Float) = drawPath(Path().apply {
            moveTo(p[0] * u, p[1] * u + lift)
            for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u + lift)
            close()
        }, c)
        shape(Color(0xFFFF6B3D), 44f, 66f, 56f, 66f, 50f, 82f + 4 * sin(t * 12))
        shape(CYAN, 50f, 20f, 60f, 52f, 74f, 70f, 50f, 63f, 26f, 70f, 40f, 52f)
        shape(Color.White, 50f, 32f, 55f, 50f, 50f, 55f, 45f, 50f)
    }
}
