# Abode project guidance

Read CLAUDE.md, STATUS.md, AGENT_NOTES.md and, where present, the handoff under handoff/Abode-Codex before editing. The handoff and earlier screenshots are local and ignored by Git. Preserve the supplied files. Follow the global coding and logging rules.

- Keep demo offline and vendor-free. Isolate all Tuya dependencies and permissions in live. Never fabricate a live report or treat a publish acknowledgement as relay confirmation.
- Never commit local properties, keys, vendor binaries, private identifiers, credentials or real-device captures. Never ask for secrets in chat.
- No purchases, publishing, hardware pairing, reset or appliance operation without explicit owner approval. Keep all H checks separate from simulations.
- Use the Gradle wrapper and update README.md, AGENTS.md, AGENT_NOTES.md and STATUS.md when changing behaviour or verification. Preserve the original icon artwork.
- This repository is public. Never commit details of the owner's home, devices, phone, workstation or usage. Record device trials in the ignored `.tools/private-notes/`. Keep demo names neutral.

## Implementation notes

- The single app module has demo and live source sets. Shared code owns command reconciliation, Room migrations, UI and preferences. Public vendor compilation can be checked with `-PtypecheckSdk :app:compileLiveDebugKotlin`. Never relax verifyLive for packaging.
- The Android 36 test baseline uses JDK 21, Gradle 8.14.3 and Build Tools 36.0.0. Run `:app:testDemoDebugUnitTest :app:lintDemoDebug :app:assembleDemoDebug` and the demo-only instrumented tests on an isolated emulator. Inspect screenshots, the merged manifest, signature and 16 KiB alignment after changes.
- Keep timestamps, DP units and history quality explicit. Preserve the last known reading separately from online state. Never replay a previous ON or convert watts into measured kWh. Reconcile provider scene ownership before every edit or retry.
- The demo regression suite covers timeout and duplicate suppression, partial solar repair, member-only retries, quick OFF, hidden switch restoration, activity recreation and Room upgrade. Keep tests isolated from live builds and real devices.

- Keep the owner-selected live ID `in.shrn82256.abode` and demo ID `in.shrn82256.abode.demo`. The original handoff retains its provisional example.
- When changing Tuya versions, match the Android download's `thingsmart_home_sdk/dependencies.txt` and rerun live compilation, dex merging and native alignment checks with the associated security AAR. Keep the download and local signer helper out of source distributions.
- Run live installation tests only on a clean offline ARM64 emulator. Stop at consent. Check R8 references before adding exceptions, especially the SoLoader calls used during SDK startup. Keep configured build logs and live APKs owner-only.
- Scope authorised phone package queries and installs to the main Android profile. Preserve the signed-in account and home data across updates. Record the installed version code and launch result separately from owner-confirmed pairing. Keep home and room setup separate from hardware pairing results.
- Keep ThingOptimusProvider removed in live. Register OptimusLifecycle only after consent and SDK initialisation. Verify activity recreation and the saved-consent launch path whenever changing Tuya startup.
- Keep Wi-Fi saving explicit and account- and home-scoped. Use HomeWifi with Android Keystore, keep drafts and AP tokens out of saved state, and protect the editor with FLAG_SECURE. Never inspect pairing fields or capture a real pairing screen. Test with synthetic credentials on an isolated emulator.
- Prepare AP while online before joining the hotspot. Keep tickets single-use, expiring and bound to the home. Treat activation error 1006 as a timeout and check inventory before retrying.
- Nearby discovery belongs to the foreground Add device route. Stop on pause, clear on exit and reject callbacks from previous searches. Keep scan results separate from home inventory. Deduplicate Bluetooth candidates by SDK UUID, select by an opaque stable key and never use a visible list position as the activation target.
- Treat open hotspot names as unverified suggestions. No automatic joining, sending Wi-Fi details, binding or appliance commands. Handle Bluetooth denial independently from Wi-Fi scanning. Only a completed home refresh may report an inventory change.

## Android UI verification

- The Full UI package supersedes all previous appearance guides. Read handoff/Abode-Full-UI/START-HERE.md, android/INTEGRATION.md, SCREENS.md and CODEX-PROMPT.txt. Inspect the matching reference PNGs. Keep AbodeHome and FirstRun for the dashboard, Pages.kt and AbodePage for feature destinations. DesignScreens belongs only in androidTestDemo.
- Keep pairing failures on the active Add device session. Invalidate callbacks on exit and require a completed inventory refresh before a timeout retry. Keep interrupted checks, stale inventory and confirmed empty homes distinct.
- Use a disposable offline API 36 emulator for tools/capture-ui.sh. The script clears demo data and changes the test display. Check the captures at 319, 398 and 838 dp against the local evidence/full/index.html. Preserve the original before captures. Never run capture scripts on the owner’s phone.
- For SmartLife 7.11.0 combo activation, pass the original ScanDeviceBean to MultiModeActivatorBean and populate its device identifiers, type and capability flags explicitly. Exercise the production configuration helper with synthetic scan data. Retire stale selections on failure without discarding the in-memory Wi-Fi draft or automatically binding again.
- Use the same eligibility check for Bluetooth discovery and activation. Keep optional Tuya MAC and address values as supplied, including null. Recheck the selected UUID against the original search after obtaining the token. Never derive a missing identifier from a different field.
- For relay changes, run RelayReportTest and the two RepairTest OFF cases. Wait for device reports independently of publish callbacks. Release Pending before any reconciliation refresh. Keep the device timestamp separate from event receipt time and reject cached, duplicated and reordered readings.

- Keep list and detail arguments distinct when navigating to the same route pattern. Test room editing, cancellation and Back through the actual graph. Keep group and quick-off reports on their result screens without duplicating global retry controls.
- Exercise AccountForm on the isolated demo with empty fields. Check each route, field count and FLAG_SECURE without pixel capture. Only the test-only design models may illustrate these forms in the gallery.
- Use tools/capture-catalogue.sh for the isolated Android renderer, destination and large-type passes. Keep the distinction between design inputs, injected conditions, launcher screenshots and actual hardware results in the local evidence/full/COVERAGE.md. Never bypass FLAG_SECURE for captures.
- Activation returns the bound identity. Apply name and room only from Finish setup to that device in the active home. An inventory delta alone cannot establish the activation target. Keep location requests and vendor account operations in live. A countdown is not a recurring shut-off capability.
