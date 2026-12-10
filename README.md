# ChromaFlow

Android live wallpaper inspired by Diffuse. Local album artwork, fluid GPU animation, and optional internal playback beat detection. No physical microphone source or network access.

## Install
Open Actions → Android APK → successful run → ChromaFlow-debug artifact. Extract app-debug.apk and install. Allow music notification access in the app; on Android 13+ sideloaded apps may require allowing restricted settings in App info. Set the live wallpaper. Enable internal audio and select System output or Direct PCM (Android 10+, system capture consent).

PCM uses 10 ms blocks, causal bass onset detection and immediate attack; end-to-end latency is device dependent. Some players disallow capture. No audio is saved. Android requires RECORD_AUDIO permission even for internal audio. Stop PCM in the app or system controls.

## Build
JDK 17, Gradle 8.9 and Android SDK 35. Run gradle :app:assembleDebug. Device compatibility, Spotify capture and actual latency remain unverified.
