package cn.qingjian.book;
import android.app.*;
import android.app.job.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.widget.*;
import android.view.*;
import android.provider.Settings;
import android.database.Cursor;
import java.io.InputStream;
import java.util.*;
import org.json.*;
public class Main extends BookActivity{
 @Override void receiveIntent(){
  String action=getIntent().getAction();
  if(!TodayWidget.OPEN.equals(action)&&!QuickWidget.OUT.equals(action)&&!QuickWidget.IN.equals(action)){super.receiveIntent();return;}
  getIntent().setAction(Intent.ACTION_MAIN);
  Runnable open=()->{
   hideSoft();tab=0;editionPage=false;shotsPage=false;selecting=false;selected.clear();
   filter=query="";flow="all";limit=40;
   if(TodayWidget.OPEN.equals(action)){month=Calendar.getInstance();tab=0;addStep=0;return;}
   addStep=1;addType=QuickWidget.IN.equals(action)?"收入":"支出";
   addAmount="0";addCat=addNoteText="";addDate=Calendar.getInstance();
  };
  if(addStep==2&&(!"0".equals(addAmount)||!addNoteText.isEmpty())){
   new AlertDialog.Builder(this).setTitle("当前账单还没保存")
    .setNegativeButton("继续编辑",null).setPositiveButton("放弃并新建",(d,i)->{open.run();draw();}).show();
  }else open.run();
 }
 @Override void editionRow(LinearLayout card){
  settingsRow(card,"桌面小组件",v->QuickWidget.settings(this));
  addCardDivider(card);
  settingsRow(card,"将账单同步到电脑",v->openEdition());
 }
 @Override void updateSection(){
  space(col,16);txt("软件更新",17);
  if(db.syncEnabled()){updateCard();space(col,10);}
  githubUpdateCard();
 }
 void githubUpdateCard(){
  int cur=0;String curName="";
  try{PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);cur=pi.versionCode;curName=pi.versionName==null?"":pi.versionName;}catch(Exception ignored){}
  boolean active=ReleaseUpdates.auto(db);
  String readyVer=db.prefs.getString("ghReady","");
  boolean ready=!readyVer.isEmpty();
  boolean checking=ReleaseUpdates.running.get();
  LinearLayout card=layout(false);card.setPadding(dp(16),dp(15),dp(16),dp(15));card.setBackground(cardBg(20));elevate(card,1.5f);
  LinearLayout h=layout(true);fill(h,label("GitHub 更新",16,INK,true));
  h.setOnClickListener(v->ReleaseUpdates.panel(this));
  String badge=checking?"检查中":ready?"新版 "+readyVer+" 已就绪":active?"自动更新":"手动更新";
  TextView tag=label(badge,11,ready?WHITE:active?GREEN:MUTED,true);tag.setPadding(dp(10),dp(4),dp(10),dp(4));
  tag.setBackground(box(ready?GREEN:active?MINT:SUBTLE,99));h.addView(tag);card.addView(h);
  space(card,8);
  card.addView(num(label("当前版本 "+curName+"（"+cur+"）",13,SUB,false)));
  space(card,5);
  String statusMsg=checking?"正在检查或下载更新…":db.prefs.getString("ghStatus","无需登录，直接从 GitHub 下载更新。账单保留在本机。");
  TextView desc=label(statusMsg,12,MUTED,false);desc.setLineSpacing(dp(3),1f);card.addView(desc);
  space(card,12);
  LinearLayout btns=layout(true);
   TextView check=label(checking?"检查中…":"检查更新",14,checking?MUTED:INK,true);check.setGravity(Gravity.CENTER);check.setPadding(0,dp(12),0,dp(12));
   check.setBackground(checking?box(SUBTLE,13):pressFillBg(SUBTLE,0x180d6b5d,13));
   if(!checking){check.setOnClickListener(v->ReleaseUpdates.manual(this));pressable(check);}
   fill(btns,check);space(btns,8);
   TextView act=label(ready?"立即安装 "+readyVer:"更新设置",14,ready?WHITE:GREEN,true);act.setGravity(Gravity.CENTER);act.setPadding(0,dp(12),0,dp(12));
   act.setBackground(ready?pressFillBg(GREEN,0x30ffffff,13):pressFillBg(MINT,0x220d6b5d,13));
   act.setOnClickListener(v->{if(ready)ReleaseUpdates.install(this);else ReleaseUpdates.panel(this);});pressable(act);
   fill(btns,act);
  card.addView(btns);
  col.addView(card);
 }
 @Override boolean isEditionAction(String s){return s.startsWith("立即同步")||s.startsWith("扫码开启")||s.startsWith("恢复同步");}
 @Override boolean isDangerAction(String s){return s.startsWith("取消配对");}
 @Override String editionTitle(){return "电脑同步";}
 @Override String deletionWarning(boolean single){
  if(!db.syncEnabled())return super.deletionWarning(single);
  return single?"同步后也会从电脑移除。":"手机和电脑账本会一起删除，不可恢复。";
 }
 Sync.Watch watch;
 boolean pendingInstall;
 final SharedPreferences.OnSharedPreferenceChangeListener onChange=(prefs,name)->{
  if(("ghReady".equals(name)||"ghStatus".equals(name)||"update".equals(name)||"pcUpdateCheck".equals(name))&&db!=null&&db.visible&&!isDestroyed())
   runOnUiThread(()->{if(!isDestroyed()&&db.visible&&addStep==0&&tab==3&&!editionPage&&!shotsPage)draw();});
 };
 protected void onCreate(Bundle b){super.onCreate(b);db.periodic();ReleaseUpdates.schedule(db);}
 void watch(){
  // 电脑推送更新统一改为每 24 小时自动检查，不再维持前台常驻长轮询。
  if(watch!=null){watch.close();watch=null;}
 }
 protected void onStart(){
  super.onStart();TodayWidget.changed(this);QuickWidget.changed(this);db.prefs.registerOnSharedPreferenceChangeListener(onChange);watch();ReleaseUpdates.foreground(this);
  if(db.syncEnabled()&&System.currentTimeMillis()-db.prefs.getLong("pull",0)>120000)db.schedule();
 }
 protected void onStop(){if(watch!=null)watch.close();db.prefs.unregisterOnSharedPreferenceChangeListener(onChange);super.onStop();}
 protected void onResume(){
  super.onResume();
  if(PayReview.EDIT.equals(getIntent().getAction())&&getIntent().getData()!=null){
   String key=getIntent().getData().getLastPathSegment();getIntent().setAction(Intent.ACTION_MAIN).setData(null);
   if(key!=null&&key.matches("[a-f0-9-]{36}"))PayReview.edit(this,key);return;
  }
  if(getIntent().getBooleanExtra("ghInstall",false)){
   getIntent().removeExtra("ghInstall");ReleaseUpdates.install(this);return;
  }
  if(db.syncEnabled()&&getIntent().getBooleanExtra("installUpdate",false)){getIntent().removeExtra("installUpdate");installUpdate();}
  else if(db.syncEnabled()&&pendingInstall&&canInstall()){pendingInstall=false;installUpdate();}
 }
 // 离线扫码，首次连接后再激活
 boolean storePair(JSONObject p){
  try{
   String token=p.getString("token"),cert=p.getString("cert");JSONArray hs=p.getJSONArray("hosts");
   if(!token.matches("[a-f0-9]{64}")||hs.length()<1||hs.length()>8||cert.length()<100)throw new Exception();
   for(int i=0;i<hs.length();i++)if(!hs.getString(i).matches("\\d{1,3}(\\.\\d{1,3}){3}"))throw new Exception();
   Sync.factory(p);
   boolean onlyMesh=true;for(int i=0;i<hs.length();i++)if(!hs.getString(i).startsWith("100."))onlyMesh=false;
   p.put("meshOnly",onlyMesh);
   String old=db.prefs.getString("identity","");
   if(!old.isEmpty()&&!old.equals(cert))return false;
   db.prefs.edit().remove("pausedPair").putBoolean("devicePair",true).putString("identity",cert).putString("pair",p.toString()).putBoolean("meshOnly",onlyMesh).putBoolean("remote",true).putBoolean("unpaired",false).remove("msg").apply();
   db.periodic();
   return true;
  }catch(Exception e){return false;}
 }
 void scan(){
  if(checkSelfPermission("android.permission.CAMERA")!=0)requestPermissions(new String[]{"android.permission.CAMERA"},88);
  else startActivityForResult(new Intent(this,Scan.class),88);
 }
 public void onRequestPermissionsResult(int code,String[] perms,int[] result){
  super.onRequestPermissionsResult(code,perms,result);
  if(code==88&&result.length>0&&result[0]==0)scan();
  else if(code==88)say("请允许使用相机，或继续本机记账");
 }
 // ============ 我的 / 同步设置 ============
 @Override void editionSettings(){
  if(!db.syncEnabled()){
   boolean paused=db.prefs.contains("pausedPair");
   txt("开启后，会将手机里已有和新增的账单同步到你的电脑，也会取回电脑上的账单。修改和删除会在两端生效。",14);
   if(paused){
    button("恢复同步",v->{db.resumeSync();watch();send();});
    button("重新扫码配对",v->scan());
   }else{
    txt("在电脑上双击「手机扫码配对.cmd」，再用手机扫描二维码。",14);
    button("扫码开启同步",v->scan());
   }
   return;
  }
  boolean pending=db.prefs.getString("pair","").contains("\"invite\"");
  Switch enabled=new Switch(this);enabled.setText("自动同步账单");enabled.setTextSize(16);enabled.setTextColor(INK);
  enabled.setChecked(true);enabled.setMinHeight(dp(50));col.addView(enabled);
  enabled.setOnCheckedChangeListener((v,on)->{if(!on)pauseSync();});
  status=txt(busy?"正在连接电脑…":db.prefs.getString("msg",pending?"请在生成二维码后 24 小时内完成首次同步。":"账单先保存在手机，连接电脑后自动同步。"),14);
  {
   button("立即同步",v->send());
   button("登录内置 Tailscale（不在家时同步用）",v->login());
   button("扫码重新配对",v->scan());
   txt("上次同步  "+(db.prefs.getLong("pull",0)==0?"等待首次同步":fmt("M 月 d 日 HH:mm",new Date(db.prefs.getLong("pull",0)))),13);
   if(!db.prefs.getString("detailMsg","").isEmpty()){txt(db.prefs.getString("detailMsg",""),13);db.prefs.edit().remove("detailMsg").apply();}
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)button("允许新版推送提醒",v->requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},9));
   Switch sw=new Switch(this);sw.setText("允许后台任务使用移动网络");sw.setChecked(db.prefs.getBoolean("remote",true));col.addView(sw);
   sw.setOnCheckedChangeListener((v,on)->{db.prefs.edit().putBoolean("remote",on).apply();getSystemService(JobScheduler.class).cancel(71);getSystemService(JobScheduler.class).cancel(72);db.periodic();if(db.pending())db.schedule();});
   space(col,8);
   button("取消配对",v->{
    pauseSync();
    db.prefs.edit().remove("pausedPair").remove("pull").putBoolean("unpaired",true).apply();
   });
  }
 }
 void pauseSync(){
  db.pauseSync();pendingInstall=false;
  if(watch!=null){watch.close();watch=null;}
  if(db.meshUsed)new Thread(()->{try{Mesh.request(db,"",new JSONObject(),"stop","");}catch(Exception|LinkageError ignored){}}).start();
  home(3);
 }
 void updateCard(){
  int cur=0;String curName="";
  try{PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);cur=pi.versionCode;curName=pi.versionName==null?"":pi.versionName;}catch(Exception ignored){}
  JSONObject up=null;
  try{if(db.prefs.contains("update"))up=new JSONObject(db.prefs.getString("update",""));}catch(Exception ignored){}
  boolean ready=up!=null&&up.optInt("version")>cur;
  LinearLayout card=layout(false);card.setPadding(dp(16),dp(15),dp(16),dp(15));card.setBackground(cardBg(20));elevate(card,1.5f);
  LinearLayout h=layout(true);fill(h,label("电脑推送更新",16,INK,true));
  long checked=db.prefs.getLong("pcUpdateCheck",db.prefs.getLong("pull",0));
  boolean retryUpdate=!ready&&db.prefs.getBoolean("updateRetry",false);
  String badge=retryUpdate?"更新待重试":ready?"新版 "+up.optString("name")+" 已就绪":(checked>0?"已是最新":"等待电脑推送");
  TextView tag=label(badge,11,ready?WHITE:GREEN,true);tag.setPadding(dp(10),dp(4),dp(10),dp(4));tag.setBackground(box(ready?GREEN:MINT,99));h.addView(tag);card.addView(h);
  space(card,8);
  card.addView(num(label("当前版本 "+curName+"（"+cur+"）"+(checked>0?" · 上次检查 "+fmt("M/d HH:mm",new Date(checked)):""),13,SUB,false)));
  space(card,5);
  TextView desc=label(retryUpdate?"新版下载或校验未完成，不影响账单同步。点「检查更新」重试。":ready?"电脑已把新版推送到手机并下载校验完成，点「立即更新」即可安装，账单数据保留。":"每 24 小时自动检查一次电脑推送更新，手机校验后一键安装，也可随时手动检查。",12,MUTED,false);
  desc.setLineSpacing(dp(3),1f);card.addView(desc);
  space(card,12);
  LinearLayout btns=layout(true);
  TextView check=label("检查更新",14,INK,true);check.setGravity(Gravity.CENTER);check.setPadding(0,dp(12),0,dp(12));check.setBackground(pressFillBg(SUBTLE,0x180d6b5d,13));
  check.setOnClickListener(v->checkPcUpdate());pressable(check);
  fill(btns,check);space(btns,8);
  TextView install=label(retryUpdate?"等待下载":ready?"立即更新到 "+up.optString("name"):"已是最新",14,ready?WHITE:MUTED,true);install.setGravity(Gravity.CENTER);install.setPadding(0,dp(12),0,dp(12));install.setBackground(ready?pressFillBg(GREEN,0x30ffffff,13):box(SUBTLE,13));
  install.setOnClickListener(v->{if(ready)installUpdate();});if(ready)pressable(install);
  fill(btns,install);
  card.addView(btns);
  if(Build.VERSION.SDK_INT>=26&&!canInstall()){
   space(card,10);
   TextView perm=label("首次一键更新需允许「安装未知应用」，点此开启 ›",12,GREEN,true);
   perm.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+getPackageName()))));
   card.addView(perm);
  }
  col.addView(card);
 }
 boolean canInstall(){return Build.VERSION.SDK_INT<26||getPackageManager().canRequestPackageInstalls();}
 void installUpdate(){
  JSONObject up;
  try{up=new JSONObject(db.prefs.getString("update","{}"));}catch(Exception e){up=new JSONObject();}
  int cur=0;try{cur=getPackageManager().getPackageInfo(getPackageName(),0).versionCode;}catch(Exception ignored){}
  if(up.optInt("version")<=cur){db.prefs.edit().remove("update").apply();say("已经是最新版本");return;}
  try{
   if(!Inbox.verify(db,up)){
    db.prefs.edit().remove("update").apply();Inbox.apk(db).delete();
    say("更新包未通过校验，正在重新获取");send();return;
   }
   if(!canInstall()){
    pendingInstall=true;
    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+getPackageName())));
    say("请允许青简安装更新，返回后会自动继续");
    return;
   }
   Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(ApkProvider.uri(this),"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
   startActivity(i);
   say("请在系统弹窗点「更新」，账单会保留");
  }catch(Exception e){say("无法启动安装，请重试");}
 }
 void checkPcUpdate(){
  if(busy||!db.syncEnabled())return;
  busy=true;say("正在向电脑检查新版…");
  new Thread(()->{
   Sync.send(db,false,true);
   runOnUiThread(()->{
    busy=false;
    if(isDestroyed()||!db.visible||!db.syncEnabled())return;
    if(addStep==0&&tab==3)draw();
    int cur=0;try{cur=getPackageManager().getPackageInfo(getPackageName(),0).versionCode;}catch(Exception ignored){}
    JSONObject up=null;try{if(db.prefs.contains("update"))up=new JSONObject(db.prefs.getString("update",""));}catch(Exception ignored){}
    if(up!=null&&up.optInt("version")>cur)say("新版 "+up.optString("name")+" 已就绪");
    else if(db.prefs.getBoolean("updateRetry",false))say("更新包下载未完成，请稍后重试");
    else say("已是最新版本");
   });
  }).start();
 }
 void send(){
  if(busy||!db.syncEnabled())return;
  busy=true;draw();
  new Thread(()->{
   Sync.send(db,false);
   runOnUiThread(()->{
    busy=false;
    if(isDestroyed()||!db.visible||!db.syncEnabled())return;
    watch();
    if(addStep==0&&tab==3&&editionPage)draw();
   });
  }).start();
 }
 void autoSend(){
  if(!db.syncEnabled())return;
  new Thread(()->{Sync.send(db,true);runOnUiThread(()->{if(!isDestroyed()&&db.visible&&addStep==0)draw();});}).start();
 }
 void login(){
  if(busy||!db.syncEnabled())return;busy=true;status.setText("正在连接 Tailscale…");
  new Thread(()->{
   try{
     String url=Mesh.request(db,"",new JSONObject(),"login","");
    runOnUiThread(()->{
     busy=false;if(isDestroyed()||!db.syncEnabled()||!editionPage||tab!=3)return;
     if(url.startsWith("https://login.tailscale.com/")){
      try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){say("请安装浏览器");}
      status.setText("在浏览器用电脑所在网络的账号授权，然后返回青简点立即同步。");
     }else{db.prefs.edit().putBoolean("tailscaleReady",true).apply();status.setText("内置 Tailscale 已连接。请点立即同步。");}
    });
   }catch(Exception|LinkageError e){runOnUiThread(()->{busy=false;if(!db.syncEnabled()||!editionPage||tab!=3)return;status.setText("远程登录未完成，请检查手机联网后重试；同一 Wi-Fi 下可直接同步。");});}
  }).start();
 }
 // ============ 更新包 ============
 void exportUpdate(android.net.Uri dest){
  new Thread(()->{
   try{
    if(!Inbox.verify(db,new JSONObject(db.prefs.getString("update",""))))throw new java.io.IOException();
    try(java.io.InputStream in=new java.io.FileInputStream(Inbox.apk(db));java.io.OutputStream out=getContentResolver().openOutputStream(dest,"w")){Inbox.copy(in,out,64<<20);}
    runOnUiThread(()->say("已保存，请在我的文件中点击安装，保留旧版数据"));
   }catch(Exception e){runOnUiThread(()->say("保存失败，请重新同步"));}
  }).start();
 }
 protected void onActivityResult(int a,int b,Intent data){
  super.onActivityResult(a,b,data);if(a==ReleaseUpdates.PERMISSION){if(canInstall())ReleaseUpdates.install(this);else say("未允许安装，更新包已保留");return;}if(b!=RESULT_OK||data==null)return;
  if(a==5){exportUpdate(data.getData());return;}
  if(a!=88)return;
  try{
   JSONObject p=new JSONObject(data.getStringExtra("pair"));
   new AlertDialog.Builder(this).setTitle("与这台电脑同步？")
    .setMessage("请确认二维码来自你自己的电脑。开启后，两端会同步账单、修改和删除记录。\n\n"+p.getJSONArray("hosts").join("、").replace("\"",""))
    .setNegativeButton("取消",null)
    .setPositiveButton("确认配对",(dialog,which)->{
     if(!storePair(p)){say("配对信息异常，请重试");return;}
     openEdition();send();
    }).show();
  }catch(Exception e){say("配对信息异常，请重试");}
 }
}
