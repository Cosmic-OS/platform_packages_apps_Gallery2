package com.cosmic.gallery.feature_node.presentation.edit.adjustments

import android.graphics.Bitmap
import com.cosmic.gallery.feature_node.domain.model.editor.Adjustment

data class Markup(val newBitmap: Bitmap): Adjustment {

    override fun apply(bitmap: Bitmap): Bitmap {
        return newBitmap
    }

}