package com.hdg.simplepipe.core.ui

import com.hdg.simplepipe.core.extractor.model.ExtractionException

/** Something read from YouTube once, such as a channel header. */
sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>

    data class Failed(
        val error: ExtractionException,
    ) : Loadable<Nothing>

    data class Loaded<T>(
        val value: T,
    ) : Loadable<T>
}
