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
 static final String REVIEW="scanReview", PAGE="payPage", EDIT="cn.qingjian.book.REVIEW", ALERT="payment_review";
 static boolean transfers(Store db){return enabled(db)&&db.prefs.getBoolean("includeTransfers",true);}
 static boolean enabled(Store db){return db.prefs.getBoolean(PAGE,false);}
 static NotificationManager manager(Store db){return db.ctx.getSystemService(NotificationManager.class);}
 static Notification.Builder notice(Store db){
  manager(db).createNotificationChannel(new NotificationChannel(ALERT,"付款待确认",4));
  return new Notification.Builder(db.ctx,ALERT).setSmallIcon(android.R.drawable.ic_menu_edit)
    .setVisibility(Notification.VISIBILITY_SECRET).setOnlyAlertOnce(true);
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
 static long count(Store db){
  return DatabaseUtils.longForQuery(table(db),"SELECT count(*) FROM pay_review WHERE data IS NOT NULL",null);
 }
 static void changed(Store db){
  db.prefs.edit().putLong("reviewChanged",SystemClock.elapsedRealtimeNanos()).apply();
 }
 // Both workers and the confirmation receiver serialize here. Keep a short-lived
 // receipt after sync, dismissal or confirmation even if entries has been drained.
 static synchronized void accept(Store db,boolean page,String id,String ch,long posted,long time,String[] f)throws Exception{
  if(!(page?enabled(db):db.prefs.getBoolean("active",false))||f==null||f.length<3)return;
  long cents=Store.cents(f[0]),now=System.currentTimeMillis();
  boolean transfer=PagePayParser.transfer(f);
  if(transfer&&(!page||!transfers(db)))return;
  boolean review=transfer||db.prefs.getBoolean(REVIEW,false);
  if(cents<=0&&(!review||page))return;
  String merchant=f[1]==null||f[1].trim().isEmpty()?ch:f[1].trim();
  String category=db.recognizedCategory(f[2],false);
  SQLiteDatabase sql=table(db);
  JSONObject data=null;boolean merged=false,pending=review;
  sql.beginTransaction();
  try{
   sql.delete("pay_review","data IS NULL AND at<?",new String[]{""+(now-600000)});
   if(DatabaseUtils.longForQuery(sql,"SELECT EXISTS(SELECT 1 FROM entries WHERE id=?) OR EXISTS(SELECT 1 FROM pay_review WHERE id=?)",new String[]{id,id})!=0)return;
   String range=" BETWEEN ? AND ?";
   String lo=""+(now-60000),hi=""+(now+60000);
   // Delivery time controls the live window, not the transaction time printed in the message.
   if(!page&&posted>0&&posted<now-60000)time=Math.min(time,posted);
   try(Cursor c=sql.rawQuery("SELECT id,source,cents,data,1 FROM pay_review WHERE at"+range+
     " UNION ALL SELECT id,'',0,data,0 FROM entries WHERE stamp"+range+" AND "+Store.LOCAL_ROWS,
     new String[]{lo,hi,lo,hi})){
    while(c.moveToNext()){
     boolean receipt=c.getInt(4)==1;
     String key=c.getString(0);
     JSONObject old=c.isNull(3)?db.local(key):new JSONObject(c.getString(3));
     String source=receipt?c.getString(1):old.optString("channel");
     long prior=receipt?c.getLong(2):old.optLong("cents");
     boolean same=ch.equals(source);
     if(old!=null&&transfer!=old.optBoolean("personalTransfer"))continue;
     if(old!=null&&!"支出".equals(old.optString("type","支出")))continue;
     if(!same&&(old==null||merchant.equals(ch)||!merchant.equals(old.optString("merchant"))))continue;
     boolean fillAmount=same&&receipt&&prior==0&&cents>0;
     if(prior!=cents&&!fillAmount&&!(same&&cents==0))continue;
     if(old==null)return;
     if(fillAmount&&c.isNull(3))return;
     boolean fillName=cents>0&&!merchant.equals(ch)&&source.equals(old.optString("merchant"));
     if(!fillName&&!fillAmount)return;
     if(fillName){
      old.put("merchant",merchant);
      String priorCategory=old.optString("category");
      if(priorCategory.isEmpty()||"待分类".equals(priorCategory)||"其他".equals(priorCategory))old.put("category",category);
     }
     if(fillAmount)old.put("cents",cents).put("amount",f[0]);
     pending=receipt&&!c.isNull(3);
     if(pending)sql.execSQL("UPDATE pay_review SET data=?,cents=? WHERE id=?",new Object[]{old.toString(),cents,key});
     else sql.execSQL("UPDATE entries SET data=? WHERE id=?",new Object[]{old.toString(),key});
     merged=true;data=old;id=key;break;
    }
   }
   if(!merged){
    Date when=new Date(time);
    String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(when);
    data=new JSONObject().put("ref",id).put("channel",ch).put("date",day)
      .put("time",new SimpleDateFormat("HH:mm:ss",Locale.US).format(when)).put("type","支出")
      .put("merchant",merchant).put("category",category).put("note","").put("project",Topics.activeFor(db,day)).put("amount",f[0]).put("cents",cents);
    if(transfer)data.put("personalTransfer",true);
    if(!review)sql.execSQL("INSERT INTO entries(id,stamp,data,state,day) VALUES(?,?,?,?,?)",new Object[]{id,now,data.toString(),"本机",data.optString("date")});
    sql.execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{id,now,ch,cents,review?data.toString():null});
   }
   sql.setTransactionSuccessful();
  }finally{sql.endTransaction();}
  changed(db);
  if(pending){
   try{if(manager(db).areNotificationsEnabled())notifyDraft(db,id,data);}catch(RuntimeException ignored){}
  }else{
   db.schedule();
   if(!merged){
    String msg="已自动记账："+Topics.display(category)+" ¥"+String.format(Locale.US,"%.2f",cents/100.0);
    new Handler(Looper.getMainLooper()).post(()->Toast.makeText(db.ctx,msg,Toast.LENGTH_SHORT).show());
   }
  }
 }
 static PendingIntent action(Store db,String id,String op){
  boolean edit=EDIT.equals(op);
  Intent i=new Intent(db.ctx,edit?Main.class:PayReview.class).setAction(op).setData(android.net.Uri.parse("qingjian://review/"+id));
  int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
  return edit?PendingIntent.getActivity(db.ctx,0,i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
   :PendingIntent.getBroadcast(db.ctx,0,i,flags);
 }
 static String summary(JSONObject d){
  String category=d.optString("category"),merchant=d.optString("merchant");
  // An absent payee is stored as the channel name by accept().
  if(merchant.equals(d.optString("channel")))merchant="";
  String title=Topics.title(category,merchant,d.optString("note"));
  String amount=d.optLong("cents")>0?"¥"+d.optString("amount"):"待补金额";
  String path=Topics.display(category);
  return amount+" · "+title+(path.isEmpty()||title.equals(path)?"":" · "+path);
 }
 static void notifyDraft(Store db,String id,JSONObject d){
  PendingIntent edit=action(db,id,EDIT);
  Notification.Builder b=notice(db).setContentTitle(d.optString("channel")+" · 要记这笔吗？")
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
  x.project=d.optString("project");x.memo=d.optString("note");x.kind=d.optString("type","支出");
  x.reimbursable=Store.reimbursable(d);x.cat=d.optString("category");x.amount=d.optString("amount");x.title=d.optString("merchant");x.time=d.optString("time");x.date=d.optString("date");
  if(x.amount.isEmpty()&&d.optLong("cents")>0)x.amount=String.format(Locale.US,"%.2f",d.optLong("cents")/100.0);
  a.editDraft(x,()->{
   try{
    d.put("project",x.project).put("amount",x.amount).put("cents",x.cents()).put("merchant",x.title).put("category",x.cat)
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
    card.addView(a.num(a.label(item.optString("date")+" "+item.optString("time")+" · "+item.optString("channel")+(item.optBoolean("personalTransfer")?" · 个人转账":""),12,SUB,false)));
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
 static void settings(Main a,LinearLayout card){
  if(enabled(a.db)){
   Switch sw=new Switch(a);sw.setText("包含个人转账（进待确认）");sw.setTextColor(SUB);sw.setTextSize(14);
   sw.setPadding(a.pad,0,a.pad,a.dp(6));sw.setMinHeight(a.dp(46));sw.setChecked(transfers(a.db));
   sw.setOnCheckedChangeListener((v,checked)->a.db.prefs.edit().putBoolean("includeTransfers",checked).apply());
   card.addView(sw);
  }
  boolean on=a.db.prefs.getBoolean(REVIEW,false);
  LinearLayout modes=a.layout(true);modes.setPadding(a.dp(4),a.dp(4),a.dp(4),a.dp(4));
  modes.setBackground(a.box(SUBTLE,16));
  for(int i=0;i<2;i++){
   boolean review=i==1,chosen=review==on;
   TextView t=a.label(review?"先确认再入账":"直接入账",14,chosen?WHITE:SUB,true);
   t.setGravity(Gravity.CENTER);t.setSelected(chosen);
   t.setBackground(a.pressFillBg(chosen?GREEN:0,chosen?0x30ffffff:0x180d6b5d,13));
   t.setOnClickListener(v->{
    a.db.prefs.edit().putBoolean(REVIEW,review).apply();a.draw();
   });
   a.pressable(t);modes.addView(t,new LinearLayout.LayoutParams(0,a.dp(42),1));
  }
  LinearLayout.LayoutParams lp=a.size(-1,-2);lp.setMargins(a.pad,0,a.pad,0);card.addView(modes,lp);
  String hint="支付页仅在支付成功页本地识别，不读取聊天与输入内容。通知可补充免密扣款和自动续费。"+(on?"请在明细页核对后入账。":"有金额时直接记入账本。");
  TextView desc=a.label(hint,12,MUTED,false);desc.setPadding(a.pad,a.dp(9),a.pad,a.dp(14));desc.setLineSpacing(a.dp(3),1);
  card.addView(desc);
  a.fullDivider(card);
  long n=count(a.db);
  if(on&&!manager(a.db).areNotificationsEnabled()){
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
 static void explain(Main a){
   LinearLayout tips=a.layout(false);tips.setPadding(a.dp(14),0,a.dp(14),0);
   String[][] blocks={
    {"授权方式","在无障碍设置中启用「青简 · 支付页识别」，无需通知使用权。"},
    {"本机处理","仅识别微信、支付宝、三星钱包和云闪付的支付成功页。微信与支付宝个人转账默认只进待确认，可单独关闭。控件缺少金额时，Android 11 及以上会尝试一次内存截图识别，截图不保存、不上传。"},
    {"随时暂停","不会代你操作。受保护页面可能无法识别，建议先选「先确认再入账」核对。"}
   };
   for(String[] block:blocks){
    LinearLayout info=a.layout(false);info.setBackground(a.cardBg(16));
    info.setPadding(a.dp(14),a.dp(12),a.dp(14),a.dp(12));
    info.addView(a.label(block[0],14,GREEN,true));a.space(info,5);
    info.addView(a.label(block[1],14,SUB,false));tips.addView(info);a.space(tips,8);
   }
   Sheet b=new Sheet(a,"支付页自动识别",null,tips);
   b.action("取消",false,null);
   b.action(PayAssist.connected?"开启":"开启并去授权",true,()->{
    a.db.prefs.edit().putBoolean(PAGE,true).apply();a.draw();
    if(PayAssist.connected)return;
    try{a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(Exception e){a.say("请在系统设置中打开无障碍服务");}
   });b.dialog.show();
 }
}
