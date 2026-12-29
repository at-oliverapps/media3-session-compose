# media3-session-compose

[![Maven Central](https://img.shields.io/maven-central/v/io.oliverapps/media3-session-compose?label=Maven%20Central)](https://central.sonatype.com/artifact/io.oliverapps/media3-session-compose)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Start by adding the library to your project
```
Groovy: implementation "io.oliverapps:media3-session-compose:1.11.2"

Kotlin: implementation("io.oliverapps:media3-session-compose:1.11.2")

Version Catalog: media3-session-compose = { module = "io.oliverapps:media3-session-compose", version = "1.11.2" }
```

## 🤔 What This Solves

The official `media3-ui-compose` library provides great state helpers like `rememberPlayPauseButtonState(player)` or a bunch of other convinience methods, but it leaves you with one big question:

**How do you get the `player` object from your `MediaSessionService` in a clean, composable way?**

This usually requires a lot of boilerplate code (managing `SessionToken`, `ListenableFuture`, and `DisposableEffect`) in your Activity or ViewModel. These utilities solve that problem by providing a single, clean function to handle the connection.

## ✨ Features

* **`rememberMediaController`:** A one-line Composable function to safely connect to your `MediaSessionService` and get a `Player` instance.

---

## 🚀 Quick Start

# The MediaSessionService Setup
if you arent already using a service i highly recommend you to switch, this is the bare minimum you need to make your `PlaybackService` run. This service holds the `ExoPlayer` and the `MediaSession`, allowing background playback and external control.

```kotlin
@UnstableApi
private class PlaybackService : MediaSessionService() {

    private lateinit var mediaSession: MediaSession

    private val player: ExoPlayer by lazy {
        ExoPlayer.Builder(this).build()
            .apply {
                
                // this isn't necessary its just there so you can seek through the playing contents of a station faster
                setSeekBackIncrementMs( 30*1000L )
                setSeekForwardIncrementMs( 30*1000L )
                
                setAudioAttributes(AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).setUsage(C.USAGE_MEDIA).build(), true)
                setHandleAudioBecomingNoisy(true)
                setWakeMode(WAKE_MODE_NETWORK)
                
            }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onCreate() {
        super.onCreate()

        mediaSession = MediaSession.Builder(this, player).build()

        player.run {
            addMediaItems(
                listOf(
                    MediaItem.Builder().setMediaId("1").setUri("http://nebula.shoutca.st:8545/stream").setMediaMetadata(MediaMetadata.Builder().setTitle("ZFM").setArtworkUri("https://nz.radio.net/300/zfm.png?version=a00d95bdda87861f1584dc30caffb0f9".toUri()).build()).build(),
                    MediaItem.Builder().setMediaId("2").setUri("https://live.visir.is/hls-radio/fm957/chunklist_DVR.m3u8").setMediaMetadata(MediaMetadata.Builder().setTitle("FM 957").setArtworkUri("https://www.visir.is/mi/300x300/ci/ef50c5c5-6abf-4dfe-910c-04d88b6bdaef.png".toUri()).build()).build()
                )
            )
        }

    }

    override fun onDestroy() {
        super.onDestroy()
        mediaSession.run {
            release()
            player.stop()
            player.release()
        }
    }
}
```

---

# Your typical `MainActivity` or the class hosting your very root composable
```kotlin
private class YourMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            //you just init your composable as usual no extra ordinary is required for the mediaController to function
            App()
        }
    }
}
```

---

# Your Main `App()` composable 
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {

    //The magic starts here, this is your bridge between your service and the ui replace "PlayerService" with either an extension of "MediaLibraryService" or a "MediaSessionService"
    val mediaController by rememberMediaController<PlaybackService>()

    // as media3 have adapted their components to use "Player?" instead of "Player" in never versions of media3 we don't need to wrap the entire app in a ?.let{} anymore
    Surface {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(title = { Text(stringResource(shared.string.media_item_list)) })
            },
            content = { padding ->
                MediaItemList(paddingValues = padding, player = { mediaController })
            },
            bottomBar = {
                MiniPlayer(
                    modifier = Modifier.padding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).asPaddingValues()),
                    player = { mediaController }
                )
            }
        )
    }
}
```
