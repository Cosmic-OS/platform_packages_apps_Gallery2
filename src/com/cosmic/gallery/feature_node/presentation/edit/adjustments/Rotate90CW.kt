package com.cosmic.gallery.feature_node.presentation.edit.adjustments

import android.graphics.Bitmap
import com.cosmic.gallery.feature_node.domain.model.editor.Adjustment
import com.cosmic.gallery.feature_node.presentation.util.rotate

data class Rotate90CW(
    val angle: Float
) : Adjustment {

    override fun apply(bitmap: Bitmap): Bitmap {
        return bitmap.rotate(angle)
    }

}