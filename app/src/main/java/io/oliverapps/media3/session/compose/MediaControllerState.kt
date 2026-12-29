package io.oliverapps.media3.session.compose

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/**
 * Remembers and manages a [MediaController] bound to [sessionToken] for the given [lifecycle].
 *
 * Connects when [lifecycle] reaches [minActiveState] (`STARTED` by default), returns `null` while
 * connecting or if the session rejects the connection, and synchronously releases both connected
 * controllers and in-flight connection futures when the lifecycle drops below [minActiveState] or
 * leaves composition.
 *
 * Always binds using `applicationContext` (never an `Activity` context) so Media3's asynchronous
 * `Handler`-posted `unbindService()` during Activity destruction/recreation can never trigger
 * `ServiceConnectionLeaked` or `IllegalArgumentException: Service not registered`.
 *
 * Matches the upcoming `androidx.media3.ui.compose.lifecycle.rememberMediaController` signature so
 * migrating to Media3's official composable is a drop-in swap.
 */
@Composable
fun rememberMediaController(
    sessionToken: SessionToken,
    lifecycle: Lifecycle = LocalLifecycleOwner.current.lifecycle,
    minActiveState: Lifecycle.State = Lifecycle.State.STARTED,
    configure: MediaController.Builder.() -> Unit = {},
): MediaController? {
    val appContext = LocalContext.current.applicationContext
    val currentConfigure by rememberUpdatedState(configure)
    return rememberController(
        appContext = appContext,
        key = Pair(appContext, sessionToken),
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        buildFuture = { onDisconnected ->
            MediaController.Builder(appContext, sessionToken)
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
    val appContext = LocalContext.current.applicationContext
    val sessionToken = remember(appContext) {
        SessionToken(appContext, ComponentName(appContext, S::class.java))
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
    val appContext = LocalContext.current.applicationContext
    val currentConfigure by rememberUpdatedState(configure)
    return rememberController(
        appContext = appContext,
        key = Pair(appContext, sessionToken),
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        buildFuture = { onDisconnected ->
            MediaBrowser.Builder(appContext, sessionToken)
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
    val appContext = LocalContext.current.applicationContext
    val sessionToken = remember(appContext) {
        SessionToken(appContext, ComponentName(appContext, S::class.java))
    }
    return rememberMediaBrowser(
        sessionToken = sessionToken,
        lifecycle = lifecycle,
        minActiveState = minActiveState,
        configure = configure,
    )
}

@Composable
internal fun <T : MediaController> rememberController(
    appContext: Context,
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
    val currentBuildFuture by rememberUpdatedState(buildFuture)
    val currentReleaseFuture by rememberUpdatedState(releaseFuture)

    DisposableEffect(key, lifecycle, minActiveState) {
        val startEvent = Lifecycle.Event.upTo(minActiveState)
        val stopEvent = Lifecycle.Event.downFrom(minActiveState)
        val mainExecutor = ContextCompat.getMainExecutor(appContext)
        var activeFuture: ListenableFuture<T>? = null

        fun disconnect() {
            val future = activeFuture ?: return
            activeFuture = null
            controller = null
            currentReleaseFuture(future)
        }

        fun connect() {
            if (activeFuture != null) return
            var thisFuture: ListenableFuture<T>? = null
            val future = currentBuildFuture { disconnected ->
                val expected = thisFuture
                if ((expected != null && activeFuture === expected) || controller === disconnected) {
                    activeFuture = null
                    controller = null
                }
            }
            thisFuture = future
            activeFuture = future
            future.addListener(
                {
                    if (activeFuture !== future) return@addListener
                    try {
                        controller = future.get()
                    } catch (_: Exception) {
                        if (activeFuture === future) {
                            activeFuture = null
                            controller = null
                        }
                    }
                },
                mainExecutor,
            )
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                startEvent -> connect()
                stopEvent -> disconnect()
                Lifecycle.Event.ON_DESTROY -> disconnect()
                else -> Unit
            }
        }

        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(minActiveState)) {
            connect()
        }

        onDispose {
            lifecycle.removeObserver(observer)
            disconnect()
        }
    }

    return controller
}
