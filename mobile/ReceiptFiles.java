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
class ReceiptFiles {
 static File file(Store db,String id){return new File(db.ctx.getDir("receipts",0),UUID.fromString(id).toString());}
 static String save(Store db,Uri u)throws Exception{
  if(!"content".equals(u.getScheme()))throw new IOException();
  String id=UUID.randomUUID().toString();File f=file(db,id);
  try{
   try(InputStream in=db.ctx.getContentResolver().openInputStream(u);OutputStream out=new FileOutputStream(f)){copy(in,out,6000000);}
   android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
   android.graphics.BitmapFactory.decodeFile(f.getPath(),o);
   if(o.outWidth<=0||o.outHeight<=0||o.outWidth>4096||o.outHeight>32000||(long)o.outWidth*o.outHeight>40000000||!(o.outMimeType==null||"image/png".equals(o.outMimeType)||"image/jpeg".equals(o.outMimeType)))throw new IOException();
   db.getWritableDatabase().execSQL("INSERT INTO shots VALUES(?,?,?,?)",new Object[]{id,System.currentTimeMillis(),"排队中","等待本机识别"});
  }catch(Exception e){f.delete();throw e;}
  return id;
 }
 static final String PENDING="state IS NOT '已入账'";
 // Claim a screenshot exactly once, in the same transaction as its entries.
 static boolean markComplete(android.database.sqlite.SQLiteDatabase sql,String id){
  ContentValues done=new ContentValues();done.put("state","已入账");done.put("detail","");
  return sql.update("shots",done,"id=? AND "+PENDING,new String[]{id})==1;
 }
 static void finish(Store db,String id){
  markComplete(db.getWritableDatabase(),id);cleanup(db,id);
 }
 static void cleanup(Store db,String id){
  try{
   File f=file(db,id);
   if(!f.exists()||f.delete())db.getWritableDatabase().delete("shots","id=? AND state='已入账'",new String[]{id});
  }catch(RuntimeException ignored){/* Keep marker; retry after restart. */}
 }
 static void resumeCleanup(Store db){
  ArrayList<String> pending=new ArrayList<>();
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id FROM shots WHERE state='已入账'",null)){
   while(c.moveToNext())pending.add(c.getString(0));
  }
  for(String id:pending)cleanup(db,id);
 }
 static void copy(InputStream in,OutputStream out,int limit)throws IOException{
  byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){limit-=n;if(limit<0)throw new IOException();out.write(buf,0,n);}
 }
}
