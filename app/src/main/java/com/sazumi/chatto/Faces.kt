package com.sazumi.chatto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val sazumi_side = 192

suspend fun faceOf(
    sazumi_context: Context,
    sazumi_id: String,
    sazumi_name: String,
    sazumi_photo: String,
    sazumi_hidden: Boolean = false,
): Bitmap = withContext(Dispatchers.IO) {
    val sazumi_cat = sazumi_cats.firstOrNull { it.sazumi_key == sazumi_photo }
    val sazumi_picture = when {
        sazumi_cat != null -> drawn(sazumi_cat.sazumi_art)
        sazumi_hidden -> null
        else -> loaded(sazumi_context, faceUrl(sazumi_photo) ?: decodeInfo(sazumi_photo))
    }
    round(sazumi_picture ?: letters(sazumi_context, sazumi_id, sazumi_name))
}

private suspend fun loaded(sazumi_context: Context, sazumi_model: Any?): Bitmap? {
    if (sazumi_model == null) return null
    val sazumi_request = ImageRequest.Builder(sazumi_context).data(sazumi_model).size(sazumi_side).allowHardware(false).build()
    return withTimeoutOrNull(2000) { SingletonImageLoader.get(sazumi_context).execute(sazumi_request).image?.toBitmap() }
}

private fun drawn(sazumi_art: ImageVector): Bitmap {
    val sazumi_bitmap = Bitmap.createBitmap(sazumi_side, sazumi_side, Bitmap.Config.ARGB_8888)
    val sazumi_canvas = androidx.compose.ui.graphics.Canvas(sazumi_bitmap.asImageBitmap())
    val sazumi_zoom = sazumi_side / sazumi_art.viewportWidth
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, sazumi_canvas, Size(sazumi_side.toFloat(), sazumi_side.toFloat())) {
        withTransform({ scale(sazumi_zoom, sazumi_zoom, Offset.Zero) }) { paint(sazumi_art.root) }
    }
    return sazumi_bitmap
}

private fun DrawScope.paint(sazumi_group: VectorGroup) {
    for (sazumi_node in sazumi_group) {
        if (sazumi_node is VectorGroup) {
            withTransform({
                translate(sazumi_node.translationX + sazumi_node.pivotX, sazumi_node.translationY + sazumi_node.pivotY)
                rotate(sazumi_node.rotation, Offset.Zero)
                scale(sazumi_node.scaleX, sazumi_node.scaleY, Offset.Zero)
                translate(-sazumi_node.pivotX, -sazumi_node.pivotY)
            }) { paint(sazumi_node) }
        } else if (sazumi_node is VectorPath) {
            val sazumi_path = sazumi_node.pathData.toPath()
            sazumi_node.fill?.let { drawPath(sazumi_path, it) }
            sazumi_node.stroke?.let {
                drawPath(
                    sazumi_path, it,
                    style = Stroke(sazumi_node.strokeLineWidth, cap = sazumi_node.strokeLineCap, join = sazumi_node.strokeLineJoin),
                )
            }
        }
    }
}

private fun letters(sazumi_context: Context, sazumi_id: String, sazumi_name: String): Bitmap {
    val sazumi_bitmap = Bitmap.createBitmap(sazumi_side, sazumi_side, Bitmap.Config.ARGB_8888)
    val sazumi_paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sazumi_plum.toArgb()
        textAlign = Paint.Align.CENTER
        textSize = sazumi_side * .38f
        typeface = sazumi_context.resources.getFont(R.font.plus_jakarta_sans)
        fontVariationSettings = "'wght' 800"
    }
    Canvas(sazumi_bitmap).apply {
        drawColor(colorOf(sazumi_id).toArgb())
        drawText(initials(sazumi_name), sazumi_side / 2f, (sazumi_side - sazumi_paint.ascent() - sazumi_paint.descent()) / 2f, sazumi_paint)
    }
    return sazumi_bitmap
}

private fun round(sazumi_picture: Bitmap): Bitmap {
    val sazumi_bitmap = Bitmap.createBitmap(sazumi_side, sazumi_side, Bitmap.Config.ARGB_8888)
    val sazumi_zoom = sazumi_side.toFloat() / minOf(sazumi_picture.width, sazumi_picture.height)
    val sazumi_shader = BitmapShader(sazumi_picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    sazumi_shader.setLocalMatrix(
        Matrix().apply {
            setScale(sazumi_zoom, sazumi_zoom)
            postTranslate((sazumi_side - sazumi_picture.width * sazumi_zoom) / 2, (sazumi_side - sazumi_picture.height * sazumi_zoom) / 2)
        }
    )
    val sazumi_paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = sazumi_shader }
    Canvas(sazumi_bitmap).drawCircle(sazumi_side / 2f, sazumi_side / 2f, sazumi_side / 2f, sazumi_paint)
    return sazumi_bitmap
}
