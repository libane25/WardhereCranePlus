package com.libane25.wardherecraneplus;
import java.util.regex.*;
/**
 * Pure-Java (host-testable) script builders + Suite prefs parsing.
 *
 * Shell-injection rules (v0.1.2):
 * - Scripts are fed to `su --mount-master` on STDIN, never `su -c "..."`,
 *   so no outer shell re-parses/quotes them.
 * - Every value that enters a script is a validated token (package/container
 *   id regex) AND single-quote escaped via shq(). User-typed container names
 *   never enter a script at all: they only go into crane.xml, which is
 *   written base64-encoded (alphabet [A-Za-z0-9+/=], nothing to inject).
 * - crane.xml is read whole and parsed in Java; no sed/grep pattern is built
 *   from config values.
 */
public final class SwitchScript {
    public static boolean validPkg(String pkg) {
        return pkg != null && pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
            && !isBlocked(pkg);
    }
    /** Explicit safety allowlist: these apps must never be excluded by Uber rules. */
    public static boolean isAllowed(String pkg) {
        return "com.bankid.bus".equals(pkg) || "com.swishapp".equals(pkg);
    }
    /** Block the Uber app family and known Uber-owned/associated consumer apps. */
    public static boolean isUberPackage(String pkg) {
        if (pkg == null) return false;
        return "com.ubercab".equals(pkg) || pkg.startsWith("com.ubercab.")
            || "com.uber".equals(pkg) || pkg.startsWith("com.uber.")
            || "com.postmates.android".equals(pkg);
    }
    public static boolean isBlocked(String pkg) {
        if (isAllowed(pkg)) return false;
        return isUberPackage(pkg)
            || "com.libane25.wardherecraneplus".equals(pkg)
            || "com.libane25.wardherecloner".equals(pkg) || "android".equals(pkg);
    }
    static void checkPkg(String pkg) {
        if (!validPkg(pkg)) throw new IllegalArgumentException("bad/blocked pkg " + pkg);
    }
    static void checkCfg(String cfg) {
        if (cfg == null || !cfg.matches("[A-Za-z0-9._|;-]+"))
            throw new IllegalArgumentException("bad cfg");
    }
    public static final String SUITE = "com.libane25.wardherecloner";
    public static final String PREFS =
        "/data/user/0/" + SUITE + "/shared_prefs/crane.xml";

    private SwitchScript() {}

    public static boolean validId(String id) {
        return id != null && id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,31}");
    }
    /** Single-quote a value for POSIX sh. Result includes the quotes. */
    public static String shq(String v) {
        if (v == null) v = "";
        return "'" + v.replace("'", "'\\''") + "'";
    }
    static String assign(String var, String value) {
        return var + "=" + shq(value) + "\n";
    }

    // ---------- Suite crane.xml parsing (Java side, no shell patterns) ----------
    public static String xmlUnescape(String s) {
        if (s == null) return null;
        return s.replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&amp;", "&");
    }
    public static String xmlEscape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
    /** Value of <string name="key">…</string>, or null. Key is a constant. */
    public static String pickPref(String xml, String key) {
        if (xml == null) return null;
        Matcher m = Pattern.compile(
            "<string name=\"" + Pattern.quote(key) + "\">([^<]*)</string>").matcher(xml);
        return m.find() ? xmlUnescape(m.group(1)).trim() : null;
    }
    /** Replace/insert one <string> entry, preserving every other entry. */
    public static String setPref(String xml, String key, String value) {
        String entry = "<string name=\"" + key + "\">" + xmlEscape(value) + "</string>";
        if (xml == null || xml.indexOf("<map") < 0)
            return "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    "
                 + entry + "\n</map>\n";
        Pattern p = Pattern.compile(
            "<string name=\"" + Pattern.quote(key) + "\">[^<]*</string>");
        Matcher m = p.matcher(xml);
        if (m.find()) return m.replaceFirst(Matcher.quoteReplacement(entry));
        int end = xml.lastIndexOf("</map>");
        if (end < 0) return xml + entry + "\n";
        return xml.substring(0, end) + "    " + entry + "\n" + xml.substring(end);
    }
    /** Container display name: letters/digits/space/-/_ only, max 24 chars. */
    public static String sanitizeName(String raw) {
        if (raw == null) return "Container";
        String s = raw.replaceAll("[^\\p{L}0-9 _-]", " ").replaceAll("\\s+", " ").trim();
        if (s.length() > 24) s = s.substring(0, 24).trim();
        return s.length() == 0 ? "Container" : s;
    }

    // ---------- scripts (stdin, quoted assignments only) ----------
    public static String readPrefsScript() {
        return assign("F", PREFS)
             + "cat \"$F\" 2>/dev/null\n"
             + "echo __PREFS_END__\n";
    }
    /** Write crane.xml from base64. Force-stops Suite first so its cached
     *  SharedPreferences cannot overwrite the edit when it next saves. */
    public static String writePrefsScript(String base64) {
        if (base64 == null || !base64.matches("[A-Za-z0-9+/=]+"))
            throw new IllegalArgumentException("bad base64");
        return assign("F", PREFS) + assign("SUITE", SUITE) + assign("B64", base64)
             + "am force-stop \"$SUITE\" 2>/dev/null\n"
             + "T=\"$F.plus-tmp\"\n"
             + "set -- $(stat -c '%u %g %a' \"$F\" 2>/dev/null); U=$1; G=$2; M=$3\n"
             + "if [ -z \"$U\" ]; then U=$(stat -c %u \"/data/user/0/$SUITE\"); G=$U; M=660; fi\n"
             + "printf %s \"$B64\" | base64 -d > \"$T\" || { echo PREFS_FAIL; exit 1; }\n"
             + "chown $U:$G \"$T\"; chmod $M \"$T\"; restorecon \"$T\" 2>/dev/null\n"
             + "mv \"$T\" \"$F\" && echo PREFS_OK || echo PREFS_FAIL\n";
    }
    /** fullCfg = whole multi-app config "pkg|active|legacy;pkg2|..." */
    public static String syncScript(String pkg, String active, String legacy,
                                    boolean launch, String fullCfg) {
        checkPkg(pkg); checkCfg(fullCfg);
        if (!validId(active) || !validId(legacy))
            throw new IllegalArgumentException("bad container id");
        if (!fullCfg.contains(pkg + "|" + active + "|" + legacy))
            throw new IllegalArgumentException("cfg missing entry");
        return assign("PKG", pkg) + assign("CFG", fullCfg)
             + "settings put global wardherecraneplus_cfg_v1 \"$CFG\"\n"
             + "am force-stop \"$PKG\"\n"
             + (launch ? "sleep 1\nmonkey -p \"$PKG\" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1\n" : "")
             + "echo SYNCED\n";
    }
    /** Remove one app: fullCfg = remaining entries, or "" to delete key. */
    public static String disableScript(String pkg, String fullCfg) {
        checkPkg(pkg);
        if (fullCfg == null || fullCfg.length() == 0)
            return assign("PKG", pkg)
             + "settings delete global wardherecraneplus_cfg_v1\n"
             + "am force-stop \"$PKG\"\n"
             + "echo DISABLED\n";
        checkCfg(fullCfg);
        return assign("PKG", pkg) + assign("CFG", fullCfg)
             + "settings put global wardherecraneplus_cfg_v1 \"$CFG\"\n"
             + "am force-stop \"$PKG\"\n"
             + "echo DISABLED\n";
    }

    /**
     * Container data switch, same engine rules as Suite Crane v0.5.5:
     * sibling rename CE/DE/EXT/MEDIA (.crane.<pkg>.<id>), shared lock +
     * journal, auto-repair of a stored copy of the ACTIVE container
     * (never deletes real data), skeleton creation with owner/mode/SELinux
     * context copied from the live dir, rollback on any failure.
     */
    public static String switchScript(String pkg, String from, String to) {
        checkPkg(pkg);
        if (!validId(from) || !validId(to) || from.equals(to))
            throw new IllegalArgumentException("bad switch " + from + "->" + to);
        return assign("PKG", pkg) + assign("FROM", from) + assign("TO", to)
        + "CE=\"/data/user/0/$PKG\"; DE=\"/data/user_de/0/$PKG\"\n"
        + "EXT=\"/data/media/0/Android/data/$PKG\"; MEDIA=\"/data/media/0/Android/media/$PKG\"\n"
        + "CE_FROM=\"/data/user/0/.crane.$PKG.$FROM\"; CE_TO=\"/data/user/0/.crane.$PKG.$TO\"\n"
        + "DE_FROM=\"/data/user_de/0/.crane.$PKG.$FROM\"; DE_TO=\"/data/user_de/0/.crane.$PKG.$TO\"\n"
        + "EXT_FROM=\"/data/media/0/Android/data/.crane.$PKG.$FROM\"; EXT_TO=\"/data/media/0/Android/data/.crane.$PKG.$TO\"\n"
        + "MEDIA_FROM=\"/data/media/0/Android/media/.crane.$PKG.$FROM\"; MEDIA_TO=\"/data/media/0/Android/media/.crane.$PKG.$TO\"\n"
        + "JOURNAL=\"/data/local/tmp/wardherecrane-$PKG.journal\"\n"
        + "LOCK=/data/local/tmp/wardherecrane.lock\n"
        + "mkdir \"$LOCK\" 2>/dev/null || { echo 'FAIL: another Crane operation is running (lock exists)'; exit 2; }\n"
        + "log(){ echo \"$(date +%s) $1\" >> \"$JOURNAL\"; }\n"
        + "M1=0; M2=0; M3=0; M4=0; N1=0; N2=0; N3=0; N4=0; C1=0; C2=0\n"
        + "rollback(){\n"
        + " [ \"$N4\" = 1 ] && [ -e \"$MEDIA\" ] && mv \"$MEDIA\" \"$MEDIA_TO\" 2>/dev/null; [ \"$M4\" = 1 ] && [ -e \"$MEDIA_FROM\" ] && mv \"$MEDIA_FROM\" \"$MEDIA\" 2>/dev/null\n"
        + " [ \"$N3\" = 1 ] && [ -e \"$EXT\" ] && mv \"$EXT\" \"$EXT_TO\" 2>/dev/null; [ \"$M3\" = 1 ] && [ -e \"$EXT_FROM\" ] && mv \"$EXT_FROM\" \"$EXT\" 2>/dev/null\n"
        + " [ \"$N2\" = 1 ] && [ -e \"$DE\" ] && mv \"$DE\" \"$DE_TO\" 2>/dev/null; [ \"$C2\" = 1 ] && rm -rf \"$DE\" 2>/dev/null; [ \"$M2\" = 1 ] && [ -e \"$DE_FROM\" ] && mv \"$DE_FROM\" \"$DE\" 2>/dev/null\n"
        + " [ \"$N1\" = 1 ] && [ -e \"$CE\" ] && mv \"$CE\" \"$CE_TO\" 2>/dev/null; [ \"$C1\" = 1 ] && rm -rf \"$CE\" 2>/dev/null; [ \"$M1\" = 1 ] && [ -e \"$CE_FROM\" ] && mv \"$CE_FROM\" \"$CE\" 2>/dev/null\n"
        + "}\n"
        + "fail(){ echo \"FAIL: $1\"; log \"FAIL: $1\"; rollback; echo \"ROLLBACK_DONE active stays $FROM\"; rm -rf \"$LOCK\"; exit 1; }\n"
        + "echo \"=== CranePlus switch $PKG $FROM->$TO $(date) ===\" > \"$JOURNAL\"\n"
        + "if [ ! -d \"$CE\" ] && [ -d \"/data/data/$PKG\" ]; then CE=\"/data/data/$PKG\"; CE_FROM=\"/data/data/.crane.$PKG.$FROM\"; CE_TO=\"/data/data/.crane.$PKG.$TO\"; fi\n"
        + "[ -d \"$CE\" ] || fail \"CE data dir missing - launch the app once, then retry\"\n"
        // auto-repair: stored copy of ACTIVE container also exists
        + "count_files(){ if [ -e \"$1\" ]; then find \"$1\" \\( -type f -o -type l \\) 2>/dev/null | wc -l; else echo 0; fi; }\n"
        + "repair_from(){ area=$1; live=$2; stored=$3; [ -e \"$stored\" ] || return 0;\n"
        + " sn=$(count_files \"$stored\" | tr -d ' '); ln=$(count_files \"$live\" | tr -d ' ')\n"
        + " echo \"REPAIR_CHECK stored $FROM $area files=$sn live_files=$ln\"; log \"REPAIR_CHECK $area stored=$sn live=$ln\";\n"
        + " if [ \"$sn\" = 0 ]; then rm -rf \"$stored\"; echo \"REPAIR removed empty stored $FROM $area\";\n"
        + " elif [ ! -e \"$live\" ] || [ \"$ln\" = 0 ]; then ts=$(date +%Y%m%d-%H%M%S); [ -e \"$live\" ] && { mv \"$live\" \"$live.empty-$ts\" || fail \"repair move empty live $area\"; }; mv \"$stored\" \"$live\" || fail \"repair restore $area\"; echo \"REPAIR_RESTORED $area\";\n"
        + " else orphan=\"$stored.orphan-$(date +%Y%m%d-%H%M%S)\"; mv \"$stored\" \"$orphan\" || fail \"repair orphan $area\"; echo \"REPAIR_ORPHAN $area preserved at $orphan\"; fi;\n"
        + " [ -e \"$stored\" ] && fail \"stored $FROM $area still exists after repair\"; return 0; }\n"
        + "repair_from CE \"$CE\" \"$CE_FROM\"\n"
        + "repair_from DE \"$DE\" \"$DE_FROM\"\n"
        + "repair_from EXT \"$EXT\" \"$EXT_FROM\"\n"
        + "repair_from MEDIA \"$MEDIA\" \"$MEDIA_FROM\"\n"
        + "set -- $(stat -c '%u %g %a' \"$CE\"); UIDV=$1; GIDV=$2; MODEV=$3\n"
        + "CTXV=$(ls -Zd \"$CE\" 2>/dev/null | awk '{print $1}'); DECTX=$(ls -Zd \"$DE\" 2>/dev/null | awk '{print $1}')\n"
        + "EXTCTX=$(ls -Zd \"$EXT\" 2>/dev/null | awk '{print $1}'); MEDIACTX=$(ls -Zd \"$MEDIA\" 2>/dev/null | awk '{print $1}')\n"
        + "[ -n \"$UIDV\" ] && [ \"$UIDV\" != 0 ] || fail \"bad owner uid=$UIDV\"\n"
        + "am force-stop \"$PKG\"\n"
        + "i=0; while pidof \"$PKG\" >/dev/null 2>&1 && [ $i -lt 30 ]; do sleep 0.1; i=$((i+1)); done\n"
        + "PIDS=$(pidof \"$PKG\" 2>/dev/null); [ -n \"$PIDS\" ] && { kill -9 $PIDS 2>/dev/null; sleep 0.3; }\n"
        // phase 1: live -> stored FROM
        + "mv1(){ if [ -e \"$1\" ]; then mv \"$1\" \"$2\" || fail \"move $3 current->stored $FROM\"; eval \"$4=1\"; fi; }\n"
        + "mv1 \"$CE\" \"$CE_FROM\" CE M1\n"
        + "mv1 \"$DE\" \"$DE_FROM\" DE M2\n"
        + "mv1 \"$EXT\" \"$EXT_FROM\" EXT M3\n"
        + "mv1 \"$MEDIA\" \"$MEDIA_FROM\" MEDIA M4\n"
        // phase 2: stored TO -> live, or create skeleton (CE/DE)
        + "skeleton(){ mkdir \"$1\" || fail \"create $3 skeleton\"; for d in cache code_cache files shared_prefs databases no_backup; do mkdir \"$1/$d\"; done;"
        + " chown $UIDV:$GIDV \"$1\" \"$1/cache\" \"$1/code_cache\" \"$1/files\" \"$1/shared_prefs\" \"$1/databases\" \"$1/no_backup\";"
        + " chmod $MODEV \"$1\"; chmod 700 \"$1/cache\" \"$1/code_cache\" \"$1/files\" \"$1/shared_prefs\" \"$1/databases\" \"$1/no_backup\";"
        + " restorecon \"$1\" 2>/dev/null; [ -n \"$2\" ] && chcon \"$2\" \"$1\" \"$1/cache\" \"$1/code_cache\" \"$1/files\" \"$1/shared_prefs\" \"$1/databases\" \"$1/no_backup\" 2>/dev/null; eval \"$4=1\"; }\n"
        + "mv2(){ if [ -e \"$2\" ]; then mv \"$2\" \"$1\" || fail \"move $3 stored $TO->live\"; eval \"$4=1\"; fi; }\n"
        + "if [ -e \"$CE_TO\" ]; then mv2 \"$CE\" \"$CE_TO\" CE N1; else skeleton \"$CE\" \"$CTXV\" CE C1; fi\n"
        + "if [ -e \"$DE_TO\" ]; then mv2 \"$DE\" \"$DE_TO\" DE N2; else skeleton \"$DE\" \"$DECTX\" DE C2; fi\n"
        + "mv2 \"$EXT\" \"$EXT_TO\" EXT N3\n"
        + "mv2 \"$MEDIA\" \"$MEDIA_TO\" MEDIA N4\n"
        // skeleton repair for containers created broken by old builds
        + "for base in \"$CE\" \"$DE\"; do [ -d \"$base\" ] || mkdir \"$base\"; for d in cache code_cache files shared_prefs databases no_backup; do [ -d \"$base/$d\" ] || mkdir \"$base/$d\"; chown $UIDV:$GIDV \"$base/$d\" 2>/dev/null; chmod 700 \"$base/$d\" 2>/dev/null; done; chown $UIDV:$GIDV \"$base\" 2>/dev/null; chmod $MODEV \"$base\" 2>/dev/null; done\n"
        + "[ -n \"$CTXV\" ] && chcon \"$CTXV\" \"$CE\" \"$CE/cache\" \"$CE/code_cache\" \"$CE/files\" \"$CE/shared_prefs\" \"$CE/databases\" \"$CE/no_backup\" 2>/dev/null\n"
        + "[ -n \"$DECTX\" ] && chcon \"$DECTX\" \"$DE\" \"$DE/cache\" \"$DE/code_cache\" \"$DE/files\" \"$DE/shared_prefs\" \"$DE/databases\" \"$DE/no_backup\" 2>/dev/null\n"
        + "mkext(){ if [ ! -d \"$1\" ]; then mkdir \"$1\" 2>/dev/null && { mkdir \"$1/files\" \"$1/cache\" 2>/dev/null; chown $UIDV:1078 \"$1\" \"$1/files\" \"$1/cache\" 2>/dev/null; chmod 2770 \"$1\" \"$1/files\" \"$1/cache\" 2>/dev/null; restorecon \"$1\" 2>/dev/null; [ -n \"$2\" ] && chcon \"$2\" \"$1\" \"$1/files\" \"$1/cache\" 2>/dev/null; }; fi; }\n"
        + "mkext \"$EXT\" \"$EXTCTX\"\n"
        + "mkext \"$MEDIA\" \"$MEDIACTX\"\n"
        + "ls -ldZ \"$CE\" \"$CE/cache\" \"$DE\" \"$EXT\" >> \"$JOURNAL\" 2>&1\n"
        + "[ -d \"$CE\" ] || fail \"verify CE missing after swap\"\n"
        + "NEWUID=$(stat -c %u \"$CE\"); [ \"$NEWUID\" = \"$UIDV\" ] || fail \"verify CE owner $NEWUID != $UIDV\"\n"
        + "log \"SWITCH_OK $PKG now container $TO\"\n"
        + "rm -rf \"$LOCK\"\n"
        + "echo SWITCH_OK\n";
    }
}
