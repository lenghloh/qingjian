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
   case "com.tencent.mm":channel="微信支付";break;
   case "com.eg.android.AlipayGphone":channel="支付宝";break;
   case "com.samsung.android.spay":case "com.samsung.android.spaymini":channel="三星钱包";break;
   default:channel=db.prefs.getString("bank."+pkg,null);if(channel==null)return;
  }
  Notification n=sb.getNotification();
  if(n==null||n.extras==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
  String title=n.extras.getCharSequence(Notification.EXTRA_TITLE,"").toString().trim();
  if(channel.equals("微信支付")&&!title.matches("微信支付(凭证)?")&&!(PayReview.armed(db,channel,sb.getPostTime())&&title.matches("支付成功|付款成功|付款凭证|支付凭证")))return;
  if(Notification.CATEGORY_MESSAGE.equals(n.category)&&!channel.equals("微信支付")&&!channel.equals("支付宝"))return;
  String body=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT,n.extras.getCharSequence(Notification.EXTRA_TEXT,"")).toString();
  if(body.length()>600)return;
  long t=sb.getPostTime();
  String id=UUID.nameUUIDFromBytes((sb.getKey()+"/"+t).getBytes(StandardCharsets.UTF_8)).toString();
  try{worker.execute(()->{
   try{
    if(!db.prefs.getBoolean("active",false))return;
    String text=body.replaceAll("[\\r\\n]+","，");
    String[] f=Parse.read(title,text);
    if(f==null&&PayReview.armed(db,channel,t)&&title.matches("支付宝|支付宝支付|微信支付|微信支付凭证|支付成功|付款成功|支付凭证|付款凭证")
       &&(title+" "+text).matches(".*(支付成功|付款成功|已付款|已支付).*")&&!(title+" "+text).matches(".*(失败|退款|撤销|转账|验证码|待付|未支付|收款成功|红包|测试消息).*"))
     f=new String[]{"","","待分类"};
    if(f==null&&!channel.equals("微信支付")&&!channel.equals("支付宝"))f=Parse.read("交易提醒",title+" "+text);
    if(PayReview.route(db,id,channel,t,Journal.notificationTime(body,t),f))return;
    if(f==null){
     if(!(title+" "+text).matches(".*(消费|支付成功|付款成功|支出|支付凭证|微信支付|交易提醒).*"))return;
     f=new String[]{"","","待分类"};
    }
    db.measure();
    db.add(id,Journal.notificationTime(body,t),channel,f,false);
   }catch(Exception e){db.prefs.edit().putString("msg","有通知解析失败，请核对账单").apply();}
  });}catch(RejectedExecutionException stopped){/* Service has already disconnected. */}
 }
}
