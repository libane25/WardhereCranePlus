# WardhereCranePlus

Standalone CranePlus LSPosed/Vector module. It does not bundle WardhereSuite or WardhereCloner.

## Package rules
- Block Uber and its app family (`com.ubercab` and all `com.ubercab.*` packages), the `com.uber` package family, and Postmates (`com.postmates.android`).
- Explicitly allow BankID (`com.bankid.bus`) and Swish (`com.swishapp`); these remain selectable and are never blocked by the Uber rules.
- Other supported launchable apps remain selectable by the user.

The module remains active only for apps selected in CranePlus and enabled in Vector/LSPosed scope. Existing Crane container configuration is retained.

## Build

Pushes to `main` and manual workflow dispatch run the Android build. The APK is published as the `WardhereCranePlus-debug` Actions artifact. The build requires JDK 17, Android SDK platform 35/build-tools 35.0.0, and the LSPosed API 101 artifact fetched from Maven Central.
