# WardhereCranePlus v0.2.0-test

Standalone CranePlus LSPosed/Vector module and manager. No Suite or Cloner app is bundled.

- Uber (`com.ubercab`), Uber Driver (`com.ubercab.driver`) and Uber Eats (`com.ubercab.eats`) are excluded from selection and hook activation.
- BankID (`com.bankid.bus`) and Swish (`com.swishapp`) are allowed.
- Other launchable user apps can be selected.
- Container data and configuration remain compatible with the existing Crane container layout.
- No Android ID or device identity spoofing.

Build dependencies required by `build.sh`: Android 15 build tools (`d8`, `aapt2`, `zipalign`, `apksigner`), Android 35 `android.jar`, JDK 17, and LSPosed API 101 JAR at the relative path referenced by the script.
