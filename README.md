# Material You TV

Fire TV launcher (`:tv-launcher`) + Android phone companion (`:phone-companion`).
Kotlin, Jetpack Compose, `androidx.tv.material3`, embedded Ktor, NSD.

> **Status: written but never compiled.** The sandbox it was written in can't reach Maven/Google
> repos, so the first real build happens on GitHub Actions. Expect to fix a typo or two from the
> build log on the first run.

## Build without Android Studio (GitHub Actions)

1. Create an empty GitHub repo and push this folder to `main`.
2. Open the repo's **Actions** tab -> *Build APKs* -> when it's green, download the **apks** artifact.
   (Or push a tag like `v0.1.0` and the APKs get attached to a Release - handy because
   the Downloader app on the TV can fetch a release URL directly.)
3. If it fails, open the failed step and send me the red lines.

Local build (any x86-64 machine with JDK 17 + Android SDK 34): `./gradlew :tv-launcher:assembleRelease :phone-companion:assembleRelease`

## Install

**TV (Fire OS 7):** Settings -> My Fire TV -> About: click the device name 7 times -> Developer options:
turn on *ADB debugging* and *Apps from Unknown Sources*, then
`adb connect <tv-ip>:5555 && adb install -r material-you-tv-launcher.apk`
(or load it with the Downloader app).

**Phone:** install `material-you-tv-companion.apk` normally (Android 10+).

Open *Material You TV* once on the TV. It starts the foreground service (Ktor on :8080 + NSD
`_materialtv._tcp`) and will also start it after every reboot.

## HTTP API (TV, port 8080, plain HTTP, no auth)

| Method | Path | Body |
|---|---|---|
| GET | `/status` | - |
| GET | `/apps` | - |
| GET | `/apps/{pkg}/icon` | - |
| GET / POST | `/favorites` | `{"packages":["a.b.c", ...]}` |
| POST | `/wallpaper` | raw JPEG/PNG bytes |
| POST | `/launch/{packageName}` | - |

Quick test from a laptop: `curl -X POST --data-binary @photo.jpg http://<tv-ip>:8080/wallpaper`

## Customising the voice assistant

`MaterialTvApp.kt` -> `assistantHandler`. Implement `AssistantHandler.handle(query)` and assign it.
The default one understands "open / launch / start / play <app name>".

## Layout

```
tv-launcher/    theme/ThemeEngine.kt   Palette -> M3 ColorScheme (tv.material3)
                server/                Ktor routes, foreground service, NSD advertiser, boot receiver
                assistant/             AssistantHandler + default implementation
                ui/                    HomeScreen (top bar, favorites, all apps), HomeViewModel
phone-companion/ net/                  NSD discovery, OkHttp client
                ui/CompanionApp.kt     discovery screen, wallpaper tab, drag-to-reorder favorites
```
