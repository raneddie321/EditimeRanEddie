# Delivery and launch gates

## Implemented in source

Native Android project library with local search, recent ordering, rename, copy and confirmed deletion. English and Hebrew controls, light and dark modes, phone drawer and a persistent media panel on wide screens. Single sequential video track, source audio mute, basic clip effects and text. Deterministic commands, pause detection, undo and redo, Media3 composition and foreground export. H.264/AAC MP4 is the output target. Input is delegated to the Android video picker and supported device decoders. Requested output heights are 480, 720, 1080, 1440 and 2160. These are not hardware certifications.

## Externally gated

Kaki has no Editime allowlist entry. Nothing was changed in Kaki. Follow identity.md and deploy.md before using cloud features. No PostgreSQL production database, model key or paid plans were provisioned. Auth, opt-in metadata snapshots, project recovery, ledger and OpenRouter planners have code paths but no live end-to-end validation. The system does not run a model locally. The app does not support automatic multi-device reconciliation or source upload.

## Verification

* Gradle debug APK, unsigned release bundle, release vital lint and instrumentation APK builds succeeded. APK signature verification and bundle ZIP integrity passed. Four timeline tests and two Robolectric UI tests passed. The UI tests exercise offline entry, local command execution, project persistence and RTL layout. Compilation reported deprecated Android APIs and annotation warnings.
* Three Node tests passed covering API access, tool bounds, and an embedded PostgreSQL migration including owner isolation, optimistic concurrency, insufficient balance, duplicate reservations and refunds. Type checking, Prettier, JS syntax checks and npm audit for production dependencies passed.
* Chromium checks at 390×844, 800×1000 and 1366×850 covered width overflow, scene selection, video playback, pause on dismissal and FAQ interaction under reduced motion. Vercel served the homepage and health endpoint and denied anonymous project access. GitHub CI is configured. Check Actions separately for hosted results.
* The full software emulator restarted Android system services before the app could run. The unexecuted device test uses an original synthetic five-second H.264/AAC pattern and tone. It requests a one-second trim, grayscale and a Hebrew caption and checks frame count, output height, audio presence and duration. It does not certify sync, text legibility or hardware support.

## Before a commercial launch

1. Verify offline launch, permission revocation, missing media, long projects, orientation, text input, accessibility and recovery on physical phones and tablets. Compare portrait and landscape AVC, HEVC and variable-frame-rate inputs. Check output frames, captions, timestamps, audio drift, cancellation, low storage and heat.
2. Replace preference-based storage for scale, build resilient background jobs and export notifications, add device capability filtering, exact resolution controls, proxy caching, tablet polish, automated UI coverage and an independent security review.
3. Complete identity registration, retention policies, backups, cloud credential provisioning, reconciliation, disconnect, deletion, data export and support. Test stale writers, duplicate tasks, prompt injection and abuse controls.
4. Advanced multitrack editing, keyframes, transitions, mixed audio, transcription, animated subtitles, visual analysis, smart reframing, multimedia generation, direct provider adapters and autonomous long-form editing are outstanding. The two-step cloud planner is limited to existing clip operations.
5. No Google Play checkout, receipt verification, subscription lifecycle, paid credit purchases, admin console, purchase webhook or commercial pricing has been implemented. Verify current Play policy before building these. Establish a business entity, contact address, final legal review and support process.
6. Record a physical-device walkthrough with real footage after functional verification. The current landing page uses original AI-generated cover artwork and Android UI test captures. The narrated clip demonstrates deterministic editing on test metadata. It does not show video rendering, AI planning or generation. Review Play target SDK requirements, package ownership, data safety, content rating, privacy declarations and developer verification. Sign and upload to an internal track before wider testing.

## Demo sources and reproduction

ScreenTest renders the Android view tree in Robolectric native graphics mode with synthetic timeline metadata. The click path goes through the app's offline, command and Apply controls. The test clip URI does not point to actual footage. The demo uses the resulting captures under android/build/screens, static cuts and fades, Piper text-to-speech using [LJ Speech medium](https://huggingface.co/rhasspy/piper-voices/tree/main/en/en_US/ljspeech/medium) trained on the public domain LJ Speech dataset, original synthesized music and DejaVu Sans. Review voice and artwork rights in target markets before paid promotion. The voice model is not distributed.

Run the Android unit tests. For narration use a separate working directory with the Piper model renamed voice.onnx and its JSON configuration named voice.onnx.json. With piper-tts installed, run tools/narrate.py from that directory by absolute path. From the repository root run python tools/walkthrough.py /absolute/path/to/working-directory with NumPy, FFmpeg and DejaVu Sans installed. The output is public/guide.mp4 and public/guide.vtt. Encode phone and tablet prompt, chat and settings captures to WebP at quality 92 for the site. Serve public/ on port 8071 and run python tools/browser_test.py with Python Playwright and Chromium at /usr/bin/chromium.

The synthetic instrumentation sample can be regenerated with FFmpeg using testsrc2 at 320×180, 24 fps and a 440 Hz sine tone, 5 seconds, libx264 CRF 32 and AAC at 32 kbps.
