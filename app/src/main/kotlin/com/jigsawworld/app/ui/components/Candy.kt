package com.jigsawworld.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.res.painterResource
import com.jigsawworld.app.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jigsawworld.app.ui.theme.JigsawColors

/** Candy Arcade (direction B) shared pieces: gradient world, HUD pills, chunky buttons. */

// Multi-stop blend so purple -> pink -> blue has no visible band transitions.
val CandyGradient = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to JigsawColors.CandyPurple,
        0.22f to Color(0xFF9C27C8),
        0.42f to JigsawColors.CandyPink,
        0.62f to Color(0xFFB0309E),
        0.82f to Color(0xFF6A3DF0),
        1.0f to JigsawColors.CandyBlue,
    ),
)

/** Accent footer colour per collection, cycled by catalog order. */
fun collectionAccent(index: Int): Color = when (index % 6) {
    0 -> JigsawColors.CandyTeal
    1 -> JigsawColors.CandyOrange
    2 -> Color(0xFF3D8BFD)
    3 -> Color(0xFF9B5DE5)
    4 -> Color(0xFFF15BB5)
    else -> Color(0xFF00BBF9)
}

@Composable
fun CandyBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Clean gradient only: no edge blobs that read as artifacts (#19).
    Box(modifier = modifier.fillMaxSize().background(CandyGradient)) {
        content()
    }
}

@Composable
fun HudPill(text: String, container: Color, contentColor: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(text = text, color = contentColor, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

/** Gold coin balance pill: vector coin icon + amount, candy style. */
@Composable
fun CoinPill(balance: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(Color(0xFFFFF3C4))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_coin),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = balance.toString(),
            color = Color(0xFF92400E),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
        )
    }
}

/** Big chunky game button with a darker 3D bottom edge. */
@Composable
fun ChunkyButton(
    title: String,
    subtitle: String? = null,
    container: Color = JigsawColors.CandyGreen,
    edge: Color = JigsawColors.CandyGreenDark,
    contentColor: Color = Color.White,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier.matchParentSize().offset(y = 6.dp)
                .clip(RoundedCornerShape(26.dp)).background(edge),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(container.copy(alpha = 0.92f), container),
                    ),
                )
                .border(3.dp, Color.White, RoundedCornerShape(26.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "▶", color = contentColor, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = contentColor,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 32.sp,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = contentColor.copy(alpha = 0.95f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** Chunky progress bar with a white track, as in the B prototype. */
@Composable
fun CandyProgress(
    fraction: Float,
    modifier: Modifier = Modifier,
    fill: Color = JigsawColors.CandyYellow,
    track: Color = Color.White.copy(alpha = 0.9f),
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(fill),
        )
    }
}

@Composable
fun StarRow(earned: Int, total: Int = 3, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(total) { index ->
            Text(
                text = "★",
                color = if (index < earned) JigsawColors.CandyYellow
                else Color.White.copy(alpha = 0.45f),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}
