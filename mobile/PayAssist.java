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
 // generation invalidates in-flight callbacks. A visit lasts across harmless
 // title/animation updates to one result, but never across a real departure.
 volatile long generation,visit;
 volatile String pkg="",activity="";
 enum Result { NONE, PAYMENT, TRANSFER, BLOCKED }
 volatile Result announced=Result.NONE;
 volatile boolean stopped;
 ScheduledFuture<?> queued;
 long lastScan,lastShot=-3000,shotSession=-1,nextPage;
 // Confined to the single reader thread. No payment history or timeout-based
 // amount filter here: only PayReview can reconcile different events.
 static final class Page {
  final long visit,serial;
  final String channel,id=UUID.randomUUID().toString();
  final boolean transfer;
  long cents;
  String merchant="",reference="";
  long retryToken=-1;
  Page(long visit,long serial,String channel,boolean transfer){
   this.visit=visit;this.serial=serial;this.channel=channel;this.transfer=transfer;
  }
  boolean matches(long visit,String channel,boolean transfer,long amount,String name,String txn){
   return this.visit==visit&&this.channel.equals(channel)&&this.transfer==transfer
     &&(amount==0||cents==0||cents==amount)
     &&(name.isEmpty()||merchant.isEmpty()||name.equals(merchant))
     &&!PagePayParser.distinctReferences(txn,reference);
  }
 }
 Page page;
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
 void resetWindow(){
  generation++;visit++;announced=Result.NONE;activity="";pkg="";window=-1;
  if(queued!=null)queued.cancel(false);
 }
 public void onDestroy(){stopped=true;resetWindow();connection(false);worker.shutdown();super.onDestroy();}
 public void onInterrupt(){resetWindow();}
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
 static Result heading(CharSequence text){
  if(text==null||text.length()>64)return Result.NONE;
  String v=PagePayParser.clean(text.toString());
  if(PagePayParser.BAD.matcher(v).find())return Result.BLOCKED;
  if(!PagePayParser.heading(v))return Result.NONE;
  return v.matches(PagePayParser.TRANSFER+".*")||v.matches("待.{1,32}确认收款")?Result.TRANSFER:Result.PAYMENT;
 }
 static Result combine(Result a,Result b){
  if(a==Result.NONE)return b;
  return b==Result.NONE||a==b?a:Result.BLOCKED;
 }
 public void onAccessibilityEvent(AccessibilityEvent e){
  try{
   if(stopped||e==null)return;
   if(!PayReview.enabled(Store.get(this))){if(window!=-1)resetWindow();return;}
   String p=String.valueOf(e.getPackageName()),cls=String.valueOf(e.getClassName());
   if(channel(p)==null){if(window!=-1)resetWindow();return;}
   int id=e.getWindowId();
   boolean state=e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
   if(window!=id||!pkg.equals(p)){
    resetWindow();window=id;pkg=p;
   }
   if(e.isPassword()||blocked(cls)){
    generation++;visit++;announced=Result.NONE;if(state)activity=cls;
    return;
   }
   if(state&&!cls.startsWith("android.")&&!cls.startsWith("androidx.")&&!cls.equals(activity)){
    generation++;visit++;activity=cls;announced=Result.NONE;
   }
   if(blocked(activity)||transferResult(activity)&&!PayReview.transfers(Store.get(this)))return;
   // Do not inspect click text, message bodies or editable fields.
   if(state){
    Result event=Result.NONE;boolean titled=false;
    if(!cls.startsWith("android.widget."))for(CharSequence title:e.getText()){
     titled|=title!=null&&title.length()>0;
     event=combine(event,heading(title));
    }
    if(event!=announced){
     generation++;
     if(event==Result.BLOCKED||titled&&event==Result.NONE)visit++;
     announced=event;
    }
   }
   if(queued!=null&&!queued.isDone()&&!state)return;
   if(queued!=null&&state)queued.cancel(false);
   long token=generation;
   queued=worker.schedule(()->{
    try{if(active(token))inspect(token,null);}catch(Exception|LinkageError|OutOfMemoryError ignored){}
   },state?160:360,TimeUnit.MILLISECONDS);
  }catch(RuntimeException ignored){}
 }
 boolean active(long token){
  return !stopped&&token==generation&&announced!=Result.BLOCKED&&PayReview.enabled(Store.get(this))&&!blocked(activity);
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
  if(heading||paymentContainer()||announced!=Result.NONE){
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
 // A verified heading can live only in a window title. Preserve its meaning
 // through node collection, the delayed retry and the in-memory OCR fallback.
 static String[] parseResult(String ch,List<String> lines,Result kind,boolean transferClass){
  if(kind==Result.BLOCKED||ch==null)return null;
  boolean transfer=kind==Result.TRANSFER||transferClass;
  if(kind!=Result.NONE&&!lines.stream().anyMatch(PagePayParser::heading)){
   lines=new ArrayList<>(lines);
   lines.add(0,transfer?"转账成功":"支付成功");
  }
  return PagePayParser.parse(ch,lines,transfer);
 }
 String[] read(long token){
  if(!active(token))return null;
  return readRoot(token,getRootInActiveWindow());
 }
 String[] readRoot(long token,AccessibilityNodeInfo root){
  if(root==null)return null;
  try{
   if(!matches(root,token))return null;
   Rect rect=new Rect();root.getBoundsInScreen(rect);
   Result explicit=Result.NONE;boolean titled=false;
   AccessibilityWindowInfo win=root.getWindow();
   if(win!=null)try{
    if(!win.isActive()||win.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)return null;
    CharSequence label=win.getTitle();
    titled=label!=null&&label.length()>0;explicit=heading(label);
   }finally{win.recycle();}
   Result kind=combine(explicit,announced);
   if(kind==Result.BLOCKED||kind==Result.TRANSFER&&!PayReview.transfers(Store.get(this))){
    if(active(token))page=null;
    return null;
   }
   if(kind==Result.NONE&&!paymentContainer())return null;
   if(explicit==Result.NONE&&!title(root,rect,0,new int[]{64})&&!(announced!=Result.NONE&&resultClass(activity))){
    // WebViews often reuse both the activity and the window ID. A visible,
    // titled non-result page ends this visit; a missing root during layout
    // by itself does not.
    if(titled&&root.isVisibleToUser()&&!rect.isEmpty()&&active(token))page=null;
    return null;
   }
   List<String> lines=new ArrayList<>();
   if(!collect(root,lines,0,new int[]{200}))return null;
   String[] parsed=parseResult(channel(pkg),lines,kind,transferResult(activity));
   return PagePayParser.transfer(parsed)&&!PayReview.transfers(Store.get(this))?null:parsed;
  }finally{root.recycle();}
 }
 Page pageFor(String ch,boolean transfer,long amount,String name,String txn){
  if(page==null||!page.matches(visit,ch,transfer,amount,name,txn))
   page=new Page(visit,++nextPage,ch,transfer);
  return page;
 }
 boolean current(long token,Page p){return active(token)&&p==page&&p.visit==visit;}
 void save(long token,String[] f)throws Exception{
  if(!active(token)||f==null||f[0].isEmpty())return;
  String ch=channel(pkg);
  if(ch==null||!active(token))return;
  String name=PayReview.merchantKey(ch,f[1]),txn=PagePayParser.reference(f);
  long amount=Store.cents(f[0]);
  if(amount<=0)return;
  Page p=pageFor(ch,PagePayParser.transfer(f),amount,name,txn);
  if(p.cents>0&&(name.isEmpty()||!p.merchant.isEmpty())&&(txn.isEmpty()||!p.reference.isEmpty()))return;
  if(!current(token,p))return;
  long now=System.currentTimeMillis();
  PayReview.accept(Store.get(this),true,p.id,ch,now,now,f);
  // After the first send, compare only against data PayReview actually saw.
  if(p.cents==0||!name.isEmpty())p.merchant=name;
  if(p.cents==0||!txn.isEmpty())p.reference=txn;
  p.cents=amount;
 }
 void inspect(long token,Page retry)throws Exception{
  long now=SystemClock.elapsedRealtime();
  if(retry==null&&lastScan>0&&now-lastScan<300){
   worker.schedule(()->{
    try{if(active(token))inspect(token,null);}catch(Exception|LinkageError|OutOfMemoryError ignored){}
   },300-(now-lastScan),TimeUnit.MILLISECONDS);
   return;
  }
  lastScan=now;
  String[] f=read(token);
  if(!active(token)||f==null)return;
  if(retry!=null&&(!current(token,retry)||retry.transfer!=PagePayParser.transfer(f)))return;
  if(!f[0].isEmpty()){save(token,f);return;}
  String ch=channel(pkg);
  if(Build.VERSION.SDK_INT<30||ch==null)return;
  String name=PayReview.merchantKey(ch,f[1]),txn=PagePayParser.reference(f);
  Page p=pageFor(ch,PagePayParser.transfer(f),0,name,txn);
  if(p.cents>0||shotSession==p.serial||p.retryToken==token)return;
  // A WebView can expose its merchant/order before it renders the amount.
  // Remember the fingerprints so an unrelated new order gets its own OCR slot.
  if(!name.isEmpty())p.merchant=name;
  if(!txn.isEmpty())p.reference=txn;
  if(retry!=p||now-lastShot<3000){
   p.retryToken=token;
   worker.schedule(()->{
    if(p.retryToken==token)p.retryToken=-1;
    try{if(current(token,p))inspect(token,p);}catch(Exception|LinkageError|OutOfMemoryError ignored){}
   },Math.max(400,3000-(now-lastShot)),TimeUnit.MILLISECONDS);
  }else if(allowShot(p.serial,shotSession,now,lastShot)&&safeDisplay(token)){
   shotSession=p.serial;lastShot=SystemClock.elapsedRealtime();
   Capture.request(this,token,p);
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
  static void request(PayAssist a,long token,Page page){
   boolean transfer=page.transfer;
   TakeScreenshotCallback callback=new TakeScreenshotCallback(){
    public void onFailure(int code){}
    public void onSuccess(ScreenshotResult result){
     Bitmap soft=null;
     try{
      try(android.hardware.HardwareBuffer buffer=result.getHardwareBuffer()){
       if(!a.current(token,page)||!a.safeDisplay(token))return;
       String[] current=a.read(token);
       if(current==null||!a.current(token,page)||transfer!=PagePayParser.transfer(current))return;
       if(!current[0].isEmpty()){a.save(token,current);return;}
       Bitmap hw=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
       if(hw==null)return;
       try{soft=hw.copy(Bitmap.Config.ARGB_8888,false);}finally{hw.recycle();}
      }
      if(soft==null||!a.current(token,page))return;
      String text=Ocr.recognize(a,soft);
      String[] f=parseResult(channel(a.pkg),Arrays.asList(text.split("[\\r\\n]+")),transfer?Result.TRANSFER:Result.PAYMENT,transferResult(a.activity));
      if(a.current(token,page)&&f!=null&&!f[0].isEmpty())a.save(token,f);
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
