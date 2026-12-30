/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.layout
import androidx.core.graphics.createBitmap
import com.bumptech.glide.Glide
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.main.MainActivity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shows the picture that was made of the chosen photos when the widget was put on the home screen. */
abstract class PhotoWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { show(context, manager, it) }

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { file(context, it).delete() }

    companion object {
        private const val SIZE = 1024
        private const val GAP = 10f

        private fun file(context: Context, id: Int) = File(File(context.filesDir, "widgets").apply { mkdirs() }, "$id.jpg")

        fun show(context: Context, manager: AppWidgetManager, id: Int) {
            val picture = BitmapFactory.decodeFile(file(context, id).path)
            val views = RemoteViews(context.packageName, R.layout.widget_photo)
            views.setImageViewBitmap(R.id.widget_image, picture)
            views.setViewVisibility(R.id.widget_image, if (picture != null) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_empty, if (picture != null) View.GONE else View.VISIBLE)
            views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            manager.updateAppWidget(id, views)
        }

        /** Puts [uris] next to each other into one picture. The last row is as wide as the others, however many it has. */
        suspend fun make(context: Context, id: Int, uris: List<Uri>) = withContext(Dispatchers.IO) {
            val across = if (uris.size == 1) 1 else if (uris.size <= 4) 2 else 3
            val rows = uris.chunked(across)
            val whole = createBitmap(SIZE, SIZE)
            val canvas = Canvas(whole)
            canvas.drawColor(Color.BLACK)
            val high = (SIZE - GAP * (rows.size - 1)) / rows.size
            rows.forEachIndexed { y, row ->
                val wide = (SIZE - GAP * (row.size - 1)) / row.size
                row.forEachIndexed { x, uri ->
                    val photo = runCatching { Glide.with(context.applicationContext).asBitmap().load(uri).centerCrop().override(wide.toInt(), high.toInt()).submit().get() }.getOrNull() ?: return@forEachIndexed
                    val at = RectF(x * (wide + GAP), y * (high + GAP), x * (wide + GAP) + wide, y * (high + GAP) + high)
                    canvas.drawBitmap(photo, null, at, Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
            file(context, id).outputStream().use { whole.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
    }
}

class OnePhotoWidget : PhotoWidget()

class ManyPhotosWidget : PhotoWidget()
