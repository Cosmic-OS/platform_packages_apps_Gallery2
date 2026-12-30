package com.cosmic.gallery.feature_node.presentation.ignored.setup

import com.cosmic.gallery.feature_node.domain.model.Album

sealed class IgnoredType {

    data class SINGLE(val selectedAlbum: Album?) : IgnoredType()

    data class MULTIPLE(val selectedAlbums: List<Album> = emptyList()) : IgnoredType()

    data class REGEX(val regex: String = "") : IgnoredType()
}