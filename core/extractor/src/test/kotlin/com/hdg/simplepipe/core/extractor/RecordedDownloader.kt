package com.hdg.simplepipe.core.extractor

import com.google.gson.Gson
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.File

/**
 * Replays YouTube responses recorded by NewPipe Extractor's own test suite (see
 * `src/test/resources/recorded/README.md`). A request that was not recorded fails the test,
 * so no test reaches the network.
 */
internal class RecordedDownloader(
    case: String,
) : Downloader() {
    private val responses: Map<Request, Response> = load(case)

    override fun execute(request: Request): Response =
        responses[request] ?: throw AssertionError("No recorded response for ${request.httpMethod()} ${request.url()}")

    private class Recording(
        val request: Request,
        val response: Response,
    )

    private companion object {
        fun load(case: String): Map<Request, Response> {
            val directory = File(checkNotNull(RecordedDownloader::class.java.getResource("/recorded/$case")).toURI())
            return directory
                .listFiles { file -> file.name.endsWith(".json") }
                .orEmpty()
                .map { file -> file.reader().use { Gson().fromJson(it, Recording::class.java) } }
                .associate { it.request to it.response }
        }
    }
}
