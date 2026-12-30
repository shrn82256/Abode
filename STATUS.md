# Status

Version history and verification summary. Automated checks run on an offline Android 16 emulator with synthetic data. Device trials are recorded privately and are not part of this repository.

## Limits

- Passing tests do not establish that a particular plug, switch or bulb works. Check pairing, relay reports, meter accuracy and schedules on your own hardware.
- Not verified: independent meter accuracy, data retention at Tuya, cloud schedules with the phone off, control over mobile data, TalkBack, right-to-left layouts, and vendor-specific colour palettes, hinges and pop-up windows.
- An acknowledgement from Tuya is not a relay report. A relay report cannot confirm physical isolation.

## 0.3.0 (9) · Full UI

- Native dashboard, pairing, energy, lighting, groups, schedules and settings across cover, unfolded and split widths.
- 45 JVM test executions and 20 demo emulator tests passed. Both variants passed lint, signature, 16 KiB zipalign and ELF alignment checks.
