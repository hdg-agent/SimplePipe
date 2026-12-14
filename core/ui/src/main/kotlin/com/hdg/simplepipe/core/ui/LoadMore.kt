package com.hdg.simplepipe.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Calls [onLoadMore] when the list shows its last [threshold] items and more can be loaded. */
@Composable
fun LoadMoreEffect(
    listState: LazyListState,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    threshold: Int = 10,
) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val nearEnd by remember(listState, threshold) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - threshold
        }
    }
    val itemCount = listState.layoutInfo.totalItemsCount
    LaunchedEffect(nearEnd, canLoadMore, itemCount) {
        if (nearEnd && canLoadMore) currentOnLoadMore()
    }
}

/** A spinner while the next page loads, or a retry button when it failed. */
fun LazyListScope.loadMoreFooter(
    list: RemoteList<*>,
    onLoadMore: () -> Unit,
) {
    val error = list.loadMoreError
    when {
        list.isLoadingMore -> {
            item(key = "loading-more") {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        error != null -> {
            item(key = "load-more-failed") {
                MessageBlock(message = stringResource(error.messageRes()), onRetry = onLoadMore)
            }
        }
    }
}
