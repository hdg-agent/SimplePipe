package com.hdg.simplepipe.core.extractor

import com.hdg.simplepipe.core.extractor.network.OkHttpDownloader
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.Locale

/** Configures NewPipe Extractor, which keeps its downloader and localization in global state. */
object NewPipeExtractorSetup {
    /**
     * Uses [client] for every YouTube request, and [locale] for the language of YouTube's
     * texts and for the country of its content.
     */
    fun init(
        client: OkHttpClient,
        locale: Locale,
    ) {
        NewPipe.init(
            OkHttpDownloader(client),
            Localization.fromLocale(locale),
            ContentCountry(locale.country.ifBlank { DEFAULT_COUNTRY }),
        )
    }

    private const val DEFAULT_COUNTRY = "US"
}
