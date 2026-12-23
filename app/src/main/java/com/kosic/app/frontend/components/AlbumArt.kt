package com.kosic.app.frontend.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.kosic.app.R
import com.kosic.app.backend.data.AlbumArtLoader

@Composable
fun AlbumArt(
    albumId: Long,
    size: Dp,
    modifier: Modifier = Modifier,
    iconSize: Dp = size * 0.44f,
    fallbackTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onBitmapLoaded: ((Bitmap?) -> Unit)? = null,
) {
    val context = LocalContext.current
    var bitmap by remember(albumId) { mutableStateOf(AlbumArtLoader.peek(albumId)) }

    LaunchedEffect(albumId) {
        val loaded = AlbumArtLoader.load(context, albumId)
        bitmap = loaded
        onBitmapLoaded?.invoke(loaded)
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val art = bitmap
        if (art != null) {
            Image(
                bitmap = art.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = fallbackTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
