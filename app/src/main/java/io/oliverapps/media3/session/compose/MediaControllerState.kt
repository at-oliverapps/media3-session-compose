package io.oliverapps.media3.session.compose

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Remembers and manages a [MediaController] bound to [sessionToken] for the given [lifecycle].
 *
 * Connects when [lifecycle] reaches [minActiveState] (`STARTED` by default), returns `null` while
 * connecting or if the session rejects the connection, and releases both connected controllers and
 * in-flight connection futures when the lifecycle drops below [minActiveState] or leaves
 * composition.
 *
 * Matches the upcoming `androidx.media3.ui.compose.lifecycle.rememberMediaController` signature
 * so migrating to Media3's official API is a drop-in swap.
 */
@Composable
fun rememberMediaController(
    sessionToken: SessionToken,
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    configure: MediaController.Builder.() -> Unit = {},
): MediaController? {
    val context = LocalContext.current
    val currentConfigure by rememberUpdatedState(configure)
    return rememberController(
        context = context,
        key = Pair(context, sessionToken),
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        buildFuture = { onDisconnected ->
            MediaController.Builder(context, sessionToken)
                .setListener(
                    object : MediaController.Listener {
                        override fun onDisconnected(controller: MediaController) {
                            onDisconnected(controller)
                        }
                    }
                )
                .apply(currentConfigure)
                .buildAsync()
        },
        releaseFuture = MediaController::releaseFuture,
    )
}

/**
 * Convenience overload for binding a [MediaController] directly to an in-app [MediaSessionService].
 */
@Composable
inline fun <reified S : MediaSessionService> rememberMediaController(
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    noinline configure: MediaController.Builder.() -> Unit = {},
): MediaController? {
    val context = LocalContext.current
    val sessionToken = remember(context) {
        SessionToken(context, ComponentName(context, S::class.java))
    }
    return rememberMediaController(
        sessionToken = sessionToken,
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        configure = configure,
    )
}

/**
 * Remembers and manages a [MediaBrowser] bound to [sessionToken] for the given [lifecycle].
 */
@Composable
fun rememberMediaBrowser(
    sessionToken: SessionToken,
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    configure: MediaBrowser.Builder.() -> Unit = {},
): MediaBrowser? {
    val context = LocalContext.current
    val currentConfigure by rememberUpdatedState(configure)
    return rememberController(
        context = context,
        key = Pair(context, sessionToken),
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        buildFuture = { onDisconnected ->
            MediaBrowser.Builder(context, sessionToken)
                .setListener(
                    object : MediaBrowser.Listener {
                        override fun onDisconnected(controller: MediaController) {
                            onDisconnected(controller)
                        }
                    }
                )
                .apply(currentConfigure)
                .buildAsync()
        },
        releaseFuture = MediaBrowser::releaseFuture,
    )
}

/**
 * Convenience overload for binding a [MediaBrowser] directly to an in-app [MediaLibraryService].
 */
@Composable
inline fun <reified S : MediaLibraryService> rememberMediaBrowser(
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    noinline configure: MediaBrowser.Builder.() -> Unit = {},
): MediaBrowser? {
    val context = LocalContext.current
    val sessionToken = remember(context) {
        SessionToken(context, ComponentName(context, S::class.java))
    }
    return rememberMediaBrowser(
        sessionToken = sessionToken,
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        configure = configure,
    )
}

@Composable
private fun <T : MediaController> rememberController(
    context: Context,
    key: Any,
    lifecycle: Lifecycle,
    minActiveState: Lifecycle.State,
    buildFuture: (onDisconnected: (MediaController) -> Unit) -> ListenableFuture<T>,
    releaseFuture: (ListenableFuture<T>) -> Unit,
): T? {
    require(minActiveState.isAtLeast(Lifecycle.State.CREATED)) {
        "minActiveState must be at least Lifecycle.State.CREATED, was $minActiveState"
    }

    var controller by remember(key) { mutableStateOf<T?>(null) }

    LaunchedEffect(key, lifecycle, minActiveState) {
        lifecycle.repeatOnLifecycle(minActiveState) {
            val future = buildFuture { disconnected ->
                if (controller === disconnected) {
                    controller = null
                }
            }
            try {
                controller = awaitFutureOnMain(context, future, releaseFuture)
                awaitCancellation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Connection rejected or failed to bind — stay null cleanly
                controller = null
            } finally {
                controller = null
                releaseFuture(future)
            }
        }
    }

    return controller
}

private suspend fun <T> awaitFutureOnMain(
    context: Context,
    future: ListenableFuture<T>,
    releaseFuture: (ListenableFuture<T>) -> Unit,
): T = suspendCancellableCoroutine { cont ->
    future.addListener(
        {
            if (!cont.isActive) return@addListener
            try {
                cont.resume(future.get())
            } catch (t: Throwable) {
                if (cont.isActive) cont.resumeWithException(t)
            }
        },
        ContextCompat.getMainExecutor(context),
    )
    cont.invokeOnCancellation {
        releaseFuture(future)
    }
}
