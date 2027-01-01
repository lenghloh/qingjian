package cn.qingjian.book;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.util.Base64;
import java.io.*;
import java.security.*;
import java.util.*;
import org.json.*;
class Inbox extends ReceiptFiles {
 static final long UPDATE_INTERVAL=86400000L;
 static File apk(Store db){return ApkProvider.file(db.ctx);}
 // 内置 Tailscale 先写入自己的私有目录。下载结束后移到与局域网相同的校验路径。
 static void acceptMeshApk(Store db)throws IOException{
  File staged=new File(db.ctx.getDir("mesh",0),"update.apk");
  java.nio.file.Files.move(staged.toPath(),apk(db).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
 }
 static boolean verify(Store db,JSONObject upd)throws Exception{
  return verifyFile(db,upd,apk(db));
 }
 static boolean verifyFile(Store db,JSONObject upd,File f)throws Exception{
  if(!f.isFile())return false;
  MessageDigest digest=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(f)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}
  String hash=String.format(Locale.US,"%064x",new java.math.BigInteger(1,digest.digest()));
  if(!hash.equals(upd.getString("sha256")))return false;
  PackageManager pm=db.ctx.getPackageManager();
  PackageInfo p=pm.getPackageArchiveInfo(f.getPath(),PackageManager.GET_SIGNATURES);
  PackageInfo cur=pm.getPackageInfo(db.ctx.getPackageName(),PackageManager.GET_SIGNATURES);
  return p!=null&&p.packageName.equals(cur.packageName)&&p.versionCode==upd.getInt("version")&&p.versionCode>cur.versionCode&&p.signatures!=null&&p.signatures.length>0&&Arrays.equals(cur.signatures,p.signatures);
 }
 static void refresh(Store db,Sync.Link link)throws Exception{refresh(db,link,false);}
 static void refresh(Store db,Sync.Link link,boolean forceUpdate)throws Exception{
  JSONObject update;
  while(true){
   JSONObject page=new JSONObject(link.post("/changes",new JSONObject().put("after",db.seq()).toString()));
   if(!link.pair.toString().equals(db.prefs.getString("pair","")))throw new IOException();
   boolean last=!page.getBoolean("more");
   db.applyPage(page,last);
   if(last){update=page.optJSONObject("update");break;}
  }
  long now=System.currentTimeMillis();
  db.prefs.edit().remove("summary").putLong("pull",now).apply();
  // 自动推送更新每 24 小时检查一次；手动点「检查更新」或上次下载失败时立即检查。
  boolean due=forceUpdate||db.prefs.getBoolean("updateRetry",false)||now-db.prefs.getLong("pcUpdateCheck",0)>=UPDATE_INTERVAL;
  if(!due)return;
  // 此处账单已落库。安装包的传输或校验失败不应导致整轮账单重发。
  try{
   receiveUpdate(db,link,update);
   db.prefs.edit().remove("updateRetry").putLong("pcUpdateCheck",now).apply();
  }catch(Exception|LinkageError e){
   if(link.pair.toString().equals(db.prefs.getString("pair","")))
    db.prefs.edit().remove("update").putBoolean("updateRetry",true).apply();
  }
 }
 static void receiveUpdate(Store db,Sync.Link link,JSONObject update)throws Exception{
  int current=db.ctx.getPackageManager().getPackageInfo(db.ctx.getPackageName(),0).versionCode;
  if(update==null||update.optInt("version")<=current){
   boolean had=db.prefs.contains("update");
   db.prefs.edit().remove("update").apply();apk(db).delete();
   if(had)try{db.ctx.getSystemService(NotificationManager.class).cancel(9);}catch(Exception ignored){}
   return;
  }
  boolean fresh=!update.toString().equals(db.prefs.getString("update",""));
  if(!verify(db,update)){
   link.post("/apk","");
   if(!verify(db,update)){apk(db).delete();throw new IOException();}
  }
  synchronized(db){
  if(!link.pair.toString().equals(db.prefs.getString("pair","")))return;
  db.prefs.edit().putString("update",update.toString()).apply();
  if(fresh)try{
   NotificationManager nm=db.ctx.getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("updates","版本更新",NotificationManager.IMPORTANCE_DEFAULT));
   Intent open=new Intent(db.ctx,Main.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("installUpdate",true);
   PendingIntent pi=PendingIntent.getActivity(db.ctx,1,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Notification.Builder n=new Notification.Builder(db.ctx,"updates").setSmallIcon(db.ctx.getApplicationInfo().icon).setContentTitle("青简 "+update.optString("name")+" 已推送到手机").setContentText("已下载并校验，点此安装，账单保留").setContentIntent(pi).setAutoCancel(true).addAction(0,"立即安装",pi);
   nm.notify(9,n.build());
  }catch(RuntimeException ignored){}
  }
 }
}
