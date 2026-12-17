# Editime

[Android development build](android/) · [Prelaunch website](https://editime-raneddie.vercel.app) · [Setup and costs](docs/deploy.md) · [RanEddie ID](docs/identity.md) · [Release status](docs/status.md)

This is an early development build. Do not distribute as a production release. No public download or payment flow is enabled.

## Run on Android

Install Android Studio with JDK 17, SDK Platform 35, Build Tools 35.0.0 and platform-tools. Open this repository root. Use a device on Android 10 or later. Use SDK Manager to install missing components and accept licenses. The wrapper pins Gradle 8.11.1. The Android Gradle plugin is 8.9.2.

```sh
./gradlew :android:testDebugUnitTest :android:assembleDebug :android:bundleRelease
adb install -r android/build/outputs/apk/debug/android-debug.apk
./gradlew :android:connectedDebugAndroidTest
```

1. Choose Continue offline until the identity team registers Editime. Create a named project and import a disposable test video from Documents.
2. In Chat try `trim first 1s and mute`, `split at 3s`, `remove pauses`, `mono`, `rotate`, `color`, `duplicate` or `caption שלום`. Numbers are whole seconds relative to the selected clip. The pause detector decodes PCM in 20 ms windows, uses a fixed threshold and keeps 160 ms on each side. Listen for clipped speech before saving. The detector cannot distinguish music from dialogue.
3. In Video or Edit choose a clip to seek. Use the player controls and split within the selected clip. Trim values in Edit are milliseconds removed. More has undo even when the timeline becomes empty.
4. Choose output height in More, then Export. Keep Editime open and avoid rotating during export. The app renders into cache, checks for a video track and positive duration, publishes through MediaStore and offers the Android share sheet. Two copies may temporarily require disk space. Keep your originals.
5. For release increment versionCode and update versionName in android/build.gradle. Build an unsigned APK with :android:assembleRelease or an unsigned bundle with :android:bundleRelease (android/build/outputs/bundle/release/android-release.aab). Use Android Studio → Generate Signed Bundle or APK with a protected upload key outside the repo. Enroll in Play App Signing. Never publish the debug APK. No production key was generated here.

## Run the website and API

Use Node 24+ and npm ci. npm run build type-checks functions and checks browser script syntax. npm test exercises service contracts and embedded PostgreSQL. npm run build generates no static output because public/ is deployable directly. Run python3 -m http.server 8071 -d public for static development. For functions run npx vercel dev with the project settings in [the deployment guide](docs/deploy.md).

## Architecture and security

* Java 17 and Android Views provide a native interface, storage picker, app-private state and platform media access. The Android SDK plus Jetpack Media3 allow a single composition for playback and encoding. Java keeps the core timeline directly testable with JUnit. Compose and Kotlin remain options as the UI grows. Media3 is Apache-2.0, Gson is Apache-2.0. No FFmpeg binary is bundled. Review notices and update dependencies before distribution.
* Project schema 1 serializes millisecond source ranges, effects, clip captions, history and settings. apply validates a working copy and commits as one undo step. The last 50 changes are kept. Project persistence uses asynchronous SharedPreferences updates. It is unsuitable for very large libraries or guaranteed crash durability. A database and schema migration layer remain necessary for release.
* Media3 CompositionPlayer uses a 480-pixel preview height. Transformer requests AVC and AAC in MP4 via platform codecs. Availability, actual dimensions and fallback depend on hardware. The device handles media. No source URI or video bytes belong in cloud plans or snapshots.
* RanEddie ID is the only account provider. Android keeps a local guest workspace separate, protects session data using Android Keystore AES-GCM and requests S256 challenges. Session invalidation is checked on protected requests via Kaki. Logging out clears credentials but keeps projects on the device. An OS restart during sign-in can require retry. See docs/identity.md.
* server/core.ts enforces product binding, live token verification and a per-account 30 requests/minute limit. Snapshots omit URI, undo history and chat. Each write checks the stored revision. A conflict returns 409. Restore a copy and review changes manually. Re-linking checks duration only, so select the correct file.
* server/planner.ts filters a server allowlist against live structured text models. Auto picks the lowest input-token price. Team calls a director and finishing editor sequentially on that model. Only timing, effects and user instructions go into model requests. The server and Android validate operations independently. The user reviews remote edits. There is no arbitrary code tool. No visual understanding is implied.
* db/001.sql creates projects, tasks, rate limits, wallets and ledger. Server costs are fixed at one unit per standard plan or two for team. These are development settings. The same account and task ID cannot reserve twice. Replaying a successful identical request returns its saved plan. A new Android submission creates a new task even if a previous response was lost. The server refunds caught failures, but a process crash can leave a pending charge. Review pending tasks before any paid rollout.

## API

Relative to the deployed origin, all except health require Authorization Bearer with a product-bound RanEddie game token. Content type is application/json. See the strict schemas in server/core.ts and server/planner.ts.

|Method and path|Body or result|
|---|---|
|GET /api/health|Public version check only|
|GET /api/projects|Latest 25 owner snapshots and revisions|
|POST /api/projects|Snapshot with remote=0 to create, otherwise expected revision. Returns revision|
|DELETE /api/projects|id and remote. Deletes that revision only|
|GET /api/models|Available text planners with context, prices and modalities|
|POST /api/plan|task UUID, model ID or auto/team, prompt, selected index, clips with duration, mute, mono, rotation. Returns ops with action, index, ms and text|
|GET /api/credits|Balance and latest 50 ledger events|

Common errors include 400 schema, 401 identity, 402 insufficient credits, 409 revision or task conflict, 413 size, 422 plan, 429 limit, 502 upstream failure and 503 unavailable configuration. No administrative write API is exposed.
