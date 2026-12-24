package com.libane25.wardherecraneplus.hana;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MainActivity extends Activity {
    LinearLayout list;
    TextView log;
    EditText search;
    Button segApps;
    Button segCont;
    String lastLog = "";
    String active = "A";
    String def = "A";
    String cfg = "";
    String prefsXml = "";
    String selPkg = "com.bankid.bus";
    String selName = "BankID";
    String expandedPkg = null;
    List<Cont> conts = new ArrayList();
    List<AppInfo> apps = new ArrayList();
    Map<String, State> states = new HashMap();
    boolean busy = false;
    boolean appsLoaded = false;
    boolean firstResume = true;
    int tab = 0;

    interface Done {
        void run(String str);
    }

    static class Cont {
        String icon;
        String id;
        boolean locked;
        String name;

        Cont() {
        }
    }

    static class AppInfo {
        Drawable icon;
        String label;
        String pkg;

        AppInfo() {
        }
    }

    static class State {
        String active = "A";
        String def = "A";
        List<Cont> conts = new ArrayList();
        boolean has = false;

        State() {
        }
    }

    int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }

    GradientDrawable bg(int i, int i2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(i2));
        return gradientDrawable;
    }

    Button btn(String str, int i) {
        Button button = new Button(this);
        button.setText(str);
        button.setAllCaps(false);
        button.setTextSize(15.0f);
        button.setTextColor(i == -13703512 ? -16375012 : -1817);
        button.setBackground(bg(i, 16));
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(0, dp(5), 0, dp(5));
        button.setLayoutParams(layoutParams);
        return button;
    }

    Button smallBtn(String str, int i) {
        Button buttonBtn = btn(str, i);
        buttonBtn.setTextSize(13.0f);
        buttonBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.setMargins(dp(3), dp(4), dp(3), dp(4));
        buttonBtn.setLayoutParams(layoutParams);
        return buttonBtn;
    }

    TextView tv(String str, int i, int i2) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(i);
        textView.setTextColor(i2);
        textView.setPadding(0, dp(4), 0, dp(4));
        return textView;
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        SharedPreferences sharedPreferences = getSharedPreferences("craneplus", 0);
        String string = sharedPreferences.getString("sel_pkg", "com.bankid.bus");
        if (SwitchScript.validPkg(string)) {
            this.selPkg = string;
            this.selName = sharedPreferences.getString("sel_name", string);
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(-16051680);
        linearLayout.setPadding(dp(14), dp(36), dp(14), dp(10));
        linearLayout.addView(tv("🏗 Crane · Hana", 22, -1817));
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setBackground(bg(-15523782, 999));
        linearLayout2.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(0, dp(6), 0, dp(8));
        linearLayout2.setLayoutParams(layoutParams);
        this.segCont = segBtn("Containers");
        this.segApps = segBtn("Apps");
        linearLayout2.addView(this.segCont);
        linearLayout2.addView(this.segApps);
        linearLayout.addView(linearLayout2);
        this.segCont.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.tab = 0;
                MainActivity.this.render();
            }
        });
        this.segApps.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.tab = 1;
                MainActivity.this.render();
            }
        });
        this.search = new EditText(this);
        this.search.setSingleLine(true);
        this.search.setTextColor(-1817);
        this.search.setHintTextColor(-7363649);
        this.search.setBackground(bg(-15523782, 999));
        this.search.setPadding(dp(14), dp(9), dp(14), dp(9));
        linearLayout.addView(this.search);
        ScrollView scrollView = new ScrollView(this);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
        layoutParams2.setMargins(0, dp(8), 0, dp(4));
        scrollView.setLayoutParams(layoutParams2);
        this.list = new LinearLayout(this);
        this.list.setOrientation(1);
        scrollView.addView(this.list);
        linearLayout.addView(scrollView);
        this.log = tv("", 12, -7363649);
        linearLayout.addView(this.log);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        Button buttonSmallBtn = smallBtn("↻ Refresh", -14996924);
        Button buttonSmallBtn2 = smallBtn("📋 Diagnostic", -14996924);
        linearLayout3.addView(buttonSmallBtn);
        linearLayout3.addView(buttonSmallBtn2);
        linearLayout.addView(linearLayout3);
        setContentView(linearLayout);
        this.search.addTextChangedListener(new TextWatcher() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.3
            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i, int i2, int i3) {
                MainActivity.this.render();
            }

            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
            }
        });
        buttonSmallBtn.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.busy) {
                    return;
                }
                MainActivity.this.refresh();
            }
        });
        buttonSmallBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                String string2 = Settings.Global.getString(MainActivity.this.getContentResolver(), "wardherecraneplus_cfg_v1");
                StringBuilder sbAppend = new StringBuilder().append("WardhereCranePlus Hana v0.3.1-designA-hana\napp=").append(MainActivity.this.selPkg).append(" active=").append(MainActivity.this.active).append(" legacy/default=").append(MainActivity.this.def).append("\ncfg=");
                if (string2 == null) {
                    string2 = "(not synced)";
                }
                StringBuilder sb = new StringBuilder(sbAppend.append(string2).append("\ncontainers=").toString());
                for (Cont cont : MainActivity.this.conts) {
                    sb.append(cont.id).append('(').append(cont.name).append(") ");
                }
                sb.append('\n').append(MainActivity.this.lastLog);
                ((ClipboardManager) MainActivity.this.getSystemService("clipboard")).setPrimaryClip(ClipData.newPlainText("diag", sb.toString()));
                Toast.makeText(MainActivity.this, "Diagnostic copied", 0).show();
            }
        });
        loadApps();
        refresh();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        if (this.firstResume) {
            this.firstResume = false;
        } else {
            if (this.busy) {
                return;
            }
            refresh();
        }
    }

    Button segBtn(String str) {
        Button button = new Button(this);
        button.setText(str);
        button.setAllCaps(false);
        button.setTextSize(15.0f);
        button.setPadding(dp(10), dp(9), dp(10), dp(9));
        button.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        return button;
    }

    void styleSeg() {
        this.segCont.setBackground(bg(this.tab == 0 ? -13703512 : -15523782, 999));
        this.segCont.setTextColor(this.tab == 0 ? -16375012 : -4668200);
        this.segApps.setBackground(bg(this.tab != 1 ? -15523782 : -13703512, 999));
        this.segApps.setTextColor(this.tab != 1 ? -4668200 : -16375012);
        this.search.setHint(this.tab == 0 ? "Search container apps…" : "Search apps…");
    }

    void loadApps() {
        new Thread(new Runnable() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.6
            @Override // java.lang.Runnable
            public void run() {
                final ArrayList arrayList = new ArrayList();
                try {
                    PackageManager packageManager = MainActivity.this.getPackageManager();
                    for (ApplicationInfo applicationInfo : packageManager.getInstalledApplications(0)) {
                        boolean z = true;
                        boolean z2 = (applicationInfo.flags & 1) != 0;
                        if ((applicationInfo.flags & 128) == 0) {
                            z = false;
                        }
                        if (!z2 || z) {
                            if (!SwitchScript.isBlocked(applicationInfo.packageName) && packageManager.getLaunchIntentForPackage(applicationInfo.packageName) != null) {
                                AppInfo appInfo = new AppInfo();
                                appInfo.pkg = applicationInfo.packageName;
                                CharSequence applicationLabel = packageManager.getApplicationLabel(applicationInfo);
                                appInfo.label = applicationLabel == null ? applicationInfo.packageName : applicationLabel.toString();
                                try {
                                    appInfo.icon = packageManager.getApplicationIcon(applicationInfo);
                                } catch (Exception e) {
                                }
                                arrayList.add(appInfo);
                            }
                        }
                    }
                    Collections.sort(arrayList, new Comparator<AppInfo>() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.6.1
                        @Override // java.util.Comparator
                        public int compare(AppInfo appInfo2, AppInfo appInfo3) {
                            return appInfo2.label.compareToIgnoreCase(appInfo3.label);
                        }
                    });
                } catch (Exception e2) {
                }
                MainActivity.this.runOnUiThread(new Runnable() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.6.2
                    @Override // java.lang.Runnable
                    public void run() {
                        MainActivity.this.apps = arrayList;
                        MainActivity.this.appsLoaded = true;
                        for (AppInfo appInfo2 : MainActivity.this.apps) {
                            if (appInfo2.pkg.equals(MainActivity.this.selPkg)) {
                                MainActivity.this.selName = appInfo2.label;
                            }
                        }
                        MainActivity.this.render();
                    }
                });
            }
        }).start();
    }

    AppInfo findApp(String str) {
        for (AppInfo appInfo : this.apps) {
            if (appInfo.pkg.equals(str)) {
                return appInfo;
            }
        }
        return null;
    }

    void render() {
        if (this.list == null) {
            return;
        }
        styleSeg();
        this.list.removeAllViews();
        String lowerCase = this.search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int i = 0;
        for (AppInfo appInfo : this.apps) {
            State state = this.states.get(appInfo.pkg);
            boolean z = state != null && state.has;
            if (this.tab != 0 || z) {
                if (lowerCase.length() <= 0 || appInfo.label.toLowerCase(Locale.ROOT).contains(lowerCase) || appInfo.pkg.toLowerCase(Locale.ROOT).contains(lowerCase)) {
                    this.list.addView(appCard(appInfo, state, z));
                    i++;
                    if (i >= 300) {
                        break;
                    }
                }
            }
        }
        if (i == 0) {
            if (!this.appsLoaded) {
                this.list.addView(tv("Loading apps…", 14, -7363649));
                return;
            }
            if (this.tab == 0) {
                this.list.addView(tv("No containers yet.\nGo to Apps, tap an app, tap a container to start.", 14, -4668200));
                Button buttonBtn = btn("📱 Go to Apps", -13703512);
                buttonBtn.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.7
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        MainActivity.this.tab = 1;
                        MainActivity.this.render();
                    }
                });
                this.list.addView(buttonBtn);
                return;
            }
            this.list.addView(tv("No apps found", 14, -7363649));
        }
    }

    LinearLayout appCard(final AppInfo appInfo, State state, boolean z) {
        String str;
        boolean zEquals = appInfo.pkg.equals(this.expandedPkg);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackground(bg(zEquals ? -15325121 : -15721165, 16));
        linearLayout.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(0, dp(4), 0, dp(4));
        linearLayout.setLayoutParams(layoutParams);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        linearLayout2.setPadding(dp(2), dp(6), dp(2), dp(6));
        if (appInfo.icon != null) {
            ImageView imageView = new ImageView(this);
            imageView.setImageDrawable(appInfo.icon);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(dp(38), dp(38));
            layoutParams2.setMargins(0, 0, dp(10), 0);
            imageView.setLayoutParams(layoutParams2);
            linearLayout2.addView(imageView);
        }
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(1);
        linearLayout3.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textViewTv = tv(appInfo.label, 16, -1817);
        textViewTv.setPadding(0, 0, 0, 0);
        linearLayout3.addView(textViewTv);
        if (z) {
            Cont contFindIn = findIn(state.conts, state.active);
            str = (contFindIn == null ? state.active : contFindIn.name) + " ● active · " + state.conts.size() + " containers";
        } else {
            str = "No containers yet";
        }
        TextView textViewTv2 = tv(str, 12, z ? -13703512 : -7363649);
        textViewTv2.setPadding(0, 0, 0, 0);
        linearLayout3.addView(textViewTv2);
        linearLayout2.addView(linearLayout3);
        linearLayout2.addView(tv(zEquals ? "⌄" : "›", 20, -7363649));
        linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) throws JSONException {
                if (MainActivity.this.busy) {
                    return;
                }
                if (appInfo.pkg.equals(MainActivity.this.expandedPkg)) {
                    MainActivity.this.expandedPkg = null;
                    MainActivity.this.render();
                } else {
                    MainActivity.this.select(appInfo);
                    MainActivity.this.expandedPkg = appInfo.pkg;
                    MainActivity.this.render();
                }
            }
        });
        linearLayout.addView(linearLayout2);
        if (zEquals) {
            linearLayout.addView(optionsPanel(appInfo));
        }
        return linearLayout;
    }

    LinearLayout optionsPanel(AppInfo appInfo) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(4), dp(2), dp(4), dp(6));
        boolean zEquals = this.active.equals(this.def);
        linearLayout.addView(tv((zEquals ? "Original container" : "Separate container") + " · keys/accounts " + (zEquals ? "original" : "separate") + " · " + (new StringBuilder().append(this.active).append("|").append(this.def).toString().equals(cfgEntry(appInfo.pkg)) ? "✓ synced" : "not synced"), 12, -4668200));
        Iterator<Cont> it = this.conts.iterator();
        while (true) {
            int i = -13703512;
            if (it.hasNext()) {
                final Cont next = it.next();
                boolean zEquals2 = next.id.equals(this.active);
                String str = ((next.icon == null || next.icon.length() == 0) ? "📦" : next.icon) + "  " + next.name + (next.name.equals(next.id) ? "" : "  (" + next.id + ")") + (zEquals2 ? "   ● ACTIVE — tap to open" : "   tap to switch + open");
                if (!zEquals2) {
                    i = -14996924;
                }
                Button buttonBtn = btn(str, i);
                buttonBtn.setTextSize(14.0f);
                buttonBtn.setGravity(19);
                buttonBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
                buttonBtn.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.9
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        if (MainActivity.this.busy) {
                            return;
                        }
                        if (next.id.equals(MainActivity.this.active)) {
                            MainActivity.this.syncLaunch(next.id);
                        } else {
                            MainActivity.this.switchTo(next.id);
                        }
                    }
                });
                linearLayout.addView(buttonBtn);
            } else {
                LinearLayout linearLayout2 = new LinearLayout(this);
                linearLayout2.setOrientation(0);
                Button buttonSmallBtn = smallBtn("＋ Create", -14996924);
                Button buttonSmallBtn2 = smallBtn("▶ Sync + Open", -13703512);
                Button buttonSmallBtn3 = smallBtn("⏸ Disable", -12965349);
                linearLayout2.addView(buttonSmallBtn);
                linearLayout2.addView(buttonSmallBtn2);
                linearLayout2.addView(buttonSmallBtn3);
                linearLayout.addView(linearLayout2);
                buttonSmallBtn.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.10
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        MainActivity.this.createDialog();
                    }
                });
                buttonSmallBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.11
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        if (MainActivity.this.busy) {
                            return;
                        }
                        MainActivity.this.syncLaunch(MainActivity.this.active);
                    }
                });
                buttonSmallBtn3.setOnClickListener(new View.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.12
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        if (MainActivity.this.busy) {
                            return;
                        }
                        MainActivity.this.busy = true;
                        String str2 = MainActivity.this.selPkg;
                        final String strCfgWithout = MainActivity.this.cfgWithout(str2);
                        MainActivity.this.bg(SwitchScript.disableScript(str2, strCfgWithout), new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.12.1
                            @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
                            public void run(String str3) {
                                MainActivity.this.busy = false;
                                MainActivity.this.cfg = strCfgWithout;
                                MainActivity.this.render();
                                MainActivity.this.log.setText("Separation disabled for " + MainActivity.this.selName + ". App force-stopped.");
                            }
                        });
                    }
                });
                linearLayout.addView(tv("Vector → tick " + appInfo.label + " for separation. Backup containers in Suite first.", 11, -7363649));
                return linearLayout;
            }
        }
    }

    void select(AppInfo appInfo) throws JSONException {
        this.selPkg = appInfo.pkg;
        this.selName = appInfo.label;
        State state = this.states.get(appInfo.pkg);
        if (state == null) {
            state = parseState(this.prefsXml, appInfo.pkg);
            this.states.put(appInfo.pkg, state);
        }
        this.active = state.active;
        this.def = state.def;
        this.conts = state.conts;
        getSharedPreferences("craneplus", 0).edit().putString("sel_pkg", this.selPkg).putString("sel_name", this.selName).apply();
    }

    String cfgEntry(String str) {
        if (this.cfg == null || this.cfg.length() == 0) {
            return null;
        }
        for (String str2 : this.cfg.split(";")) {
            String[] strArrSplit = str2.split("\\|", -1);
            if (strArrSplit.length >= 3 && strArrSplit[0].equals(str)) {
                return strArrSplit[1] + "|" + strArrSplit[2];
            }
        }
        return null;
    }

    String cfgWithout(String str) {
        StringBuilder sb = new StringBuilder();
        if (this.cfg != null) {
            for (String str2 : this.cfg.split(";")) {
                if (str2.length() != 0) {
                    String[] strArrSplit = str2.split("\\|", -1);
                    if (strArrSplit.length < 3 || !strArrSplit[0].equals(str)) {
                        if (sb.length() > 0) {
                            sb.append(';');
                        }
                        sb.append(str2);
                    }
                }
            }
        }
        return sb.toString();
    }

    String cfgWith(String str, String str2, String str3) {
        String strCfgWithout = cfgWithout(str);
        return (strCfgWithout.length() > 0 ? strCfgWithout + ";" : "") + str + "|" + str2 + "|" + str3;
    }

    void bg(final String str, final Done done) {
        new Thread(new Runnable() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.13
            @Override // java.lang.Runnable
            public void run() throws InterruptedException, IOException {
                final String strSh = MainActivity.this.sh(str);
                MainActivity.this.lastLog = strSh;
                MainActivity.this.runOnUiThread(new Runnable() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.13.1
                    @Override // java.lang.Runnable
                    public void run() {
                        done.run(strSh);
                    }
                });
            }
        }).start();
    }

    String sh(String str) throws InterruptedException, IOException {
        try {
            final Process processStart = new ProcessBuilder("su", "--mount-master").redirectErrorStream(true).start();
            final StringBuilder sb = new StringBuilder();
            Thread thread = new Thread(new Runnable() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.14
                @Override // java.lang.Runnable
                public void run() throws IOException {
                    try {
                        BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(processStart.getInputStream(), "UTF-8"));
                        while (true) {
                            String line = bufferedReader.readLine();
                            if (line == null) {
                                return;
                            } else {
                                sb.append(line).append('\n');
                            }
                        }
                    } catch (Exception e) {
                    }
                }
            });
            thread.start();
            OutputStream outputStream = processStart.getOutputStream();
            outputStream.write(str.getBytes("UTF-8"));
            outputStream.flush();
            outputStream.close();
            processStart.waitFor();
            thread.join(3000L);
            return sb.toString();
        } catch (Exception e) {
            return "ERROR " + e;
        }
    }

    void refresh() {
        this.busy = true;
        bg(SwitchScript.readPrefsScript(), new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.15
            @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
            public void run(String str) throws JSONException {
                MainActivity.this.busy = false;
                int iIndexOf = str.indexOf("__PREFS_END__");
                MainActivity mainActivity = MainActivity.this;
                if (iIndexOf >= 0) {
                    str = str.substring(0, iIndexOf);
                }
                mainActivity.prefsXml = str;
                MainActivity.this.parseAll(MainActivity.this.prefsXml);
                MainActivity.this.cfg = Settings.Global.getString(MainActivity.this.getContentResolver(), "wardherecraneplus_cfg_v1");
                if (MainActivity.this.cfg == null) {
                    MainActivity.this.cfg = "";
                }
                AppInfo appInfoFindApp = MainActivity.this.findApp(MainActivity.this.selPkg);
                if (appInfoFindApp != null) {
                    MainActivity.this.select(appInfoFindApp);
                }
                MainActivity.this.render();
            }
        });
    }

    void parseAll(String str) {
        this.states = new HashMap();
        if (str == null) {
            return;
        }
        Matcher matcher = Pattern.compile("name=\"(?:containers|active)_([^\"]+)\"").matcher(str);
        while (matcher.find()) {
            String strGroup = matcher.group(1);
            if (SwitchScript.validPkg(strGroup) && !this.states.containsKey(strGroup)) {
                this.states.put(strGroup, parseState(str, strGroup));
            }
        }
    }

    State parseState(String str, String str2) throws JSONException {
        State state = new State();
        String strPickPref = SwitchScript.pickPref(str, "active_" + str2);
        String strPickPref2 = SwitchScript.pickPref(str, "default_" + str2);
        String strPickPref3 = SwitchScript.pickPref(str, "containers_" + str2);
        state.has = (strPickPref3 == null && strPickPref == null) ? false : true;
        if (!SwitchScript.validId(strPickPref)) {
            strPickPref = "A";
        }
        state.active = strPickPref;
        if (!SwitchScript.validId(strPickPref2)) {
            strPickPref2 = "A";
        }
        state.def = strPickPref2;
        if (strPickPref3 != null) {
            try {
                JSONArray jSONArray = new JSONArray(strPickPref3);
                for (int i = 0; i < jSONArray.length(); i++) {
                    JSONObject jSONObject = jSONArray.getJSONObject(i);
                    Cont cont = new Cont();
                    cont.id = jSONObject.optString("id");
                    cont.name = jSONObject.optString("name", cont.id);
                    cont.icon = jSONObject.optString("icon", "");
                    cont.locked = jSONObject.optBoolean("locked", false);
                    if (SwitchScript.validId(cont.id) && findIn(state.conts, cont.id) == null) {
                        state.conts.add(cont);
                    }
                }
            } catch (Exception e) {
            }
        }
        if (findIn(state.conts, "A") == null) {
            state.conts.add(0, mk("A", "A", "🏠"));
        }
        if (findIn(state.conts, "B") == null) {
            state.conts.add(Math.min(1, state.conts.size()), mk("B", "B", "💼"));
        }
        if (findIn(state.conts, state.active) == null) {
            state.conts.add(mk(state.active, state.active, "📦"));
        }
        if (findIn(state.conts, state.def) == null) {
            state.def = "A";
        }
        return state;
    }

    Cont mk(String str, String str2, String str3) {
        Cont cont = new Cont();
        cont.id = str;
        cont.name = str2;
        cont.icon = str3;
        return cont;
    }

    Cont findIn(List<Cont> list, String str) {
        for (Cont cont : list) {
            if (cont.id.equals(str)) {
                return cont;
            }
        }
        return null;
    }

    void markHas(String str) {
        State state = this.states.get(str);
        if (state != null) {
            state.has = true;
        }
    }

    void syncLaunch(final String str) {
        this.busy = true;
        final String str2 = this.selPkg;
        render();
        this.log.setText("Syncing " + this.selName + " container " + str + "…");
        final String strCfgWith = cfgWith(str2, str, this.def);
        bg(SwitchScript.syncScript(str2, str, this.def, true, strCfgWith), new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.16
            @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
            public void run(String str3) {
                MainActivity.this.busy = false;
                MainActivity.this.cfg = strCfgWith;
                MainActivity.this.markHas(str2);
                MainActivity.this.render();
                MainActivity.this.log.setText(str3.contains("SYNCED") ? "Synced ✓ Opening " + MainActivity.this.selName + " in container " + str + "." : "Sync failed — copy diagnostic.");
            }
        });
    }

    void switchTo(String str) {
        this.busy = true;
        String str2 = this.active;
        String str3 = this.selPkg;
        render();
        this.log.setText("Switching " + this.selName + " " + str2 + " → " + str + "…");
        bg(SwitchScript.switchScript(str3, str2, str), new AnonymousClass17(str2, str, str3));
    }

    /* renamed from: com.libane25.wardherecraneplus.hana.MainActivity$17, reason: invalid class name */
    class AnonymousClass17 implements Done {
        final /* synthetic */ String val$from;
        final /* synthetic */ String val$pkg;
        final /* synthetic */ String val$to;

        AnonymousClass17(String str, String str2, String str3) {
            this.val$from = str;
            this.val$to = str2;
            this.val$pkg = str3;
        }

        @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
        public void run(String str) {
            if (!str.contains("SWITCH_OK")) {
                MainActivity.this.busy = false;
                MainActivity.this.render();
                MainActivity.this.log.setText("Switch FAILED, still container " + this.val$from + ". Copy diagnostic.");
                return;
            }
            MainActivity.this.active = this.val$to;
            State state = MainActivity.this.states.get(this.val$pkg);
            if (state != null) {
                state.active = this.val$to;
                state.has = true;
            }
            MainActivity.this.writePrefs(this.val$pkg, new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.17.1
                @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
                public void run(String str2) {
                    final boolean zContains = str2.contains("PREFS_OK");
                    final String strCfgWith = MainActivity.this.cfgWith(AnonymousClass17.this.val$pkg, AnonymousClass17.this.val$to, MainActivity.this.def);
                    MainActivity.this.bg(SwitchScript.syncScript(AnonymousClass17.this.val$pkg, AnonymousClass17.this.val$to, MainActivity.this.def, true, strCfgWith), new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.17.1.1
                        @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
                        public void run(String str3) {
                            MainActivity.this.busy = false;
                            MainActivity.this.cfg = strCfgWith;
                            MainActivity.this.render();
                            MainActivity.this.log.setText(MainActivity.this.selName + " container " + AnonymousClass17.this.val$to + " active ✓ Opening." + (zContains ? "" : "\n⚠ Suite prefs write failed — Suite may show old container. Copy diagnostic."));
                        }
                    });
                }
            });
        }
    }

    void createDialog() {
        if (this.busy) {
            return;
        }
        final String str = this.selPkg;
        final EditText editText = new EditText(this);
        editText.setHint("Name, e.g. Work");
        editText.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Create container — " + this.selName).setMessage("Fresh container: own data, own keys, no A accounts.\nTap it after creating to switch + open.").setView(editText).setPositiveButton("Create", new DialogInterface.OnClickListener() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.18
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                final String strSanitizeName = SwitchScript.sanitizeName(editText.getText().toString());
                MainActivity.this.conts.add(MainActivity.this.mk("c" + System.currentTimeMillis(), strSanitizeName, "📦"));
                MainActivity.this.busy = true;
                MainActivity.this.log.setText("Creating container " + strSanitizeName + "…");
                MainActivity.this.writePrefs(str, new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.18.1
                    @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
                    public void run(String str2) {
                        String str3;
                        MainActivity.this.busy = false;
                        MainActivity.this.markHas(str);
                        MainActivity.this.render();
                        TextView textView = MainActivity.this.log;
                        if (str2.contains("PREFS_OK")) {
                            str3 = "Created ✓ Tap " + strSanitizeName + " to switch + open (fresh login).";
                        } else {
                            str3 = "Create failed — copy diagnostic.";
                        }
                        textView.setText(str3);
                    }
                });
            }
        }).setNegativeButton("Cancel", (DialogInterface.OnClickListener) null).show();
    }

    void writePrefs(final String str, final Done done) {
        bg(SwitchScript.readPrefsScript(), new Done() { // from class: com.libane25.wardherecraneplus.hana.MainActivity.19
            @Override // com.libane25.wardherecraneplus.hana.MainActivity.Done
            public void run(String str2) throws JSONException {
                int iIndexOf = str2.indexOf("__PREFS_END__");
                String strSubstring = iIndexOf >= 0 ? str2.substring(0, iIndexOf) : "";
                try {
                    JSONArray jSONArray = new JSONArray();
                    for (Cont cont : MainActivity.this.conts) {
                        JSONObject jSONObject = new JSONObject();
                        jSONObject.put("id", cont.id);
                        jSONObject.put("name", cont.name);
                        jSONObject.put("locked", cont.locked);
                        jSONObject.put("icon", cont.icon == null ? "" : cont.icon);
                        jSONArray.put(jSONObject);
                    }
                    String pref = SwitchScript.setPref(SwitchScript.setPref(SwitchScript.setPref(strSubstring, "containers_" + str, jSONArray.toString()), "active_" + str, MainActivity.this.active), "default_" + str, MainActivity.this.def);
                    MainActivity.this.prefsXml = pref;
                    MainActivity.this.bg(SwitchScript.writePrefsScript(Base64.encodeToString(pref.getBytes(Charset.forName("UTF-8")), 2)), done);
                } catch (Exception e) {
                    done.run("ERROR " + e);
                }
            }
        });
    }
}
