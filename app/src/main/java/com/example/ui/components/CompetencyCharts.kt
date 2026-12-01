package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyStudyBar
import com.example.model.SubjectCompetency
import com.example.ui.theme.SubjectEnglishColor
import com.example.ui.theme.SubjectHistoryGeoColor
import com.example.ui.theme.SubjectLiteratureColor
import com.example.ui.theme.SubjectMathColor
import com.example.ui.theme.SubjectScienceColor
import com.example.ui.theme.SubjectTechCivicsColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun subjectAccentColor(subject: String): Color {
    val lower = subject.lowercase()
    return when {
        lower.contains("toán") -> SubjectMathColor
        lower.contains("văn") -> SubjectLiteratureColor
        lower.contains("anh") -> SubjectEnglishColor
        lower.contains("khoa học") || lower.contains("khtn") -> SubjectScienceColor
        lower.contains("lịch sử") || lower.contains("địa") -> SubjectHistoryGeoColor
        else -> SubjectTechCivicsColor
    }
}

fun shortSubjectLabel(subject: String): String = when {
    subject.contains("Khoa học", ignoreCase = true) -> "KHTN"
    subject.contains("Lịch sử", ignoreCase = true) -> "Sử-Địa"
    subject.contains("Tiếng Anh", ignoreCase = true) -> "Anh"
    subject.contains("Ngữ văn", ignoreCase = true) -> "Văn"
    else -> subject
}

@Composable
fun SubjectCompetencyRadarChart(
    competencies: List<SubjectCompetency>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val secondaryColor = MaterialTheme.colorScheme.secondary

    if (competencies.size < 3) {
        Text(
            text = "Chưa đủ dữ liệu môn học để vẽ biểu đồ năng lực.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(16.dp)
        )
        return
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxRadius = min(size.width, size.height) * 0.34f
                val count = competencies.size
                val angleStep = (2.0 * PI / count).toFloat()
                val startAngle = (-PI / 2.0).toFloat()

                // Concentric web rings (25%, 50%, 75%, 100%)
                listOf(0.25f, 0.5f, 0.75f, 1.0f).forEach { level ->
                    val r = maxRadius * level
                    val ringPath = Path()
                    for (i in 0 until count) {
                        val angle = startAngle + i * angleStep
                        val x = cx + r * cos(angle)
                        val y = cy + r * sin(angle)
                        if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
                    }
                    ringPath.close()
                    drawPath(
                        path = ringPath,
                        color = gridColor.copy(alpha = if (level == 1f) 0.9f else 0.5f),
                        style = Stroke(width = if (level == 1f) 2.5f else 1.5f)
                    )
                }

                // Spokes
                for (i in 0 until count) {
                    val angle = startAngle + i * angleStep
                    val x = cx + maxRadius * cos(angle)
                    val y = cy + maxRadius * sin(angle)
                    drawLine(
                        color = gridColor.copy(alpha = 0.6f),
                        start = Offset(cx, cy),
                        end = Offset(x, y),
                        strokeWidth = 1.5f
                    )
                }

                // Data polygon
                val dataPath = Path()
                val vertices = mutableListOf<Offset>()
                competencies.forEachIndexed { index, item ->
                    val ratio = (item.scorePercent.coerceIn(10, 100)) / 100f
                    val r = maxRadius * ratio
                    val angle = startAngle + index * angleStep
                    val pt = Offset(cx + r * cos(angle), cy + r * sin(angle))
                    vertices.add(pt)
                    if (index == 0) dataPath.moveTo(pt.x, pt.y) else dataPath.lineTo(pt.x, pt.y)
                }
                dataPath.close()

                drawPath(
                    path = dataPath,
                    color = primaryColor.copy(alpha = 0.25f)
                )
                drawPath(
                    path = dataPath,
                    color = primaryColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                vertices.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = Color.White,
                        radius = 7f,
                        center = pt
                    )
                    drawCircle(
                        color = if (competencies[idx].scorePercent >= 80) primaryColor else secondaryColor,
                        radius = 5f,
                        center = pt
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Subject legend chips with scores
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            competencies.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { item ->
                        val accent = subjectAccentColor(item.subject)
                        Surface(
                            color = accent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = shortSubjectLabel(item.subject),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.scorePercent}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun WeeklyStudyBarChart(
    bars: List<DailyStudyBar>,
    dailyTargetMinutes: Int,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val targetLineColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val maxMinutes = maxOf(
        dailyTargetMinutes.coerceAtLeast(30),
        bars.maxOfOrNull { it.minutes } ?: 60
    ).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(horizontal = 6.dp)
        ) {
            val count = bars.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = slotWidth * 0.48f
            val chartHeight = size.height - 12f

            // Target dashed line
            val targetRatio = (dailyTargetMinutes / maxMinutes).coerceIn(0f, 1f)
            val targetY = chartHeight - (chartHeight * targetRatio)
            drawLine(
                color = targetLineColor.copy(alpha = 0.7f),
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            bars.forEachIndexed { idx, bar ->
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                // Background track
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.6f),
                    topLeft = Offset(left, 6f),
                    size = Size(barWidth, chartHeight - 6f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val ratio = (bar.minutes / maxMinutes).coerceIn(0f, 1f)
                val h = ((chartHeight - 6f) * ratio).coerceAtLeast(if (bar.minutes > 0) 10f else 0f)
                if (h > 0f) {
                    drawRoundRect(
                        color = if (bar.minutes >= dailyTargetMinutes) barColor else barColor.copy(alpha = 0.72f),
                        topLeft = Offset(left, chartHeight - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { bar ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${bar.minutes}p",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStudyIllustrationCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_study),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(14.dp))
                action()
            }
        }
    }
}
