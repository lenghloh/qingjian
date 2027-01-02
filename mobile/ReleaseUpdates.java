package cn.qingjian.book;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

// Independent of the desktop pairing, database and APK cache.
public final class ReleaseUpdates extends JobService {
 static final int JOB=78,PERMISSION=79,NOTICE=78;
 static final String REPO="https://api.github.com/repos/lenghloh/qingjian";
 static final String API=REPO+"/releases/";
 static final AtomicBoolean running=new AtomicBoolean();
 static final long INTERVAL=86400000L;
 static File apk(Store d){return new File(d.ctx.getFilesDir(),"release.apk");}
 static PackageInfo installed(Store d)throws Exception{return d.ctx.getPackageManager().getPackageInfo(d.ctx.getPackageName(),0);}
 static String version(Store d){try{return installed(d).versionName;}catch(Exception e){return "";}}
 static boolean auto(Store d){return d.prefs.getBoolean("ghAuto",false);}
 // Migrate the local preference once. No account data is needed for public downloads.
 static void migrate(Store d){
  if(d.prefs.getBoolean("publicUpdatesV1",false))return;
  boolean keepAuto=d.prefs.contains("ghSecret")&&d.prefs.getBoolean("ghAuto",true);
  clear(d);
  d.prefs.edit().remove("ghSecret").remove("ghLast").remove("ghStatus")
    .putBoolean("ghAuto",keepAuto).putBoolean("publicUpdatesV1",true).apply();
 }
 static class Problem extends IOException{Problem(String why){super(why);}}
 static boolean allowed(URL u){
  String host=u.getHost();
  return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)
   &&("release-assets.githubusercontent.com".equals(host)||"objects.githubusercontent.com".equals(host)
     ||"github-releases.githubusercontent.com".equals(host));
 }
 static String request(String version,File target)throws Exception{
  URL url=new URL(target==null?API+"latest":"https://github.com/lenghloh/qingjian/releases/download/v"+version+"/Qingjian.apk");
  for(int hop=0;hop<4;hop++){
   HttpsURLConnection h=(HttpsURLConnection)url.openConnection();
   try{
    h.setUseCaches(false);h.setInstanceFollowRedirects(false);h.setConnectTimeout(9000);h.setReadTimeout(35000);
    h.setRequestProperty("User-Agent","Qingjian-Android");
    if(hop==0){
     h.setRequestProperty("Accept",target==null?"application/vnd.github+json":"application/octet-stream");
     h.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
    }
    int code=h.getResponseCode();
    if((code==301||code==302||code==307||code==308)&&target!=null){
     url=new URL(h.getHeaderField("Location"));if(!allowed(url))throw new Problem("下载地址不受信任");continue;
    }
    if(code==403||code==429)throw new Problem("GitHub 暂时限制请求，请稍后重试");
    if(code!=200)throw new Problem("GitHub 请求失败（"+code+"），请稍后重试");
    if(target==null)return Sync.read(h.getInputStream());
    try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(target)){ReceiptFiles.copy(in,out,64<<20);}
    return "";
   }finally{h.disconnect();}
  }
  throw new IOException();
 }
 static boolean newer(String a,String b){
  if(!a.matches("\\d{1,6}(\\.\\d{1,6}){1,3}")||!b.matches("\\d{1,6}(\\.\\d{1,6}){1,3}"))return false;
  String[] x=a.split("\\."),y=b.split("\\.");
  for(int i=0;i<4;i++){
   int n=i<x.length?Integer.parseInt(x[i]):0,m=i<y.length?Integer.parseInt(y[i]):0;
   if(n!=m)return n>m;
  }
  return false;
 }
 static JSONObject asset(JSONObject release)throws Exception{
  String name=release.getString("tag_name").replaceFirst("^v","");
  if(!release.optBoolean("draft")&&!release.optBoolean("prerelease")&&name.matches("\\d{1,6}(\\.\\d{1,6}){1,3}")){
   JSONArray list=release.getJSONArray("assets");
   for(int i=0;i<list.length();i++){
    JSONObject a=list.getJSONObject(i);String digest=a.optString("digest");
    if(!a.optString("name").equals("Qingjian.apk")||a.optLong("id")<=0||!digest.matches("sha256:[a-f0-9]{64}"))continue;
    return new JSONObject().put("name",name).put("sha256",digest.substring(7)).put("id",a.getLong("id"));
   }
  }
  throw new Problem("未找到带校验值的正式安装包");
 }
 static void clear(Store d){
  d.prefs.edit().remove("ghReady").remove("ghInfo").apply();apk(d).delete();
  d.ctx.getSystemService(NotificationManager.class).cancel(NOTICE);
 }
 static String check(Store d)throws Exception{
  JSONObject info=asset(new JSONObject(request(null,null)));
  String name=info.getString("name");
  if(!newer(name,version(d)))return "已是最新版本";
  if(name.equals(d.prefs.getString("ghReady",""))&&apk(d).isFile())return "新版 "+name+" 已就绪";
  File temp=File.createTempFile("gh-",".apk",d.ctx.getCacheDir());
  try{
   request(name,temp);
   PackageInfo p=d.ctx.getPackageManager().getPackageArchiveInfo(temp.getPath(),PackageManager.GET_SIGNATURES);
   if(p==null||!name.equals(p.versionName)||!Inbox.verifyFile(d,info.put("version",p.versionCode),temp))
    throw new Problem("安装包校验失败，已拒绝更新");
    Files.move(temp.toPath(),apk(d).toPath(),StandardCopyOption.REPLACE_EXISTING);
    d.prefs.edit().putString("ghInfo",info.toString()).putString("ghReady",name).apply();
    notifyReady(d,name);
   return "新版 "+name+" 已校验，点「安装更新」继续";
  }finally{temp.delete();}
 }
 static void notifyReady(Store d,String name){
  try{
   NotificationManager nm=d.ctx.getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("updates","版本更新",NotificationManager.IMPORTANCE_DEFAULT));
   Intent open=new Intent(d.ctx,Main.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("ghInstall",true);
   PendingIntent pi=PendingIntent.getActivity(d.ctx,NOTICE,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   nm.notify(NOTICE,new Notification.Builder(d.ctx,"updates").setSmallIcon(d.ctx.getApplicationInfo().icon)
     .setContentTitle("青简 "+name+" 已就绪").setContentText("GitHub · 点此安装更新").setContentIntent(pi).setAutoCancel(true).build());
  }catch(RuntimeException ignored){}
 }
 static void install(Main a){
  Store d=a.db;
  new Thread(()->{
   boolean ok=false;
   try{ok=Inbox.verifyFile(d,new JSONObject(d.prefs.getString("ghInfo","{}")),apk(d));}catch(Exception ignored){}
   boolean valid=ok;
   a.runOnUiThread(()->{
    if(a.isDestroyed()||a.isFinishing())return;
    if(!valid){clear(d);a.say("安装包无效或已经更新，请重新检查");return;}
    try{
     if(!a.canInstall()){
      a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())),PERMISSION);return;
     }
     a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://"+a.getPackageName()+".updates/release.apk"),
       "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }catch(Exception e){a.say("无法启动系统安装器");}
   });
  }).start();
 }
 static void schedule(Store d){
  migrate(d);
  JobScheduler js=d.ctx.getSystemService(JobScheduler.class);
  if(!auto(d)){js.cancel(JOB);return;}
  JobInfo old=js.getPendingJob(JOB);
  if(old==null||old.getIntervalMillis()!=INTERVAL||!old.getService().getClassName().equals(ReleaseUpdates.class.getName())){
   js.cancel(JOB);
   js.schedule(new JobInfo.Builder(JOB,new ComponentName(d.ctx,ReleaseUpdates.class))
     .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(INTERVAL).build());
  }
 }
 static void foreground(Main a){
  Store d=a.db;
  if(d.prefs.contains("ghReady")&&!newer(d.prefs.getString("ghReady",""),version(d))){
   clear(d);
   d.prefs.edit().remove("ghStatus").apply();
  }
  if(auto(d)&&System.currentTimeMillis()-d.prefs.getLong("ghLast",0)>INTERVAL)start(d,null);
 }
 static void start(Store d,Runnable finish){
  if(!running.compareAndSet(false,true)){if(finish!=null)finish.run();return;}
  new Thread(()->{
   String result;
   try{result=check(d);}catch(Problem e){result=e.getMessage();}
   catch(Exception e){result="检查未完成，请检查网络或稍后重试";}
   d.prefs.edit().putString("ghStatus",result).putLong("ghLast",System.currentTimeMillis()).apply();
   running.set(false);
   if(finish!=null)finish.run();
  },"public-release").start();
 }
 public boolean onStartJob(JobParameters p){
  Store d=Store.get(this);if(!auto(d)||running.get())return false;
  start(d,()->jobFinished(p,false));return true;
 }
 public boolean onStopJob(JobParameters p){return false;}

 static void panel(Main a){
  Store d=a.db;
  LinearLayout body=a.layout(false);
  body.setPadding(a.dp(22),a.dp(16),a.dp(22),a.dp(6));
  Sheet panel=new Sheet(a,"GitHub 更新",null,body);
  Switch sw=new Switch(a);
  sw.setText("每天自动检查并下载");sw.setMinHeight(a.dp(48));sw.setChecked(auto(d));
  sw.setOnCheckedChangeListener((v,on)->{d.prefs.edit().putBoolean("ghAuto",on).apply();schedule(d);a.draw();});
  body.addView(sw);
  body.addView(a.label("从 GitHub 公开仓库获取正式版，无需登录。下载可能使用移动数据，安装前需确认。",14,Screen.SUB,false));
  if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
   a.space(body,12);body.addView(a.chip("允许更新提醒",v->{panel.dialog.dismiss();a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},9);}));
  }
  a.space(body,12);
  body.addView(a.chip("查看版本记录",v->{
   try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/lenghloh/qingjian/releases")));}
   catch(Exception e){a.say("无法打开浏览器");}
  }));
  body.setBackground(a.cardBg(18));
  panel.action("完成",true,null);panel.dialog.show();
 }
 static void manual(Main a){
  start(a.db,()->a.runOnUiThread(()->{
   if(!a.isDestroyed()&&a.db.visible&&a.tab==3&&!a.editionPage&&!a.shotsPage&&!a.motionPage&&a.addStep==0){
    a.draw();a.say(a.db.prefs.getString("ghStatus","检查完成"));
   }
  }));
  a.draw();
 }
}
