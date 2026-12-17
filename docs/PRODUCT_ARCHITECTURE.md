# FrameX Product & Engineering Architecture

## Product statement

FrameX is a portrait-first Android motion-design studio. A user describes a visual result in natural language. Gemini produces a structured and editable scene plan. FrameX validates that plan, renders a live preview from its actual scene data, and stores the project locally.

**The AI is a creative planner; the app is the renderer and editor.** The model does not directly return a finished MP4 merely because a prompt asks for a video. Export requires a separate rendering pipeline.

## Current phase: 0.1 foundation

Implemented in the repository:

- Native Kotlin / Jetpack Compose application shell.
- Dark, restrained glass-inspired visual language; custom in-app navigation and model picker.
- Motion-oriented splash and looping dot indicator.
- Gemini API key entry, AES-GCM encryption at rest with an Android Keystore key, and local removal.
- Live model discovery from the Gemini Models API. The app filters the returned list by `generateContent`; model IDs are not hard-coded or disguised.
- Real Gemini request to produce structured JSON motion-scene data.
- Validation of scene count, timing bounds, supported motion names, and six-digit colors.
- WorkManager generation task, observable progress events, foreground notification, and task restoration after relaunch.
- Local project history, delete confirmation, and three useful starter skills plus user-created skills.
- Live vector preview driven by the selected project's scene data.
- Basic scene timing adjustment in the editor.

Not implemented yet: finished MP4 rendering/export, generated voice or SFX, multi-track video editing, image/video asset import, audio waveform, full keyframe editor, undo/redo history, and full revision chat. These are separate engineering phases, not hidden placeholders.

## Observable activity, not invented reasoning

FrameX does not display private chain-of-thought or pretend that a model's internal reasoning is readable. The UI's task rail is driven by operations performed by the app:

1. Preparing the request.
2. Sending the request to the selected model.
3. Receiving the API response.
4. Parsing its structured output.
5. Validating scenes and timing.
6. Saving the project locally.

The elapsed timer measures the actual job wall-clock duration. The progress percentage is a stage indicator for observable pipeline milestones, not a claim that the model has disclosed its internal token-by-token thinking. A decorative dot animation can loop independently without representing hidden model activity.

On completion, the active work rail is dismissed and a completion summary remains in the project card and History. A failed task stores its error so users can see what actually went wrong.

## Gemini integration

### Model discovery

Use `GET /v1beta/models` with the user's key in the `x-goog-api-key` request header. Filter the returned model objects using `supportedGenerationMethods` and only display entries containing `generateContent`.

Models available to an API key may vary by account, region, project, quota, rollout, and time. Therefore:

- Always refresh the list from the provider.
- Display the returned model name/ID.
- Do not silently substitute a different model after a failure.
- Report quota, authentication, access, safety, unsupported-output, and network failures distinctly where the API response provides enough information.
- Keep provider credentials out of source control and logs.

### Prompt and response contract

Gemini returns a JSON scene plan with project title, total duration, frame rate, and scenes. Each scene stores text, colors, start time, duration, and a constrained motion identifier. FrameX validates and normalizes those fields before storing or drawing them.

The current API request uses JSON response mode. Some model/API combinations may have different output capabilities; unsupported generation settings should surface as an explicit model/API error rather than silently fabricating a result.

### Revision design (next phase)

A revision must preserve the project identity and pass a compact prior project snapshot plus the new instruction back to Gemini. The response should be a structured patch or a full replacement scene plan. Before applying it:

- Validate the returned schema.
- Keep the previous version for undo/restore.
- Show a visual diff of scenes added, removed, or modified.
- Never overwrite the only saved version on an invalid response.
- Record the selected model and revision prompt in project metadata.

## Rendering and long videos (next phase)

A scene plan is not an MP4. The production export engine should be deterministic and render every frame from the project's timeline:

1. Resolve and validate project assets.
2. Build a timeline graph with exact frame/time mapping.
3. Render vector/text/shape layers using a controlled Canvas/OpenGL renderer.
4. Composite imported images and video clips.
5. Mix voice, music, and SFX on audio tracks.
6. Encode video/audio with Android MediaCodec / Media3 Transformer where supported.
7. Write to an app-owned temporary output, verify the output file, then publish it to MediaStore.
8. Persist render metadata and the exact exported file URI.

For long projects, export should be chunk-aware or use a resumable render plan. Store intermediate output in app-private cache and clean it after success/failure according to a retention policy. Never show 100% until the file has been finalized and verified.

Suggested render controls:
- 24 / 25 / 30 / 50 / 60 FPS as supported by project/export profile.
- 720p / 1080p / 1440p / 4K profiles subject to device capability.
- H.264 baseline/main/high where supported, with optional HEVC after capability checks.
- MP4 container initially; later add WebM if codec support and use case warrant it.
- Quality/bitrate and audio sampling controls with safe defaults.
- Cancellation, estimated file size based on measured project properties, and cleanup on failure.

Never promise a given export resolution or frame rate until the device codec capability has been queried.

## Audio design (next phase)

Offer independent modes:
- No generated voice.
- Voice narration.
- SFX-only.
- Voice + SFX.

Narration text should be produced and reviewed separately from the scene plan. TTS output is a real audio asset with duration, sample rate, channel count, and provenance metadata. SFX should be generated or selected from licensed assets, then placed on explicit timeline events. Do not label a silent render as audio-complete. Provide volume, fade, trim, ducking, and mute controls in the editor.

Keep generated speech optional and clearly identify synthetic narration. Provide a local preview before committing the sound to the timeline.

## Editing model (next phase)

Use one project graph shared by preview and export. Recommended tracks:

- Video / footage
- Images
- Text and vector shapes
- Voice
- Music
- Sound effects

Recommended editing capabilities:

- Multi-track timeline with horizontal scroll, pinch zoom, snapping, playhead scrub, markers, and track visibility/lock.
- Clip trim, split, duplicate, reorder, replace, and delete.
- Transform controls: position, scale, rotation, anchor, crop, opacity.
- Keyframes for transform, opacity, color, text reveal, and audio volume.
- Easing curves and interpolation modes.
- Built-in transitions with duration and direction.
- Text controls for font family, weight, size, tracking, alignment, line height, outline, and fill.
- Audio waveform, volume envelopes, fades, and clip gain.
- Preview quality mode, frame-step, playback speed, and safe-area guides.
- Undo/redo with a bounded command stack and autosave.
- Project versions, duplicate project, and restore checkpoint.

Do not show an editing tool unless its action is implemented and saved to the project graph. The preview and exporter must interpret the same timeline model.

## Background execution and notifications

Use WorkManager for persistent deferrable work and foreground execution when a long operation requires it. Store work UUID and project ID locally so a relaunched UI can reconnect to the task. Use progress events produced by the worker and a foreground notification.

Android is still in control of background execution. Battery saver, vendor process management, notification permission, foreground-service policy, thermal throttling, and storage limits can delay or constrain tasks. FrameX must explain a paused/failed job accurately; it must not promise unstoppable background processing.

On Android 13+, request notification permission at runtime before relying on notifications for visible completion alerts. A user who denies the permission can still use the app, but visible notifications may be unavailable.

## Security and privacy

- API key: AES-GCM encryption at rest with an AES key stored in Android Keystore.
- Never print credentials in logcat, progress messages, crash reports, or GitHub Actions logs.
- Disable app backup for the credential-bearing app data unless a deliberate, secure migration strategy is introduced.
- Use HTTPS only.
- Local projects and skills remain in app-private storage in the current phase.
- Provide clear controls to remove credentials and delete projects.
- A client-side BYOK key is still present in app memory while making requests. Device compromise, debugging, or a modified app can expose it. For a public multi-user product, prefer an authenticated backend proxy with per-user quotas, abuse controls, and provider credentials stored server-side.

## Visual and interaction system

- Portrait first; all main pages scroll safely and respect system bars / keyboard insets.
- Dark graphite/navy foundation, muted blue accents, selective warm-gold activity focus.
- Custom model selector and dialogs; no default Android spinner UI.
- Vector icons rather than decorative emoji.
- Glass effects should be subtle and preserve legibility; avoid blur on every surface.
- Motion should use purposeful easing and stable layout: fade/slide transitions, no flashing, no layout jumps, and no content clipping.
- Respect system reduced-motion / animator settings in a later accessibility pass.
- Every button must perform a real action and show a real state.

## Build and verification

GitHub Actions builds a debug APK and stores it as a workflow artifact. A successful workflow build is necessary but not sufficient for release quality. Next verification steps:

- Unit tests for JSON parsing, timing normalization, project-store persistence, and skill storage.
- Instrumented tests for API key save/remove and notification permission states.
- Emulator test on Android 13 and Android 14+.
- Physical-device testing on low-memory devices and vendor battery management.
- Test generation success, invalid JSON, API-key rejection, quota exhaustion, lost network, worker retry, process death, cancellation, and app relaunch.
- Test export output metadata, audio/video sync, actual duration, and playback on more than one Android player.

## Roadmap

| Phase | Goal | Exit criteria |
|---|---|---|
| 0.1 | Foundation | Gemini scene plan, model discovery, local history/skills, preview, basic timing editor |
| 0.2 | Conversational revisions | Chat context, revision snapshots, structured diffs, safe rollback |
| 0.3 | Real video renderer | Deterministic vector frame rendering, MediaCodec/Media3 export, verified MP4 output |
| 0.4 | Audio | TTS and SFX assets, timeline mixing, preview, export sync |
| 0.5 | Full editor | Multi-track timeline, keyframes, transitions, transforms, undo/redo, autosave |
| 0.6 | Production hardening | Capability detection, storage management, diagnostics, accessibility, performance testing |

## Official technical references

- Gemini API models: https://ai.google.dev/api/models
- Gemini API generateContent: https://ai.google.dev/api/generate-content
- Gemini API authentication: https://ai.google.dev/gemini-api/docs/api-key
- Android WorkManager long-running workers: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
- Android notifications runtime permission: https://developer.android.com/develop/ui/views/notifications/notification-permission
- Media3 Transformer: https://developer.android.com/media/media3/transformer
- Android Keystore: https://developer.android.com/privacy-and-security/keystore
