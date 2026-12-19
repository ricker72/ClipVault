package io.github.ricker72.clipvault.ui.components.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Selector visual para publicaciones tipo slideshow. */
@Composable
internal fun SlideshowImageSelector(
    imageUrls: List<String>,
    selectedIndexes: Set<Int>,
    onSelectionChanged: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (imageUrls.isEmpty()) return

    val colors = LocalAppColors.current
    val selected = selectedIndexes.filter { it in imageUrls.indices }.toSet()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.slideshow_title),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.slideshow_selected_count, selected.size, imageUrls.size),
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Text(
            text = stringResource(R.string.slideshow_description),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = { onSelectionChanged(imageUrls.indices.toSet()) }) {
                Text(stringResource(R.string.slideshow_select_all))
            }
            TextButton(onClick = { onSelectionChanged(emptySet()) }) {
                Text(stringResource(R.string.slideshow_select_none))
            }
        }
        imageUrls.chunked(2).forEachIndexed { rowIndex, rowUrls ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowUrls.forEachIndexed { columnIndex, url ->
                    val index = rowIndex * 2 + columnIndex
                    val isSelected = index in selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.78f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceElevated)
                            .clickable {
                                onSelectionChanged(
                                    if (isSelected) selected - index else selected + index
                                )
                            }
                            .testTag("slideshow_image_$index")
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = stringResource(
                                R.string.preview_image_cd,
                                index + 1,
                                imageUrls.size
                            ),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = (index + 1).toString(),
                                color = androidx.compose.ui.graphics.Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = {
                                onSelectionChanged(if (it) selected + index else selected - index)
                            },
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        )
                    }
                }
                if (rowUrls.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
