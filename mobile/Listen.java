package cn.qingjian.book;
import android.app.Notification;
import android.service.notification.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
public class Listen extends NotificationListenerService{
 final ExecutorService worker=new ThreadPoolExecutor(0,1,8,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>());
 public void onDestroy(){worker.shutdown();super.onDestroy();}
 public void onListenerConnected(){Store.get(this).prefs.edit().putBoolean("live",true).apply();}
 public void onListenerDisconnected(){Store.get(this).prefs.edit().putBoolean("live",false).apply();}
 public void onNotificationPosted(StatusBarNotification sb){
  Store db=Store.get(this);
  if(!db.prefs.getBoolean("active",false))return;
  String pkg=sb.getPackageName(),channel;
  switch(pkg){
   case "com.tencent.mm":channel="微信支付";break;
   case "com.eg.android.AlipayGphone":channel="支付宝";break;
   case "com.samsung.android.spay":case "com.samsung.android.spaymini":channel="三星钱包";break;
   default:channel=db.prefs.getString("bank."+pkg,null);if(channel==null)return;
  }
  Notification n=sb.getNotification();
  if(n.extras==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
  String title=n.extras.getCharSequence(Notification.EXTRA_TITLE,"").toString().trim();
  if(channel.equals("微信支付")&&!title.matches("微信支付(凭证)?"))return;
  if(Notification.CATEGORY_MESSAGE.equals(n.category)&&!channel.equals("微信支付")&&!channel.equals("支付宝"))return;
  String body=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT,n.extras.getCharSequence(Notification.EXTRA_TEXT,"")).toString();
  if(body.length()>600)return;
  long t=sb.getPostTime();
  String id=UUID.nameUUIDFromBytes((sb.getKey()+"/"+t).getBytes(StandardCharsets.UTF_8)).toString();
  worker.execute(()->{
   try{
    String text=body.replaceAll("[\\r\\n]+","，");
    String[] f=Parse.read(title,text);
    if(f==null&&!channel.equals("微信支付")&&!channel.equals("支付宝"))f=Parse.read("交易提醒",title+" "+text);
    if(f==null){
     if(!(title+" "+text).matches(".*(消费|支付成功|付款成功|支出|支付凭证|微信支付|交易提醒).*"))return;
     f=new String[]{"","","待分类"};
    }
    db.measure();
    db.add(id,Journal.notificationTime(body,t),channel,f,false);
   }catch(Exception e){db.prefs.edit().putString("msg","有通知解析失败，请核对账单").apply();}
  });
 }
}
