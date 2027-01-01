/*
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.feature_node.presentation.edit

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import app.cosmic.glass.GlassKind
import app.cosmic.hue.PickColour
import com.cosmic.gallery.R
import com.cosmic.gallery.feature_node.presentation.main.open
import com.cosmic.gallery.feature_node.presentation.mediaview.Deed
import com.cosmic.gallery.feature_node.presentation.util.rememberActivityResult
import com.cosmic.gallery.feature_node.presentation.util.rememberAppBottomSheetState
import com.cosmic.gallery.feature_node.presentation.util.tell
import com.cosmic.gallery.ui.glass.Answers
import com.cosmic.gallery.ui.glass.AskSheet
import com.cosmic.gallery.ui.glass.GlassButton
import com.cosmic.gallery.ui.glass.GlassSlider
import com.cosmic.gallery.ui.glass.PillButton
import com.cosmic.gallery.ui.glass.SheetTitle
import com.cosmic.gallery.ui.glass.StateSheet
import com.cosmic.gallery.ui.glass.pane
import com.cosmic.gallery.ui.theme.LocalLook
import com.cosmic.gallery.ui.theme.OnGlass
import com.cosmic.gallery.ui.theme.OnPhoto
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

private enum class Tool(val label: Int, val icon: ImageVector) {
    CROP(R.string.crop, Icons.Outlined.Crop),
    LIGHT(R.string.light, Icons.Outlined.Tune),
    MOOD(R.string.mood, Icons.Outlined.AutoAwesome),
    DRAW(R.string.draw, Icons.Outlined.Draw),
}

/** Shapes to crop a photo to, as width by height. Null is free, zero is how the photo is. */
private val SHAPES = listOf(R.string.shape_free to null, R.string.shape_original to 0f, R.string.shape_square to 1f, R.string.shape_4_3 to 4f / 3, R.string.shape_3_2 to 3f / 2, R.string.shape_16_9 to 16f / 9)

@Composable
fun EditScreen(uri: Uri, onClose: () -> Unit, onSaved: (Uri) -> Unit) {
    val viewModel = hiltViewModel<EditViewModel>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val leaveSheet = rememberAppBottomSheetState()
    val saveSheet = rememberAppBottomSheetState()
    var tool by rememberSaveable { mutableStateOf(Tool.CROP) }
    var shape by rememberSaveable { mutableStateOf<Float?>(null) }
    var pen by rememberSaveable { mutableStateOf(Pen.PEN) }
    var colour by rememberSaveable { mutableIntStateOf(0xFFFF5A4D.toInt()) }
    var thick by rememberSaveable { mutableFloatStateOf(0.35f) }
    LaunchedEffect(uri) { viewModel.open(uri) }
    LaunchedEffect(viewModel.hasFailed) {
        if (!viewModel.hasFailed) return@LaunchedEffect
        context.tell(R.string.error_toast)
        onClose()
    }

    fun save(asCopy: Boolean) = scope.launch { viewModel.save(asCopy)?.let(onSaved) ?: context.tell(R.string.error_toast) }
    val writer = rememberActivityResult { save(false) }
    val leave = { if (viewModel.hasChanged) scope.launch { leaveSheet.show() } else onClose() }
    BackHandler(viewModel.hasChanged) { leave() }

    OnPhoto {
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                GlassButton(Icons.Outlined.Close, stringResource(R.string.close)) { leave() }
                Spacer(Modifier.weight(1f))
                GlassButton(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), enabled = viewModel.canUndo) { viewModel.undo() }
                GlassButton(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), enabled = viewModel.canRedo) { viewModel.redo() }
                OnGlass {
                    PillButton(stringResource(R.string.save), Modifier.height(44.dp), chosen = true, enabled = viewModel.hasChanged && !viewModel.isSaving) {
                        if (viewModel.canReplace) scope.launch { saveSheet.show() } else save(true)
                    }
                }
            }
            val photo = viewModel.photo
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                if (photo != null) when (tool) {
                    Tool.CROP -> CropPicture(photo, viewModel.now, shape, { viewModel.show(it) }) { viewModel.keep() }
                    else -> Picture(photo, viewModel.now, if (tool == Tool.DRAW) DrawWith(pen, colour, 0.004f + thick * 0.03f) else null) { viewModel.keep(it) }
                }
                if (photo == null || viewModel.isSaving) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) { detectTapGestures {} }, Alignment.Center) { CircularProgressIndicator(color = LocalLook.current.accent) }
            }
            if (photo != null) OnGlass {
                Column(Modifier.fillMaxWidth().padding(12.dp).pane(32.dp, GlassKind.SHEET).padding(6.dp).animateContentSize()) {
                    when (tool) {
                        Tool.CROP -> CropTools(viewModel, photo, shape) { shape = it }
                        Tool.LIGHT -> LightTools(viewModel)
                        Tool.MOOD -> MoodTools(viewModel, photo)
                        Tool.DRAW -> DrawTools(pen, { pen = it }, colour, { colour = it }, thick) { thick = it }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) { Tool.entries.forEach { one -> Deed(one.icon, stringResource(one.label), isChosen = one == tool) { tool = one } } }
                }
            }
        }
    }

    AskSheet(leaveSheet, stringResource(R.string.leave_edits), stringResource(R.string.leave_edits_line), stringResource(R.string.leave), onClose)
    StateSheet(saveSheet) { close ->
        SheetTitle(stringResource(R.string.save), stringResource(R.string.save_line))
        Answers(
            stringResource(R.string.save),
            {
                close {
                    val media = viewModel.media ?: return@close
                    writer.launch(IntentSenderRequest.Builder(MediaStore.createWriteRequest(context.contentResolver, listOf(media.uri)).intentSender).build())
                }
            },
            stringResource(R.string.save_copy),
            { close { save(true) } },
        )
    }
}

@Composable
private fun Tools(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically, content)

@Composable
private fun CropTools(viewModel: EditViewModel, photo: Bitmap, shape: Float?, onShape: (Float?) -> Unit) {
    val edits = viewModel.now
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        GlassButton(Icons.AutoMirrored.Outlined.RotateRight, stringResource(R.string.rotate)) { viewModel.keep(edits.turned()) }
        GlassSlider(edits.lean / 60 + 0.5f, Modifier.weight(1f).semantics { }, middle = 0.5f, onDone = { viewModel.keep() }) {
            // Near the middle it falls into place.
            val lean = (it - 0.5f) * 60
            viewModel.show(viewModel.now.copy(lean = if (abs(lean) < 0.8f) 0f else lean))
        }
        Text("%.0f°".format(edits.lean), Modifier.widthIn(min = 34.dp), style = MaterialTheme.typography.labelMedium)
        GlassButton(Icons.Outlined.Flip, stringResource(R.string.flip)) { viewModel.keep(edits.flipped()) }
    }
    Tools {
        SHAPES.forEach { (name, wanted) ->
            PillButton(stringResource(name), chosen = shape == wanted) {
                onShape(wanted)
                val size = edits.turnedSize(photo.width, photo.height)
                if (wanted != null) viewModel.keep(edits.copy(crop = fitting(size.width / size.height, if (wanted == 0f) size.width / size.height else if (size.width < size.height) 1 / wanted else wanted)))
            }
        }
    }
}

/** The biggest part in the middle of a photo as wide as [photo] that is as wide as [wanted], both in heights. */
private fun fitting(photo: Float, wanted: Float): RectF {
    val wide = min(1f, wanted / photo)
    val high = min(1f, photo / wanted)
    return RectF((1 - wide) / 2, (1 - high) / 2, (1 + wide) / 2, (1 + high) / 2)
}

@Composable
private fun LightTools(viewModel: EditViewModel) {
    var light by rememberSaveable { mutableStateOf(Light.BRIGHTNESS) }
    val value = viewModel.now.light[light] ?: 0f
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        GlassSlider(if (light.goBelow) value / 2 + 0.5f else value, Modifier.weight(1f), middle = if (light.goBelow) 0.5f else 0f, onDone = { viewModel.keep() }) {
            val next = if (light.goBelow) (it - 0.5f) * 2 else it
            viewModel.show(viewModel.now.copy(light = if (abs(next) < 0.03f) viewModel.now.light - light else viewModel.now.light + (light to next)))
        }
        Text("%.0f".format(value * 100), Modifier.widthIn(min = 34.dp), style = MaterialTheme.typography.labelMedium)
    }
    Tools {
        Light.entries.forEach { one ->
            val touch = remember { MutableInteractionSource() }
            Column(
                Modifier.width(76.dp).pane(20.dp, if (one == light) GlassKind.CHOSEN else GlassKind.CHIP, if (one == light) LocalLook.current.accent else null, touch).clip(RoundedCornerShape(20.dp)).selectable(one == light, touch, LocalIndication.current, role = Role.Tab) { light = one }.padding(vertical = 10.dp, horizontal = 4.dp),
                Arrangement.spacedBy(5.dp),
                Alignment.CenterHorizontally,
            ) {
                val ink = if (one == light) LocalLook.current.onAccent else if (one in viewModel.now.light) MaterialTheme.colorScheme.primary else LocalLook.current.cardInk
                Icon(one.icon, null, Modifier.size(22.dp), tint = ink)
                Text(stringResource(one.label), color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MoodTools(viewModel: EditViewModel, photo: Bitmap) {
    val small = remember(photo) { photo.scale(max(1, 180 * photo.width / max(photo.width, photo.height)), max(1, 180 * photo.height / max(photo.width, photo.height))) }
    val edits = viewModel.now
    if (edits.mood != null) Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        GlassSlider(edits.strength, Modifier.weight(1f), onDone = { viewModel.keep() }) { viewModel.show(viewModel.now.copy(strength = it)) }
        Text("%.0f".format(edits.strength * 100), Modifier.widthIn(min = 34.dp), style = MaterialTheme.typography.labelMedium)
    }
    Tools {
        (listOf(null) + Mood.entries).forEach { mood ->
            val isOn = edits.mood == mood
            Column(
                Modifier.clip(RoundedCornerShape(20.dp)).selectable(isOn, role = Role.Tab) { viewModel.keep(viewModel.now.copy(mood = mood, strength = 1f)) }.padding(3.dp),
                Arrangement.spacedBy(5.dp),
                Alignment.CenterHorizontally,
            ) {
                val painter = remember { Painter() }
                Canvas(Modifier.size(66.dp).clip(RoundedCornerShape(18.dp)).then(if (isOn) Modifier.border(2.5.dp, LocalLook.current.accent, RoundedCornerShape(18.dp)) else Modifier)) {
                    val bigger = max(size.width / small.width, size.height / small.height)
                    withTransform({
                        translate((size.width - small.width * bigger) / 2, (size.height - small.height * bigger) / 2)
                        scale(bigger, bigger, Offset.Zero)
                    }) { drawIntoCanvas { painter.draw(it.nativeCanvas, small, Edits(mood = mood)) } }
                }
                Text(mood?.label ?: stringResource(R.string.mood_none), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun DrawTools(pen: Pen, onPen: (Pen) -> Unit, colour: Int, onColour: (Int) -> Unit, thick: Float, onThick: (Float) -> Unit) {
    val scope = rememberCoroutineScope()
    val colourSheet = rememberAppBottomSheetState()
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        val name = stringResource(R.string.colour)
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(colour)).border(2.dp, LocalLook.current.cardInk.copy(alpha = 0.7f), CircleShape).clickable(role = Role.Button, onClickLabel = name) { scope.launch { colourSheet.show() } })
        GlassSlider(thick, Modifier.weight(1f), onChange = onThick)
        Box(Modifier.size(38.dp), Alignment.Center) { Box(Modifier.size(5.dp + 30.dp * thick).background(if (pen == Pen.ERASER) LocalLook.current.cardInk else Color(colour), CircleShape)) }
    }
    Tools { Pen.entries.forEach { one -> PillButton(stringResource(one.label), chosen = one == pen, icon = one.icon) { onPen(one) } } }
    StateSheet(colourSheet) { close ->
        SheetTitle(stringResource(R.string.colour))
        PickColour(colour, onColour, Modifier.fillMaxWidth().padding(horizontal = 18.dp))
        Answers(stringResource(R.string.ok), { close {} })
    }
}
