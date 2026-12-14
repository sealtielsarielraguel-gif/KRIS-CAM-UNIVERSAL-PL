package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldForest
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldLuxury
import com.example.ui.theme.MetatronGold
import com.example.ui.theme.MetatronGoldBright
import com.example.ui.theme.MetatronSilver
import com.example.ui.theme.MetatronSilverBright
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusNeutral
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarning
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rysuje świętą geometrię Sześcianu Metatrona (13 węzłów okręgów oraz linie konstrukcyjne)
 * w kolorze metalicznego złota i srebra na ciemnym tle szmaragdowo-obsydianowym.
 */
fun DrawScope.drawMetatronsCube(
  center: Offset,
  radius: Float,
  goldColor: Color,
  silverColor: Color,
  emeraldGlow: Color,
  alphaScale: Float = 1f
) {
  if (radius <= 0f || alphaScale <= 0.01f) return
  val nodeRadius = radius * 0.21f
  val innerRingR = radius * 0.42f
  val outerRingR = radius * 0.84f

  val nodes = ArrayList<Offset>(13)
  nodes.add(center)
  for (i in 0 until 6) {
    val angle = (i * 60.0 - 90.0) * PI / 180.0
    nodes.add(
      Offset(
        x = center.x + (innerRingR * cos(angle)).toFloat(),
        y = center.y + (innerRingR * sin(angle)).toFloat()
      )
    )
  }
  for (i in 0 until 6) {
    val angle = (i * 60.0 - 90.0) * PI / 180.0
    nodes.add(
      Offset(
        x = center.x + (outerRingR * cos(angle)).toFloat(),
        y = center.y + (outerRingR * sin(angle)).toFloat()
      )
    )
  }

  // Złoto-srebrne linie łączące wszystkie 13 centrów (Sześcian Metatrona)
  for (i in nodes.indices) {
    for (j in i + 1 until nodes.size) {
      val isOuterEdge = i >= 7 && j >= 7
      val lineColor = if ((i + j) % 2 == 0) {
        goldColor.copy(alpha = (if (isOuterEdge) 0.34f else 0.19f) * alphaScale)
      } else {
        silverColor.copy(alpha = (if (isOuterEdge) 0.28f else 0.15f) * alphaScale)
      }
      drawLine(
        color = lineColor,
        start = nodes[i],
        end = nodes[j],
        strokeWidth = if (isOuterEdge) 1.5f else 1.0f
      )
    }
  }

  // 13 okręgów węzłowych w srebrze i złocie
  nodes.forEachIndexed { idx, pt ->
    val circleColor = when {
      idx == 0 -> emeraldGlow.copy(alpha = 0.50f * alphaScale)
      idx <= 6 -> goldColor.copy(alpha = 0.32f * alphaScale)
      else -> silverColor.copy(alpha = 0.28f * alphaScale)
    }
    drawCircle(
      color = circleColor,
      radius = nodeRadius,
      center = pt,
      style = Stroke(width = if (idx == 0) 2.2f else 1.2f)
    )
  }

  // Zewnętrzny pierścień kalibracyjny
  drawCircle(
    color = goldColor.copy(alpha = 0.26f * alphaScale),
    radius = radius,
    center = center,
    style = Stroke(width = 1.6f)
  )
}

@Composable
fun MetatronBackgroundCanvas(
  intensity: Float,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            ObsidianVoid,
            Color(0xFF091410),
            ObsidianVoid
          )
        )
      )
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            EmeraldForest.copy(alpha = 0.28f),
            Color.Transparent
          ),
          center = Offset(size.width * 0.5f, size.height * 0.18f),
          radius = size.maxDimension * 0.55f
        ),
        radius = size.maxDimension * 0.55f,
        center = Offset(size.width * 0.5f, size.height * 0.18f)
      )

      val geoRadius = size.minDimension * 0.44f
      drawMetatronsCube(
        center = Offset(size.width * 0.85f, size.height * 0.14f),
        radius = geoRadius,
        goldColor = MetatronGold,
        silverColor = MetatronSilver,
        emeraldGlow = EmeraldGlow,
        alphaScale = intensity.coerceIn(0f, 1f) * 0.65f
      )
    }
  }
}

@Composable
fun MetatronSealBadge(
  size: Dp = 44.dp,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier.size(size),
    contentAlignment = Alignment.Center
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawMetatronsCube(
        center = Offset(this.size.width / 2f, this.size.height / 2f),
        radius = this.size.minDimension * 0.46f,
        goldColor = MetatronGoldBright,
        silverColor = MetatronSilverBright,
        emeraldGlow = EmeraldLuxury,
        alphaScale = 1f
      )
    }
  }
}

@Composable
fun MetatronLuxuryCard(
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  val borderBrush = Brush.linearGradient(
    colors = if (highlighted) {
      listOf(EmeraldGlow, MetatronGoldBright, EmeraldLuxury)
    } else {
      listOf(
        MetatronGold.copy(alpha = 0.45f),
        MetatronSilver.copy(alpha = 0.30f),
        EmeraldDeep.copy(alpha = 0.35f)
      )
    }
  )
  val containerColor = if (highlighted) Color(0xFF12231D) else BasaltSurface

  if (onClick != null) {
    Card(
      onClick = onClick,
      modifier = modifier.fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = BorderStroke(1.dp, borderBrush),
      elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
      Column(modifier = Modifier.padding(16.dp), content = content)
    }
  } else {
    Card(
      modifier = modifier.fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = containerColor),
      border = BorderStroke(1.dp, borderBrush),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
      Column(modifier = Modifier.padding(16.dp), content = content)
    }
  }
}

@Composable
fun GoldSilverDivider(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(1.dp)
      .background(
        Brush.horizontalGradient(
          colors = listOf(
            Color.Transparent,
            MetatronGold.copy(alpha = 0.6f),
            MetatronSilver.copy(alpha = 0.7f),
            EmeraldLuxury.copy(alpha = 0.5f),
            Color.Transparent
          )
        )
      )
  )
}

@Composable
fun StatusPill(
  text: String,
  tone: PillTone,
  modifier: Modifier = Modifier
) {
  val (dotColor, bgColor, borderColor) = when (tone) {
    PillTone.ONLINE -> Triple(StatusOnline, EmeraldForest.copy(alpha = 0.45f), EmeraldLuxury.copy(alpha = 0.6f))
    PillTone.WARNING -> Triple(StatusWarning, Color(0xFF3A2807), StatusWarning.copy(alpha = 0.55f))
    PillTone.ERROR -> Triple(StatusError, Color(0xFF3B1012), StatusError.copy(alpha = 0.6f))
    PillTone.GOLD -> Triple(MetatronGoldBright, Color(0xFF282009), MetatronGold.copy(alpha = 0.6f))
    PillTone.NEUTRAL -> Triple(StatusNeutral, Color(0xFF1A2421), MetatronSilver.copy(alpha = 0.35f))
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bgColor,
    border = BorderStroke(0.8.dp, borderColor)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(dotColor)
      )
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MetatronSilverBright,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

enum class PillTone {
  ONLINE, WARNING, ERROR, GOLD, NEUTRAL
}

@Composable
fun SectionHeaderBanner(
  title: String,
  subtitle: String,
  icon: ImageVector,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(
        Brush.horizontalGradient(
          colors = listOf(Color(0xFF0E1D17), Color(0xFF14241E), Color(0xFF0E1915))
        )
      )
      .border(
        width = 1.dp,
        brush = Brush.horizontalGradient(
          listOf(MetatronGold.copy(alpha = 0.5f), MetatronSilver.copy(alpha = 0.4f))
        ),
        shape = RoundedCornerShape(16.dp)
      )
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .size(42.dp)
        .clip(CircleShape)
        .background(EmeraldForest.copy(alpha = 0.6f))
        .border(1.dp, MetatronGold.copy(alpha = 0.7f), CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = MetatronGoldBright,
        modifier = Modifier.size(22.dp)
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MetatronSilverBright,
        fontWeight = FontWeight.Bold
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = EmeraldGlow,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun EmptyMetatronState(
  icon: ImageVector,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null
) {
  MetatronLuxuryCard(modifier = modifier) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(contentAlignment = Alignment.Center) {
        MetatronSealBadge(size = 86.dp)
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = MetatronGoldBright,
          modifier = Modifier.size(28.dp)
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MetatronSilverBright,
        textAlign = TextAlign.Center
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
      if (action != null) {
        Spacer(modifier = Modifier.height(16.dp))
        action()
      }
    }
  }
}
