package com.miz.alitheiasread.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun RatingStars(
    rating: Int,
    modifier: Modifier = Modifier,
    onRate: ((Int) -> Unit)? = null
) {
    Row(modifier) {
        for (i in 1..5) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = "$i stars",
                tint = if (i <= rating) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                modifier = if (onRate != null) Modifier.clickable { onRate(i) } else Modifier
            )
        }
    }
}
