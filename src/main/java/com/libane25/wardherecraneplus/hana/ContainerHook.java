package com.libane25.wardherecraneplus.hana;

import android.accounts.Account;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import java.lang.reflect.Method;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/* loaded from: classes.dex */
public class ContainerHook extends XposedModule {
    static final Set<String> BLOCKED = new HashSet();
    static final String CFG_KEY = "wardherecraneplus_cfg_v1";
    static final String PREFIX = "craneplus::";
    static final String TAG = "WardhereCranePlusHook";
    private ClassLoader appCl;
    private String pkg;
    private volatile String cfgRaw = null;
    private volatile long cfgAt = 0;
    private volatile boolean loggedActive = false;
    private volatile int ksCalls = 0;
    private volatile int acctCalls = 0;

    static /* synthetic */ int access$308(ContainerHook containerHook) {
        int i = containerHook.ksCalls;
        containerHook.ksCalls = i + 1;
        return i;
    }

    static /* synthetic */ int access$508(ContainerHook containerHook) {
        int i = containerHook.acctCalls;
        containerHook.acctCalls = i + 1;
        return i;
    }

    static {
        // Do not install container hooks in Uber or its com.ubercab.* companion apps.
        // BankID and Swish are deliberately not excluded.
        BLOCKED.add("com.libane25.wardherecraneplus");
        BLOCKED.add("com.libane25.wardherecraneplus.hana");
        BLOCKED.add("android");
        BLOCKED.add(SwitchScript.SUITE);
    }

    public void onPackageLoaded(XposedModuleInterface.PackageLoadedParam packageLoadedParam) {
        try {
            this.pkg = packageLoadedParam.getPackageName();
            this.appCl = packageLoadedParam.getDefaultClassLoader();
            if (this.pkg != null && !BLOCKED.contains(this.pkg) && !SwitchScript.isUberPackage(this.pkg)) {
                install();
                log(4, TAG, "hooks installed in " + this.pkg + " (active only if enabled in Crane + ticked in Vector scope)");
            }
        } catch (Throwable th) {
            log(6, TAG, "install failed in " + this.pkg + " (fail-open)", th);
        }
    }

    private Context appContext() {
        try {
            Object objInvoke = Class.forName("android.app.ActivityThread").getMethod("currentApplication", new Class[0]).invoke(null, new Object[0]);
            if (objInvoke instanceof Context) {
                return (Context) objInvoke;
            }
        } catch (Throwable th) {
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String[] config() {
        try {
            long jCurrentTimeMillis = System.currentTimeMillis();
            if (this.cfgRaw == null || jCurrentTimeMillis - this.cfgAt > 2000) {
                Context contextAppContext = appContext();
                if (contextAppContext == null) {
                    return null;
                }
                this.cfgRaw = Settings.Global.getString(contextAppContext.getContentResolver(), CFG_KEY);
                this.cfgAt = jCurrentTimeMillis;
            }
        } catch (Throwable th) {
        }
        if (this.cfgRaw != null && this.cfgRaw.length() != 0) {
            for (String str : this.cfgRaw.split(";")) {
                String[] strArrSplit = str.split("\\|", -1);
                if (strArrSplit.length >= 3 && strArrSplit[0].equals(this.pkg)) {
                    if (!this.loggedActive) {
                        this.loggedActive = true;
                        log(4, TAG, "SEPARATION ACTIVE pkg=" + this.pkg + " container=" + strArrSplit[1] + " legacy=" + strArrSplit[2]);
                    }
                    return new String[]{strArrSplit[1], strArrSplit[2]};
                }
            }
            return null;
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isLegacy(String[] strArr) {
        return strArr[0].equals(strArr[1]);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String mapAlias(String str, String[] strArr) {
        return (str == null || isLegacy(strArr) || str.startsWith(PREFIX)) ? str : PREFIX + strArr[0] + "::" + str;
    }

    private void install() throws Throwable {
        hookKeyStore();
        hookKeyGenBuilder();
        hookAccounts();
        hookFcmLog();
    }

    private XposedInterface.Hooker aliasArgHooker(final boolean z) {
        return new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.1
            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                try {
                    String[] strArrConfig = ContainerHook.this.config();
                    if (strArrConfig != null && !ContainerHook.this.isLegacy(strArrConfig)) {
                        if (z) {
                            Object thisObject = chain.getThisObject();
                            if (!(thisObject instanceof KeyStore) || !"AndroidKeyStore".equals(((KeyStore) thisObject).getType())) {
                                return chain.proceed();
                            }
                        }
                        List args = chain.getArgs();
                        if (!args.isEmpty() && (args.get(0) instanceof String)) {
                            Object[] array = args.toArray();
                            array[0] = ContainerHook.this.mapAlias((String) args.get(0), strArrConfig);
                            ContainerHook.access$308(ContainerHook.this);
                            return chain.proceed(array);
                        }
                        return chain.proceed();
                    }
                    return chain.proceed();
                } catch (Throwable th) {
                    ContainerHook.this.log(5, ContainerHook.TAG, "alias hook fail-open", th);
                    return chain.proceed();
                }
            }
        };
    }

    private void hookKeyStore() throws SecurityException {
        try {
            hook(KeyStore.class.getDeclaredMethod("aliases", new Class[0])).intercept(new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.2
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    try {
                        String[] strArrConfig = ContainerHook.this.config();
                        if (strArrConfig == null) {
                            return objProceed;
                        }
                        Object thisObject = chain.getThisObject();
                        if ((thisObject instanceof KeyStore) && "AndroidKeyStore".equals(((KeyStore) thisObject).getType()) && (objProceed instanceof Enumeration)) {
                            ArrayList arrayList = new ArrayList();
                            Enumeration enumeration = (Enumeration) objProceed;
                            String str = ContainerHook.PREFIX + strArrConfig[0] + "::";
                            while (enumeration.hasMoreElements()) {
                                Object objNextElement = enumeration.nextElement();
                                if (objNextElement instanceof String) {
                                    String str2 = (String) objNextElement;
                                    if (ContainerHook.this.isLegacy(strArrConfig)) {
                                        if (!str2.startsWith(ContainerHook.PREFIX)) {
                                            arrayList.add(str2);
                                        }
                                    } else if (str2.startsWith(str)) {
                                        arrayList.add(str2.substring(str.length()));
                                    }
                                }
                            }
                            return Collections.enumeration(arrayList);
                        }
                        return objProceed;
                    } catch (Throwable th) {
                        ContainerHook.this.log(5, ContainerHook.TAG, "aliases filter fail-open", th);
                        return objProceed;
                    }
                }
            });
        } catch (Throwable th) {
            log(5, TAG, "no aliases hook", th);
        }
        String[][] strArr = {new String[]{"containsAlias"}, new String[]{"deleteEntry"}, new String[]{"isKeyEntry"}, new String[]{"isCertificateEntry"}, new String[]{"getCertificate"}, new String[]{"getCertificateChain"}, new String[]{"getCreationDate"}};
        for (int i = 0; i < 7; i++) {
            String[] strArr2 = strArr[i];
            try {
                hook(KeyStore.class.getDeclaredMethod(strArr2[0], String.class)).intercept(aliasArgHooker(true));
            } catch (Throwable th2) {
                log(5, TAG, "no " + strArr2[0] + " hook", th2);
            }
        }
        try {
            hook(KeyStore.class.getDeclaredMethod("getEntry", String.class, KeyStore.ProtectionParameter.class)).intercept(aliasArgHooker(true));
        } catch (Throwable th3) {
            log(5, TAG, "no getEntry hook", th3);
        }
        try {
            hook(KeyStore.class.getDeclaredMethod("setEntry", String.class, KeyStore.Entry.class, KeyStore.ProtectionParameter.class)).intercept(aliasArgHooker(true));
        } catch (Throwable th4) {
            log(5, TAG, "no setEntry hook", th4);
        }
        try {
            hook(KeyStore.class.getDeclaredMethod("getKey", String.class, char[].class)).intercept(aliasArgHooker(true));
        } catch (Throwable th5) {
            log(5, TAG, "no getKey hook", th5);
        }
        try {
            hook(KeyStore.class.getDeclaredMethod("entryInstanceOf", String.class, Class.class)).intercept(aliasArgHooker(true));
        } catch (Throwable th6) {
            log(5, TAG, "no entryInstanceOf hook", th6);
        }
        try {
            hook(KeyStore.class.getDeclaredMethod("setCertificateEntry", String.class, Certificate.class)).intercept(aliasArgHooker(true));
        } catch (Throwable th7) {
            log(5, TAG, "no setCertificateEntry hook", th7);
        }
        for (Method method : KeyStore.class.getDeclaredMethods()) {
            if (method.getName().equals("setKeyEntry")) {
                try {
                    hook(method).intercept(aliasArgHooker(true));
                } catch (Throwable th8) {
                    log(5, TAG, "no setKeyEntry hook", th8);
                }
            }
        }
    }

    private void hookKeyGenBuilder() {
        try {
            hook(KeyGenParameterSpec.Builder.class.getDeclaredConstructor(String.class, Integer.TYPE)).intercept(new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.3
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    try {
                        String[] strArrConfig = ContainerHook.this.config();
                        if (strArrConfig != null && !ContainerHook.this.isLegacy(strArrConfig)) {
                            List args = chain.getArgs();
                            if (!args.isEmpty() && (args.get(0) instanceof String)) {
                                Object[] array = args.toArray();
                                array[0] = ContainerHook.this.mapAlias((String) args.get(0), strArrConfig);
                                ContainerHook.access$308(ContainerHook.this);
                                ContainerHook.this.log(4, ContainerHook.TAG, "keygen alias namespaced for container " + strArrConfig[0] + " (call #" + ContainerHook.this.ksCalls + ")");
                                return chain.proceed(array);
                            }
                            return chain.proceed();
                        }
                        return chain.proceed();
                    } catch (Throwable th) {
                        ContainerHook.this.log(5, ContainerHook.TAG, "keygen hook fail-open", th);
                        return chain.proceed();
                    }
                }
            });
        } catch (Throwable th) {
            log(5, TAG, "no KeyGenParameterSpec.Builder hook", th);
        }
    }

    private SharedPreferences hookPrefs() {
        Context contextAppContext = appContext();
        if (contextAppContext == null) {
            return null;
        }
        return contextAppContext.getSharedPreferences("wardherecraneplus_hook", 0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Set<String> accountAllowlist(String[] strArr, Account[] accountArr) {
        SharedPreferences sharedPreferencesHookPrefs = hookPrefs();
        if (sharedPreferencesHookPrefs == null) {
            return null;
        }
        if (!sharedPreferencesHookPrefs.contains("accounts_init")) {
            HashSet hashSet = new HashSet();
            if (isLegacy(strArr) && accountArr != null) {
                for (Account account : accountArr) {
                    hashSet.add(account.type + "\n" + account.name);
                }
            }
            sharedPreferencesHookPrefs.edit().putBoolean("accounts_init", true).putStringSet("accounts", hashSet).apply();
            log(4, TAG, "account allowlist init container=" + strArr[0] + " legacy=" + isLegacy(strArr) + " adopted=" + hashSet.size());
            return hashSet;
        }
        Set<String> stringSet = sharedPreferencesHookPrefs.getStringSet("accounts", null);
        return stringSet == null ? new HashSet() : new HashSet(stringSet);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void recordAccount(Account account, boolean z) {
        try {
            SharedPreferences sharedPreferencesHookPrefs = hookPrefs();
            if (sharedPreferencesHookPrefs != null && account != null) {
                HashSet hashSet = new HashSet(sharedPreferencesHookPrefs.getStringSet("accounts", new HashSet()));
                if (z) {
                    hashSet.add(account.type + "\n" + account.name);
                } else {
                    hashSet.remove(account.type + "\n" + account.name);
                }
                sharedPreferencesHookPrefs.edit().putBoolean("accounts_init", true).putStringSet("accounts", hashSet).apply();
                log(4, TAG, "account " + (z ? "recorded" : "forgotten") + " type=" + account.type);
            }
        } catch (Throwable th) {
        }
    }

    private void hookAccounts() throws SecurityException {
        try {
            Class<?> cls = Class.forName("android.accounts.AccountManager");
            XposedInterface.Hooker hooker = new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.4
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object objProceed = chain.proceed();
                    try {
                        String[] strArrConfig = ContainerHook.this.config();
                        if (strArrConfig != null && (objProceed instanceof Account[])) {
                            Account[] accountArr = (Account[]) objProceed;
                            Set setAccountAllowlist = ContainerHook.this.accountAllowlist(strArrConfig, accountArr);
                            if (setAccountAllowlist == null) {
                                return objProceed;
                            }
                            ArrayList arrayList = new ArrayList();
                            for (Account account : accountArr) {
                                if (setAccountAllowlist.contains(account.type + "\n" + account.name)) {
                                    arrayList.add(account);
                                }
                            }
                            ContainerHook.access$508(ContainerHook.this);
                            if (arrayList.size() != accountArr.length) {
                                ContainerHook.this.log(4, ContainerHook.TAG, "accounts filtered container=" + strArrConfig[0] + " visible=" + arrayList.size() + "/" + accountArr.length);
                            }
                            return arrayList.toArray(new Account[0]);
                        }
                        return objProceed;
                    } catch (Throwable th) {
                        ContainerHook.this.log(5, ContainerHook.TAG, "account filter fail-open", th);
                        return objProceed;
                    }
                }
            };
            try {
                hook(cls.getDeclaredMethod("getAccounts", new Class[0])).intercept(hooker);
            } catch (Throwable th) {
                log(5, TAG, "no getAccounts hook", th);
            }
            try {
                hook(cls.getDeclaredMethod("getAccountsByType", String.class)).intercept(hooker);
            } catch (Throwable th2) {
                log(5, TAG, "no getAccountsByType hook", th2);
            }
            for (Method method : cls.getDeclaredMethods()) {
                if (method.getName().equals("addAccountExplicitly")) {
                    try {
                        hook(method).intercept(new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.5
                            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                                Object objProceed = chain.proceed();
                                try {
                                    if (ContainerHook.this.config() != null && Boolean.TRUE.equals(objProceed) && (chain.getArg(0) instanceof Account)) {
                                        ContainerHook.this.recordAccount((Account) chain.getArg(0), true);
                                    }
                                } catch (Throwable th3) {
                                }
                                return objProceed;
                            }
                        });
                    } catch (Throwable th3) {
                        log(5, TAG, "no addAccountExplicitly hook", th3);
                    }
                }
            }
            try {
                hook(cls.getDeclaredMethod("removeAccountExplicitly", Account.class)).intercept(new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.6
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        Object objProceed = chain.proceed();
                        try {
                            if (ContainerHook.this.config() != null && (chain.getArg(0) instanceof Account)) {
                                ContainerHook.this.recordAccount((Account) chain.getArg(0), false);
                            }
                        } catch (Throwable th4) {
                        }
                        return objProceed;
                    }
                });
            } catch (Throwable th4) {
            }
            try {
                hook(cls.getDeclaredMethod("peekAuthToken", Account.class, String.class)).intercept(new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.7
                    public Object intercept(XposedInterface.Chain chain) throws Throwable {
                        try {
                            String[] strArrConfig = ContainerHook.this.config();
                            if (strArrConfig != null && (chain.getArg(0) instanceof Account)) {
                                Account account = (Account) chain.getArg(0);
                                Set setAccountAllowlist = ContainerHook.this.accountAllowlist(strArrConfig, null);
                                if (setAccountAllowlist != null && !setAccountAllowlist.contains(account.type + "\n" + account.name)) {
                                    ContainerHook.this.log(4, ContainerHook.TAG, "peekAuthToken hidden for other-container account type=" + account.type);
                                    return null;
                                }
                            }
                        } catch (Throwable th5) {
                        }
                        return chain.proceed();
                    }
                });
            } catch (Throwable th5) {
                log(5, TAG, "no peekAuthToken hook", th5);
            }
        } catch (Throwable th6) {
            log(5, TAG, "no AccountManager", th6);
        }
    }

    private void hookFcmLog() {
        try {
            Class<?> cls = Class.forName("com.google.firebase.messaging.FirebaseMessaging", false, this.appCl);
            String[] strArr = {"getToken", "deleteToken"};
            for (int i = 0; i < 2; i++) {
                try {
                    hook(cls.getDeclaredMethod(strArr[i], new Class[0])).intercept(new XposedInterface.Hooker() { // from class: com.libane25.wardherecraneplus.hana.ContainerHook.8
                        public Object intercept(XposedInterface.Chain chain) throws Throwable {
                            try {
                                String[] strArrConfig = ContainerHook.this.config();
                                if (strArrConfig != null) {
                                    ContainerHook.this.log(4, ContainerHook.TAG, "FCM " + chain.getExecutable().getName() + " container=" + strArrConfig[0] + " (token prefs are inside container data)");
                                }
                            } catch (Throwable th) {
                            }
                            return chain.proceed();
                        }
                    });
                } catch (Throwable th) {
                }
            }
        } catch (Throwable th2) {
        }
    }
}
