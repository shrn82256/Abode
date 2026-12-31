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

Daily statistics use the public `thingsmart-businessapiextensionkit` artifact, not the larger `thingsmart-expansion-sdk` that lists it. It calls `thing.m.dp.rang.stat.day.list` 2.0. Requests repeated within about 50 ms return FREQUENCY_LIMIT_ERROR.

### Pairing

PairSession holds temporary credentials, ticket and attempt state in memory. AddDevice renders recovery and retires it on explicit exit. The activity ViewModel survives window changes. Do not move an activation error into HomeModel.message or Session.message. HomeWifi persists only an explicit save, encrypted per account and home with Android Keystore. Verify the activation ID before updating a device.

### Relay reports

HomeModel.send starts one publish and observes reports concurrently. Cancelling the coroutine that waits for a publish result does not undo the original command. Reconciliation watches only the latest unresolved operation for each control for up to 60 seconds from dispatch. No command is replayed. Synthetic delay hooks stay in demo.

`registerDeviceListener` passes reports through `convertIdToCodeMap`, so a relay change arrives as `switch_1` with no matching time. The provider uses `registerDevListener` with raw DP IDs.

Reports can share one timestamp. `Reading.supersedes` lets a later live event with a different value win such a tie. Cloud snapshots, duplicates and older events still lose. Tuya can round a time down to a whole second and still send it in milliseconds, so `sdkReading` checks the value itself.

HomeModel logs one `Abode` line per command with elapsed time and, on failure, the report source and offset from dispatch. It contains no names, identifiers or commanded values.

### Interface

MainActivity retains the single navigation host and adaptive insets. FeaturePage dispatches stable route and control keys. Pages binds UI events to scoped callbacks. Screen drafts live above the pane layout. The account and Wi-Fi editors use secure windows. Room navigation deduplicates only matching route and item pairs.

`Working` draws the spinner in toggles and power buttons. The view `Control.on` carries the last report while the state is PENDING. The Compose test clock freezes the animation, so captures show a short static arc.

`AbodeGooeySwitch` is a Compose port of the MIT-licensed Gooey Toggle Switch. `Goo` computes the outline of the original's blur filter as a path, so it needs no blur or offscreen layer. `GooeySwitchTest` with `-e gooey yes` exports its frames in the original's colours for comparison.

`abodePalette(dark, amoled, system, custom)` builds the whole palette and `scheme()` maps it onto Material roles. Accents are lightened or deepened until text reads at 4.5:1, so a raw custom colour may differ slightly from its hex value. The sunrise, sunset and lamp backdrops stay dark in every theme because they carry white text. The lamp preview takes `#RRGGBB@percent` per bulb, where `@0` means no light.

### Icons

`tools/icons.py <lucide-static icons directory>` writes the `abode_icon_*` drawables and the generated table in `home/IconLibrary.kt`. The current set came from lucide-static 1.97.0 plus the original drawings in the script's `OWN` table. Drawables that already existed as `abode_ui_*` are reused.

`IconChoice` stores `icon:`, `iconHidden:`, `iconColour:` and `iconHex:` followed by the target, plus `recentIcons`, in the scoped preferences. An unknown icon ID falls back to the automatic icon. Plug tiles and channel rows on Home show an icon only when one was chosen. The picker scrolls to its search field whenever the height changes, because the keyboard resizes the page after focus.

### Captures

tools/capture-ui.sh and tools/capture-catalogue.sh need `ANDROID_SERIAL` set to an isolated, offline emulator. They clear demo data and change the test display. ContinuityTest needs 320 dpi and 796x1860 first, otherwise the resize can crash the software renderer. A freshly booted emulator can change its navigation bar height by 30 px, so capture both sides of a comparison after it settles. Read-only copies of one AVD can share the suite with `numShards`.
