package com.personal.digitalvault.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.digitalvault.data.db.DocumentEntity
import com.personal.digitalvault.util.daysLeft
import com.personal.digitalvault.util.statusText

private val Red = Color(0xFFE5533D)
private val Gold = Color(0xFFF2A33C)
private val Green = Color(0xFF5FB38A)

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = text,
        color = if (selected) colors.onPrimary else colors.onSurface,
        fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.primary else colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
fun ExpiryRing(days: Long?, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outline
    val color: Color
    val fraction: Float
    val label: String
    when {
        days == null -> { color = track; fraction = 0f; label = "–" }
        days < 0 -> { color = Red; fraction = 1f; label = "!" }
        else -> {
            fraction = (days / 365f).coerceIn(0.06f, 1f)
            color = if (days <= 30) Red else if (days <= 90) Gold else Green
            label = if (days > 99) "${days / 30}m" else "${days}d"
        }
    }
    Box(modifier = modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = stroke)
            if (fraction > 0f) {
                drawArc(color, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = stroke)
            }
        }
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun DocRow(doc: DocumentEntity, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ext = doc.storedFile.substringAfterLast('.').uppercase()
    val days = daysLeft(doc.expiryDay)
    val statusColor = when {
        days == null -> colors.onSurfaceVariant
        days <= 30 -> Red
        days <= 90 -> Gold
        else -> colors.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background),
            contentAlignment = Alignment.Center
        ) {
            Text(ext, color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(doc.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(statusText(doc.expiryDay), color = statusColor, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        ExpiryRing(days)
    }
}
