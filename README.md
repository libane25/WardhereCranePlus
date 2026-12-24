# WardhereCranePlus v0.3.2-uber-block-bankid-swish — source

Last build **before** the notification-routing tests (v0.4.x). Design A UI
(segmented Containers | Apps, tap app → options expand inside), side-by-side
Hana variant so it does not collide with the GPT version.

- Package: `com.libane25.wardherecraneplus.hana`
- Label: WardhereCranePlus Hana
- versionCode 32, versionName 0.3.2-uber-block-bankid-swish
- minSdk 31, targetSdk 35
- LSPosed module: `META-INF/xposed/java_init.list` →
  `com.libane25.wardherecraneplus.hana.ContainerHook`, staticScope=false

## Provenance

Decompiled with jadx 1.5.2 (`--show-bad-code`) from
`WardhereCranePlus-v0.3.1-designA-hana.apk`
(SHA-256 `4d7b71d5a25c4e7344b437c886b3b0fee1b2d359598a3538c51a1bbad3a075c7`),
the backup taken before the v0.4.0 notification build. No methods were
flagged as decompiled incorrectly. Comments and some local variable names
are lost in decompilation; class/method names survived (not obfuscated).

## Contents

- `src/main/java/com/libane25/wardherecraneplus/hana/`
  - `MainActivity.java` — design A UI, app/container lists, switch + sync
  - `ContainerHook.java` — LSPosed hook: keystore alias namespacing,
    AccountManager allowlist per container
  - `SwitchScript.java` — root container-switch script generation
  - `R.java` — generated
- `AndroidManifest.xml`
- `res/drawable/ic_launcher.xml`
- `META-INF/xposed/` — module.prop, java_init.list, scope.list

No signing keystore is included.


## Package policy update (v0.3.2)

- Blocks `com.ubercab` and every package in the `com.ubercab.*` namespace
  from Crane app selection and from LSPosed hook installation.
- Allows BankID (`com.bankid.bus`) and Swish (`com.swishapp`) in the app list.
- Initial LSPosed scope contains BankID and Swish; Uber is not in the scope.
- Default selected app is BankID.
- This changes Crane's container eligibility/hook scope. It does not uninstall,
  disable, or prevent the standalone Uber apps from launching outside Crane.

Build note: this archive is decompiled Java source and does not include a Gradle
project or signing keystore. It is source for review/integration, not a ready APK.
