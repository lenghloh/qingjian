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
 static void refresh(Store db,Sync.Link link)throws Exception{
  while(true){
   JSONObject page=new JSONObject(link.post("/changes",new JSONObject().put("after",db.seq()).toString()));
   if(!link.pair.toString().equals(db.prefs.getString("pair","")))throw new IOException();
   boolean last=!page.getBoolean("more");
   synchronized(db){
    if(!link.pair.toString().equals(db.prefs.getString("pair","")))throw new IOException();
    db.applyPage(page,last);
    if(last)db.prefs.edit().remove("summary").putLong("pull",System.currentTimeMillis()).apply();
   }
   if(last)break;
  }

 }
}
