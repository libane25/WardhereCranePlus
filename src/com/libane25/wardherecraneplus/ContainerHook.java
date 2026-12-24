package com.libane25.wardherecraneplus;

import android.accounts.Account;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * WardhereCrane v0.4.1 — per-container separation WITHOUT clone profiles,
 * Crane-for-iOS style: the original app runs, data dir already swaps, and
 * this module (scoped ONLY to apps the user ticks in Vector) namespaces the
 * three things Android keeps outside the data dir:
 *
 * 1. AndroidKeyStore aliases. Crane iOS gives each container separate
 *    keychain access groups; Android has no such API, so aliases are
 *    prefixed per container:  crane::<containerId>::<alias>.
 *    The DEFAULT container (A unless user set another default; chosen by
 *    Crane at enable time, v0.4.1 — v0.4.0 wrongly used active-at-enable)
 *    is the LEGACY container and keeps UNPREFIXED aliases, so its existing keys /
 *    login keep working untouched. Other containers only ever see their own
 *    prefixed keys (aliases() is filtered + prefix stripped), so a fresh
 *    container generates fresh keys instead of reusing container A's.
 *    Covered entry points: KeyStore alias methods (aliases, containsAlias,
 *    getEntry, setEntry, deleteEntry, getKey, getCertificate(+Chain),
 *    getCreationDate, entryInstanceOf, isKeyEntry, isCertificateEntry,
 *    setKeyEntry x2, setCertificateEntry) for AndroidKeyStore instances
 *    only, plus KeyGenParameterSpec.Builder(alias, purposes) — the single
 *    construction point for KeyGenerator/KeyPairGenerator key creation
 *    (also what EncryptedSharedPreferences/MasterKey uses internally).
 *
 * 2. AccountManager visibility. System accounts are global; we keep an
 *    allowlist of account type/name pairs INSIDE the container's own data
 *    (SharedPreferences "wardherecraneplus_hook"), so the list swaps with the
 *    container automatically. getAccounts()/getAccountsByType() are filtered
 *    to the allowlist; addAccountExplicitly() records into it;
 *    removeAccountExplicitly() forgets; peekAuthToken() for an account not
 *    in this container returns null. Legacy container: on first sight it
 *    adopts all currently visible accounts (its existing state). New
 *    container: empty allowlist = no accounts visible until added there.
 *    LIMIT: Credential Manager / Google Sign-In account picker is a system
 *    UI outside the app process and is NOT filtered by this.
 *
 * 3. FCM. Registration token + Firebase Installation ID live in the app's
 *    SharedPreferences/data, which already swap per container, so each
 *    container gets its own token when first launched. We deliberately do
 *    NOT fake tokens (that would break delivery). LIMIT: a push to an
 *    INACTIVE container still arrives and tapping it opens the ACTIVE
 *    container's data — only clone profiles (v0.3 FULL) separate delivery.
 *    FirebaseMessaging.getToken/deleteToken are logged for diagnostics.
 *
 * Config channel: Crane app (root) writes Settings.Global
 * "wardherecraneplus_cfg_v1" = "pkg|activeContainer|legacyContainer;..." for
 * enabled apps. Hook reads it per call (2s cache). No config / app not
 * Uber family = hooks pass through untouched; BankID and Swish are allowed.
 *
 * FAIL-OPEN everywhere: any exception in hook logic proceeds with the
 * original arguments. Worst case = v0.3 behaviour (shared), never a crash
 * loop caused by this module. Diagnostic: logcat tag WardhereCranePlusHook.
 */
public class ContainerHook extends XposedModule {
    static final String TAG = "WardhereCranePlusHook";
    static final String CFG_KEY = "wardherecraneplus_cfg_v1";
    static final String PREFIX = "craneplus::";
    static final Set<String> BLOCKED = new HashSet<String>();
    static {
        BLOCKED.add("com.libane25.wardherecraneplus");
        BLOCKED.add("com.libane25.wardherecloner");
        BLOCKED.add("android");
    }
    static boolean isAllowedPackage(String packageName) {
        return "com.bankid.bus".equals(packageName) || "com.swishapp".equals(packageName);
    }
    static boolean isUberPackage(String packageName) {
        if (packageName == null) return false;
        return "com.ubercab".equals(packageName) || packageName.startsWith("com.ubercab.")
            || "com.uber".equals(packageName) || packageName.startsWith("com.uber.")
            || "com.postmates.android".equals(packageName);
    }
    static boolean isBlockedPackage(String packageName) {
        if (isAllowedPackage(packageName)) return false;
        return BLOCKED.contains(packageName) || isUberPackage(packageName);
    }

    private String pkg;
    private ClassLoader appCl;
    private volatile String cfgRaw = null;
    private volatile long cfgAt = 0;
    private volatile boolean loggedActive = false;
    private volatile int ksCalls = 0, acctCalls = 0;

    @Override public void onPackageLoaded(PackageLoadedParam param) {
        try {
            pkg = param.getPackageName();
            appCl = param.getDefaultClassLoader();
            if (pkg == null || isBlockedPackage(pkg)) return; // any app; active only if in cfg + Vector scope
            install();
            log(Log.INFO, TAG, "hooks installed in " + pkg
                + " (active only if enabled in Crane + ticked in Vector scope)");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "install failed in " + pkg + " (fail-open)", t);
        }
    }

    // ---------- config ----------
    private Context appContext() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object app = at.getMethod("currentApplication").invoke(null);
            if (app instanceof Context) return (Context) app;
        } catch (Throwable ignored) {}
        return null;
    }
    /** @return [activeContainer, legacyContainer] or null if not enabled. */
    private String[] config() {
        try {
            long now = System.currentTimeMillis();
            if (cfgRaw == null || now - cfgAt > 2000) {
                Context ctx = appContext();
                if (ctx == null) return null;
                cfgRaw = Settings.Global.getString(ctx.getContentResolver(), CFG_KEY);
                cfgAt = now;
            }
            if (cfgRaw == null || cfgRaw.length() == 0) return null;
            for (String entry : cfgRaw.split(";")) {
                String[] p = entry.split("\\|", -1);
                if (p.length >= 3 && p[0].equals(pkg)) {
                    if (!loggedActive) {
                        loggedActive = true;
                        log(Log.INFO, TAG, "SEPARATION ACTIVE pkg=" + pkg
                            + " container=" + p[1] + " legacy=" + p[2]);
                    }
                    return new String[]{p[1], p[2]};
                }
            }
        } catch (Throwable t) { /* fail-open */ }
        return null;
    }
    private boolean isLegacy(String[] cfg) { return cfg[0].equals(cfg[1]); }
    private String mapAlias(String alias, String[] cfg) {
        if (alias == null || isLegacy(cfg)) return alias;
        if (alias.startsWith(PREFIX)) return alias; // already namespaced
        return PREFIX + cfg[0] + "::" + alias;
    }

    // ---------- install ----------
    private void install() throws Throwable {
        hookKeyStore();
        hookKeyGenBuilder();
        hookAccounts();
        hookFcmLog();
    }

    private XposedInterface.Hooker aliasArgHooker(final boolean keystoreOnly) {
        return new XposedInterface.Hooker() {
            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                try {
                    String[] cfg = config();
                    if (cfg == null || isLegacy(cfg)) return chain.proceed();
                    if (keystoreOnly) {
                        Object self = chain.getThisObject();
                        if (!(self instanceof KeyStore)
                                || !"AndroidKeyStore".equals(((KeyStore) self).getType()))
                            return chain.proceed();
                    }
                    List<Object> args = chain.getArgs();
                    if (args.isEmpty() || !(args.get(0) instanceof String))
                        return chain.proceed();
                    Object[] copy = args.toArray();
                    copy[0] = mapAlias((String) args.get(0), cfg);
                    ksCalls++;
                    return chain.proceed(copy);
                } catch (Throwable t) {
                    log(Log.WARN, TAG, "alias hook fail-open", t);
                    return chain.proceed();
                }
            }
        };
    }

    private void hookKeyStore() {
        // aliases(): filter to this container, strip prefix.
        try {
            Method m = KeyStore.class.getDeclaredMethod("aliases");
            hook(m).intercept(new XposedInterface.Hooker() {
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object r = chain.proceed();
                    try {
                        String[] cfg = config();
                        if (cfg == null) return r;
                        Object self = chain.getThisObject();
                        if (!(self instanceof KeyStore)
                                || !"AndroidKeyStore".equals(((KeyStore) self).getType())
                                || !(r instanceof Enumeration)) return r;
                        List<String> out = new ArrayList<String>();
                        Enumeration<?> e = (Enumeration<?>) r;
                        String mine = PREFIX + cfg[0] + "::";
                        while (e.hasMoreElements()) {
                            Object a = e.nextElement();
                            if (!(a instanceof String)) continue;
                            String alias = (String) a;
                            if (isLegacy(cfg)) {
                                if (!alias.startsWith(PREFIX)) out.add(alias);
                            } else if (alias.startsWith(mine)) {
                                out.add(alias.substring(mine.length()));
                            }
                        }
                        return Collections.enumeration(out);
                    } catch (Throwable t) {
                        log(Log.WARN, TAG, "aliases filter fail-open", t);
                        return r;
                    }
                }
            });
        } catch (Throwable t) { log(Log.WARN, TAG, "no aliases hook", t); }

        // All single-alias KeyStore methods: transform arg0.
        String[][] sigs = {
            {"containsAlias"}, {"deleteEntry"}, {"isKeyEntry"},
            {"isCertificateEntry"}, {"getCertificate"}, {"getCertificateChain"},
            {"getCreationDate"}
        };
        for (String[] s : sigs) {
            try {
                Method m = KeyStore.class.getDeclaredMethod(s[0], String.class);
                hook(m).intercept(aliasArgHooker(true));
            } catch (Throwable t) { log(Log.WARN, TAG, "no " + s[0] + " hook", t); }
        }
        try {
            hook(KeyStore.class.getDeclaredMethod("getEntry", String.class,
                    KeyStore.ProtectionParameter.class)).intercept(aliasArgHooker(true));
        } catch (Throwable t) { log(Log.WARN, TAG, "no getEntry hook", t); }
        try {
            hook(KeyStore.class.getDeclaredMethod("setEntry", String.class,
                    KeyStore.Entry.class, KeyStore.ProtectionParameter.class))
                .intercept(aliasArgHooker(true));
        } catch (Throwable t) { log(Log.WARN, TAG, "no setEntry hook", t); }
        try {
            hook(KeyStore.class.getDeclaredMethod("getKey", String.class, char[].class))
                .intercept(aliasArgHooker(true));
        } catch (Throwable t) { log(Log.WARN, TAG, "no getKey hook", t); }
        try {
            hook(KeyStore.class.getDeclaredMethod("entryInstanceOf", String.class, Class.class))
                .intercept(aliasArgHooker(true));
        } catch (Throwable t) { log(Log.WARN, TAG, "no entryInstanceOf hook", t); }
        try {
            hook(KeyStore.class.getDeclaredMethod("setCertificateEntry", String.class,
                    java.security.cert.Certificate.class)).intercept(aliasArgHooker(true));
        } catch (Throwable t) { log(Log.WARN, TAG, "no setCertificateEntry hook", t); }
        for (Method m : KeyStore.class.getDeclaredMethods()) {
            if (m.getName().equals("setKeyEntry")) {
                try { hook(m).intercept(aliasArgHooker(true)); }
                catch (Throwable t) { log(Log.WARN, TAG, "no setKeyEntry hook", t); }
            }
        }
    }

    private void hookKeyGenBuilder() {
        // Key creation: Builder(alias, purposes) is the choke point for
        // KeyGenerator/KeyPairGenerator with AndroidKeyStore.
        try {
            java.lang.reflect.Constructor<?> ctor =
                KeyGenParameterSpec.Builder.class.getDeclaredConstructor(String.class, int.class);
            hook(ctor).intercept(new XposedInterface.Hooker() {
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    try {
                        String[] cfg = config();
                        if (cfg == null || isLegacy(cfg)) return chain.proceed();
                        List<Object> args = chain.getArgs();
                        if (args.isEmpty() || !(args.get(0) instanceof String))
                            return chain.proceed();
                        Object[] copy = args.toArray();
                        copy[0] = mapAlias((String) args.get(0), cfg);
                        ksCalls++;
                        log(Log.INFO, TAG, "keygen alias namespaced for container "
                            + cfg[0] + " (call #" + ksCalls + ")");
                        return chain.proceed(copy);
                    } catch (Throwable t) {
                        log(Log.WARN, TAG, "keygen hook fail-open", t);
                        return chain.proceed();
                    }
                }
            });
        } catch (Throwable t) { log(Log.WARN, TAG, "no KeyGenParameterSpec.Builder hook", t); }
    }

    // ---------- accounts ----------
    private SharedPreferences hookPrefs() {
        Context ctx = appContext();
        if (ctx == null) return null;
        return ctx.getSharedPreferences("wardherecraneplus_hook", Context.MODE_PRIVATE);
    }
    private Set<String> accountAllowlist(String[] cfg, Account[] visibleNow) {
        SharedPreferences p = hookPrefs();
        if (p == null) return null;
        if (!p.contains("accounts_init")) {
            Set<String> init = new HashSet<String>();
            if (isLegacy(cfg) && visibleNow != null) {
                // Legacy container adopts accounts that exist today.
                for (Account a : visibleNow) init.add(a.type + "\n" + a.name);
            }
            p.edit().putBoolean("accounts_init", true)
                    .putStringSet("accounts", init).apply();
            log(Log.INFO, TAG, "account allowlist init container=" + cfg[0]
                + " legacy=" + isLegacy(cfg) + " adopted=" + init.size());
            return init;
        }
        Set<String> s = p.getStringSet("accounts", null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }
    private void recordAccount(Account a, boolean add) {
        try {
            SharedPreferences p = hookPrefs();
            if (p == null || a == null) return;
            Set<String> s = new HashSet<String>(
                p.getStringSet("accounts", new HashSet<String>()));
            if (add) s.add(a.type + "\n" + a.name); else s.remove(a.type + "\n" + a.name);
            p.edit().putBoolean("accounts_init", true).putStringSet("accounts", s).apply();
            log(Log.INFO, TAG, "account " + (add ? "recorded" : "forgotten")
                + " type=" + a.type);
        } catch (Throwable ignored) {}
    }

    private void hookAccounts() {
        Class<?> am;
        try { am = Class.forName("android.accounts.AccountManager"); }
        catch (Throwable t) { log(Log.WARN, TAG, "no AccountManager", t); return; }

        XposedInterface.Hooker filterHooker = new XposedInterface.Hooker() {
            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                Object r = chain.proceed();
                try {
                    String[] cfg = config();
                    if (cfg == null || !(r instanceof Account[])) return r;
                    Account[] all = (Account[]) r;
                    Set<String> allow = accountAllowlist(cfg, all);
                    if (allow == null) return r;
                    List<Account> out = new ArrayList<Account>();
                    for (Account a : all)
                        if (allow.contains(a.type + "\n" + a.name)) out.add(a);
                    acctCalls++;
                    if (out.size() != all.length)
                        log(Log.INFO, TAG, "accounts filtered container=" + cfg[0]
                            + " visible=" + out.size() + "/" + all.length);
                    return out.toArray(new Account[0]);
                } catch (Throwable t) {
                    log(Log.WARN, TAG, "account filter fail-open", t);
                    return r;
                }
            }
        };
        try { hook(am.getDeclaredMethod("getAccounts")).intercept(filterHooker); }
        catch (Throwable t) { log(Log.WARN, TAG, "no getAccounts hook", t); }
        try { hook(am.getDeclaredMethod("getAccountsByType", String.class)).intercept(filterHooker); }
        catch (Throwable t) { log(Log.WARN, TAG, "no getAccountsByType hook", t); }

        // Record accounts added from inside this container.
        for (Method m : am.getDeclaredMethods()) {
            if (!m.getName().equals("addAccountExplicitly")) continue;
            try {
                hook(m).intercept(new XposedInterface.Hooker() {
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object r = chain.proceed();
                        try {
                            if (config() != null && Boolean.TRUE.equals(r)
                                    && chain.getArg(0) instanceof Account)
                                recordAccount((Account) chain.getArg(0), true);
                        } catch (Throwable ignored) {}
                        return r;
                    }
                });
            } catch (Throwable t) { log(Log.WARN, TAG, "no addAccountExplicitly hook", t); }
        }
        try {
            hook(am.getDeclaredMethod("removeAccountExplicitly", Account.class))
                .intercept(new XposedInterface.Hooker() {
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object r = chain.proceed();
                        try {
                            if (config() != null && chain.getArg(0) instanceof Account)
                                recordAccount((Account) chain.getArg(0), false);
                        } catch (Throwable ignored) {}
                        return r;
                    }
                });
        } catch (Throwable t) { /* older API shape, optional */ }

        // No auth token peek for accounts belonging to another container.
        try {
            hook(am.getDeclaredMethod("peekAuthToken", Account.class, String.class))
                .intercept(new XposedInterface.Hooker() {
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        try {
                            String[] cfg = config();
                            if (cfg != null && chain.getArg(0) instanceof Account) {
                                Account a = (Account) chain.getArg(0);
                                Set<String> allow = accountAllowlist(cfg, null);
                                if (allow != null && !allow.contains(a.type + "\n" + a.name)) {
                                    log(Log.INFO, TAG, "peekAuthToken hidden for other-container account type=" + a.type);
                                    return null;
                                }
                            }
                        } catch (Throwable ignored) {}
                        return chain.proceed();
                    }
                });
        } catch (Throwable t) { log(Log.WARN, TAG, "no peekAuthToken hook", t); }
    }

    private void hookFcmLog() {
        // Diagnostic only — token prefs already swap with container data.
        // Class may not exist in this app; that's fine.
        try {
            Class<?> fm = Class.forName("com.google.firebase.messaging.FirebaseMessaging", false, appCl);
            for (String name : new String[]{"getToken", "deleteToken"}) {
                try {
                    hook(fm.getDeclaredMethod(name)).intercept(new XposedInterface.Hooker() {
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            try {
                                String[] cfg = config();
                                if (cfg != null)
                                    log(Log.INFO, TAG, "FCM " + chain.getExecutable().getName()
                                        + " container=" + cfg[0]
                                        + " (token prefs are inside container data)");
                            } catch (Throwable ignored) {}
                            return chain.proceed();
                        }
                    });
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) { /* no Firebase in this app */ }
    }
}
