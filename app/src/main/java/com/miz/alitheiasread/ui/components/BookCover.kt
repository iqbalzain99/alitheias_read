package com.miz.alitheiasread.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import com.miz.alitheiasread.ui.theme.AccentRed
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.miz.alitheiasread.data.Book

// ponytail: deterministic color per book, no Palette dep; upgrade to cover
// dominant-color extraction if fallbacks should match each cover.
private val CoverPalette = listOf(
    Color(0xFF6B2737), Color(0xFF2F4A2F), Color(0xFF1F3A5F), Color(0xFF5A3A2A),
    Color(0xFF6D1A36), Color(0xFF4A4A2A), Color(0xFF2E3A4A), Color(0xFF4A2A4A)
)

private val CoverShape = RoundedCornerShape(4.dp)

private val CoverPaper = Color(0xFFF4ECDC)
private val CoverAuthor = Color(0xFFD9CDB2)
private val CoverGold = Color(0xFFC9A25B)

private fun fallbackColor(book: Book): Color =
    CoverPalette[(book.id % CoverPalette.size).toInt()]

fun coverHeightDp(book: Book): Dp {
    val seed = if (book.pageCount > 0) book.pageCount else (book.id % 991L).toInt()
    return (140 + (seed % 5) * 5).dp
}

fun coverWidthDp(book: Book): Dp = coverHeightDp(book) * (2f / 3f)

@Composable
fun BookCover(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .aspectRatio(2f / 3f)
            .shadow(8.dp, CoverShape)
            .clip(CoverShape)
            .background(fallbackColor(book))
            .semantics { contentDescription = "Book: ${book.title} by ${book.author}" }
            .clickable(onClick = onClick)
    ) {
        PrintedFace(book)
        if (book.coverUrl != null) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        // Spine fold: dark strip on the left with a light crease at its edge.
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.16f)
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.55f to Color.Black.copy(alpha = 0.12f),
                        0.75f to Color.White.copy(alpha = 0.10f),
                        1f to Color.Transparent
                    )
                )
        )
        // Thin highlight along the top edge of the cover.
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
        )
        if (book.favorite) {
            Icon(
                Icons.Filled.Favorite,
                contentDescription = null,
                tint = AccentRed,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(14.dp)
            )
        }
    }
}

@Composable
private fun PrintedFace(book: Book) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            book.title,
            style = MaterialTheme.typography.labelLarge,
            color = CoverPaper,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .fillMaxWidth(0.7f)
                    .height(1.dp)
                    .background(CoverGold.copy(alpha = 0.55f))
            )
            Spacer(Modifier.height(4.dp))
            Text(
                book.author,
                style = MaterialTheme.typography.labelSmall,
                color = CoverAuthor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
