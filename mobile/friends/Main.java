package cn.qingjian.book;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;

public class Main extends BookActivity{
 static final int CHOOSE_APK=71,ALLOW_INSTALL=72,INSTALL=73;
 static final String MIME="application/vnd.android.package-archive";
 private boolean checking;
 @Override void autoSend(){}
 @Override String editionTitle(){return "版本更新";}
 @Override boolean isEditionAction(String name){return name.equals("选择安装包");}
 @Override void editionRow(LinearLayout card){settingsRow(card,"版本更新",v->openEdition());}
 @Override void editionSettings(){
  String version="";
  try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException ignored){}
  space(col,12);
  LinearLayout card=layout(false);card.setBackground(cardBg(18));card.setPadding(pad,pad,pad,pad);
  card.addView(label("青简记账 · 朋友版",16,INK,true));space(card,6);
  card.addView(label("当前版本  "+version,14,GREEN,true));col.addView(card);
  space(col,10);
  txt("先将收到的朋友版 APK 保存到手机，再选择文件。通过校验后，按系统提示更新即可保留本机账单。",14);
  space(col,8);
  if(checking)txt("正在校验安装包…",15);
  else button("选择安装包",v->chooseApk());
 }
 private void chooseApk(){
  // 有些聊天应用保存的文件只带通用 MIME，交给系统包解析器检查内容。
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
    .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
  try{startActivityForResult(i,CHOOSE_APK);}catch(ActivityNotFoundException e){say("请先启用系统文件管理器");}
 }
 static String problem(PackageInfo current,PackageInfo next){
  if(next==null)return "无法读取安装包，请选择完整的 APK 文件";
  if(!current.packageName.equals(next.packageName))return "请选择青简记账朋友版安装包";
  if(current.signatures==null||current.signatures.length==0||!Arrays.equals(current.signatures,next.signatures))
   return "安装包签名不一致，已停止更新";
  if(next.versionCode<=current.versionCode)return "所选版本不高于当前版本，无需更新";
  return null;
 }
 private void checkFile(Uri source){
  if(checking)return;
  checking=true;draw();
  new Thread(()->{
   File temp=null;
   try{
    File apk=ApkProvider.file(this);
    if(!"content".equals(source.getScheme()))throw new IOException();
    temp=File.createTempFile("candidate-",".apk",getCacheDir());
    try(InputStream in=getContentResolver().openInputStream(source);OutputStream out=new FileOutputStream(temp)){
     if(in==null)throw new IOException();
     ReceiptFiles.copy(in,out,96<<20);
    }
    PackageManager pm=getPackageManager();
    PackageInfo current=pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNATURES);
    PackageInfo next=pm.getPackageArchiveInfo(temp.getPath(),PackageManager.GET_SIGNATURES);
    String error=problem(current,next);
    if(error!=null){complete(error,null);return;}
    Files.move(temp.toPath(),apk.toPath(),StandardCopyOption.REPLACE_EXISTING);
    complete(null,next.versionName==null?String.valueOf(next.versionCode):next.versionName);
   }catch(Exception e){complete("读取失败，请检查文件和手机存储空间",null);}
   finally{if(temp!=null)temp.delete();}
  },"local-update").start();
 }
 private void complete(String error,String version){
  runOnUiThread(()->{
   checking=false;
   if(isDestroyed()||isFinishing()||!editionPage||addStep!=0||!db.visible)return;
   draw();
   if(error!=null){say(error);return;}
   new AlertDialog.Builder(this).setTitle("更新至 "+version+"？")
    .setMessage("签名已通过校验。覆盖安装会保留账单和分类。")
    .setNegativeButton("取消",(d,i)->ApkProvider.file(this).delete())
    .setOnCancelListener(d->ApkProvider.file(this).delete())
    .setPositiveButton("继续更新",(d,i)->install()).show();
  });
 }
 private void install(){
  try{
   if(!getPackageManager().canRequestPackageInstalls()){
    say("请允许青简安装更新，返回后继续");
    startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),ALLOW_INSTALL);
    return;
   }
   Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(ApkProvider.uri(this),MIME)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).putExtra(Intent.EXTRA_RETURN_RESULT,true);
   startActivityForResult(i,INSTALL);
  }catch(Exception e){say("请在系统文件管理器中打开原安装包");}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==CHOOSE_APK&&result==RESULT_OK&&data!=null&&data.getData()!=null)checkFile(data.getData());
  if(request==INSTALL)ApkProvider.file(this).delete();
  if(request==ALLOW_INSTALL){
   if(getPackageManager().canRequestPackageInstalls())install();
   else{ApkProvider.file(this).delete();say("未授权安装更新，账单不受影响");}
  }
 }
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  // 覆盖安装成功后及时清理旧安装包副本。
  if(b==null)ApkProvider.file(this).delete();
 }
}
