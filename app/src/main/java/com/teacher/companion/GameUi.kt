package com.teacher.companion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.CircleShape

/** False in the teacher-only edition: hides what only makes sense with learner games. */
var learnerSide = true

// Teaching Companion 2 look: soft gradient pills and clean choice cards in the brand colours.
private val IndigoOn = Brush.verticalGradient(listOf(Color(0xFF6C7DF0), Color(0xFF3E55D6)))
private val TealOn = Brush.verticalGradient(listOf(Color(0xFF3BCBB8), Color(0xFF0E9F8F)))

private fun label(size: Int) = TextStyle(
    fontSize = size.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center,
    shadow = Shadow(Color(0x66000000), Offset(0f, 2f), 3f))

@Composable
fun GameButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, green: Boolean = false,
               enabled: Boolean = true, textSize: Int = 18, height: Dp = 48.dp) {
    val shape = RoundedCornerShape(50)
    Box(modifier.height(height).alpha(if (enabled) 1f else 0.5f).shadow(6.dp, shape)
        .background(if (green) TealOn else IndigoOn, shape)
        .border(2.dp, Color.White.copy(alpha = 0.35f), shape)
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center) { Text(text, style = label(textSize), maxLines = 1) }
}

/** A choice that can be switched on or off (replaces chips and radio rows). */
@Composable
fun GameChoice(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, sub: String? = null,
               enabled: Boolean = true, textSize: Int = 17) {
    val shape = RoundedCornerShape(18.dp)
    val cs = MaterialTheme.colorScheme
    Box(modifier.alpha(if (enabled) 1f else 0.5f).shadow(if (on) 3.dp else 1.dp, shape)
        .background(if (on) cs.primaryContainer else cs.surface, shape)
        .border(if (on) 2.dp else 1.dp, if (on) cs.primary else cs.outlineVariant, shape)
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).background(if (on) cs.primary else cs.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                Text(if (on) "✔" else "", color = cs.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(text, fontSize = textSize.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                if (sub != null) Text(sub, fontSize = 12.sp, color = cs.onSurfaceVariant, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** "Written Production 3" style label of what a game counts towards, for the learner's level. */
fun feedLabel(feeds: String, level: String): String {
    val tags = feeds.split(",").map { it.trim() }.filter { it.isNotEmpty() && it != "none" }
    if (tags.isEmpty()) return "practice only"
    return tags.joinToString(" + ") { t ->
        val feed = t.substringBefore(":"); val n = t.substringAfter(":", "")
        val name = skillsFor(level).firstOrNull { feedOfSkill(it) == feed }?.name ?: feed
        if (n.isEmpty()) name else "$name $n"
    }
}
/** Does a game that counts towards [feeds] cover criterion [ci] (0-based) of the skill with game feed [feed]? */
fun coversCriterion(feeds: String, feed: String, ci: Int) = feeds.split(",").map { it.trim() }.any { it == feed || it == "$feed:${ci + 1}" }

/** Every picture sits in the same rounded white frame, so all cards look the same size. */
@Composable
fun PicFrame(bmp: androidx.compose.ui.graphics.ImageBitmap, w: Dp = 380.dp, h: Dp = 300.dp) {
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.size(width = w, height = h).shadow(6.dp, shape).clip(shape).background(Color.White)
        .border(3.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(12.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Image(bmp, null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
    }
}

/** "How many?" games: the same small picture repeated count times, in tidy rows. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CountedPictures(bmp: androidx.compose.ui.graphics.ImageBitmap, count: Int) {
    val shape = RoundedCornerShape(28.dp)
    androidx.compose.foundation.layout.FlowRow(Modifier.widthIn(max = 640.dp).shadow(6.dp, shape).clip(shape).background(Color.White)
        .border(3.dp, MaterialTheme.colorScheme.outlineVariant, shape).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count.coerceIn(1, 12)) { androidx.compose.foundation.Image(bmp, null, Modifier.size(92.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
    }
}


/** A small picture on a white rounded tile, for buttons and grids (same look as PicFrame). */
@Composable
fun SmallPic(bmp: androidx.compose.ui.graphics.ImageBitmap, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.clip(shape).background(Color.White).padding(4.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Image(bmp, null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
    }
}
