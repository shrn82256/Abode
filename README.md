# Abode

A private native Android controller for a resizable phone, foldable or tablet window. Rebuilding live from source requires your own Android SDK registration. **Keep your existing smart home apps and automations until the physical acceptance checks pass.**

[Current results](STATUS.md)

## Install the private build

Build the app as described under [Local SmartLife setup](#local-smartlife-setup). [STATUS.md](STATUS.md) lists the changes in each build. Keep a live APK private because Android SDK credentials are embedded in it. With USB debugging authorised, install it with `adb -s SERIAL install -r --user 0 PATH`, using the serial from `adb devices`. Use the same signer and package for updates so that app data is kept. The offline demo can remain installed alongside it.

Open **Abode**, review the privacy notice and continue only if you agree. Choose **Create an account** for a first-time Abode user in India. Enter your email, request a code, then enter a new password and the emailed code inside Abode. Keep the developer login separate. On **Choose your home**, select an existing home or enter a home name, city, city latitude and city longitude in decimal degrees. City-centre coordinates are sufficient for sunrise and sunset. Tap **Create home** to open the dashboard. Use **Add room** on an empty home or **Home settings → Rooms**. Once a spare device is ready for a supervised trial, open **Add device** and use the pairing method in its manual. The offline emulator check ends at the privacy notice.

## Full UI

The Home header opens settings and pairing. Under **Home settings → Rooms**, choose a room to view its devices, then use **Edit room**. Expand **Dashboard filter** to limit the Home view. Select a device name for its controls, settings and report history. Open the Switches heading to edit visibility and names. Tap a board header for visible-channel actions. Energy today covers every plug that measures power or energy, and says so when a figure covers only some of them. Tap it for consumption, periods, tariff settings and CSV export. Missing readings stay unknown. The Home screen widget is read-only and opens Abode.

The live sign-in flow supports email verification, registration and password recovery for India. Home location can be entered manually or requested once in live mode. Verify city coordinates before saving. Finish setup offers the name and room after activation. When the new device is missing, check inventory before trying again.

## Find a nearby device

Open **+ → Add device** with Wi-Fi, Bluetooth and Location enabled. Allow **Nearby devices** and **precise location** when Android asks. Abode searches automatically for one minute while this page is visible. Put only the intended device into pairing mode according to its manual. Tap its card under **Found nearby**. Check the selected home and Wi-Fi before choosing **Start pairing**. Select the room on **Finish setup** once the device is added. Tap **Scan again** to repeat a search.

- For [Tuya Bluetooth and Wi-Fi combo devices](https://developer.tuya.com/en/docs/app-development/android-bluetooth-ble?id=Karv7r2ju4c21), Abode filters out bound and Bluetooth-only devices. A missing optional MAC address no longer blocks setup. If a search has ended, select the recognisable result again under **Found nearby**. Tuya may receive the discovered product and device identifiers to look up the display name. Scanning alone never sends your home password.
- A **Possible setup hotspot** comes from an Android Wi-Fi scan. Only select a hotspot you can identify as your own device. Selecting it opens the AP instructions. You still join the hotspot in Android Wi-Fi settings. Unknown hotspot names, devices that only listen for EZ broadcasts and some branded products may need manual setup.
- If Bluetooth access is denied, hotspot discovery and manual Wi-Fi pairing remain available with the required Wi-Fi and location permissions. Android can [limit scan frequency](https://developer.android.com/develop/connectivity/wifi/wifi-scan). Use **AP · slow blink** or **EZ · fast blink** according to your manual. [Tuya recommends AP mode](https://support.tuya.com/en/help/_detail/K9hut35zlr4fd) as an option when both bands share a network name.

**Check devices** stays on the setup page and compares the current home with its inventory at the start of setup or the most recent activation attempt. If new devices appear, select one to verify its identity, name and first report. After a timeout, **Try again** becomes available only after a successful check finds no additions. If checking fails, reconnect to the internet and check again. Leaving Add device clears the recovery page.

A Bluetooth + Wi-Fi result and a possible hotspot can appear together. Their names alone cannot confirm that they belong to the same device. If Bluetooth setup fails, check the current home first. When the device is absent, tap **Set up** on a fresh result you recognise. Abode retains your Wi-Fi draft while you stay in setup and waits for **Start pairing**.

## Save Wi-Fi for a home


Select a nearby device or confirm the manual pairing mode. Under **Home network**, enter the network name and password. The password is visible by default, including when refilled. Tap **Hide** for privacy. Abode blocks screenshots while the Wi-Fi editor is open. A failed attempt keeps the entries on that screen.

Tap **Save for this home** to refill these details the next time you pair a device. Starting pairing alone never saves them. Abode encrypts one network per account and home using Android Keystore on this phone. Saved entries survive sign-out. Use **Update saved Wi-Fi** to replace an entry or **Forget Wi-Fi** to remove it. You can also use **Account & diagnostics → Diagnostics → Device schemas & tools → Forget saved Wi-Fi** without starting pairing. Forgetting does not disconnect devices.

[Tuya error 1006](https://developer.tuya.com/en/docs/app-development/errorcode?id=Ka6o3bubtl735) during activation means pairing timed out. Tap **Check devices** before another attempt. If the device is missing, follow its manual. For EZ with a fast-blinking 2.4 GHz plug, connect the phone to 2.4 GHz and tap **Recheck band**. For a supported slow-blinking [AP mode](https://developer.tuya.com/en/docs/app-development/hotspotmode?id=Kaixk6wxla1oy), tap **Prepare AP** while online. Then join the device hotspot, return to Abode, confirm the connection and tap **Start pairing**. Keep the home network name in the form.

## Run the demo

Open this folder in Android Studio, select a JDK 21 Gradle runtime, install Android 36, Build Tools 36.0.0 and platform tools in SDK Manager, then sync and select **demoDebug**. Point the ignored `local.properties` at your SDK with `sdk.dir=/absolute/path/to/sdk`. The first build downloads public dependencies. The installed demo has no INTERNET permission and needs neither a Tuya account nor a vendor binary.

Set the environment to your JDK 21 and Android SDK, or use Android Studio's.

```sh
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/36.0.0:$PATH"
./gradlew :app:tasks --all
./gradlew :app:assembleDemoDebug :app:testDemoDebugUnitTest :app:lintDemoDebug
adb install -r app/build/outputs/apk/demo/debug/app-demo-debug.apk
```

Set `sdk.dir` in the ignored `local.properties`. Android Studio needs JDK 21 as its Gradle JDK because Gradle 8.14.3 cannot run on the JDK 25 bundled with current Studio releases. Set `java.home` in the ignored `.gradle/config.properties` or choose it under **Settings → Build Tools → Gradle**.

To produce APKs that update an existing installation, copy the original debug keystore into `.tools/private/` and set `ABODE_DEBUG_KEYSTORE=.tools/private/debug.keystore` in the ignored `abode.local.properties`. Both debug variants then use that signer and the workstation's own `~/.android/debug.keystore` is left alone. Leave the setting blank to use the workstation default.

Use `adb -s SERIAL install -r PATH` with more than one target. On the phone you can also open the APK in My Files, allow that installer temporarily if required, and revoke its permission afterwards. Keep the same package and certificate for updates. A signature conflict requires the original signer or a deliberate uninstall that removes local data. Never uninstall a live controller to troubleshoot cloud rules.

**Demo** uses `in.shrn82256.abode.demo` by default, version 0.5.0 (17), Android debug signing. The source APK lives under app/build/outputs/apk/demo/debug. The delivery copy and its checksum are under dist. The live ID is the same without the .demo suffix. Changing the local base ID affects both. Both debug variants use the workstation debug certificate unless `ABODE_DEBUG_KEYSTORE` selects another. Release builds are unsigned until you explicitly sign one with your privately backed-up key.

## Personalise your home

Tap the sliders at the top of Home, then **Appearance**. Abode follows your Android or Samsung colour palette until you choose **Abode teal** or a custom accent. Teal is also the fallback before Android 12. System, Light, Dark and AMOLED modes are available, and AMOLED stays black with every accent. Device, warning and error colours do not change with the accent. Use **Device names, order & visibility** to edit the dashboard. To show a switch panel as a single button on Home, tap the panel's name and turn on **Control as one switch**.

To change an icon, hold it on a heating card, or open a device and choose **Device settings**, then **Device icon**. Switchboards list the panel and each channel there. The Flower Lamp and saved groups have a **Group icon** row on their own pages. Choose from 139 bundled icons, pick a colour, hide the icon or return to automatic. Icons are stored on this phone for the current account and home, and are never sent to Tuya.

Tap the populated home name to refresh, or the refresh button on an empty home.

## Explore the sample home


- Tap the heating card for the meter report, ranges and CSV export. Demo days distribute the supplied 7- and 30-day totals over generated samples. Prices apply to covered kWh from each saved effective date.
- Tap a plug name for its last relay report, room, meter and compatible countdown. The trailing control sends a single requested state. A spinner on the control means Abode is waiting for the device. The control keeps its last reported position until a fresh matching report arrives or 10 seconds pass. **Unconfirmed** means the requested change has not been verified. Check the plug before retrying. A late report can clear the warning without another command. A relay report cannot establish electrical isolation or actual heat production.
- Use Settings for visibility, drag or accessible move actions, groups, scenes, appearance and diagnostics. The diagnostic scenarios include a missing report, partial lamp failure, idle heating and a white-only bulb. Return to Normal after testing. Sample device state and added sample devices last for the process lifetime. Personalisation, saved groups and schedules persist.
- Tap Flower Lamp for individual bulbs, tap the balcony event row for rules. Demo schedules are editable examples. Only foreground demo countdowns run. Real unattended actions require device or cloud confirmation.
- Select appliances in Away check. The widget opens Abode and shows a timestamped snapshot. Alerts are optional and best effort. Neither location tracking nor guaranteed safety monitoring is provided.

## Local SmartLife setup

1. Sign in privately at the [Tuya Developer Platform](https://platform.tuya.com/). Under App SDK development, use or create a **SmartLife App SDK Android** registration for `in.shrn82256.abode`. Confirm India account support, product binding permissions, quotas, trial expiry and any cost before enabling services. No subscription is required for the demo.
2. Create the private file once with `(umask 077; cp -n abode.local.properties.example abode.local.properties)`. Keep the real file outside version control. Set `ABODE_LIVE_APPLICATION_ID` to the registered package.
3. Run `./gradlew :app:signingReport` after building the demo to generate the workstation debug keystore. Register the **liveDebug SHA-256** in Tuya's Android certificate settings. The fingerprint depends on the actual signer. For private release use Android Studio's signed APK flow with your own existing key and register its separate SHA-256 first. Do not share keys, passwords or console downloads.
4. Under **Get SDK**, build the required Smart Life App SDK and download Android. Abode uses the 7.11.0 dependency specified by the generated `thingsmart_home_sdk/dependencies.txt`. Extract the AAR inside `security-algorithm.tar.gz` to a private folder and set `ABODE_TUYA_SECURITY_AAR` to its absolute or project-relative path. The ignored `.tools/private/` is a suitable place. Under [Get Key → Android](https://developer.tuya.com/en/docs/app-development/preparation?id=Ka69nt983bhh5), copy the **AppKey** and **AppSecret** to `ABODE_TUYA_APP_KEY` and `ABODE_TUYA_APP_SECRET` without quotes. Restrict both files to your user. Never use a cloud project access secret or developer password. SDK manifest credentials can be extracted from a compiled app. Treat live APKs, intermediates, logs and build caches as private.
5. Run `./gradlew :app:assembleLiveDebug :app:testLiveDebugUnitTest :app:lintLiveDebug`. The expected output is `app/build/outputs/apk/live/debug/app-live-debug.apk`. Verify it with `apksigner verify --verbose --print-certs PATH`, `zipalign -c -P 16 -v 4 PATH` and `java tools/CheckPages.java PATH`. Install with `adb -s SERIAL install -r PATH` after review. The project intentionally rejects live packaging without local credentials and the matching AAR.
6. Read the privacy notice, consent to initialisation and use a separate India (+91) app account. Select or create a home with city coordinates and choose the correct home timezone in Settings. Create rooms there. Use Add device only after authorising a trial with a spare, safe load. Choose the method supported by its manual. Do not reset or unbind existing devices as a troubleshooting shortcut. For AP keep internet access available for the activation token. For Bluetooth choose a Wi-Fi combo device, not a standalone BLE peripheral.
7. Inspect the resulting functions in diagnostics. Assign the heating, balcony, quick OFF and lamp roles in device details. Verify each switch index before naming it. Remote ON is available for every plug with a single tap and no confirmation, so connect only loads rated and safe for unattended starts. A timed or remote OFF request is never a safety guarantee.

### Measured energy

Daily kWh comes from Tuya's cloud, so usage is recorded while Abode is closed. The live build uses `ThingSmartBusinessRequest.getDayData` from `com.thingclips.smart:thingsmart-businessapiextensionkit`, published in the same Tuya repository and pinned to the SmartLife version. It needs no extra local settings.

Tuya's [device statistics guide](https://developer.tuya.com/en/docs/app-development/Data_Statistics?id=Kf3zbuyuajh8p) asks developers to submit a ticket to subscribe. The service may also answer without one. If it stops answering, check the entitlement with Tuya before changing code. Fees and retention are not documented there. Do not purchase or deploy a collector automatically.

Only plugs that expose `cur_power` or `add_ele` count as metered, and only `add_ele` provides kWh. Values arrive already scaled to kWh, with days labelled in India time, so history loads only when the home zone is Asia/Kolkata. A day marked `#` has no reading and stays missing, never zero. Tuya rejects requests sent close together, so plugs are queried in turn with a pause and up to two retries. Totals refresh every ten minutes while Abode is open, or two minutes after a new energy report. Home counts an online plug that last reported energy before today as 0 kWh. Watts are never converted into measured consumption.

## Architecture and verification

Gradle 8.14.3, AGP 8.13.2, Kotlin and Compose compiler 2.2.21, KSP 2.2.21-2.0.4, Java bytecode 17, min API 26 and compile/target 36. The live build selects arm64-v8a. Tuya's integration guide documents target 35. Validate target 36, permissions and the private native component on real hardware.

Shared Kotlin lives in app/src/main/kotlin/abode. HomeModel owns lifecycle state and command tracking. Domain maps semantic schema codes and timestamps. Room stores scoped energy and owned rules. DataStore scopes UI choices by home and account. WorkManager requests deferrable refresh while an authorised session is resident. AndroidX WindowManager and Material 3 Adaptive drive layout. Navigation Compose holds nonsecret UI state. Flavor-specific providers in app/src/demo and app/src/live separate fixtures and SDK calls.

Run `ANDROID_SERIAL=emulator-5580 ./gradlew :app:connectedDemoDebugAndroidTest` with the isolated API 36 emulator, substituting the emulator serial if needed. Never run live device operations in CI. For public SDK compilation only, run `./gradlew -PtypecheckSdk :app:compileLiveDebugKotlin :app:checkLiveDebugDuplicateClasses :app:mergeLiveDebugNativeLibs :app:mergeExtDexLiveDebug`. That task set cannot produce an installable live app. See STATUS.md for the distinction between passed, partial and blocked checks.

The [build log](STATUS.md) separates unit and instrumented checks from hardware results.

To repeat the visual tests, use a disposable offline Android 36 emulator. Both scripts reset the emulator’s demo data and display configuration. The first runs the installed app through Home and setup, plus a resize test with an unsaved edit. The second exercises the 108 example inputs, production destinations, additional conditions and large text. Only the instrumentation APK includes the design catalogue.

```sh
export ANDROID_SERIAL=emulator-5580
bash tools/capture-ui.sh .tools/full/launcher
bash tools/capture-catalogue.sh .tools/full/review
```

Android treats a changed application ID as a separate app. The renamed demo installs alongside any earlier demo and uses separate local data.
