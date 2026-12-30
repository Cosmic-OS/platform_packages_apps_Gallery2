/*
 * SPDX-FileCopyrightText: 2023-2026 IacobIacob01
 * SPDX-FileCopyrightText: 2026 The Cosmic-OS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cosmic.gallery.core

import androidx.compose.foundation.lazy.grid.GridCells

/** How many photos can be next to each other. */
val cellsList = (9 downTo 1).map { GridCells.Fixed(it) }

/** How many albums can be next to each other. */
val albumCellsList = (7 downTo 1).map { GridCells.Fixed(it) }
