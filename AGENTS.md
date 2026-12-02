# PaceFit AI — Project notes

## Source and ticket scope
- The requirements source is `recursos/PaceFit_AI_informe_final_Kanban.docx`. `TICKETS.md` maps implementation tickets to the report's RF/B/T identifiers; PF numbering is operational, not original report numbering.
- Work only within the agreed scope; never automatically advance through the backlog. After `0.2.0-local.1`, the user authorized the original Integrante 4 requirements (PF-001/007/011/015), a full UI redesign and only necessary PF-003/010/012 dependencies (`0.3.0-beta.1`).
- Main sections: Inicio/Actividad/Ciudad/Comunidad/Perfil; account and settings are secondary destinations. Ciudad contains the map and local record workflows; Comunidad contains the existing shared feed and publication details. SQLite inspection is available through Android Studio. Preserve the distinction between private local health/routes and explicitly published city data.
- The user authorized the dark burgundy/coral visual edition `0.3.0-beta.2`, based on the local `recursos/estetica` kit. Keep the native Compose theme/components, accessible contrast/48 dp controls and explicitly decorative heart. The kit's 36 demo views/metrics are not implemented features; retain the real OSM maps. See `docs/ESTETICA.md`.
- The user then authorized the task-focused UX revision `0.3.0-beta.3`: map-first Activity/City, separate activity history, concise health/account/privacy profile and SQLite under Settings → Advanced. See `docs/UX.md`. Map viewing uses ephemeral visible-screen GPS/network fixes, a real-position/accuracy indicator and explicit recentering; it never starts a recording, publishes a location or labels a default city/history as the current position. Approximate map positions do not weaken the recording-service precision filter. Routine cloud loading is inline; deletion/recovery/global logout retain critical guards.
- FGS recording, Auth/RLS/Storage/account deletion and city publishing are implemented. The authorized exclusive Supabase project `ymfypllkcrqwfwihqzpf` is deployed on Free; the UX beta3 passed 28 Android tests on each API 26/35 on APK `6826c97f…`, including wrong/valid email OTP, public name, view-only map location and account deletion. Actual Gmail receipt, public OTP, session refresh/logout and disposable-account cleanup passed in the private desktop helper. Email UI acceptance on a physical Android, five consented Gemini photos and GPS field acceptance remain pending. PF-012 implements only photo and its quota, not the other five tasks/advisor. BLE, health calculations, meals, chat, PDF and optional modules remain backlog. PF-014 zones has a local Android/Room implementation and a prepared SQL migration; it is not applied to cloud and has no two-runner/adversarial acceptance yet.
- Cloud authorization is Free-only. Preserve the other existing projects; never enable billing, resize to paid compute or create another project automatically. `scripts/cloud-admin.py` checks the specific project and organization plan, reads the authorized CLI keyring and never prints secrets. Missing Gemini/SMTP credentials require private user entry, not chat.
- Gemini key/model were privately deployed and their presence confirmed on 27 November 2026, without reading secret values. This is configuration/model-list evidence, not inference. Five consented-photo calls and manual review are still pending; never rerun the old HTTP smoke expecting Gemini 503 after activation.
- The updated photo gateway has structured safe error codes, strict JSON/label validation and no automatic retry/paid fallback. A 3.8 probe returned Google HTTP 503 `UNAVAILABLE`; a manually selected 3.6 Flash alternative then passed one synthetic-image inference. Only the model setting changed, not the key/billing. Five consented user photos are still pending; do not call them passed or keep resending images.
- Acceptance scripts include a DPAPI application-data backup and isolated PostgreSQL/photo restore rehearsal, not Auth/PITR or full production recovery. The current-user limited task `PaceFitAI-Backup-ymfypllkcrqwfwihqzpf` is installed (03:00 local + logon) and its full-capture/prune execution passed. Never overwrite an unrelated task; validate its registered XML SID/action/triggers. No Windows password is stored. Retention while powered off/logged out and provider recovery remain unverified; Free inventory has zero backups/PITR disabled. A personal Android was connected during the visual edition; this is not authorization to install, uninstall or run tests on it. Synthetic GPS or desktop helpers never close field/phone acceptance. Temporary acceptance accounts use durable owned-run journals; recover only when no acceptance tool is active.

## Repository and verification
- This directory is now an independent Git repository. Check `git rev-parse --show-toplevel` before Git operations; never stage the parent Windows home directory.
- The project remote is `https://github.com/JOSEALEJANDRODIAZALI88/PROY-DISPOSITIVOS-2.git`; the first delivery is published on `primera-version`. Do not replace it with the parent repository's remote or overwrite `main`.
- PF-001 is Done in beta.4 after installation, offline persistence and rotation acceptance on API 26 as allowed by `TICKETS.md`. Real verification belongs in `docs/VERIFICACION.md`; historical results do not verify later edits.
- Windows verification: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`. Instrumented execution requires a connected device: `:app:connectedDebugAndroidTest`.
- Run instrumentation only on explicitly selected disposable emulators. When a personal phone is connected, never invoke unscoped `connectedDebugAndroidTest`; Gradle can uninstall the app and erase its files. Use the guarded private-fixture driver with an owned emulator serial. `verify-android.py` records the actual APK version via AAPT and actual unit-test counts; previous hashes do not verify later edits.
- APK: `app/build/outputs/apk/debug/app-debug.apk`. Build success alone does not verify persistence across app restarts, rotation, offline use or deletion on a device.
- Use JDK 21, wrapper Gradle 8.13, AGP 8.13.0, Kotlin/Compose plugin 2.2.10; Java source/target is 17. SDK 36 is required, min API 26, target 35. `local.properties` stays machine-local.

## State and privacy contracts
- Kotlin sources are under `app/src/main/java/com/pacefit/ai/`: `domain/` holds the profile and validation, `data/` Room/repository code, and `ui/` Compose and ViewModel state.
- `PaceFitApplication` owns the single Room database. The profile has singleton primary key 1. Preserve exported `app/schemas/`; add migrations for schema changes, not destructive fallback.
- `ProfileViewModel` preserves edits during repository emissions. Do not replace an in-progress draft whenever the database emits. Do not log health values.
- Internet is for configured HTTPS services and OSM maps, not health upload. GPS/steps/notifications are requested only for their features, never health/manual coordinates. Location FGS starts while UI is visible; no automatic GPS restart after process death, background-location, camera or storage permission. Preserve backup/transfer exclusions.
- Room v4 uses `MIGRATION_1_2`, `MIGRATION_2_3` and `MIGRATION_3_4`, never destructive fallback. Preserve schemas 1/2/3/4. Photos live in `files/pacefit/photos/{plogging,reports}` with UUID names and fresh JPEG encoding without source EXIF. Serialize DB/file mutations through `LocalRepository`; preserve `erase.pending`.
- Supabase URL/public anon key come from local.properties/environment; Gemini/service_role secrets NEVER enter APK/Git/logs. Session tokens use Android Keystore encryption/noBackup files. Preserve account deletion intent/ack/receipt retry, including after Auth/JWT deletion.
- Email confirmation uses an OTP entered in Cuenta, not session tokens in a URI. The hosted project currently uses eight digits; the client supports six/eight without lowering server settings. Never log/save OTP or passwords in SavedState. Admin-generated test OTPs are not evidence of actual email delivery.
- Supabase SQL must maintain RLS/minimal grants, no direct equivalent of sensitive RPC/Edge mutations, per-user private Storage and server-calculated points. AI payload excludes health/identity/GPS; manual classification remains available and real inference is never fabricated.
- Instrumentation uses PaceFitTestRunner with isolated database/photo/session namespaces. Do not let UI/service tests modify production records. Backend tests target localhost and clean only their own users/objects.
- Numeric input accepts Spanish decimal commas and rejects nonfinite values. Input bounds are typo checks, not medical guidance.
- UI copy and ticket state must distinguish implemented, tested and planned. Do not mark device acceptance or Kanban evidence complete without execution.


# Optimización de recursos

- Leer únicamente los archivos necesarios.
- No analizar todo el repositorio sin necesidad.
- No explorar node_modules, .venv, dist, build ni .git.
- Evitar repetir análisis y comprobaciones.
- Modificar únicamente el código necesario.
- No reescribir archivos completos innecesariamente.
- Realizar pruebas específicas.
- Evitar delegar tareas simples a subagentes.
- Dar respuestas breves y precisas.
- Priorizar soluciones eficientes y funcionales.