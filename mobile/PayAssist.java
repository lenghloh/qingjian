package cn.qingjian.book;

import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.os.*;
import android.view.Display;
import android.view.accessibility.*;
import java.util.*;
import java.util.concurrent.*;

public final class PayAssist extends AccessibilityService {
 static volatile boolean connected;
 final ScheduledThreadPoolExecutor worker=new ScheduledThreadPoolExecutor(1);
 volatile int window=-1;
 volatile long generation;
 volatile String pkg="",activity="";
 volatile boolean announced,stopped;
 ScheduledFuture<?> queued;
 long lastScan,lastShot=-3000,shotSession=-1,savedSession=-1;
 String savedAmount="",savedMerchant="";
 long absentSince=-1,retrySession=-1,lastSavedAt=-45000;
 String savedChannel="";
 static boolean repeat(String previous,String current,long elapsed){
  return previous.equals(current)&&elapsed>=0&&elapsed<45000;
 }
 static boolean allowShot(long session,long previous,long now,long last){
  return session!=previous&&now-last>=3000;
 }
 protected void onServiceConnected(){
  super.onServiceConnected();worker.setKeepAliveTime(8,TimeUnit.SECONDS);worker.allowCoreThreadTimeOut(true);
  worker.setRemoveOnCancelPolicy(true);connection(true);
 }
 void connection(boolean live){
  connected=live;Store.get(this).prefs.edit().putBoolean("pageLive",live).apply();
 }
 public void onDestroy(){stopped=true;generation++;connection(false);worker.shutdown();super.onDestroy();}
 public void onInterrupt(){generation++;announced=false;activity="";}
 static String channel(String pkg){
  if("com.tencent.mm".equals(pkg))return "微信支付";
  if("com.eg.android.AlipayGphone".equals(pkg))return "支付宝";
  if("com.samsung.android.spay".equals(pkg)||"com.samsung.android.spaymini".equals(pkg))return "三星钱包";
  if("com.unionpay".equals(pkg))return "云闪付";
  return null;
 }
 static boolean transferResult(String name){
  return name.matches("(?i).*(remittance|transfer)(pay|money|payment|order)?(result|success|finish|complete).*");
 }
 static boolean blocked(String name){
  return name.matches("(?i).*(chatting|conversation|chatui|messaging|password|passwd|edittext|keyboard|redpacket|luckymoney|redenvelope|transferinput|remittanceinput|billlist|billdetail|transactionlist|qrcode|paycode|receivecode|cashierinput).*")||name.matches("(?i).*(remittance|transfer).*")&&!transferResult(name);
 }
 static boolean resultClass(String name){
  return transferResult(name)||name.matches("(?i).*(pay|wallet|trade|cashier|transaction|receipt).*(success|result|finish|orderinfo|complete|receipt).*");
 }
 public void onAccessibilityEvent(AccessibilityEvent e){
  try{
   if(stopped||e==null||!PayReview.enabled(Store.get(this)))return;
   String p=String.valueOf(e.getPackageName()),cls=String.valueOf(e.getClassName());
   if(channel(p)==null)return;
   int id=e.getWindowId();
   boolean state=e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
   if(window!=id||!pkg.equals(p)){
    generation++;window=id;pkg=p;activity="";announced=false;
   }
   if(e.isPassword()||blocked(cls)){
    generation++;announced=false;if(state)activity=cls;
    return;
   }
   if(state&&!cls.startsWith("android.")&&!cls.startsWith("androidx.")&&!cls.equals(activity)){
    generation++;activity=cls;announced=false;
   }
   if(blocked(activity)||transferResult(activity)&&!PayReview.transfers(Store.get(this)))return;
   // Do not inspect click text, message bodies or editable fields.
   if(state&&!cls.startsWith("android.widget."))for(CharSequence title:e.getText()){
    if(title!=null&&title.length()<=12&&PagePayParser.heading(title.toString()))announced=true;
   }
   if(queued!=null&&!queued.isDone()&&!state)return;
   if(queued!=null&&state)queued.cancel(false);
   queued=worker.schedule(()->{
    try{inspect(generation,false);}catch(Exception|LinkageError|OutOfMemoryError ignored){}
   },state?160:360,TimeUnit.MILLISECONDS);
  }catch(RuntimeException ignored){}
 }
 boolean active(long token){
  return !stopped&&token==generation&&PayReview.enabled(Store.get(this))&&!blocked(activity);
 }
 boolean matches(AccessibilityNodeInfo root,long token){
  return root!=null&&active(token)&&root.getWindowId()==window&&pkg.contentEquals(String.valueOf(root.getPackageName()))
    &&!root.isPassword()&&!root.isEditable()&&!blocked(String.valueOf(root.getClassName()));
 }
 static boolean unsafe(AccessibilityNodeInfo n){
  return n.isPassword()||n.isEditable()||blocked(String.valueOf(n.getClassName()));
 }
 // A generic web container needs a success title, never just a payment amount.
 boolean paymentContainer(){
  String name=activity.substring(activity.lastIndexOf('.')+1);
  return resultClass(activity)||name.matches("(?i).*(pay|wallet|cashier|trade|webview|appbrand|uniapp).*");
 }
 boolean title(AccessibilityNodeInfo n,Rect bounds,int depth,int[] budget){
  if(depth>9||--budget[0]<0||!n.isVisibleToUser()||unsafe(n))return false;
  Rect r=new Rect();n.getBoundsInScreen(r);
  if(r.isEmpty()||r.top>bounds.top+bounds.height()*0.34f)return false;
  boolean heading=Build.VERSION.SDK_INT>=28&&n.isHeading();
  if(heading||paymentContainer()||announced){
   if(r.height()<bounds.height()/4&&(heading||Math.abs(r.centerX()-bounds.centerX())<bounds.width()/4)){
    for(CharSequence v:new CharSequence[]{n.getText(),n.getContentDescription()})
     if(v!=null&&v.length()<=20&&PagePayParser.heading(v.toString()))return true;
   }
  }
  for(int i=0;i<n.getChildCount()&&budget[0]>0;i++){
   AccessibilityNodeInfo child=n.getChild(i);
   if(child!=null)try{if(title(child,bounds,depth+1,budget))return true;}finally{child.recycle();}
  }
  return false;
 }
 boolean collect(AccessibilityNodeInfo n,List<String> lines,int depth,int[] budget){
  if(!n.isVisibleToUser())return true;
  if(depth>20||--budget[0]<0||unsafe(n))return false;
  CharSequence text=n.getText();
  if(text==null||text.length()==0)text=n.getContentDescription();
  if(text!=null){
   if(text.length()>512)return false;
   for(String line:text.toString().split("[\\r\\n]+")){
    if(PagePayParser.BAD.matcher(PagePayParser.clean(line)).find())return false;
    if(!line.trim().isEmpty()&&(lines.isEmpty()||!lines.get(lines.size()-1).equals(line)))lines.add(line);
   }
  }
  for(int i=0;i<n.getChildCount();i++){
   AccessibilityNodeInfo child=n.getChild(i);
   if(child!=null)try{if(!collect(child,lines,depth+1,budget))return false;}finally{child.recycle();}
  }
  return true;
 }
 String[] read(long token){
  if(!active(token))return null;
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root==null)return null;
  try{
   if(!matches(root,token))return null;
   Rect rect=new Rect();root.getBoundsInScreen(rect);
   boolean explicit=false;
   AccessibilityWindowInfo win=root.getWindow();
   if(win!=null)try{
    if(!win.isActive()||win.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)return null;
    CharSequence label=win.getTitle();
    if(label!=null)explicit=PagePayParser.heading(label.toString());
   }finally{win.recycle();}
   if(!explicit&&!announced&&!paymentContainer())return null;
   if(!explicit&&!title(root,rect,0,new int[]{64})&&!(announced&&resultClass(activity)))return null;
   List<String> lines=new ArrayList<>();
   if(!collect(root,lines,0,new int[]{200}))return null;
   if((explicit||announced&&resultClass(activity))&&!lines.stream().anyMatch(PagePayParser::heading))lines.add(0,"支付成功");
   String[] parsed=PagePayParser.parse(channel(pkg),lines,transferResult(activity));
   return PagePayParser.transfer(parsed)&&!PayReview.transfers(Store.get(this))?null:parsed;
  }finally{root.recycle();}
 }
 void save(long token,String[] f)throws Exception{
  if(!active(token)||f==null||f[0].isEmpty())return;
  String ch=channel(pkg);
  if(ch==null||!active(token))return;
  long tick=SystemClock.elapsedRealtime();
  if(savedChannel.equals(ch)&&savedAmount.equals(f[0])&&(!savedMerchant.isEmpty()||f[1].isEmpty())
     &&(savedSession==token||repeat(savedChannel,ch,tick-lastSavedAt)))return;
  long now=System.currentTimeMillis();
  PayReview.accept(Store.get(this),true,UUID.randomUUID().toString(),ch,now,now,f);
  savedSession=token;savedAmount=f[0];savedMerchant=f[1];savedChannel=ch;lastSavedAt=tick;
 }
 void inspect(long token,boolean retry)throws Exception{
  long now=SystemClock.elapsedRealtime();
  if(!retry&&lastScan>0&&now-lastScan<300){
   worker.schedule(()->{
    try{if(active(token))inspect(token,false);}catch(Exception|LinkageError|OutOfMemoryError ignored){}
   },300-(now-lastScan),TimeUnit.MILLISECONDS);
   return;
  }
  lastScan=now;
  String[] f=read(token);
  if(!active(token))return;
  if(f==null){if(absentSince<0)absentSince=now;return;}
  // Some WebViews reuse the window ID across consecutive purchases.
  if(absentSince>=0&&now-absentSince>=1500){
   savedSession=-1;shotSession=-1;
  }
  absentSince=-1;
  if(!f[0].isEmpty()){save(token,f);return;}
  if(Build.VERSION.SDK_INT<30||savedSession==token||shotSession==token)return;
  if(!retry){
   if(retrySession==token)return;
   retrySession=token;
   worker.schedule(()->{
    retrySession=-1;
    try{if(active(token))inspect(token,true);}catch(Exception|LinkageError|OutOfMemoryError ignored){}
   },400,TimeUnit.MILLISECONDS);
  }else if(allowShot(token,shotSession,now,lastShot)&&safeDisplay(token)){
   shotSession=token;lastShot=SystemClock.elapsedRealtime();
   Capture.request(this,token,PagePayParser.transfer(f));
  }
 }
 boolean safeDisplay(long token){
  if(!active(token)||getSystemService(android.app.KeyguardManager.class).isKeyguardLocked())return false;
  List<AccessibilityWindowInfo> wins=getWindows();boolean found=false;
  try{
   for(AccessibilityWindowInfo w:wins){
    if(w.getId()==window)found=w.isActive()&&w.isFocused();
    else if(w.getType()!=AccessibilityWindowInfo.TYPE_SYSTEM||w.isActive()||w.isFocused())return false;
   }
   return found;
  }finally{for(AccessibilityWindowInfo w:wins)w.recycle();}
 }
 // Keep API 30 classes out of the service loaded by older Android versions.
 static final class Capture {
  static void request(PayAssist a,long token,boolean transfer){
   TakeScreenshotCallback callback=new TakeScreenshotCallback(){
    public void onFailure(int code){}
    public void onSuccess(ScreenshotResult result){
     Bitmap soft=null;
     try{
      try(android.hardware.HardwareBuffer buffer=result.getHardwareBuffer()){
       if(!a.safeDisplay(token))return;
       String[] current=a.read(token);
       if(current==null)return;
       if(!current[0].isEmpty()){a.save(token,current);return;}
       Bitmap hw=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
       if(hw==null)return;
       try{soft=hw.copy(Bitmap.Config.ARGB_8888,false);}finally{hw.recycle();}
      }
      if(soft==null||!a.active(token))return;
      String text=Ocr.recognize(a,soft);
      String[] f=PagePayParser.parse(channel(a.pkg),Arrays.asList(text.split("[\\r\\n]+")),transfer||transferResult(a.activity));
      if(a.active(token)&&f!=null&&!f[0].isEmpty())a.save(token,f);
     }catch(Exception|LinkageError|OutOfMemoryError ignored){}
     finally{if(soft!=null)soft.recycle();}
    }
   };
   Executor executor=r->{try{a.worker.execute(r);}catch(RejectedExecutionException stopped){r.run();}};
   if(Build.VERSION.SDK_INT>=34)a.takeScreenshotOfWindow(a.window,executor,callback);
   else a.takeScreenshot(Display.DEFAULT_DISPLAY,executor,callback);
  }
 }
}
