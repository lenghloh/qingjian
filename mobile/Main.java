package cn.qingjian.book;
import android.app.*;
import android.app.job.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.widget.*;
import android.view.*;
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
   hideSoft();tab=0;clearSubpages();clearSelection();
   filter=query="";flow="out";motionPage=false;limit=40;
   resetDraftState();
   if(TodayWidget.OPEN.equals(action)){month=Calendar.getInstance();tab=0;return;}
   addStep=1;addType=QuickWidget.IN.equals(action)?"收入":"支出";
   addDate=Calendar.getInstance();captureDraftBaseline();
  };
  if(hasModifiedDraft()){
   boolean toLedger=TodayWidget.OPEN.equals(action);
   Sheet choice=Sheet.message(this,"当前账单还没保存",toLedger?"切换页面将放弃正在编辑的内容。":"新建后将放弃正在编辑的内容。");
   choice.action("继续编辑",false,null);
   choice.action(toLedger?"放弃并查看":"放弃并新建",true,()->{open.run();draw();});
   choice.dialog.show();
  }else open.run();
 }
 @Override boolean supportsScanReview(){return true;}
 @Override boolean themedLauncher(){return true;}
 @Override void onThemeChanged(){AppTheme.syncLauncherIcon(this);TodayWidget.changed(this);QuickWidget.changed(this);}
 String syncStatus(){
  if(!db.syncEnabled())return db.prefs.contains("pausedPair")?"已暂停":"未配对";
  if(busy)return "连接中";
  if(db.issueCount()>0)return "待核对";
  if(db.prefs.getBoolean("syncFailed",false))return "待同步";
  if(db.prefs.getLong("pull",0)==0||db.prefs.getString("pair","").contains("\"invite\""))return "待首次同步";
  if(db.pending())return "待同步";
  return "已同步";
 }
 @Override void editionRow(LinearLayout card){
  settingsRowBadge(card,"电脑同步",syncStatus(),false,v->openEdition());
 }
 @Override void appearanceRows(LinearLayout card){
  addCardDivider(card);settingsRow(card,"桌面小组件",v->QuickWidget.settings(this));
 }
 @Override void updateSection(){
  space(col,6);txt("软件更新",17);
  githubUpdateCard();
 }
 void githubUpdateCard(){col.addView(new UpdateCard());}

 // A detached card never holds a timer or a reference from the update job.
 final class UpdateCard extends LinearLayout implements Runnable{
  final TextView badge,description,check,action,channel,percent,amount,speed;
  final LinearLayout transfer;
  final ProgressBar bar;
  UpdateCard(){
   super(Main.this);setOrientation(VERTICAL);
   setPadding(dp(16),dp(15),dp(16),dp(15));setBackground(cardBg(20));elevate(this,1.5f);
   LinearLayout h=Main.this.layout(true);fill(h,label("GitHub 更新",16,INK,true));
   h.setOnClickListener(v->ReleaseUpdates.panel(Main.this));
   badge=label("",11,GREEN,true);badge.setPadding(dp(10),dp(4),dp(10),dp(4));
   badge.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
   h.addView(badge);addView(h);space(this,8);
   try{
    PackageInfo pi=ReleaseUpdates.installed(db);
    addView(num(label("当前版本 "+pi.versionName+"（"+pi.versionCode+"）",13,SUB,false)));
   }catch(Exception ignored){}
   space(this,5);
   description=label("",12,MUTED,false);description.setLineSpacing(dp(3),1f);addView(description);
   transfer=Main.this.layout(false);addView(transfer,size(-1,-2));
   channel=num(label("",13,INK,true));percent=num(label("",14,GREEN,true));
   transfer.addView(metricLine(channel,percent),size(-1,-2));
   space(transfer,8);
   bar=new ProgressBar(Main.this,null,android.R.attr.progressBarStyleHorizontal);
   bar.setPadding(0,0,0,0);bar.setMax(1000);
   android.graphics.drawable.ScaleDrawable fillBar=new android.graphics.drawable.ScaleDrawable(box(GREEN,6),Gravity.START,1f,-1f);
   android.graphics.drawable.LayerDrawable track=new android.graphics.drawable.LayerDrawable(
     new android.graphics.drawable.Drawable[]{box(MINT,6),fillBar});
   track.setId(0,android.R.id.background);track.setId(1,android.R.id.progress);
   bar.setProgressDrawable(track);
   bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(GREEN));
   bar.setContentDescription("安装包下载进度");
   transfer.addView(bar,size(-1,dp(6)));space(transfer,8);
   amount=num(label("",12,SUB,false));speed=num(label("",12,SUB,true));
   transfer.addView(metricLine(amount,speed),size(-1,-2));
   space(this,12);
   LinearLayout btns=Main.this.layout(true);
   check=label("检查更新",14,INK,true);action=label("更新设置",14,GREEN,true);
   for(TextView button:new TextView[]{check,action}){
    button.setGravity(Gravity.CENTER);button.setMinHeight(dp(46));button.setPadding(0,dp(12),0,dp(12));
    pressable(button);
   }
   check.setBackground(pressFillBg(SUBTLE,0x180d6b5d,13));
   check.setOnClickListener(v->{if(ReleaseUpdates.active.get()==null)ReleaseUpdates.manual(Main.this);});
   action.setOnClickListener(v->{
    if(ReleaseUpdates.active.get()==null&&!db.prefs.getString("ghReady","").isEmpty())ReleaseUpdates.install(Main.this);
    else ReleaseUpdates.panel(Main.this);
   });
   fill(btns,check);space(btns,8);fill(btns,action);addView(btns);
   bind();
  }
  LinearLayout metricLine(TextView left,TextView right){
   LinearLayout line=new LinearLayout(Main.this){
    @Override protected void onMeasure(int width,int height){
     float textWidth=left.getPaint().measureText(left.getText().toString())+right.getPaint().measureText(right.getText().toString());
     // Keep large type readable even when the current rate happens to be short.
      boolean stack=Math.max(14*left.getTextSize(),textWidth+dp(12))>MeasureSpec.getSize(width);
     int orientation=stack?VERTICAL:HORIZONTAL;
     if(getOrientation()!=orientation){
      setOrientation(orientation);
      left.setLayoutParams(stack?size(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
      right.setPadding(0,stack?dp(4):0,0,0);
     }
     super.onMeasure(width,height);
    }
   };
   line.setGravity(Gravity.CENTER_VERTICAL);fill(line,left);line.addView(right);return line;
  }
  void textIfChanged(TextView view,String value){
   if(!value.contentEquals(view.getText()))view.setText(value);
  }
  boolean wasBusy;
  void bind(){
   UpdateProgress meter=ReleaseUpdates.active.get();
   boolean busy=meter!=null;
   if(!busy||!wasBusy){
    String readyVer=db.prefs.getString("ghReady","");
    boolean ready=!busy&&!readyVer.isEmpty(),auto=ReleaseUpdates.auto(db);
    badge.setTextColor(ready?WHITE:busy||auto?GREEN_DARK:MUTED);
    badge.setBackground(box(ready?GREEN:busy||auto?MINT:SUBTLE,99));
    check.setEnabled(!busy);check.setTextColor(busy?SUB:INK);
    action.setText(ready?"立即安装 "+readyVer:"更新设置");action.setTextColor(ready?WHITE:GREEN);
    action.setBackground(ready?pressFillBg(GREEN,0x30ffffff,13):pressFillBg(MINT,0x180d6b5d,13));
    if(!busy){
     badge.setText(ready?"新版 "+readyVer+" 已就绪":auto?"自动更新":"手动更新");
     transfer.setVisibility(GONE);description.setVisibility(VISIBLE);
     description.setText(db.prefs.getString("ghStatus","无需登录，直接从 GitHub 下载更新。账单保留在本机。"));
    }
   }
   wasBusy=busy;
   if(!busy)return;
   UpdateProgress.Snapshot p=meter.snapshot();
   textIfChanged(badge,p.title());
   boolean querying=p.stage==UpdateProgress.Stage.QUERY,verify=p.stage==UpdateProgress.Stage.VERIFY;
   boolean show=!querying&&(!verify||p.received>0);
   description.setVisibility(show?GONE:VISIBLE);transfer.setVisibility(show?VISIBLE:GONE);
   if(!show){
    textIfChanged(description,querying?p.channel+" · 正在查询最新版本":p.channel+" · 正在校验安装包");return;
   }
   textIfChanged(channel,p.channel+" · "+p.version);
   textIfChanged(percent,p.total>0?p.percent()+"%":"");
   boolean unknown=p.total<=0&&animEnabled();
   if(bar.isIndeterminate()!=unknown)bar.setIndeterminate(unknown);
   if(!unknown)bar.setProgress(p.total>0?(int)Math.min(1000,p.received*1000/p.total):0);
   textIfChanged(amount,p.amount());
   textIfChanged(speed,verify?"下载完成":p.received==0?"等待数据":UpdateProgress.bytes(p.rate)+"/s");
  }
  @Override public void run(){
   removeCallbacks(this);
   if(!isAttachedToWindow()||!db.visible)return;
   bind();
   if(wasBusy)postDelayed(this,400);
  }
  @Override protected void onAttachedToWindow(){
   super.onAttachedToWindow();ReleaseUpdates.listeners.add(this);run();
  }
  @Override protected void onWindowVisibilityChanged(int visibility){
   super.onWindowVisibilityChanged(visibility);if(visibility==VISIBLE)run();else removeCallbacks(this);
  }
  @Override protected void onDetachedFromWindow(){
   ReleaseUpdates.listeners.remove(this);removeCallbacks(this);super.onDetachedFromWindow();
  }
 }
 @Override boolean isEditionAction(String s){return s.startsWith("立即同步")||s.startsWith("扫码开启")||s.startsWith("恢复同步");}
 @Override boolean isDangerAction(String s){return s.startsWith("取消配对");}
 @Override String editionTitle(){return "电脑同步";}
 @Override String deletionWarning(boolean single){
  if(!db.syncEnabled())return super.deletionWarning(single);
  return single?"同步后也会从电脑移除。":"手机和电脑账本会一起删除，不可恢复。";
 }
 final Runnable refreshSettings=()->{
  if(!isDestroyed()&&db.visible&&addStep==0&&tab==3&&!shotsPage&&!motionPage&&!busy)draw();
 };
 final SharedPreferences.OnSharedPreferenceChangeListener onChange=(prefs,name)->{
  if(db==null||!db.visible||isDestroyed())return;
  if("reviewChanged".equals(name)){
   if(PayReview.openDialogs>0)return;
   if(tab==0&&addStep==0&&!selecting){draw();return;}
  }
  if(tab!=3)return;
  boolean sync="pull".equals(name)||"msg".equals(name)||"syncFailed".equals(name);
  boolean dashboard="ghLast".equals(name)||"ghReady".equals(name)||"ghStatus".equals(name)||"pageLive".equals(name)||"live".equals(name)||"reviewChanged".equals(name);
  if(sync||dashboard&&!editionPage){
   View root=getWindow().getDecorView();root.removeCallbacks(refreshSettings);root.post(refreshSettings);
  }
 };
 protected void onCreate(Bundle b){super.onCreate(b);
  AppTheme.syncLauncherIcon(this);
  if(db.prefs.contains("update")||db.prefs.contains("pcUpdateCheck")||db.prefs.contains("updateRetry")){
   getSystemService(NotificationManager.class).cancel(9);
   new java.io.File(getFilesDir(),"update.apk").delete();
   db.prefs.edit().remove("update").remove("pcUpdateCheck").remove("updateRetry").apply();
  }
  db.periodic();ReleaseUpdates.schedule(db);}
 protected void onStart(){
  super.onStart();TodayWidget.changed(this);QuickWidget.changed(this);db.prefs.registerOnSharedPreferenceChangeListener(onChange);ReleaseUpdates.foreground(this);
  if(db.syncEnabled()&&System.currentTimeMillis()-db.prefs.getLong("pull",0)>120000)db.schedule();
 }
 protected void onStop(){getWindow().getDecorView().removeCallbacks(refreshSettings);db.prefs.unregisterOnSharedPreferenceChangeListener(onChange);super.onStop();}
 protected void onResume(){
  super.onResume();
  if(PayReview.EDIT.equals(getIntent().getAction())&&getIntent().getData()!=null){
   String key=getIntent().getData().getLastPathSegment();getIntent().setAction(Intent.ACTION_MAIN).setData(null);
   if(key!=null&&key.matches("[a-f0-9-]{36}")){
    JSONObject item=PayReview.get(db,key);
    if(item!=null&&item.has("similarPayment"))PayReview.list(this);
    else PayReview.edit(this,key);
   }
   return;
  }
  if(getIntent().getBooleanExtra("ghInstall",false)){
   getIntent().removeExtra("ghInstall");ReleaseUpdates.install(this);return;
  }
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
   db.prefs.edit().remove("syncFailed").remove("pull").remove("pausedPair").putBoolean("devicePair",true).putString("identity",cert).putString("pair",p.toString()).putBoolean("meshOnly",onlyMesh).putBoolean("remote",true).putBoolean("unpaired",false).remove("msg").apply();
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
  if(code==91||code==9){draw();return;}
  if(code==88&&result.length>0&&result[0]==0)scan();
  else if(code==88)say("请允许使用相机，或继续本机记账");
 }
 // ============ 我的 / 同步设置 ============
 @Override void editionSettings(){
  boolean linked=db.syncEnabled(),paused=!linked&&db.prefs.contains("pausedPair");
  String state=syncStatus();
  LinearLayout card=layout(false);
  card.setPadding(pad,pad,pad,pad);card.setBackground(cardBg(20));elevate(card,1.5f);
  LinearLayout title=layout(true);fill(title,label("同步状态",17,INK,true));
  title.addView(badge(state,"已同步".equals(state)));card.addView(title);space(card,10);
  long last=linked||paused?db.prefs.getLong("pull",0):0;
  card.addView(num(label("上次同步  "+(last>0?fmt("yyyy年M月d日 HH:mm",new Date(last)):"暂无记录"),13,SUB,false)));
  space(card,9);
  String hint=paused?"账单继续保存在手机，恢复后同步待处理的修改。":
    !linked?"在电脑运行「手机扫码配对.cmd」，用手机扫码。开启后双方会同步账单、修改和删除。":
    db.prefs.getString("msg",last>0?"账单保存在手机，连接到电脑后自动同步。":"请在配对码生成后 24 小时内完成首次同步。");
  status=label(busy?"正在连接电脑…":hint,13,MUTED,false);
  status.setLineSpacing(dp(3),1);card.addView(status);
  space(card,14);
  LinearLayout buttons=layout(true);
  TextView primary=Sheet.control(this,linked?"立即同步":paused?"恢复同步":"扫码开启同步",true);
  primary.setOnClickListener(v->{if(!linked&&!paused)scan();else{if(paused)db.resumeSync();send();}});
  primary.setEnabled(!busy);primary.setAlpha(busy?.6f:1);
  buttons.addView(primary,new LinearLayout.LayoutParams(0,dp(46),1));
  if(linked){
   space(buttons,10);
   TextView pause=Sheet.control(this,"暂停同步",false);
   pause.setOnClickListener(v->pauseSync());
   buttons.addView(pause,new LinearLayout.LayoutParams(0,dp(46),1));
  }
  card.addView(buttons);col.addView(card);
  SyncIssues.section(this);
  if(!linked&&!paused)return;
  LinearLayout options=group("连接选项");
  View mesh=settingsRowBadge(options,"内置 Tailscale",db.prefs.getBoolean("tailscaleReady",false)?"已登录":"登录",false,v->{
   if(!db.syncEnabled())say("请先恢复同步");else login();
  });
  mesh.setEnabled(!busy);mesh.setAlpha(busy?.6f:1);
  fullDivider(options);
  LinearLayout mobile=layout(true);mobile.setPadding(pad,0,pad,0);mobile.setMinimumHeight(dp(56));
  fill(mobile,label("允许后台使用移动网络",15,INK,false));
  Switch sw=new Switch(this);sw.setContentDescription("允许后台使用移动网络");
  sw.setChecked(db.prefs.getBoolean("remote",true));
  sw.setThumbTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{GREEN,MUTED}));
  sw.setTrackTintList(android.content.res.ColorStateList.valueOf(MINT_DEEP));
  sw.setOnCheckedChangeListener((v,on)->{
   db.prefs.edit().putBoolean("remote",on).apply();
   JobScheduler js=getSystemService(JobScheduler.class);js.cancel(71);js.cancel(72);
   db.periodic();if(db.pending())db.schedule();
  });
  mobile.setOnClickListener(v->sw.toggle());mobile.addView(sw);options.addView(mobile);
  fullDivider(options);
  settingsRow(options,"重新扫码配对",v->{if(!busy)scan();else say("请等待当前连接结束");});
  space(col,20);
  TextView remove=Sheet.control(this,"取消配对",false);
  remove.setOnClickListener(v->Sheet.confirm(this,"取消与电脑的配对？",
    "将停止自动同步，保留本机账单和待同步的修改。恢复连接需要重新扫描原电脑的配对码。","取消配对",()->{
     stopSync();db.prefs.edit().remove("pausedPair").remove("pull").remove("syncFailed")
       .remove("devicePair").remove("meshOnly").putBoolean("unpaired",true).apply();
     draw();
    }));
  col.addView(remove,size(-1,dp(50)));
 }
 void stopSync(){
  db.pauseSync();
  if(db.meshUsed)new Thread(()->{try{Mesh.request(db,"",new JSONObject(),"stop","");}catch(Exception|LinkageError ignored){}}).start();
 }
 void pauseSync(){stopSync();draw();}
 boolean canInstall(){return Build.VERSION.SDK_INT<26||getPackageManager().canRequestPackageInstalls();}
 void send(){
  if(busy||!db.syncEnabled())return;
  busy=true;draw();
  new Thread(()->{
   try{Sync.send(db,false);}
   finally{runOnUiThread(()->{busy=false;refreshSettings.run();});}
  }).start();
 }
 void autoSend(){
  if(!db.syncEnabled())return;
  new Thread(()->{Sync.send(db,true);runOnUiThread(()->{if(!isDestroyed()&&db.visible&&addStep==0&&!shotsPage&&!motionPage&&!selecting)draw();});}).start();
 }
 boolean canShowLogin(String pair){
  return !isDestroyed()&&db.visible&&editionPage&&tab==3&&addStep==0&&pair.equals(db.prefs.getString("pair",""));
 }
 void login(){
  if(busy||!db.syncEnabled())return;
  String pair=db.prefs.getString("pair","");
  busy=true;draw();status.setText("正在连接 Tailscale…");
  new Thread(()->{
   try{
    String url=Mesh.request(db,"",new JSONObject(),"login","");
    runOnUiThread(()->finishLogin(pair,url));
   }catch(Exception|LinkageError e){runOnUiThread(()->finishLogin(pair,null));}
  }).start();
 }
 void finishLogin(String pair,String url){
  busy=false;
  if(!canShowLogin(pair)){refreshSettings.run();return;}
  boolean browser=url!=null&&url.startsWith("https://login.tailscale.com/");
  if(url!=null&&!browser)db.prefs.edit().putBoolean("tailscaleReady",true).apply();
  draw();
  if(url==null)status.setText("远程登录未完成，请检查手机联网后重试；同一 Wi-Fi 下可直接同步。");
  else if(browser){
   try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){say("请安装浏览器");}
   status.setText("在浏览器用电脑所在网络的账号授权，然后返回青简点立即同步。");
  }else status.setText("内置 Tailscale 已连接。请点立即同步。");
 }
 // ============ 更新包 ============
 protected void onActivityResult(int a,int b,Intent data){
  super.onActivityResult(a,b,data);if(a==ReleaseUpdates.PERMISSION){if(canInstall())ReleaseUpdates.install(this);else say("未允许安装，更新包已保留");return;}if(b!=RESULT_OK||data==null)return;
  if(a!=88)return;
  try{
   JSONObject p=new JSONObject(data.getStringExtra("pair"));
   Sheet.confirm(this,"与这台电脑同步？","请确认二维码来自你自己的电脑。开启后，两端会同步账单、修改和删除记录。\n\n"+p.getJSONArray("hosts").join("、").replace("\"",""),"确认配对",()->{
     if(!storePair(p)){say("配对信息异常，请重试");return;}
     openEdition();send();
    });
  }catch(Exception e){say("配对信息异常，请重试");}
 }
}
