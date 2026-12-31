# Status

Version history and verification summary. Automated checks run on an offline Android 16 emulator with synthetic data. Device trials are recorded privately and are not part of this repository.

## Limits

- Passing tests do not establish that a particular plug, switch or bulb works. Check pairing, relay reports, meter accuracy and schedules on your own hardware.
- Not verified: independent meter accuracy, data retention at Tuya, cloud schedules with the phone off, control over mobile data, TalkBack, right-to-left layouts, and vendor-specific colour palettes, hinges and pop-up windows.
- An acknowledgement from Tuya is not a relay report. A relay report cannot confirm physical isolation.

## Unreleased · Gooey switches

- Every on/off switch uses one native Compose port of the Gooey Toggle Switch, in the app's own colours. Channel and bulb rows without a current report no longer draw a switch in the OFF position.
- Frames matched the original in Chrome at the same animation times, and element bounds on 144 captured pages did not change. See `evidence/switch`.
- 95 JVM test executions passed, 35 on demo and 60 on live. 37 demo emulator tests passed, and the window-resize, theme-capture and frame-capture tests passed separately. Lint reported zero errors. Not yet seen on a phone.

## 0.5.0 (17) · Heating cards and device icons

- Heating cards show an icon, a toggle and the name. Power and kWh are on the device and Energy pages. Offline and unknown devices show a label instead of a toggle, and a conflicting power report stays on the card.
- 139 bundled icons with search, 15 icon colours and automatic, custom and hidden modes for plugs, bulbs, switchboards, channels and groups.
- 89 JVM test executions passed, 32 on demo and 57 on live. 31 demo emulator tests passed, and the window-resize and theme-capture tests passed separately. Lint reported zero errors.

## 0.4.0 (16) · Colours, panel buttons and denser plugs

- One token file holds every colour. The Android system palette is the default until teal or a custom accent is chosen.
- A switch panel can show one on/off button on Home. Heating and other plugs sit two per row.
- 71 JVM test executions and 25 demo emulator tests passed.

## 0.3.5 (14) · Report ages and meter lag

- Relay reports no longer expire while a device is online, because Tuya reports a switch only when it changes. Device states are checked with the cloud every four minutes while the app is open.
- Power measured before an OFF report counts as 0 W. A conflict needs power measured over 60 seconds after OFF.
- 59 JVM test executions and 23 demo emulator tests passed.

## 0.3.4 (13) · Measured energy

- Daily kWh loads from Tuya's statistics service for every metered plug. Partial totals state how many plugs they cover.
- 53 JVM test executions and 23 demo emulator tests passed.

## 0.3.3 (12) · One-tap switching

- Every plug switches on with one tap. A spinner in the control shows a pending command. Schedules and scenes cannot start heating devices.
- 48 JVM test executions and 22 demo emulator tests passed.

## 0.3.1 (10) and 0.3.2 (11) · Relay confirmation

- The provider listens for raw DP IDs, and rounded report times no longer count as older than the command that caused them.
- 48 JVM test executions and 20 demo emulator tests passed.

## 0.3.0 (9) · Full UI

- Native dashboard, pairing, energy, lighting, groups, schedules and settings across cover, unfolded and split widths.
- 45 JVM test executions and 20 demo emulator tests passed. Both variants passed lint, signature, 16 KiB zipalign and ELF alignment checks.
