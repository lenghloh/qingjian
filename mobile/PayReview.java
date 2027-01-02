package cn.qingjian.book;

import android.app.*;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import android.view.*;
import static cn.qingjian.book.Screen.*;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.*;

public final class PayReview extends BroadcastReceiver {
 static final String REVIEW="scanReview", EDIT="cn.qingjian.book.REVIEW", ALERT="payment_review", WAIT="payment_watch";
 static final long WINDOW=180000;
 static boolean enabled(Store db){return db.prefs.getBoolean("active",false)&&db.prefs.getBoolean(REVIEW,false);}
 static long start(Store db,String ch){return db.prefs.getLong("scanAt."+ch,0);}
 static boolean armed(Store db,String ch,long now){
  long t=start(db,ch);return enabled(db)&&t>0&&now>=t&&now-t<WINDOW;
 }
 static NotificationManager manager(Store db){return db.ctx.getSystemService(NotificationManager.class);}
 static Notification.Builder notice(Store db,boolean alert){
  String id=alert?ALERT:WAIT;
  manager(db).createNotificationChannel(new NotificationChannel(id,alert?"付款待确认":"扫码识别状态",alert?4:2));
  return new Notification.Builder(db.ctx,id).setSmallIcon(android.R.drawable.ic_menu_edit)
    .setVisibility(Notification.VISIBILITY_SECRET).setOnlyAlertOnce(true);
 }
 static void arm(Store db,String ch,long t){
  if(!enabled(db)||armed(db,ch,t)&&t-start(db,ch)<4000)return;
  db.prefs.edit().putLong("scanAt."+ch,t).apply();
  try{
   manager(db).notify(ch,501,notice(db,false).setContentTitle(ch+" · 等待付款结果")
    .setContentText("3 分钟内留意支付提醒，未确认不会入账").setTimeoutAfter(WINDOW).build());
  }catch(SecurityException ignored){}
 }
 static final Handler handler=new Handler(Looper.getMainLooper());
 static void success(Store db,String ch,long now){
  long token=start(db,ch);
  handler.postDelayed(()->{
   if(!enabled(db)||token!=start(db,ch))return;
   try{offer(db,UUID.randomUUID().toString(),ch,now,now,new String[]{"","","待分类"});}
   catch(Exception ignored){}
  },4500);
 }
 static SQLiteDatabase table(Store db){
  SQLiteDatabase sql=db.getWritableDatabase();
  sql.execSQL("CREATE TABLE IF NOT EXISTS pay_review(id TEXT PRIMARY KEY,at INTEGER,source TEXT,cents INTEGER,data TEXT)");
  return sql;
 }
 static JSONObject get(Store db,String id){
  try(Cursor c=table(db).rawQuery("SELECT data FROM pay_review WHERE id=? AND data IS NOT NULL",new String[]{id})){
   if(c.moveToFirst())return new JSONObject(c.getString(0));
  }catch(JSONException ignored){}
  return null;
 }
 static boolean route(Store db,String id,String ch,long posted,long time,String[] f)throws Exception{
  if(!enabled(db))return false;
  boolean wallet=ch.equals("微信支付")||ch.equals("支付宝");
  if(!wallet&&("三星钱包".equals(ch)||!armed(db,"微信支付",posted)&&!armed(db,"支付宝",posted)))return false;
  if(f!=null&&Math.abs(System.currentTimeMillis()-posted)<WINDOW)offer(db,id,ch,posted,time,f);
  return true;
 }
 static synchronized void offer(Store db,String id,String ch,long posted,long time,String[] f)throws Exception{
  if(!enabled(db))return;
  SQLiteDatabase sql=table(db);
  long cents=Store.cents(f[0]);
  sql.delete("pay_review","data IS NULL AND at<?",new String[]{""+(posted-600000)});
  String key=id;
  try(Cursor c=sql.rawQuery("SELECT id,source,cents,data,at FROM pay_review WHERE at BETWEEN ? AND ? ORDER BY at DESC",
    new String[]{""+(posted-45000),""+(posted+45000)})){
   while(c.moveToNext()){
    boolean same=ch.equals(c.getString(1));
    long old=c.getLong(2);
    if(same&&c.getLong(4)>=start(db,ch)&&cents==0&&old>0)return;
    if(same&&c.getLong(4)>=start(db,ch)&&old==0&&cents>0){
     if(c.isNull(3))return;
     key=c.getString(0);break;
    }
    if(same&&old==cents&&Math.abs(posted-c.getLong(4))<5000&&c.getLong(4)>=start(db,ch)){
     if(c.isNull(3)||new JSONObject(c.getString(3)).optString("merchant").equals(f[1].isEmpty()?ch:f[1]))return;
    }
    if(old==cents&&(!same||cents==0||id.equals(c.getString(0)))){
     if(!same&&walletChannel(ch)&&!walletChannel(c.getString(1))&&!c.isNull(3)){key=c.getString(0);break;}
     if(!same&&walletChannel(ch)&&walletChannel(c.getString(1)))continue;
     return;
    }
   }
  }
  if(key.equals(id)&&DatabaseUtils.longForQuery(sql,"SELECT count(*) FROM pay_review WHERE id=?",new String[]{id})!=0)return;
  Date when=new Date(time);
  JSONObject data=new JSONObject().put("ref",key).put("channel",ch).put("date",new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(when))
    .put("time",new SimpleDateFormat("HH:mm:ss",Locale.US).format(when)).put("type","支出")
    .put("merchant",f[1].isEmpty()?ch:f[1]).put("category",db.recognizedCategory(f[2],false))
    .put("note","").put("project","").put("amount",f[0]).put("cents",cents);
  sql.execSQL("INSERT OR REPLACE INTO pay_review VALUES(?,?,?,?,?)",new Object[]{key,posted,ch,cents,data.toString()});
  manager(db).cancel(ch,501);
  db.prefs.edit().putLong("reviewChanged",SystemClock.elapsedRealtimeNanos()).apply();
  try{notifyDraft(db,key,data);}catch(SecurityException ignored){}
 }
 static boolean walletChannel(String ch){return "微信支付".equals(ch)||"支付宝".equals(ch);}
 static PendingIntent action(Store db,String id,String op){
  boolean edit=EDIT.equals(op);
  Intent i=new Intent(db.ctx,edit?Main.class:PayReview.class).setAction(op).setData(android.net.Uri.parse("qingjian://review/"+id));
  int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
  return edit?PendingIntent.getActivity(db.ctx,0,i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
   :PendingIntent.getBroadcast(db.ctx,0,i,flags);
 }
 static String summary(JSONObject d){
  return (d.optLong("cents")>0?"¥"+d.optString("amount"):"待补金额")+" · "+d.optString("merchant")+" · "+d.optString("category");
 }
 static void notifyDraft(Store db,String id,JSONObject d){
  PendingIntent edit=action(db,id,EDIT);
  Notification.Builder b=notice(db,true).setContentTitle(d.optString("channel")+" · 要记这笔吗？")
   .setContentText(summary(d)).setContentIntent(edit);
  if(d.optLong("cents")>0)b.addAction(0,"确认记账",action(db,id,"save"));
  b.addAction(0,"修改",edit).addAction(0,"忽略",action(db,id,"skip"));
  manager(db).notify(id,502,b.build());
 }
 static synchronized boolean finish(Store db,String id,JSONObject edited,boolean skip){
  SQLiteDatabase sql=table(db);
  sql.beginTransaction();
  try{
   JSONObject d=get(db,id);
   if(d==null)return false;
   if(!skip){
    if(edited!=null)d=edited;
    if(d.optLong("cents")<=0)return false;
    sql.execSQL("INSERT OR IGNORE INTO entries(id,stamp,data,state,day) VALUES(?,?,?,?,?)",
     new Object[]{id,System.currentTimeMillis(),d.toString(),"本机",d.optString("date")});
   }
   sql.execSQL("UPDATE pay_review SET data=NULL WHERE id=?",new Object[]{id});
   sql.setTransactionSuccessful();
  }finally{sql.endTransaction();}
  db.prefs.edit().putLong("reviewChanged",SystemClock.elapsedRealtimeNanos()).apply();
  manager(db).cancel(id,502);
  if(!skip)db.schedule();
  return true;
 }
 public void onReceive(Context context,Intent intent){
  if(intent.getData()==null||!("save".equals(intent.getAction())||"skip".equals(intent.getAction())))return;
  boolean skip="skip".equals(intent.getAction());
  if(finish(Store.get(context),intent.getData().getLastPathSegment(),null,skip))
   Toast.makeText(context,skip?"已忽略":"已记账",Toast.LENGTH_SHORT).show();
 }
 static void edit(Main a,String id){
  JSONObject d=get(a.db,id);
  if(d==null){a.say("这笔已处理");return;}
  Journal.Item x=new Journal.Item();
  x.memo=d.optString("note");x.kind=d.optString("type","支出");
  x.reimbursable=Store.reimbursable(d);x.cat=d.optString("category");x.amount=d.optString("amount");x.title=d.optString("merchant");x.time=d.optString("time");x.date=d.optString("date");
  if(x.amount.isEmpty()&&d.optLong("cents")>0)x.amount=String.format(Locale.US,"%.2f",d.optLong("cents")/100.0);
  a.editDraft(x,()->{
   try{
    d.put("amount",x.amount).put("cents",x.cents()).put("merchant",x.title).put("category",x.cat)
     .put("date",x.date).put("time",x.time).put("note",x.memo).put("type",x.kind).put("reimbursable",x.reimbursable);
    boolean saved=finish(a.db,id,d,false);
    a.say(saved?"已记账":"这笔已处理");a.draw();
    if(saved)a.autoSend();
   }catch(Exception bad){a.say("未能保存，请在待确认中重试");}
  },"确认记账");
 }
 static void list(Main a){
  List<String> ids=new ArrayList<>();
  Map<String,JSONObject> items=new HashMap<>();
  try(Cursor c=table(a.db).rawQuery("SELECT id,data FROM pay_review WHERE data IS NOT NULL ORDER BY at DESC",null)){
   while(c.moveToNext())try{
    String key=c.getString(0);
    items.put(key,new JSONObject(c.getString(1)));ids.add(key);
   }catch(JSONException ignored){}
  }
  if(ids.isEmpty()){a.say("暂无待确认付款");return;}
  ListView list=new ListView(a);list.setDivider(null);
  list.setPadding(a.dp(14),0,a.dp(14),0);
  Sheet panel=new Sheet(a,"待确认付款","确认后才会计入账本",list);
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return ids.size();}
   public JSONObject getItem(int n){return items.get(ids.get(n));}
   public long getItemId(int n){return n;}
   void resolve(String id,boolean skip){
    if(!finish(a.db,id,null,skip))a.say("这笔已处理");
    else if(!skip)a.autoSend();
    ids.remove(id);notifyDataSetChanged();
    if(ids.isEmpty())panel.dialog.dismiss();
    a.draw();
   }
   public View getView(int n,View old,ViewGroup parent){
    String id=ids.get(n);JSONObject item=getItem(n);
    LinearLayout card=a.layout(false);
    card.setPadding(a.dp(12),a.dp(14),a.dp(12),a.dp(12));card.setBackground(a.cardBg(16));
    card.addView(a.num(a.label(summary(item),16,INK,true)));
    a.space(card,5);
    card.addView(a.num(a.label(item.optString("date")+" "+item.optString("time")+" · "+item.optString("channel"),12,SUB,false)));
    LinearLayout actions=a.layout(true);a.space(card,12);card.addView(actions);
    TextView ignore=a.amountLabel("忽略",14,SUB),modify=a.amountLabel("修改",14,GREEN);
    ignore.setBackground(a.pressFillBg(SUBTLE,0x180d6b5d,14));
    modify.setBackground(a.ripple(a.strokeBox(WHITE,LINE,1,14),0x180d6b5d,14));
    ignore.setOnClickListener(v->resolve(id,true));
    modify.setOnClickListener(v->{panel.dialog.dismiss();edit(a,id);});
    for(TextView button:new TextView[]{ignore,modify}){
     button.setGravity(Gravity.CENTER);a.pressable(button);
     actions.addView(button,new LinearLayout.LayoutParams(0,a.dp(42),1));a.space(actions,6);
    }
    boolean valid=item.optLong("cents")>0;
    TextView save=a.amountLabel("确认记账",14,valid?WHITE:MUTED);
    save.setGravity(Gravity.CENTER);save.setBackground(a.pressFillBg(valid?GREEN:SUBTLE,0x30ffffff,14));
    save.setOnClickListener(v->resolve(id,false));save.setEnabled(valid);a.pressable(save);
    actions.addView(save,new LinearLayout.LayoutParams(0,a.dp(42),1.55f));
    LinearLayout row=a.layout(false);row.addView(card);a.space(row,10);return row;
   }
  });
  panel.dialog.show();
 }
 static void disarm(Store db){
  db.prefs.edit().remove("scanAt.微信支付").remove("scanAt.支付宝").apply();
  for(String ch:new String[]{"微信支付","支付宝"})manager(db).cancel(ch,501);
 }
 static void settings(Main a,LinearLayout card){
  boolean on=a.db.prefs.getBoolean(REVIEW,false);
  LinearLayout modes=a.layout(true);modes.setPadding(a.dp(4),a.dp(4),a.dp(4),a.dp(4));
  modes.setBackground(a.box(SUBTLE,16));
  for(int i=0;i<2;i++){
   boolean review=i==1,chosen=review==on;
   TextView t=a.label(review?"扫码先确认":"直接入账",14,chosen?WHITE:SUB,true);
   t.setGravity(Gravity.CENTER);t.setSelected(chosen);
   t.setBackground(a.pressFillBg(chosen?GREEN:0,chosen?0x30ffffff:0x180d6b5d,13));
   t.setOnClickListener(v->{
    if(review)explain(a,on);
    else if(on){a.db.prefs.edit().remove(REVIEW).apply();disarm(a.db);a.draw();}
   });
   a.pressable(t);modes.addView(t,new LinearLayout.LayoutParams(0,a.dp(42),1));
  }
  LinearLayout.LayoutParams lp=a.size(-1,-2);lp.setMargins(a.pad,0,a.pad,0);card.addView(modes,lp);
  String hint=on?"微信、支付宝付款先确认再入账。"+(PayAssist.connected?"":"点「扫码先确认」授权扫码识别。"):"识别微信、支付宝和三星钱包的支付通知，自动记账。";
  TextView desc=a.label(hint,12,MUTED,false);desc.setPadding(a.pad,a.dp(9),a.pad,a.dp(14));desc.setLineSpacing(a.dp(3),1);
  card.addView(desc);
  a.fullDivider(card);
  long n=DatabaseUtils.longForQuery(table(a.db),"SELECT count(*) FROM pay_review WHERE data IS NOT NULL",null);
  if((on||n>0)&&!manager(a.db).areNotificationsEnabled()){
   a.settingsRow(card,"允许发送确认通知",v->{
    if(Build.VERSION.SDK_INT>=33&&!a.db.prefs.getBoolean("reviewAsked",false)){
     a.db.prefs.edit().putBoolean("reviewAsked",true).apply();
     a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},91);
    }else try{a.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName()));}
    catch(ActivityNotFoundException e){a.say("请在系统设置中允许青简发送通知");}
   });
   a.fullDivider(card);
  }
  a.settingsRowBadge(card,"待确认付款",n+" 笔",n>0,v->list(a));
 }
 static void explain(Main a,boolean on){
   LinearLayout tips=a.layout(false);tips.setPadding(a.dp(14),0,a.dp(14),0);
   String[][] blocks={
    {"授权方式","允许支付通知识别和青简发送通知，再在无障碍设置中启用「青简 · 扫码付款」。"},
    {"只留意付款操作","仅匹配微信和支付宝的点击与窗口切换。打开扫一扫或付款码后留意 3 分钟，不截图、不读取二维码。"},
    {"确认后记账","即使未检测到扫码，微信和支付宝付款通知也会等你确认。未确认不入账、不同步，可随时暂停。"}
   };
   for(String[] block:blocks){
    LinearLayout info=a.layout(false);info.setBackground(a.cardBg(16));
    info.setPadding(a.dp(14),a.dp(12),a.dp(14),a.dp(12));
    info.addView(a.label(block[0],14,GREEN,true));a.space(info,5);
    info.addView(a.label(block[1],14,SUB,false));tips.addView(info);a.space(tips,8);
   }
   Sheet b=new Sheet(a,"扫码付款确认",null,tips);
   b.action("取消",false,null);
   b.action(on?"无障碍设置":"开启并去授权",true,()->{
    a.db.prefs.edit().putBoolean(REVIEW,true).apply();a.draw();
    try{a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(Exception e){a.say("请在系统设置中打开无障碍服务");}
   });b.dialog.show();
 }
}
