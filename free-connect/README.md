# اتصال مجاني — Free Connect

Arabic Android MVP.

- Local voice mode: UDP audio broadcast over the same Wi-Fi LAN or one phone's hotspot. No internet or mobile balance is needed, but both devices must be on the same local network. Routers with client isolation may block it.
- Internet mode: opens a Jitsi room and shares the room URL. Both devices need internet. This uses a third-party service and is not a normal phone-number call.
- This prototype does not provide carrier credit, cellular SMS, calls to ordinary phone numbers, Bluetooth calling, or emergency calling.
- Local mode is experimental and needs real-device testing; keep the app open during the call. Audio quality and compatibility depend on device and network settings.

Build: GitHub Actions runs `:app:assembleDebug` in this directory.

Build status: APK packaging is handled by the dedicated GitHub Actions workflow.

Build workflow updated for Android SDK setup.


Build configuration refreshed: Android SDK is installed from the runner's preinstalled SDK command-line tools.
