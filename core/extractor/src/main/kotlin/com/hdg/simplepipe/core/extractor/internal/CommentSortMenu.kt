package com.hdg.simplepipe.core.extractor.internal

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonWriter
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper

/**
 * The continuation token of the video's comments in "Newest first" order, or null when the video
 * offers no sort menu (comments off, live chat).
 *
 * NewPipe Extractor only reads comments in YouTube's default "Top comments" order. The `next`
 * response that it reads first for a video also holds the comments panel's sort menu, whose
 * entries are continuation tokens: the same request is made here, with the extractor's own helpers,
 * and the second entry's token is then read like any other comments page.
 */
internal fun newestCommentsToken(videoId: String): String? {
    val localization = NewPipe.getPreferredLocalization()
    val body =
        JsonWriter
            .string(
                YoutubeParsingHelper
                    .prepareDesktopJsonBuilder(localization, NewPipe.getPreferredContentCountry())
                    .value("videoId", videoId)
                    .done(),
            ).toByteArray(Charsets.UTF_8)
    val response = YoutubeParsingHelper.getJsonPostResponse("next", body, localization)
    return commentSortTokens(response).getOrNull(NEWEST_INDEX)
}

/**
 * The tokens of the comments sort menu in a video's `next` response, in menu order (top, then
 * newest). Titles are localized, so entries are told apart by position.
 */
internal fun commentSortTokens(nextResponse: JsonObject): List<String> =
    nextResponse
        .getArray("engagementPanels")
        .asSequence()
        .filterIsInstance<JsonObject>()
        .mapNotNull { panel ->
            panel
                .getObject("engagementPanelSectionListRenderer")
                .getObject("header")
                .getObject("engagementPanelTitleHeaderRenderer")
                .getObject("menu")
                .getObject("sortFilterSubMenuRenderer")
                .getArray("subMenuItems")
                .takeIf { it.isNotEmpty() }
        }.firstOrNull()
        ?.filterIsInstance<JsonObject>()
        ?.mapNotNull { item ->
            item
                .getObject("serviceEndpoint")
                .getObject("continuationCommand")
                .getString("token")
                ?.takeIf(String::isNotBlank)
        }.orEmpty()

private const val NEWEST_INDEX = 1
