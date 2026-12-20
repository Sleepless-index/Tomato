# Tomato

Android file manager in the style of Solid Explorer, with a dark Proton Drive look.

Kotlin, Jetpack Compose, Material 3. Package `io.github.sleeplessindex.tomato`, min SDK 26.

## Build

Every push to `main` runs `.github/workflows/build.yml`, which runs the unit tests and uploads `tomato-debug-apk` as a workflow artifact.

Locally or in Termux, with JDK 17 and the Android SDK available:

```
gradle testDebugUnitTest assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Debug builds are signed with `app/debug.keystore`, so each new build installs over the previous one.

## Current state

- Sidebar drawer with storage volumes and bookmarks
- Two panes you swipe between, each with its own folder, path and selection
- Date-grouped lists with image thumbnails, search, sort and hidden-file toggle
- Copy, move, paste, rename, delete, share, new folder
- All-files-access permission flow
- Android/data and Android/obb through Shizuku (Android 11+): start Shizuku, open the folder from the sidebar, grant access when asked

Files created in Android/data through Shizuku are owned by the shell user, so the owning app may not be able to read them.

Planned: cloud and network storage, archives and viewers, root access.
