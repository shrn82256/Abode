# Engineering notes

Read CLAUDE.md and AGENTS.md first. This repository is public. Keep device trials, home details, workstation paths and phone observations in the ignored `.tools/private-notes/`, never in tracked files.

### Setup

Use JDK 21, Android 36 and Build Tools 36.0.0. Local SDK paths, credentials, the security AAR and the signer are ignored by Git. Do not include .tools, local properties, intermediates or private diagnostics in source archives. Set `ANDROID_SERIAL` for emulator tests so that they never target a connected phone.

An emulator uses 320 dpi with twice the requested dp width in pixels. Demo launches use `in.shrn82256.abode.demo/abode.MainActivity`. The Kotlin namespace is independent of the application ID.

### SmartLife SDK 7.11.0

The scene compatibility surface emits deprecation warnings. Look up replacement APIs before upgrading. Revisit the optional R8 exclusions for audio, sweeper, analytics and local groups whenever the SDK changes. Never blanket-suppress missing native loader dependencies.

The merged ThingOptimusProvider subscribes to Activity creation before the app can read consent, which leaves the user manager without a storage context. LiveApplication hands existing activities to OptimusLifecycle after SDK.init. Check this on upgrades.

The combo bean constructor retains the scan object and does not fill the public fields used for activation. Use comboConfiguration in Pairing.kt. DiscoveryTest exercises the actual SDK bean. A combo UUID can arrive without a MAC, and an explicit Wi-Fi configuration type identifies the protocol when the numeric type is absent. Do not infer a brand from a Bluetooth name or hotspot.

NearbyScanner uses Tuya SINGLE scanning for unbound Wi-Fi combo devices, optional product name lookup and Android Wi-Fi scans for recent, recognisable open hotspots. Discovery requires an active foreground Add device route.

### Pairing

PairSession holds temporary credentials, ticket and attempt state in memory. AddDevice renders recovery and retires it on explicit exit. The activity ViewModel survives window changes. Do not move an activation error into HomeModel.message or Session.message. HomeWifi persists only an explicit save, encrypted per account and home with Android Keystore. Verify the activation ID before updating a device.

### Relay reports

HomeModel.send starts one publish and observes reports concurrently. Cancelling the coroutine that waits for a publish result does not undo the original command. Reconciliation watches only the latest unresolved operation for each control for up to 60 seconds from dispatch. No command is replayed. Synthetic delay hooks stay in demo.

Reports can share one timestamp. `Reading.supersedes` lets a later live event with a different value win such a tie. Cloud snapshots, duplicates and older events still lose. Tuya can round a time down to a whole second and still send it in milliseconds, so `sdkReading` checks the value itself.

HomeModel logs one `Abode` line per command with elapsed time and, on failure, the report source and offset from dispatch. It contains no names, identifiers or commanded values.

### Interface

MainActivity retains the single navigation host and adaptive insets. FeaturePage dispatches stable route and control keys. Pages binds UI events to scoped callbacks. Screen drafts live above the pane layout. The account and Wi-Fi editors use secure windows. Room navigation deduplicates only matching route and item pairs.

### Captures

tools/capture-ui.sh and tools/capture-catalogue.sh need `ANDROID_SERIAL` set to an isolated, offline emulator. They clear demo data and change the test display. ContinuityTest needs 320 dpi and 796x1860 first, otherwise the resize can crash the software renderer. A freshly booted emulator can change its navigation bar height by 30 px, so capture both sides of a comparison after it settles. Read-only copies of one AVD can share the suite with `numShards`.
