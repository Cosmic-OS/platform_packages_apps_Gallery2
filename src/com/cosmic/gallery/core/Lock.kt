/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.cosmic.gallery.feature_node.presentation.main.open

private const val ALLOWED = Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL

/** Asks for the finger, the face or the PIN of whoever may unlock the phone. */
class Lock(private val context: Context, private val title: String, private val line: String, private val onOpen: () -> Unit) {

    /** Whether the phone has a screen lock at all. */
    val isSupported get() = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    fun authenticate() {
        if (!isSupported) return
        BiometricPrompt.Builder(context)
            .setTitle(title)
            .setSubtitle(line)
            .setAllowedAuthenticators(ALLOWED)
            .build()
            .authenticate(
                CancellationSignal(),
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOpen()
                },
            )
    }
}

@Composable
fun rememberLock(title: String, line: String, onOpen: () -> Unit): Lock {
    val context = LocalContext.current
    val open by rememberUpdatedState(onOpen)
    return remember(context, title, line) { Lock(context, title, line) { open() } }
}
