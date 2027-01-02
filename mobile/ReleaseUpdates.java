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
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

// Independent of the desktop pairing, database and APK cache.
public final class ReleaseUpdates extends JobService {
 static final int JOB=78,RETRY_JOB=80,PERMISSION=79,NOTICE=78;
 static final String REPO="https://api.github.com/repos/lenghloh/qingjian";
 static final String API=REPO+"/releases/";
 static final java.util.concurrent.atomic.AtomicReference<UpdateProgress> active=new java.util.concurrent.atomic.AtomicReference<>();
 // Only the start/end of an update needs a notification. Visible cards sample
 // the current counters on the UI thread; no preference writes per chunk.
 static final CopyOnWriteArraySet<Runnable> listeners=new CopyOnWriteArraySet<>();
 static void refreshCards(){
  new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
   for(Runnable refresh:listeners)refresh.run();
  });
 }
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
 static final String DIRECT="https://lenghloh.github.io/qingjian/";
 static final String WEB="https://github.com/lenghloh/qingjian/releases/";
 static final String VERSION="\\d{1,6}(\\.\\d{1,6}){1,3}";
 static final long RETRY=3600000L;
 static final class Stale extends Problem{
  Stale(){super("备用站暂未查到新版，正式发布页暂不可达，请稍后重试");}
 }
 static final class Status extends IOException{
  final int code;
  Status(int code){this.code=code;}
 }
 static String failure(String stage,Exception e){return failure(stage,e,UpdateProgress.GITHUB);}
 static String failure(String stage,Exception e,String route){
  if(e instanceof Problem)return e.getMessage();
  String reason;
  if(e instanceof Status){
   int code=((Status)e).code;
   reason=code==403||code==429?route+" 暂时限制访问，请稍后重试":route+" 返回 "+code+"，请稍后重试";
  }else if(e instanceof java.net.UnknownHostException)reason="无法解析更新地址，请切换网络重试";
  else if(e instanceof java.net.SocketTimeoutException)reason="连接更新服务超时，请切换网络重试";
  else if(e instanceof javax.net.ssl.SSLException)reason="更新服务安全连接失败，请检查系统时间和网络";
  else if(e instanceof JSONException)reason="GitHub 返回的版本信息无法解析";
  else if(e instanceof IOException)reason="更新服务连接中断，请切换网络重试";
  else reason="操作失败，请稍后重试";
  return stage+" · "+reason;
 }
 static String checksum(String value)throws Problem{
  String line=value.trim();
  if(!line.matches("[0-9a-fA-F]{64}[ \\t]+\\*?Qingjian\\.apk"))throw new Problem("校验文件无效，已停止更新");
  return line.substring(0,64).toLowerCase(java.util.Locale.ROOT);
 }
 static String tag(URL url)throws Problem{
  String prefix=WEB+"tag/v",dest=url.toExternalForm();
  if(!dest.startsWith(prefix)||!dest.substring(prefix.length()).matches(VERSION))
   throw new Problem("正式版地址异常，已停止更新");
  return dest.substring(prefix.length());
 }
 // The static channel needs neither the API nor a redirect to a release CDN.
 // Derive every download path locally; the manifest cannot select another host.
 static JSONObject directInfo(String body)throws Exception{
  JSONObject manifest=new JSONObject(body);
  String name=manifest.optString("name"),digest=manifest.optString("sha256");
  long size=manifest.optLong("size");
  if(!name.matches(VERSION)||!digest.matches("[0-9a-f]{64}")||size<=0||size>(64L<<20))
   throw new Problem("备用站版本清单无效，已停止更新");
  return new JSONObject().put("name",name).put("sha256",digest).put("size",size).put("direct",true);
 }
 static class Source{
  final UpdateProgress progress=new UpdateProgress();
  void copyApk(InputStream in,OutputStream out)throws IOException{
   byte[] buffer=new byte[16384];int remaining=64<<20;
   for(int n;(n=in.read(buffer))!=-1;){
    remaining-=n;
    if(remaining<0)throw new Problem("安装包超过大小限制，已停止更新");
    out.write(buffer,0,n);progress.wrote(n);
   }
  }
  HttpsURLConnection open(URL url)throws IOException{return (HttpsURLConnection)url.openConnection();}
  String request(String address,File target)throws IOException{
   boolean latestPage=address.equals(WEB+"latest"),metadata=address.equals(API+"latest");
   boolean direct=address.startsWith(DIRECT);
   URL url=new URL(address);
   for(int hop=0;hop<4;hop++){
    HttpsURLConnection h=open(url);
    try{
     h.setUseCaches(false);h.setInstanceFollowRedirects(false);
     h.setConnectTimeout(latestPage?3500:5000);
     h.setReadTimeout(latestPage?4000:target==null?6500:35000);
     if(direct&&target==null)h.setRequestProperty("Cache-Control","no-cache");
     h.setRequestProperty("User-Agent","Qingjian-Android");
     h.setRequestProperty("Accept-Encoding","identity");
     h.setRequestProperty("Accept",metadata?"application/vnd.github+json":"application/octet-stream");
     if("api.github.com".equals(url.getHost()))h.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
     int code=h.getResponseCode();
     if(code==301||code==302||code==303||code==307||code==308){
      String location=h.getHeaderField("Location");
      if(location==null||location.isEmpty())throw new IOException();
      URL next=new URL(url,location);
      if(latestPage)return tag(next);
      if(direct||metadata||!allowed(next))throw new Problem("更新地址不受信任，已停止更新");
      url=next;continue;
     }
     if(code!=200)throw new Status(code);
     if(latestPage)throw new Problem("无法确认正式版地址，请检查网络登录状态");
     if(target==null)return Sync.read(h.getInputStream());
     String content=h.getContentType();
     if(content!=null&&content.toLowerCase(java.util.Locale.ROOT).startsWith("text/html"))throw new IOException();
     long length=h.getContentLengthLong();
     if(length>(64L<<20))throw new Problem("安装包超过大小限制，已停止更新");
     try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(target)){
      progress.length(length);copyApk(in,out);
     }catch(FileNotFoundException e){throw new Problem("无法写入安装包，请检查手机存储空间");}
     if(target.length()==0||(length>=0&&target.length()!=length))throw new EOFException();
     return "";
    }finally{h.disconnect();}
   }
   throw new Problem("更新地址跳转次数过多，已停止更新");
  }
  JSONObject latest(String current)throws Exception{
   progress.query(UpdateProgress.API);
   try{return asset(new JSONObject(request(API+"latest",null)));}
   catch(Problem unsafe){throw unsafe;}
   catch(IOException|JSONException unavailable){
    progress.query(UpdateProgress.DIRECT);
    // A valid Pages manifest can still point to yesterday's release during deployment.
    boolean stale=false;
    try{
     JSONObject direct=directInfo(request(DIRECT+"latest.json",null));
     if(newer(direct.getString("name"),current))return direct;
     stale=true;
    }
    catch(Problem unsafe){throw unsafe;}
    catch(IOException|JSONException offline){/* Last resort: the normal release web page. */}
    progress.query(UpdateProgress.GITHUB);
    String name;
    try{name=request(WEB+"latest",null);}
    catch(Problem unsafe){throw unsafe;}
    catch(IOException unavailablePage){if(stale)throw new Stale();throw unavailablePage;}
    JSONObject info=new JSONObject().put("name",name);
    if(newer(name,current)){
     try{info.put("sha256",checksum(request(WEB+"download/v"+name+"/SHA256SUMS.txt",null)));}
     catch(IOException e){throw new Problem(failure("获取校验文件",e));}
    }
    return info;
   }
  }
  // Four bounded streams for the static host only. Resume a broken stream
  // within this attempt. No partial file is ever offered for installation.
  static final class NoRanges extends IOException{}
  void range(URL url,File target,long start,long end,long size,AtomicBoolean stop)throws IOException{
   byte[] bytes=new byte[16384];
   try(RandomAccessFile out=new RandomAccessFile(target,"rw")){
    out.seek(start);
    for(int attempt=0;start<=end&&!stop.get();attempt++){
     HttpsURLConnection h=open(url);
     try{
      h.setUseCaches(false);h.setInstanceFollowRedirects(false);
      h.setConnectTimeout(6500);h.setReadTimeout(20000);
      h.setRequestProperty("User-Agent","Qingjian-Android");
      h.setRequestProperty("Accept-Encoding","identity");
      h.setRequestProperty("Range","bytes="+start+"-"+end);
      int status=h.getResponseCode();
      if(status==200||status==416)throw new NoRanges();
      if(status/100==3)throw new Problem("备用站跳转异常，已停止更新");
      if(status!=206)throw new Status(status);
      String expected="bytes "+start+"-"+end+"/"+size;
      if(!expected.equals(h.getHeaderField("Content-Range")))throw new Problem("备用站文件分段不匹配，已停止更新");
      try(InputStream in=h.getInputStream()){
       while(start<=end&&!stop.get()){
        int n=in.read(bytes,0,(int)Math.min(bytes.length,end-start+1));
        if(n<0)throw new EOFException();
        out.write(bytes,0,n);start+=n;progress.wrote(n);
       }
      }
     }catch(Problem|NoRanges|Status failed){throw failed;}
     catch(IOException retry){if(attempt>=2)throw retry;}
     finally{h.disconnect();}
    }
   }
  }
  void parallel(String address,File target,long size)throws IOException{
   URL url=new URL(address);
   try(RandomAccessFile out=new RandomAccessFile(target,"rw")){out.setLength(0);}
   AtomicBoolean stop=new AtomicBoolean();
   ExecutorService pool=Executors.newFixedThreadPool(4);
   java.util.ArrayList<Future<?>> jobs=new java.util.ArrayList<>();
   try{
    for(int i=0;i<4;i++){
     long start=size*i/4,end=size*(i+1)/4-1;
     jobs.add(pool.submit(()->{
      try{range(url,target,start,end,size,stop);}
      catch(Exception e){stop.set(true);throw e;}
      return null;
     }));
    }
    for(Future<?> job:jobs)job.get();
   }catch(ExecutionException e){
    if(e.getCause() instanceof IOException)throw (IOException)e.getCause();
    throw new IOException(e.getCause());
   }catch(InterruptedException e){
    Thread.currentThread().interrupt();throw new InterruptedIOException();
   }finally{
    stop.set(true);pool.shutdownNow();
    // Do not let a worker write into a file already reused by the next route.
    boolean interrupted=false;
    while(!pool.isTerminated())try{pool.awaitTermination(1,TimeUnit.SECONDS);}
    catch(InterruptedException e){interrupted=true;}
    if(interrupted)Thread.currentThread().interrupt();
   }
  }
  void download(JSONObject info,File target)throws Exception{
   String name=info.getString("name");
   if(!name.matches(VERSION))throw new Problem("版本号无效，已停止更新");
   String primary=WEB+"download/v"+name+"/Qingjian.apk",direct=DIRECT+"v"+name+"/Qingjian.apk";
   boolean fromDirect=info.optBoolean("direct");
   long id=info.optLong("id"),size=info.optLong("size");
   if(size>(64L<<20))throw new Problem("安装包超过大小限制，已停止更新");
   String[] routes={fromDirect?direct:primary,fromDirect?primary:direct,id>0?API+"assets/"+id:null};
   IOException last=null;
   for(String address:routes){
    if(address==null)continue;
    String route=address.equals(direct)?UpdateProgress.DIRECT:address.equals(primary)?UpdateProgress.GITHUB:UpdateProgress.API;
    progress.begin(route,name,size);
    try{
     if(address.equals(direct)&&size>=4L*1024*1024){
      try{parallel(address,target,size);}
      catch(NoRanges unsupported){
       progress.begin(route,name,size);request(address,target);
      }
     }else request(address,target);
     if(size>0&&target.length()!=size)throw new EOFException();
     return;
    }catch(Problem unsafe){throw unsafe;}
    catch(IOException unavailable){
     if(Thread.currentThread().isInterrupted())throw unavailable;
     last=unavailable;
    }
   }
   throw last;
  }
 }
 static boolean newer(String a,String b){
  if(a==null||b==null||!a.matches(VERSION)||!b.matches(VERSION))return false;
  String[] x=a.split("\\."),y=b.split("\\.");
  for(int i=0;i<4;i++){
   int n=i<x.length?Integer.parseInt(x[i]):0,m=i<y.length?Integer.parseInt(y[i]):0;
   if(n!=m)return n>m;
  }
  return false;
 }
 static JSONObject asset(JSONObject release)throws Exception{
  String name=release.getString("tag_name").replaceFirst("^v","");
  if(!release.optBoolean("draft")&&!release.optBoolean("prerelease")&&name.matches(VERSION)){
   JSONArray list=release.getJSONArray("assets");
   for(int i=0;i<list.length();i++){
    JSONObject a=list.getJSONObject(i);String digest=a.optString("digest");
    if(!a.optString("name").equals("Qingjian.apk")||a.optLong("id")<=0||!digest.matches("sha256:[a-f0-9]{64}"))continue;
    return new JSONObject().put("name",name).put("sha256",digest.substring(7)).put("id",a.getLong("id")).put("size",a.optLong("size"));
   }
  }
  throw new Problem("未找到带校验值的正式安装包");
 }
 static void clear(Store d){
  d.prefs.edit().remove("ghReady").remove("ghInfo").apply();apk(d).delete();
  d.ctx.getSystemService(NotificationManager.class).cancel(NOTICE);
 }
 static String check(Store d)throws Exception{return check(d,new Source());}
 static String check(Store d,Source source)throws Exception{
  String current=version(d);
  if(current==null||!current.matches(VERSION))throw new Problem("无法读取本机版本，请重新打开青简");
  JSONObject info;
  try{info=source.latest(current);}
  catch(Problem problem){throw problem;}
  catch(Exception e){throw new Problem(failure("查询版本",e,source.progress.snapshot().channel));}
  String name=info.getString("name");
  if(!newer(name,current))return "已是最新版本";
  if(name.equals(d.prefs.getString("ghReady",""))){
   source.progress.verify(name,true);
   try{
    JSONObject saved=new JSONObject(d.prefs.getString("ghInfo","{}"));
    if(info.getString("sha256").equals(saved.optString("sha256"))&&Inbox.verifyFile(d,saved,apk(d)))
     return "新版 "+name+" 已就绪";
   }catch(IOException|JSONException ignored){}
   clear(d);
  }
  File temp;
  try{temp=File.createTempFile("gh-",".apk",d.ctx.getCacheDir());}
  catch(IOException e){throw new Problem("无法创建更新文件，请检查手机存储空间");}
  try{
   try{source.download(info,temp);}
   catch(Exception e){
    String route=source.progress.snapshot().channel;
    String problem=failure("下载 "+name,e,route);
    throw new Problem(problem.contains(route)?problem:route+" · "+problem);
   }
   source.progress.verify(name,false);
   PackageInfo p=d.ctx.getPackageManager().getPackageArchiveInfo(temp.getPath(),PackageManager.GET_SIGNATURES);
   if(p==null||!name.equals(p.versionName)||!Inbox.verifyFile(d,info.put("version",p.versionCode),temp))
    throw new Problem("安装包校验失败，已拒绝更新");
   try{Files.move(temp.toPath(),apk(d).toPath(),StandardCopyOption.REPLACE_EXISTING);}
   catch(IOException e){throw new Problem("无法保存安装包，请检查手机存储空间");}
   d.prefs.edit().putString("ghInfo",info.toString()).putString("ghReady",name).apply();
   notifyReady(d,name,source.progress.snapshot().channel);
   return "新版 "+name+" 已校验，点「安装更新」继续";
  }finally{temp.delete();}
 }
 static void notifyReady(Store d,String name,String channel){
  try{
   NotificationManager nm=d.ctx.getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("updates","版本更新",NotificationManager.IMPORTANCE_DEFAULT));
   Intent open=new Intent(d.ctx,Main.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("ghInstall",true);
   PendingIntent pi=PendingIntent.getActivity(d.ctx,NOTICE,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   nm.notify(NOTICE,new Notification.Builder(d.ctx,"updates").setSmallIcon(d.ctx.getApplicationInfo().icon)
     .setContentTitle("青简 "+name+" 已就绪").setContentText(channel+" · 点此安装更新").setContentIntent(pi).setAutoCancel(true).build());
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
  if(!auto(d)){js.cancel(JOB);js.cancel(RETRY_JOB);return;}
  JobInfo old=js.getPendingJob(JOB);
  if(old==null||old.getIntervalMillis()!=INTERVAL||!old.getService().getClassName().equals(ReleaseUpdates.class.getName())){
   js.cancel(JOB);
   js.schedule(new JobInfo.Builder(JOB,new ComponentName(d.ctx,ReleaseUpdates.class))
     .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(INTERVAL).build());
  }
 }
 static void foreground(Main a){
  Store d=a.db;
  String build=version(d);
  if(build!=null&&!build.isEmpty()&&!build.equals(d.prefs.getString("ghCheckedBuild",""))){
   // A browser install may change the version without going through install().
   d.prefs.edit().putString("ghCheckedBuild",build).remove("ghStatus").remove("ghLast").remove("ghFailed").apply();
  }
  if(build!=null&&d.prefs.contains("ghReady")&&!newer(d.prefs.getString("ghReady",""),build)){
   clear(d);
   d.prefs.edit().remove("ghStatus").apply();
  }
  if(auto(d)&&due(d,System.currentTimeMillis()))start(d,null);
 }
 static boolean due(Store d,long now){
  long last=d.prefs.getLong("ghLast",0);
  return last<=0||last>now||now-last>=(d.prefs.getBoolean("ghFailed",false)?RETRY:INTERVAL);
 }
 // At most one follow-up job for each failed normal check. No timer in the app.
 static void followUp(Store d,boolean stale,boolean retryJob){
  if(retryJob)return;
  try{
   JobScheduler js=d.ctx.getSystemService(JobScheduler.class);
   if(!stale||!auto(d)){js.cancel(RETRY_JOB);return;}
   if(js.getPendingJob(RETRY_JOB)==null)
    js.schedule(new JobInfo.Builder(RETRY_JOB,new ComponentName(d.ctx,ReleaseUpdates.class))
     .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(RETRY).build());
  }catch(RuntimeException ignored){} // Foreground checks still use due().
 }
 static void start(Store d,Runnable finish){start(d,finish,false);}
 static void start(Store d,Runnable finish,boolean retryJob){
  Source source=new Source();
  if(!active.compareAndSet(null,source.progress)){if(finish!=null)finish.run();return;}
  refreshCards();
  new Thread(()->{
   try{
    String result;boolean failed=false,stale=false;
    try{result=check(d,source);}
    catch(Exception e){failed=true;stale=e instanceof Stale;result=e instanceof IOException&&!(e instanceof Problem)
       ?"无法读取更新文件，请检查手机存储空间":failure("校验更新",e);}
    d.prefs.edit().putString("ghStatus",result).putBoolean("ghFailed",failed)
      .putLong("ghLast",System.currentTimeMillis()).apply();
    followUp(d,stale,retryJob);
   }finally{
    active.compareAndSet(source.progress,null);refreshCards();
    if(finish!=null)finish.run();
   }
  },"public-release").start();
 }
 public boolean onStartJob(JobParameters p){
  Store d=Store.get(this);if(!auto(d)||active.get()!=null)return false;
  boolean retry=p.getJobId()==RETRY_JOB;
  if(retry&&(!d.prefs.getBoolean("ghFailed",false)||!due(d,System.currentTimeMillis())))return false;
  start(d,()->jobFinished(p,false),retry);return true;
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
  body.addView(a.label("优先从 GitHub 获取正式版，连接失败时自动切换到备用下载站。无需登录，安装前需确认。",14,Screen.SUB,false));
  if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
   a.space(body,12);body.addView(a.chip("允许更新提醒",v->{panel.dialog.dismiss();a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},9);}));
  }
  a.space(body,12);
  body.addView(a.chip("浏览器下载最新版",v->{
   try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(WEB+"latest/download/Qingjian.apk")));}
   catch(Exception e){a.say("无法打开浏览器");}
  }));
  a.space(body,10);
  body.addView(a.chip("打开备用下载站",v->{
   try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(DIRECT)));}
   catch(Exception e){a.say("无法打开浏览器");}
  }));
  a.space(body,10);
  body.addView(a.chip("查看版本记录",v->{
   try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/lenghloh/qingjian/releases")));}
   catch(Exception e){a.say("无法打开浏览器");}
  }));
  body.setBackground(a.cardBg(18));
  panel.action("完成",true,null);panel.dialog.show();
 }
 static void manual(Main a){
  java.lang.ref.WeakReference<Main> owner=new java.lang.ref.WeakReference<>(a);
  start(a.db,()->{
   Main screen=owner.get();
   if(screen!=null)screen.runOnUiThread(()->{
    if(!screen.isDestroyed()&&screen.db.visible&&screen.tab==3&&!screen.editionPage&&!screen.shotsPage&&!screen.motionPage&&screen.addStep==0)
     screen.say(screen.db.prefs.getString("ghStatus","检查完成"));
   });
  });
 }
}
