package com.bombpng.ui.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.bombpng.R
import com.bombpng.engine.Card
import com.bombpng.ui.theme.BombRed
import com.bombpng.ui.theme.Gold

@Composable
fun PlayingCard(
    card: Card,
    modifier: Modifier = Modifier,
    width: Dp = 62.dp,
    selected: Boolean = false,
    order: Int? = null,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(8.dp)
    val ink = if (card.suit.isRed) Color(0xFFC62828) else Color(0xFF212121)
    val border = when {
        selected -> Color(0xFF00E5FF)
        card.isBomb -> Gold
        else -> Color(0xFFBDBDBD)
    }
    Box(
        modifier
            .offset(y = if (selected) (-14).dp else 0.dp)
            .width(width)
            .height(width * 1.42f)
            .alpha(if (dimmed) 0.45f else 1f)
            .clip(shape)
            .background(if (card.isBomb) Color(0xFFFFF3C4) else Color.White)
            .border(if (selected || card.isBomb) 3.dp else 1.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(Modifier.padding(start = 4.dp, top = 2.dp)) {
            Text(card.rank.label, color = ink, fontWeight = FontWeight.Bold, fontSize = (width.value * 0.30f).sp)
            Text(card.suit.symbol, color = ink, fontSize = (width.value * 0.26f).sp)
        }
        Text(
            card.suit.symbol, color = ink, fontSize = (width.value * 0.6f).sp,
            modifier = Modifier.align(Alignment.Center)
        )
        if (card.isBomb) {
            Text(
                "BOMB", color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = (width.value * 0.17f).sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .background(BombRed, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        if (order != null) {
            Text(
                "$order", color = Color.Black, fontWeight = FontWeight.Bold,
                fontSize = (width.value * 0.22f).sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .background(Color(0xFF00E5FF), RoundedCornerShape(50))
                    .padding(horizontal = 5.dp)
            )
        }
    }
}

@Composable
fun CardBack(modifier: Modifier = Modifier, width: Dp = 62.dp, label: String? = null, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .width(width)
            .height(width * 1.42f)
            .clip(shape)
            .background(Color(0xFF8E1B1B))
            // Kalibobo Lighthouse, Madang Province — the card back artwork.
            .border(2.dp, Color.White, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.card_back),
            contentDescription = "Kalibobo Lighthouse card back",
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize()
        )
        if (label != null) {
            Text(
                label, color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = (width.value * 0.30f).sp,
                modifier = Modifier
                    .background(Color(0xCC000000), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
