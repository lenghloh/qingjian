package cn.qingjian.book;
import android.app.Notification;
import android.service.notification.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
public class Listen extends NotificationListenerService{
 final ExecutorService worker=new ThreadPoolExecutor(0,1,8,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>());
 static volatile boolean connected;
 void connection(boolean live){
  connected=live;Store.get(this).prefs.edit().putBoolean("live",live).apply();
 }
 public void onDestroy(){connection(false);worker.shutdown();super.onDestroy();}
 public void onListenerConnected(){connection(true);}
 public void onListenerDisconnected(){connection(false);}
 public void onNotificationPosted(StatusBarNotification sb){
  Store db=Store.get(this);
  if(sb==null||!db.prefs.getBoolean("active",false))return;
  String pkg=sb.getPackageName(),channel;
  if(pkg==null)return;
  switch(pkg){
   case "com.unionpay":channel="云闪付";break;
   case "com.tencent.mm":channel="微信支付";break;
   case "com.eg.android.AlipayGphone":channel="支付宝";break;
   case "com.samsung.android.spay":case "com.samsung.android.spaymini":channel="三星钱包";break;
   default:channel=db.prefs.getString("bank."+pkg,null);if(channel==null)return;
  }
  Notification n=sb.getNotification();
  if(n==null||n.extras==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
  String title=n.extras.getCharSequence(Notification.EXTRA_TITLE,"").toString().trim();
  if(channel.equals("微信支付")&&!title.matches("微信支付(凭证)?"))return;
  if(Notification.CATEGORY_MESSAGE.equals(n.category)&&!channel.equals("微信支付")&&!channel.equals("支付宝"))return;
  String body=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT,n.extras.getCharSequence(Notification.EXTRA_TEXT,"")).toString();
  if(body.length()>600)return;
  long t=sb.getPostTime();
  String notification=sb.getKey()+"/"+t;
  try{worker.execute(()->{
   try{
    if(!db.prefs.getBoolean("active",false))return;
    String text=body.replaceAll("[\\r\\n]+","，");
    String[] f=Parse.read(title,text);
    if(f==null&&!channel.equals("微信支付")&&!channel.equals("支付宝"))f=Parse.read("交易提醒",title+" "+text);
    if(f==null&&db.prefs.getBoolean(PayReview.REVIEW,false)&&title.matches("支付宝|支付宝支付|微信支付|微信支付凭证|支付成功|付款成功|支付凭证|付款凭证")
       &&(title+" "+text).matches(".*(支付成功|付款成功|已付款|已支付).*")&&!(title+" "+text).matches(".*(失败|退款|撤销|转账|验证码|待付|未支付|收款成功|红包|测试消息).*"))
     f=new String[]{"","","待分类"};
    if(f==null)return;
    db.measure();
    // Providers sometimes reuse a notification slot. Different order numbers
    // must reach reconciliation even if the OS gives both the same post time.
    String ref=PagePayParser.reference(f);
    String event=ref.isEmpty()?notification:notification+"/"+ref;
    String id=UUID.nameUUIDFromBytes(event.getBytes(StandardCharsets.UTF_8)).toString();
    PayReview.accept(db,false,id,channel,t,Journal.notificationTime(body,t),f);
   }catch(Exception ignored){/* Notification parsing never changes the computer sync status. */}
  });}catch(RejectedExecutionException stopped){/* Service has already disconnected. */}
 }
}
