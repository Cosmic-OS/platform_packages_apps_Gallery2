package com.cosmic.gallery.feature_node.presentation.settings.subsettings

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.work.WorkManager
import com.cosmic.gallery.R
import com.cosmic.gallery.core.LocalEventHandler
import com.cosmic.gallery.core.Position
import com.cosmic.gallery.core.Settings
import com.cosmic.gallery.core.SettingsEntity
import com.cosmic.gallery.core.navigate
import com.cosmic.gallery.core.workers.forceMetadataCollect
import com.cosmic.gallery.feature_node.presentation.settings.components.BaseSettingsScreen
import com.cosmic.gallery.feature_node.presentation.settings.components.rememberPreference
import com.cosmic.gallery.feature_node.presentation.settings.components.rememberSwitchPreference
import com.cosmic.gallery.feature_node.presentation.util.Screen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SettingsBackupRestore

@Composable
fun SettingsSmartFeaturesScreen() {
    @Composable
    fun settings(): SnapshotStateList<SettingsEntity> {
        val context = LocalContext.current
        val handler = LocalEventHandler.current
        var noClassification by Settings.Misc.rememberNoClassification()
        val noClassificationPref = rememberPreference(
            noClassification,
            title = stringResource(R.string.categories),
            summary = stringResource(R.string.categorise_your_media),
            onClick = {
                handler.navigate(Screen.CategoriesScreen())
            },
            screenPosition = Position.Alone
        )

        val databaseHeader = remember(context) {
            SettingsEntity.Header(
                title = context.getString(R.string.database)
            )
        }

        val refreshMetadataPref = rememberPreference(
            title = stringResource(R.string.refresh_metadata),
            summary = stringResource(R.string.refresh_metadata_summary),
            onClick = {
                Toast.makeText(
                    context,
                    context.getString(R.string.metadata_refresh_toast),
                    Toast.LENGTH_SHORT
                ).show()
                WorkManager.getInstance(context).forceMetadataCollect()
            },
            screenPosition = Position.Alone
        )

        val storageHeader = remember(context) {
            SettingsEntity.Header(
                title = context.getString(R.string.edit_backups_storage)
            )
        }

        val editBackupsPref = rememberPreference(
            title = stringResource(R.string.edit_backups),
            summary = stringResource(R.string.edit_backups_summary),
            icon = Icons.Outlined.SettingsBackupRestore,
            onClick = {
                handler.navigate(Screen.EditBackupsViewerScreen())
            },
            screenPosition = Position.Alone
        )

        return remember(
            noClassificationPref, databaseHeader, refreshMetadataPref,
            storageHeader, editBackupsPref
        ) {
            mutableStateListOf(
                noClassificationPref,
                databaseHeader, refreshMetadataPref,
                storageHeader, editBackupsPref
            )
        }
    }

    BaseSettingsScreen(
        title = stringResource(R.string.ai_category),
        settingsList = settings(),
    )
}