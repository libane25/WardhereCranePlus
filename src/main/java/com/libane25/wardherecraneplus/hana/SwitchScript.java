package com.libane25.wardherecraneplus.hana;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class SwitchScript {
    public static final String PREFS = "/data/user/0/com.libane25.wardherecloner/shared_prefs/crane.xml";
    public static final String SUITE = "com.libane25.wardherecloner";

    public static boolean validPkg(String str) {
        return (str == null || !str.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+") || isBlocked(str)) ? false : true;
    }

    /**
     * Apps excluded from Crane containers.
     * Uber's Android package family uses the com.ubercab namespace; matching
     * the namespace also excludes regional/companion Uber packages.
     * BankID (com.bankid.bus) and Swish (com.swishapp) are intentionally allowed.
     */
    public static boolean isUberPackage(String pkg) {
        return pkg != null && (pkg.equals("com.ubercab") || pkg.startsWith("com.ubercab."));
    }

    public static boolean isBlocked(String str) {
        return isUberPackage(str)
                || "com.libane25.wardherecraneplus".equals(str)
                || "com.libane25.wardherecraneplus.hana".equals(str)
                || SUITE.equals(str)
                || "android".equals(str);
    }

    static void checkPkg(String str) {
        if (!validPkg(str)) {
            throw new IllegalArgumentException("bad/blocked pkg " + str);
        }
    }

    static void checkCfg(String str) {
        if (str == null || !str.matches("[A-Za-z0-9._|;-]+")) {
            throw new IllegalArgumentException("bad cfg");
        }
    }

    private SwitchScript() {
    }

    public static boolean validId(String str) {
        return str != null && str.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,31}");
    }

    public static String shq(String str) {
        if (str == null) {
            str = "";
        }
        return "'" + str.replace("'", "'\\''") + "'";
    }

    static String assign(String str, String str2) {
        return str + "=" + shq(str2) + "\n";
    }

    public static String xmlUnescape(String str) {
        if (str == null) {
            return null;
        }
        return str.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    public static String xmlEscape(String str) {
        return str == null ? "" : str.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    public static String pickPref(String str, String str2) {
        if (str == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("<string name=\"" + Pattern.quote(str2) + "\">([^<]*)</string>").matcher(str);
        if (matcher.find()) {
            return xmlUnescape(matcher.group(1)).trim();
        }
        return null;
    }

    public static String setPref(String str, String str2, String str3) {
        String str4 = "<string name=\"" + str2 + "\">" + xmlEscape(str3) + "</string>";
        if (str == null || str.indexOf("<map") < 0) {
            return "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    " + str4 + "\n</map>\n";
        }
        Matcher matcher = Pattern.compile("<string name=\"" + Pattern.quote(str2) + "\">[^<]*</string>").matcher(str);
        if (matcher.find()) {
            return matcher.replaceFirst(Matcher.quoteReplacement(str4));
        }
        int iLastIndexOf = str.lastIndexOf("</map>");
        return iLastIndexOf < 0 ? str + str4 + "\n" : str.substring(0, iLastIndexOf) + "    " + str4 + "\n" + str.substring(iLastIndexOf);
    }

    public static String sanitizeName(String str) {
        if (str == null) {
            return "Container";
        }
        String strTrim = str.replaceAll("[^\\p{L}0-9 _-]", " ").replaceAll("\\s+", " ").trim();
        if (strTrim.length() > 24) {
            strTrim = strTrim.substring(0, 24).trim();
        }
        return strTrim.length() == 0 ? "Container" : strTrim;
    }

    public static String readPrefsScript() {
        return assign("F", PREFS) + "cat \"$F\" 2>/dev/null\necho __PREFS_END__\n";
    }

    public static String writePrefsScript(String str) {
        if (str == null || !str.matches("[A-Za-z0-9+/=]+")) {
            throw new IllegalArgumentException("bad base64");
        }
        return assign("F", PREFS) + assign("SUITE", SUITE) + assign("B64", str) + "am force-stop \"$SUITE\" 2>/dev/null\nT=\"$F.plus-tmp\"\nset -- $(stat -c '%u %g %a' \"$F\" 2>/dev/null); U=$1; G=$2; M=$3\nif [ -z \"$U\" ]; then U=$(stat -c %u \"/data/user/0/$SUITE\"); G=$U; M=660; fi\nprintf %s \"$B64\" | base64 -d > \"$T\" || { echo PREFS_FAIL; exit 1; }\nchown $U:$G \"$T\"; chmod $M \"$T\"; restorecon \"$T\" 2>/dev/null\nmv \"$T\" \"$F\" && echo PREFS_OK || echo PREFS_FAIL\n";
    }

    public static String syncScript(String str, String str2, String str3, boolean z, String str4) {
        checkPkg(str);
        checkCfg(str4);
        if (!validId(str2) || !validId(str3)) {
            throw new IllegalArgumentException("bad container id");
        }
        if (str4.contains(str + "|" + str2 + "|" + str3)) {
            return assign("PKG", str) + assign("CFG", str4) + "settings put global wardherecraneplus_cfg_v1 \"$CFG\"\nam force-stop \"$PKG\"\n" + (z ? "sleep 1\nmonkey -p \"$PKG\" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1\n" : "") + "echo SYNCED\n";
        }
        throw new IllegalArgumentException("cfg missing entry");
    }

    public static String disableScript(String str, String str2) {
        checkPkg(str);
        if (str2 == null || str2.length() == 0) {
            return assign("PKG", str) + "settings delete global wardherecraneplus_cfg_v1\nam force-stop \"$PKG\"\necho DISABLED\n";
        }
        checkCfg(str2);
        return assign("PKG", str) + assign("CFG", str2) + "settings put global wardherecraneplus_cfg_v1 \"$CFG\"\nam force-stop \"$PKG\"\necho DISABLED\n";
    }

    public static String switchScript(String str, String str2, String str3) {
        checkPkg(str);
        if (!validId(str2) || !validId(str3) || str2.equals(str3)) {
            throw new IllegalArgumentException("bad switch " + str2 + "->" + str3);
        }
        return assign("PKG", str) + assign("FROM", str2) + assign("TO", str3) + "CE=\"/data/user/0/$PKG\"; DE=\"/data/user_de/0/$PKG\"\nEXT=\"/data/media/0/Android/data/$PKG\"; MEDIA=\"/data/media/0/Android/media/$PKG\"\nCE_FROM=\"/data/user/0/.crane.$PKG.$FROM\"; CE_TO=\"/data/user/0/.crane.$PKG.$TO\"\nDE_FROM=\"/data/user_de/0/.crane.$PKG.$FROM\"; DE_TO=\"/data/user_de/0/.crane.$PKG.$TO\"\nEXT_FROM=\"/data/media/0/Android/data/.crane.$PKG.$FROM\"; EXT_TO=\"/data/media/0/Android/data/.crane.$PKG.$TO\"\nMEDIA_FROM=\"/data/media/0/Android/media/.crane.$PKG.$FROM\"; MEDIA_TO=\"/data/media/0/Android/media/.crane.$PKG.$TO\"\nJOURNAL=\"/data/local/tmp/wardherecrane-$PKG.journal\"\nLOCK=/data/local/tmp/wardherecrane.lock\nmkdir \"$LOCK\" 2>/dev/null || { echo 'FAIL: another Crane operation is running (lock exists)'; exit 2; }\nlog(){ echo \"$(date +%s) $1\" >> \"$JOURNAL\"; }\nM1=0; M2=0; M3=0; M4=0; N1=0; N2=0; N3=0; N4=0; C1=0; C2=0\nrollback(){\n [ \"$N4\" = 1 ] && [ -e \"$MEDIA\" ] && mv \"$MEDIA\" \"$MEDIA_TO\" 2>/dev/null; [ \"$M4\" = 1 ] && [ -e \"$MEDIA_FROM\" ] && mv \"$MEDIA_FROM\" \"$MEDIA\" 2>/dev/null\n [ \"$N3\" = 1 ] && [ -e \"$EXT\" ] && mv \"$EXT\" \"$EXT_TO\" 2>/dev/null; [ \"$M3\" = 1 ] && [ -e \"$EXT_FROM\" ] && mv \"$EXT_FROM\" \"$EXT\" 2>/dev/null\n [ \"$N2\" = 1 ] && [ -e \"$DE\" ] && mv \"$DE\" \"$DE_TO\" 2>/dev/null; [ \"$C2\" = 1 ] && rm -rf \"$DE\" 2>/dev/null; [ \"$M2\" = 1 ] && [ -e \"$DE_FROM\" ] && mv \"$DE_FROM\" \"$DE\" 2>/dev/null\n [ \"$N1\" = 1 ] && [ -e \"$CE\" ] && mv \"$CE\" \"$CE_TO\" 2>/dev/null; [ \"$C1\" = 1 ] && rm -rf \"$CE\" 2>/dev/null; [ \"$M1\" = 1 ] && [ -e \"$CE_FROM\" ] && mv \"$CE_FROM\" \"$CE\" 2>/dev/null\n}\nfail(){ echo \"FAIL: $1\"; log \"FAIL: $1\"; rollback; echo \"ROLLBACK_DONE active stays $FROM\"; rm -rf \"$LOCK\"; exit 1; }\necho \"=== CranePlus switch $PKG $FROM->$TO $(date) ===\" > \"$JOURNAL\"\nif [ ! -d \"$CE\" ] && [ -d \"/data/data/$PKG\" ]; then CE=\"/data/data/$PKG\"; CE_FROM=\"/data/data/.crane.$PKG.$FROM\"; CE_TO=\"/data/data/.crane.$PKG.$TO\"; fi\n[ -d \"$CE\" ] || fail \"CE data dir missing - launch the app once, then retry\"\ncount_files(){ if [ -e \"$1\" ]; then find \"$1\" \\( -type f -o -type l \\) 2>/dev/null | wc -l; else echo 0; fi; }\nrepair_from(){ area=$1; live=$2; stored=$3; [ -e \"$stored\" ] || return 0;\n sn=$(count_files \"$stored\" | tr -d ' '); ln=$(count_files \"$live\" | tr -d ' ')\n echo \"REPAIR_CHECK stored $FROM $area files=$sn live_files=$ln\"; log \"REPAIR_CHECK $area stored=$sn live=$ln\";\n if [ \"$sn\" = 0 ]; then rm -rf \"$stored\"; echo \"REPAIR removed empty stored $FROM $area\";\n elif [ ! -e \"$live\" ] || [ \"$ln\" = 0 ]; then ts=$(date +%Y%m%d-%H%M%S); [ -e \"$live\" ] && { mv \"$live\" \"$live.empty-$ts\" || fail \"repair move empty live $area\"; }; mv \"$stored\" \"$live\" || fail \"repair restore $area\"; echo \"REPAIR_RESTORED $area\";\n else orphan=\"$stored.orphan-$(date +%Y%m%d-%H%M%S)\"; mv \"$stored\" \"$orphan\" || fail \"repair orphan $area\"; echo \"REPAIR_ORPHAN $area preserved at $orphan\"; fi;\n [ -e \"$stored\" ] && fail \"stored $FROM $area still exists after repair\"; return 0; }\nrepair_from CE \"$CE\" \"$CE_FROM\"\nrepair_from DE \"$DE\" \"$DE_FROM\"\nrepair_from EXT \"$EXT\" \"$EXT_FROM\"\nrepair_from MEDIA \"$MEDIA\" \"$MEDIA_FROM\"\nset -- $(stat -c '%u %g %a' \"$CE\"); UIDV=$1; GIDV=$2; MODEV=$3\nCTXV=$(ls -Zd \"$CE\" 2>/dev/null | awk '{print $1}'); DECTX=$(ls -Zd \"$DE\" 2>/dev/null | awk '{print $1}')\nEXTCTX=$(ls -Zd \"$EXT\" 2>/dev/null | awk '{print $1}'); MEDIACTX=$(ls -Zd \"$MEDIA\" 2>/dev/null | awk '{print $1}')\n[ -n \"$UIDV\" ] && [ \"$UIDV\" != 0 ] || fail \"bad owner uid=$UIDV\"\nam force-stop \"$PKG\"\ni=0; while pidof \"$PKG\" >/dev/null 2>&1 && [ $i -lt 30 ]; do sleep 0.1; i=$((i+1)); done\nPIDS=$(pidof \"$PKG\" 2>/dev/null); [ -n \"$PIDS\" ] && { kill -9 $PIDS 2>/dev/null; sleep 0.3; }\nmv1(){ if [ -e \"$1\" ]; then mv \"$1\" \"$2\" || fail \"move $3 current->stored $FROM\"; eval \"$4=1\"; fi; }\nmv1 \"$CE\" \"$CE_FROM\" CE M1\nmv1 \"$DE\" \"$DE_FROM\" DE M2\nmv1 \"$EXT\" \"$EXT_FROM\" EXT M3\nmv1 \"$MEDIA\" \"$MEDIA_FROM\" MEDIA M4\nskeleton(){ mkdir \"$1\" || fail \"create $3 skeleton\"; for d in cache code_cache files shared_prefs databases no_backup; do mkdir \"$1/$d\"; done; chown $UIDV:$GIDV \"$1\" \"$1/cache\" \"$1/code_cache\" \"$1/files\" \"$1/shared_prefs\" \"$1/databases\" \"$1/no_backup\"; chmod $MODEV \"$1\"; chmod 700 \"$1/cache\" \"$1/code_cache\" \"$1/files\" \"$1/shared_prefs\" \"$1/databases\" \"$1/no_backup\"; restorecon \"$1\" 2>/dev/null; [ -n \"$2\" ] && chcon \"$2\" \"$1\" \"$1/cache\" \"$1/code_cache\" \"$1/files\" \"$1/shared_prefs\" \"$1/databases\" \"$1/no_backup\" 2>/dev/null; eval \"$4=1\"; }\nmv2(){ if [ -e \"$2\" ]; then mv \"$2\" \"$1\" || fail \"move $3 stored $TO->live\"; eval \"$4=1\"; fi; }\nif [ -e \"$CE_TO\" ]; then mv2 \"$CE\" \"$CE_TO\" CE N1; else skeleton \"$CE\" \"$CTXV\" CE C1; fi\nif [ -e \"$DE_TO\" ]; then mv2 \"$DE\" \"$DE_TO\" DE N2; else skeleton \"$DE\" \"$DECTX\" DE C2; fi\nmv2 \"$EXT\" \"$EXT_TO\" EXT N3\nmv2 \"$MEDIA\" \"$MEDIA_TO\" MEDIA N4\nfor base in \"$CE\" \"$DE\"; do [ -d \"$base\" ] || mkdir \"$base\"; for d in cache code_cache files shared_prefs databases no_backup; do [ -d \"$base/$d\" ] || mkdir \"$base/$d\"; chown $UIDV:$GIDV \"$base/$d\" 2>/dev/null; chmod 700 \"$base/$d\" 2>/dev/null; done; chown $UIDV:$GIDV \"$base\" 2>/dev/null; chmod $MODEV \"$base\" 2>/dev/null; done\n[ -n \"$CTXV\" ] && chcon \"$CTXV\" \"$CE\" \"$CE/cache\" \"$CE/code_cache\" \"$CE/files\" \"$CE/shared_prefs\" \"$CE/databases\" \"$CE/no_backup\" 2>/dev/null\n[ -n \"$DECTX\" ] && chcon \"$DECTX\" \"$DE\" \"$DE/cache\" \"$DE/code_cache\" \"$DE/files\" \"$DE/shared_prefs\" \"$DE/databases\" \"$DE/no_backup\" 2>/dev/null\nmkext(){ if [ ! -d \"$1\" ]; then mkdir \"$1\" 2>/dev/null && { mkdir \"$1/files\" \"$1/cache\" 2>/dev/null; chown $UIDV:1078 \"$1\" \"$1/files\" \"$1/cache\" 2>/dev/null; chmod 2770 \"$1\" \"$1/files\" \"$1/cache\" 2>/dev/null; restorecon \"$1\" 2>/dev/null; [ -n \"$2\" ] && chcon \"$2\" \"$1\" \"$1/files\" \"$1/cache\" 2>/dev/null; }; fi; }\nmkext \"$EXT\" \"$EXTCTX\"\nmkext \"$MEDIA\" \"$MEDIACTX\"\nls -ldZ \"$CE\" \"$CE/cache\" \"$DE\" \"$EXT\" >> \"$JOURNAL\" 2>&1\n[ -d \"$CE\" ] || fail \"verify CE missing after swap\"\nNEWUID=$(stat -c %u \"$CE\"); [ \"$NEWUID\" = \"$UIDV\" ] || fail \"verify CE owner $NEWUID != $UIDV\"\nlog \"SWITCH_OK $PKG now container $TO\"\nrm -rf \"$LOCK\"\necho SWITCH_OK\n";
    }
}
