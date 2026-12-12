package com.example.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EntropyAnalogMeter(entropyValue: Double = 0.998, xParam: Int = 1337) {
    // Calculate (3x + 1) entropy metric
    val collatzValue = (3 * xParam + 1).toDouble()
    val normalizedEntropy = ((entropyValue * 1000) % 100) / 100f

    val infiniteTransition = rememberInfiniteTransition(label = "gauge")
    val needleAngle by infiniteTransition.animateFloat(
        initialValue = -120f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "needle"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MOTOR DE DEFENSA TECNO-NEURAL",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "kumi-aleph-engine@1.0.0 • (3x+1) Entropía",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(200.dp)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val radius = size.minDimension / 2 - 16f

                    // Draw arc background
                    drawArc(
                        color = Color.LightGray.copy(alpha = 0.4f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        style = Stroke(width = 24f, cap = StrokeCap.Round)
                    )

                    // Draw active arc segment
                    drawArc(
                        color = Color(0xFF6200EE),
                        startAngle = 135f,
                        sweepAngle = 270f * (0.8f + normalizedEntropy.toFloat() * 0.2f),
                        useCenter = false,
                        style = Stroke(width = 24f, cap = StrokeCap.Round)
                    )

                    // Draw ticks
                    for (i in 0..10) {
                        val angle = 135f + i * 27f
                        val rad = Math.toRadians(angle.toDouble())
                        val startR = radius - 12f
                        val endR = radius - 4f
                        val start = Offset(
                            center.x + startR * cos(rad).toFloat(),
                            center.y + startR * sin(rad).toFloat()
                        )
                        val end = Offset(
                            center.x + endR * cos(rad).toFloat(),
                            center.y + endR * sin(rad).toFloat()
                        )
                        drawLine(color = Color.Gray, start = start, end = end, strokeWidth = 3f)
                    }

                    // Draw Needle
                    rotate(needleAngle, pivot = center) {
                        drawLine(
                            color = Color.Red,
                            start = center,
                            end = Offset(center.x, center.y - radius + 30f),
                            strokeWidth = 6f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Center pin
                    drawCircle(color = Color.DarkGray, radius = 10f, center = center)
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "η = $entropyValue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "3x+1 = ${collatzValue.toLong()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Jose Francisco Cantoriano Leyva (CALF8712186T5) • Android 14 TPM 2.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}
