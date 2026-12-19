package io.github.ricker72.clipvault.ui.components.preview

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.IconPack
import io.github.ricker72.clipvault.ui.components.SectionHeader
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/**
 * Selector de slideshow: el usuario elige qué imágenes descargar en HD.
 * Devuelve las URLs seleccionadas vía [onDownload].
 */
@Composable
internal fun SlideshowImagePicker(
    imageUrls: List<String>,
    accent: Color,
    onDownload: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    var selected by rememberSaveable { mutableStateOf(imageUrls.indices.toList()) }

    SectionHeader(
        title = stringResource(R.string.options_images_section),
        subtitle = stringResource(
            R.string.options_images_select_subtitle,
            selected.size,
            imageUrls.size
        )
    )
    Spacer(modifier = Modifier.height(8.dp))
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("image_slideshow_picker")
    ) {
        itemsIndexed(imageUrls) { index, url ->
            val isSelected = index in selected
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) accent else colors.textSecondary.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        selected = selected.toMutableSet().also { set ->
                            if (index in set) set.remove(index) else set.add(index)
                        }.toList().sorted()
                    }
                    .testTag("image_slide_$index")
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = stringResource(
                        R.string.preview_image_cd,
                        index + 1,
                        imageUrls.size
                    ),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                )
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { checked ->
                        selected = selected.toMutableSet().also { set ->
                            if (checked) set.add(index) else set.remove(index)
                        }.toList().sorted()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(22.dp)
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
    DownloadOptionRow(
        icon = null,
        title = stringResource(R.string.options_select_all_images),
        subtitle = stringResource(R.string.options_images_section_description, imageUrls.size),
        badge = null,
        accent = accent,
        onClick = { selected = imageUrls.indices.toList() },
        modifier = Modifier.testTag("option_images_select_all")
    )
    Spacer(modifier = Modifier.height(8.dp))
    DownloadOptionRow(
        icon = painterResource(id = IconPack.download),
        title = stringResource(R.string.options_download_selected_images),
        subtitle = stringResource(
            R.string.options_download_selected_images_subtitle,
            selected.size
        ),
        badge = if (selected.isNotEmpty()) "${selected.size}" else null,
        accent = accent,
        onClick = {
            val urls = selected.sorted().map { imageUrls[it] }
            if (urls.isNotEmpty()) onDownload(urls)
        },
        modifier = Modifier.testTag("option_images")
    )
    Spacer(modifier = Modifier.height(8.dp))
}
