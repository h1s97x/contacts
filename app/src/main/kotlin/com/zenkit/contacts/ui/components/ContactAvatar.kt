package com.zenkit.contacts.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.domain.format.ContactDisplay
import com.zenkit.contacts.ui.theme.LocalContactsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 头像占位底色：按姓名稳定取色，同一联系人每次进入颜色一致。 */
object AvatarColors {
    private val COLORS = listOf(
        Color(0xFFE8833A),
        Color(0xFF4F8EF7),
        Color(0xFF34A853),
        Color(0xFF9B59B6),
        Color(0xFFE05B6B),
        Color(0xFF12A5A5),
        Color(0xFFD98C1F),
        Color(0xFF5C6BC0),
        Color(0xFFC2185B),
        Color(0xFF00897B),
    )

    fun forName(name: String): Color {
        var hash = 0
        for (ch in name) hash = 31 * hash + ch.code
        val index = ((hash % COLORS.size) + COLORS.size) % COLORS.size
        return COLORS[index]
    }
}

/**
 * 联系人头像：有照片时在彩色首字底上淡入照片，否则显示统一的渐变首字圆底。
 * 列表（44dp）、详情（104dp）与编辑页共用同一套样式：柔和渐变底 + 细白描边。
 */
@Composable
fun ContactAvatar(
    name: String,
    photoUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    version: Long = 0L,
) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    var bitmap by remember(photoUri, sizePx, version) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(photoUri, sizePx, version) {
        val uri = photoUri
        if (uri.isNullOrEmpty()) {
            bitmap = null
        } else {
            bitmap = withContext(Dispatchers.IO) { ContactPhotoLoader.load(context, uri, sizePx, version) }
        }
    }

    val base = AvatarColors.forName(name)
    val gradient = remember(base) {
        Brush.linearGradient(
            colors = listOf(
                lerp(base, Color.White, 0.16f),
                base,
                lerp(base, Color.Black, 0.20f),
            ),
        )
    }
    val initials = remember(name) { ContactDisplay.initials(name) }
    val initialsSize = remember(size, initials) {
        (size.value * if (initials.length >= 2) 0.32f else 0.38f).sp
    }
    val photoAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "avatarPhoto",
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(gradient)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.32f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = initialsSize,
            lineHeight = initialsSize * 1.08f,
            maxLines = 1,
        )
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = photoAlpha },
            )
        }
    }
}

/** 联系人照片解码与内存缓存（按目标尺寸采样，避免大图占内存）。 */
object ContactPhotoLoader {

    private val cache = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun clear() {
        cache.evictAll()
    }

    fun load(context: Context, uriString: String, maxSizePx: Int, version: Long = 0L): ImageBitmap? {
        val target = maxSizePx.coerceAtLeast(32)
        val key = "$uriString@$target#$version"
        cache.get(key)?.let { return it }
        val bitmap = runCatching { decode(context, Uri.parse(uriString), target) }.getOrNull() ?: return null
        val image = bitmap.asImageBitmap()
        cache.put(key, image)
        return image
    }

    private fun decode(context: Context, uri: Uri, maxSize: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val maxDim = maxOf(w, h)
                if (maxDim > maxSize && maxDim > 0) {
                    val scale = maxSize.toFloat() / maxDim
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / (sample * 2) >= maxSize) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}
