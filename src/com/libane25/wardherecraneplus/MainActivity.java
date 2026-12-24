package com.libane25.wardherecraneplus;
import android.app.*;import android.content.*;import android.content.pm.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;import android.provider.Settings;import android.text.Editable;import android.text.TextWatcher;
import android.util.Base64;import android.view.*;import android.widget.*;
import java.io.*;import java.util.*;
import org.json.*;
/**
 * CranePlus manager v0.2.0: pick ANY user app, containers A/B/+create,
 * switch, sync LSPosed separation config (multi-app), launch.
 * Suite-compatible: same crane.xml entries (active_/default_/containers_
 * <pkg>), same .crane.<pkg>.<id> sibling dirs, same lock/journal as Suite
 * Crane, so Suite and CranePlus see identical container state per app.
 * Uber and associated apps blocked. BankID and Swish explicitly allowed. Vector scope: user ticks selected app.
 * All root scripts go via stdin with quoted validated values (SwitchScript).
 */
public class MainActivity extends Activity{
 static class Cont{String id,name,icon;boolean locked;}
 static class AppInfo{String pkg,label;}
 TextView status,log,selLabel,instr;LinearLayout rows,appRows;EditText search;
 String lastLog="",active="A",def="A",cfg="";
 String selPkg="",selName="Select an app";
 List<Cont> conts=new ArrayList<Cont>();
 List<AppInfo> apps=new ArrayList<AppInfo>();
 boolean busy=false;
 int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
 GradientDrawable bg(int c,int r){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));return g;}
 Button btn(String t,int c){Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setTextSize(15);
  b.setTextColor(c==0xFF2EE6A8?0xFF06231C:0xFFFFF8E7);b.setBackground(bg(c,16));b.setPadding(dp(12),dp(12),dp(12),dp(12));
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(5),0,dp(5));b.setLayoutParams(p);return b;}
 TextView tv(String t,int s,int c){TextView v=new TextView(this);v.setText(t);v.setTextSize(s);v.setTextColor(c);v.setPadding(0,dp(4),0,dp(4));return v;}
 protected void onCreate(Bundle b){super.onCreate(b);
  SharedPreferences sp=getSharedPreferences("craneplus",MODE_PRIVATE);
  String saved=sp.getString("sel_pkg","");
  if(SwitchScript.validPkg(saved)){selPkg=saved;selName=sp.getString("sel_name",saved);}
  ScrollView sv=new ScrollView(this);sv.setBackgroundColor(0xFF0B1220);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(40),dp(16),dp(24));sv.addView(root);
  root.addView(tv("🏗 CranePlus",22,0xFFFFF8E7));
  root.addView(tv("Any app: containers + keystore/accounts separated per container.\nPick app → tap container to switch + launch.",13,0xFFB8C4D8));
  root.addView(tv("📱 Select app",14,0xFFFFF8E7));
  search=new EditText(this);search.setHint("Search apps…");search.setSingleLine(true);
  search.setTextColor(0xFFFFF8E7);search.setHintTextColor(0xFF8FA3BF);
  search.setBackground(bg(0xFF13203A,14));search.setPadding(dp(12),dp(10),dp(12),dp(10));
  root.addView(search);
  ScrollView appScroll=new ScrollView(this);appScroll.setBackground(bg(0xFF0E1830,16));
  LinearLayout.LayoutParams asp=new LinearLayout.LayoutParams(-1,dp(240));
  asp.setMargins(0,dp(6),0,dp(6));appScroll.setLayoutParams(asp);
  appRows=new LinearLayout(this);appRows.setOrientation(1);appRows.setPadding(dp(8),dp(4),dp(8),dp(4));
  appScroll.addView(appRows);root.addView(appScroll);
  // app list scrolls on its own, not the whole page
  appScroll.setOnTouchListener(new View.OnTouchListener(){
   public boolean onTouch(View v,MotionEvent e){
    v.getParent().requestDisallowInterceptTouchEvent(true);return false;}});
  selLabel=tv("",16,0xFF2EE6A8);root.addView(selLabel);
  LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackground(bg(0xFF13203A,16));
  card.setPadding(dp(14),dp(10),dp(14),dp(10));
  LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,dp(6),0,dp(10));card.setLayoutParams(cp);
  status=tv("Checking…",15,0xFF2EE6A8);status.setLineSpacing(dp(3),1f);card.addView(status);root.addView(card);
  root.addView(tv("Containers",14,0xFFFFF8E7));
  rows=new LinearLayout(this);rows.setOrientation(1);root.addView(rows);
  Button create=btn("＋ Create container",0xFF1B2A44);root.addView(create);
  Button sync=btn("▶ Sync + Launch current",0xFF2EE6A8);root.addView(sync);
  Button refresh=btn("↻ Refresh",0xFF1B2A44);root.addView(refresh);
  Button disable=btn("⏸ Disable separation for this app",0xFF3A2A1B);root.addView(disable);
  Button diag=btn("📋 Copy diagnostic",0xFF1B2A44);root.addView(diag);
  instr=tv("",13,0xFFB8C4D8);root.addView(instr);
  log=tv("",12,0xFF8FA3BF);root.addView(log);
  setContentView(sv);
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){showApps(s.toString());}
   public void afterTextChanged(Editable s){}});
  create.setOnClickListener(new View.OnClickListener(){public void onClick(View v){createDialog();}});
  sync.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(!busy)syncLaunch(active);}});
  refresh.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(!busy)refresh();}});
  disable.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
   if(busy)return;busy=true;final String pkg=selPkg;
   String rest=cfgWithout(pkg);
   bg(SwitchScript.disableScript(pkg,rest),new Done(){public void run(String out){
    busy=false;cfg=rest;showStatus();
    log.setText("Separation disabled for "+selName+". App force-stopped.");}});}});
  diag.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
   String c=Settings.Global.getString(getContentResolver(),"wardherecraneplus_cfg_v1");
   StringBuilder sb=new StringBuilder("WardhereCranePlus v0.2.0-test\napp="+selPkg
    +" active="+active+" legacy/default="+def
    +"\ncfg="+(c==null?"(not synced)":c)+"\ncontainers=");
   for(Cont x:conts)sb.append(x.id).append('(').append(x.name).append(") ");
   sb.append('\n').append(lastLog);
   ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("diag",sb.toString()));
   Toast.makeText(MainActivity.this,"Diagnostic copied",0).show();}});
  loadApps();refresh();
 }
 // ---------- app selection ----------
 void loadApps(){
  new Thread(new Runnable(){public void run(){
   final List<AppInfo> out=new ArrayList<AppInfo>();
   try{PackageManager pm=getPackageManager();
    for(ApplicationInfo ai:pm.getInstalledApplications(0)){
     boolean system=(ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
     boolean updated=(ai.flags&ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0;
     if(system&&!updated)continue;
     if(SwitchScript.isBlocked(ai.packageName))continue;
     if(pm.getLaunchIntentForPackage(ai.packageName)==null)continue;
     AppInfo a=new AppInfo();a.pkg=ai.packageName;
     CharSequence l=pm.getApplicationLabel(ai);a.label=l==null?ai.packageName:l.toString();
     out.add(a);}
    Collections.sort(out,new Comparator<AppInfo>(){
     public int compare(AppInfo x,AppInfo y){
      return x.label.compareToIgnoreCase(y.label);}});
   }catch(Exception ignored){}
   runOnUiThread(new Runnable(){public void run(){
    apps=out;
    boolean selectedFound=false;
    for(AppInfo a:apps)if(a.pkg.equals(selPkg)){selName=a.label;selectedFound=true;}
    if(!selectedFound && !apps.isEmpty()){selPkg=apps.get(0).pkg;selName=apps.get(0).label;
     getSharedPreferences("craneplus",MODE_PRIVATE).edit().putString("sel_pkg",selPkg).putString("sel_name",selName).apply();}
    showApps(search.getText().toString());showSel();}});}}).start();}
 void showApps(String q){
  if(appRows==null)return;appRows.removeAllViews();
  String needle=q==null?"":q.trim().toLowerCase(Locale.ROOT);
  int shown=0;
  for(final AppInfo a:apps){
   if(needle.length()>0&&!a.label.toLowerCase(Locale.ROOT).contains(needle)
      &&!a.pkg.toLowerCase(Locale.ROOT).contains(needle))continue;
   boolean sel=a.pkg.equals(selPkg);
   Button b=btn((sel?"✓ ":"")+a.label+"\n"+a.pkg,sel?0xFF2EE6A8:0xFF1B2A44);
   b.setTextSize(13);b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
   b.setPadding(dp(10),dp(6),dp(10),dp(6));
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
   p.setMargins(0,dp(3),0,dp(3));b.setLayoutParams(p);
   b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
    if(busy||a.pkg.equals(selPkg))return;
    selPkg=a.pkg;selName=a.label;
    getSharedPreferences("craneplus",MODE_PRIVATE).edit()
     .putString("sel_pkg",selPkg).putString("sel_name",selName).apply();
    showApps(search.getText().toString());showSel();refresh();}});
   appRows.addView(b);
   if(++shown>=200)break;}
  if(shown==0)appRows.addView(tv("No apps found",13,0xFF8FA3BF));}
 void showSel(){
  selLabel.setText("Selected: "+selName+"  ("+selPkg+")");
  instr.setText("Vector → enable WardhereCranePlus → tick "+selName+" ONLY (scope)."
   +"\nA/default = original keys/login. Other containers = own keys, no A accounts, fresh login expected."
   +"\nBackup ALL containers in Suite first. Switching here updates Suite too (same containers)."
   +"\nUber and associated apps are blocked. BankID and Swish are explicitly allowed.");}
 // ---------- multi-app cfg ----------
 String cfgEntry(String pkg){ // "active|legacy" for pkg or null
  if(cfg==null||cfg.length()==0)return null;
  for(String e:cfg.split(";")){String[] p=e.split("\\|",-1);
   if(p.length>=3&&p[0].equals(pkg))return p[1]+"|"+p[2];}
  return null;}
 String cfgWithout(String pkg){
  StringBuilder sb=new StringBuilder();
  if(cfg!=null)for(String e:cfg.split(";")){
   if(e.length()==0)continue;String[] p=e.split("\\|",-1);
   if(p.length>=3&&p[0].equals(pkg))continue;
   if(sb.length()>0)sb.append(';');sb.append(e);}
  return sb.toString();}
 String cfgWith(String pkg,String act,String legacy){
  String rest=cfgWithout(pkg);
  return (rest.length()>0?rest+";":"")+pkg+"|"+act+"|"+legacy;}
 // ---------- engine ----------
 interface Done{void run(String out);}
 void bg(final String script,final Done done){
  new Thread(new Runnable(){public void run(){final String out=sh(script);lastLog=out;
   runOnUiThread(new Runnable(){public void run(){done.run(out);}});}}).start();}
 // Script via STDIN: no su -c, no outer shell quoting layer to inject through.
 String sh(String script){
  try{final Process p=new ProcessBuilder("su","--mount-master").redirectErrorStream(true).start();
   final StringBuilder sb=new StringBuilder();
   Thread reader=new Thread(new Runnable(){public void run(){
    try{BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream(),"UTF-8"));String l;
     while((l=r.readLine())!=null)sb.append(l).append('\n');}catch(Exception ignored){}}});
   reader.start();
   OutputStream os=p.getOutputStream();os.write(script.getBytes("UTF-8"));os.flush();os.close();
   p.waitFor();reader.join(3000);return sb.toString();}
  catch(Exception e){return "ERROR "+e;}}
 void refresh(){busy=true;status.setText("Checking…");
  final String pkg=selPkg;
  bg(SwitchScript.readPrefsScript(),new Done(){public void run(String out){
   busy=false;
   if(!pkg.equals(selPkg))return; // selection changed meanwhile
   parseConfig(out,pkg);
   cfg=Settings.Global.getString(getContentResolver(),"wardherecraneplus_cfg_v1");
   if(cfg==null)cfg="";
   showStatus();showRows();}});}
 void parseConfig(String out,String pkg){
  int end=out.indexOf("__PREFS_END__");String xml=end>=0?out.substring(0,end):out;
  String a=SwitchScript.pickPref(xml,"active_"+pkg);
  String d=SwitchScript.pickPref(xml,"default_"+pkg);
  active=SwitchScript.validId(a)?a:"A";def=SwitchScript.validId(d)?d:"A";
  conts=new ArrayList<Cont>();
  String raw=SwitchScript.pickPref(xml,"containers_"+pkg);
  if(raw!=null){try{JSONArray arr=new JSONArray(raw);
   for(int i=0;i<arr.length();i++){JSONObject o=arr.getJSONObject(i);Cont c=new Cont();
    c.id=o.optString("id");c.name=o.optString("name",c.id);c.icon=o.optString("icon","");
    c.locked=o.optBoolean("locked",false);
    if(SwitchScript.validId(c.id)&&find(c.id)==null)conts.add(c);}
  }catch(Exception ignored){}}
  if(find("A")==null)conts.add(0,mk("A","A","🏠"));
  if(find("B")==null)conts.add(Math.min(1,conts.size()),mk("B","B","💼"));
  if(find(active)==null)conts.add(mk(active,active,"📦"));
  if(find(def)==null)def="A";
 }
 Cont mk(String id,String name,String icon){Cont c=new Cont();c.id=id;c.name=name;c.icon=icon;return c;}
 Cont find(String id){for(Cont c:conts)if(c.id.equals(id))return c;return null;}
 void showStatus(){
  boolean orig=active.equals(def);
  boolean synced=(active+"|"+def).equals(cfgEntry(selPkg));
  Cont a=find(active);
  status.setText(selName+" container:  "+(a==null?active:a.icon+" "+a.name)+(orig?"  (original)":"  (separate)")
   +"\nLegacy/default:  "+def
   +"\nKeys/accounts:  "+(orig?"original":"separate for "+active)
   +"\nSync:  "+(synced?"✓ synced":"not synced — tap container or Sync"));}
 void showRows(){rows.removeAllViews();
  for(final Cont c:conts){
   boolean isActive=c.id.equals(active);
   Button b=btn((c.icon==null||c.icon.length()==0?"📦":c.icon)+"  "+c.name
     +(c.name.equals(c.id)?"":"  ("+c.id+")")
     +(isActive?"   ● ACTIVE — tap to launch":"   tap to switch + launch"),
     isActive?0xFF2EE6A8:0xFF1B2A44);
   b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
   b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
    if(busy)return;
    if(c.id.equals(active))syncLaunch(c.id);else switchTo(c.id);}});
   rows.addView(b);}}
 void syncLaunch(final String id){busy=true;final String pkg=selPkg;
  log.setText("Syncing "+selName+" container "+id+"…");
  final String full=cfgWith(pkg,id,def);
  bg(SwitchScript.syncScript(pkg,id,def,true,full),new Done(){public void run(String out){
   busy=false;cfg=full;showStatus();
   log.setText(out.contains("SYNCED")?"Synced ✓ Launching "+selName+" in container "+id+"."
     :"Sync failed — copy diagnostic.");}});}
 void switchTo(final String to){busy=true;final String from=active;final String pkg=selPkg;
  log.setText("Switching "+selName+" "+from+" → "+to+"…");
  bg(SwitchScript.switchScript(pkg,from,to),new Done(){public void run(String out){
   if(!out.contains("SWITCH_OK")){busy=false;showStatus();showRows();
    log.setText("Switch FAILED, still container "+from+". Copy diagnostic.");return;}
   active=to;
   writePrefs(pkg,new Done(){public void run(String wout){
    boolean prefsOk=wout.contains("PREFS_OK");
    final String full=cfgWith(pkg,to,def);
    bg(SwitchScript.syncScript(pkg,to,def,true,full),new Done(){public void run(String sout){
     busy=false;cfg=full;showStatus();showRows();
     log.setText(selName+" container "+to+" active ✓ Launching."
       +(prefsOk?"":"\n⚠ Suite prefs write failed — Suite may show old container. Copy diagnostic."));}});}});}});}
 void createDialog(){
  if(busy)return;final String pkg=selPkg;
  final EditText input=new EditText(this);input.setHint("Name, e.g. Work");
  input.setSingleLine(true);
  new AlertDialog.Builder(this).setTitle("Create container — "+selName)
   .setMessage("Fresh container: own data, own keys, no A accounts.\nTap it after creating to switch + launch.")
   .setView(input)
   .setPositiveButton("Create",new DialogInterface.OnClickListener(){
    public void onClick(DialogInterface d,int w){
     String name=SwitchScript.sanitizeName(input.getText().toString());
     Cont c=mk("c"+System.currentTimeMillis(),name,"📦");conts.add(c);
     busy=true;log.setText("Creating container "+name+"…");
     writePrefs(pkg,new Done(){public void run(String out){busy=false;showStatus();showRows();
      log.setText(out.contains("PREFS_OK")
       ?"Created ✓ Tap "+name+" to switch + launch (fresh login)."
       :"Create failed — copy diagnostic.");}});}})
   .setNegativeButton("Cancel",null).show();}
 // Persist containers/active/default into Suite crane.xml (base64 write,
 // Suite force-stopped first so its prefs cache cannot overwrite).
 void writePrefs(final String pkg,final Done done){
  bg(SwitchScript.readPrefsScript(),new Done(){public void run(String out){
   int end=out.indexOf("__PREFS_END__");String xml=end>=0?out.substring(0,end):"";
   try{JSONArray arr=new JSONArray();
    for(Cont c:conts){JSONObject o=new JSONObject();
     o.put("id",c.id);o.put("name",c.name);o.put("locked",c.locked);
     o.put("icon",c.icon==null?"":c.icon);arr.put(o);}
    xml=SwitchScript.setPref(xml,"containers_"+pkg,arr.toString());
    xml=SwitchScript.setPref(xml,"active_"+pkg,active);
    xml=SwitchScript.setPref(xml,"default_"+pkg,def);
   }catch(Exception e){done.run("ERROR "+e);return;}
   String b64=Base64.encodeToString(xml.getBytes(java.nio.charset.Charset.forName("UTF-8")),Base64.NO_WRAP);
   bg(SwitchScript.writePrefsScript(b64),done);}});}
}
