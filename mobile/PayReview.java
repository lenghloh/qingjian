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
 static int openDialogs;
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
 // Keep the old five-column pay_review table readable by older builds. A
 // short-lived companion record holds fingerprints and the mirror key only,
 // never an extra copy of the bill, payee or payment number.
 static final long WINDOW=60000L,RETENTION=600000L;
 static void receiptTable(SQLiteDatabase sql){
  sql.execSQL("CREATE TABLE IF NOT EXISTS pay_match(id TEXT PRIMARY KEY,stamp INTEGER NOT NULL,merchant TEXT,txn TEXT,transfer INTEGER,pc INTEGER,unclassified INTEGER)");
 }
 // Called inside Store.confirmLocal's transaction, before the local row leaves.
 static void synced(SQLiteDatabase sql,String id,long pc){
  if(DatabaseUtils.longForQuery(sql,"SELECT EXISTS(SELECT 1 FROM sqlite_master WHERE type='table' AND name='pay_match')",null)==0)return;
  sql.execSQL("UPDATE pay_match SET pc=? WHERE id=? AND stamp>=?",new Object[]{pc,id,System.currentTimeMillis()-WINDOW});
 }
 static String merchantKey(String channel,String name){
  if(name==null||name.isEmpty()||name.equals(channel)||"未标明商户".equals(name))return "";
  return PagePayParser.fingerprint(PagePayParser.clean(name).toLowerCase(Locale.ROOT));
 }
 static boolean unknown(String cat){return cat.isEmpty()||"待分类".equals(cat);}
 static class Match {
  String key,source,merchant;
  long pc,at;
  JSONObject data;
  boolean pending,fillAmount,unclassified,certain,sameReference,amountConflict;
  int rank;
  String comparison(){
   String time=data==null?"":data.optString("time");
   if(time.isEmpty())time=new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date(at));
   return source.isEmpty()?time:source+" · "+time;
  }
 }
 static Match find(Store db,SQLiteDatabase sql,String ch,String merchant,String txn,long cents,boolean transfer,long now)throws Exception{
  return find(db,sql,ch,merchant,txn,cents,transfer,now,"");
 }
 static Match find(Store db,SQLiteDatabase sql,String ch,String merchant,String txn,long cents,boolean transfer,long now,String event)throws Exception{
  // Only the same event or a matching payment reference proves a replay.
  // A new observation must never update a merely similar transaction.
  String query="SELECT r.id,r.source,r.cents,r.data,m.merchant,m.txn,m.transfer,m.pc,m.unclassified,1,r.at FROM pay_review r"+
    " LEFT JOIN pay_match m ON r.id=m.id WHERE r.at BETWEEN ? AND ? OR r.id=?"+
    " UNION ALL SELECT id,'',0,data,NULL,NULL,NULL,NULL,NULL,0,stamp FROM entries WHERE stamp BETWEEN ? AND ? AND "+Store.LOCAL_ROWS+
    " AND NOT EXISTS(SELECT 1 FROM pay_review r WHERE r.id=entries.id)";
  String lo=""+(now-WINDOW),hi=""+(now+WINDOW);
  Match best=null;
  try(Cursor c=sql.rawQuery(query,new String[]{txn.isEmpty()?lo:""+(now-RETENTION),hi,event,lo,hi})){
   while(c.moveToNext()){
    boolean receipt=c.getInt(9)!=0;
    String key=c.getString(0),reference=c.isNull(5)?"":c.getString(5);
    long at=c.getLong(10),pc=c.getLong(7);
    boolean sameEvent=receipt&&key.equals(event);
    boolean sameRef=!txn.isEmpty()&&PagePayParser.sameReference(txn,reference);
    if(!sameEvent&&!sameRef&&at<now-WINDOW)continue;
    JSONObject old;
    try{old=c.isNull(3)?(pc>0?db.mirrorRow(pc):db.local(key)):new JSONObject(c.getString(3));}
    catch(JSONException malformed){continue;}
    if(!receipt&&(old==null||!"支出".equals(old.optString("type","支出"))))continue;
    if(transfer!=(c.isNull(6)?old!=null&&old.optBoolean("personalTransfer"):c.getInt(6)!=0))continue;
    String source=receipt?c.getString(1):old.optString("channel");
    long prior=receipt?c.getLong(2):old.optLong("cents",Store.cents(old.optString("amount")));
    boolean same=ch.equals(source),pending=receipt&&!c.isNull(3);
    String priorName=c.isNull(4)?old==null?"":merchantKey(source,old.optString("merchant")):c.getString(4);
    boolean namesKnown=!merchant.isEmpty()&&!priorName.isEmpty(),matchName=namesKnown&&merchant.equals(priorName);
    boolean fillAmount=pending&&prior==0&&cents>0&&(same||sameRef);
    if(!sameEvent&&!sameRef){
     // Different identifiers are conclusive only within the same provider and
     // namespace. A bank serial and a wallet order often describe one payment.
     if(same&&PagePayParser.distinctReferences(txn,reference))continue;
     if(namesKnown&&!matchName)continue;
     if(prior!=cents&&!fillAmount)continue;
    }
    boolean certain=sameEvent||sameRef&&(prior==cents||fillAmount||cents==0);
    // Completing a draft without an amount never books money automatically.
    int rank=sameEvent?6:certain?5:sameRef?4:fillAmount?0:matchName&&same?3:matchName?2:1;
    if(best!=null&&(best.rank>rank||best.rank==rank&&best.at>=at))continue;
    best=new Match();best.key=key;best.rank=rank;best.source=source;best.pc=pc;best.at=at;
    best.sameReference=sameRef;best.amountConflict=sameRef&&prior!=cents&&prior>0&&cents>0;
    best.merchant=priorName;best.pending=pending;best.data=old;
    best.fillAmount=fillAmount;best.certain=certain||fillAmount;best.unclassified=c.getInt(8)!=0;
   }
  }
  return best;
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
  JSONObject data=null;boolean merged=false,pending=review,reconciled=false;
  sql.beginTransaction();
  try{
   receiptTable(sql);
   String[] expiry={""+(now-RETENTION)};
   sql.delete("pay_review","data IS NULL AND at<?",expiry);
   sql.delete("pay_match","stamp<?",expiry);
   boolean seen=DatabaseUtils.longForQuery(sql,"SELECT EXISTS(SELECT 1 FROM entries WHERE id=?) OR EXISTS(SELECT 1 FROM pay_review WHERE id=?) OR EXISTS(SELECT 1 FROM pay_match WHERE id=?)",new String[]{id,id,id})!=0;
   if(seen&&!page){sql.setTransactionSuccessful();return;}
   // Use receipt time for matching. A delayed notification keeps its payment time.
   if(!page&&posted>0&&posted<now-WINDOW)time=Math.min(time,posted);
   String payee=merchantKey(ch,merchant),txn=PagePayParser.reference(f);
   Match prior=find(db,sql,ch,payee,txn,cents,transfer,now,id);
   if(seen&&(prior==null||!id.equals(prior.key))){sql.setTransactionSuccessful();return;}
   if(seen&&prior!=null&&prior.pending&&prior.data.has("similarPayment")&&!txn.isEmpty()&&!prior.sameReference){
    // A single page can paint the transaction number after its amount. Only
    // retire an untouched suggestion when positive evidence has arrived.
    Match proof=find(db,sql,ch,payee,txn,cents,transfer,now);
    reconciled=proof!=null&&!id.equals(proof.key)&&proof.sameReference&&proof.certain&&!proof.fillAmount;
   }
   if(reconciled){
    sql.delete("pay_review","id=? AND data IS NOT NULL",new String[]{id});
   }else if(prior!=null&&prior.certain){
    // A repeat may itself be replayed by the OS after the match window closes.
    sql.execSQL("INSERT OR IGNORE INTO pay_match(id,stamp) VALUES(?,?)",new Object[]{id,now});
    sql.execSQL("UPDATE pay_match SET merchant=CASE WHEN merchant='' THEN ? ELSE merchant END,txn=CASE WHEN txn='' THEN ? ELSE txn END WHERE id=?",
      new Object[]{payee,txn,prior.key});
    JSONObject old=prior.data;
    if(old==null||!"支出".equals(old.optString("type","支出"))||prior.fillAmount&&!prior.pending){
     sql.setTransactionSuccessful();return;
    }
    String name=old.optString("merchant");
    boolean fillName=cents>0&&!payee.isEmpty()&&prior.merchant.isEmpty()&&prior.source.equals(name);
    boolean fillCat=prior.unclassified&&unknown(old.optString("category"))&&!unknown(category)&&
      (fillName||!payee.isEmpty()&&payee.equals(merchantKey(prior.source,name)));
    if(!fillName&&!fillCat&&!prior.fillAmount){sql.setTransactionSuccessful();return;}
    JSONObject patch=new JSONObject();
    if(fillName){patch.put("merchant",merchant);old.put("merchant",merchant);}
    if(fillCat){
     patch.put("category",category);old.put("category",category);
     sql.execSQL("UPDATE pay_match SET unclassified=0 WHERE id=?",new Object[]{prior.key});
    }
    if(prior.fillAmount)old.put("cents",cents).put("amount",f[0]);
    pending=prior.pending;
    if(pending)sql.execSQL("UPDATE pay_review SET data=?,cents=? WHERE id=?",new Object[]{old.toString(),old.optLong("cents"),prior.key});
    else if(prior.pc>0)db.editMirror(prior.pc,patch,false);
    else db.enrichLocal(prior.key,old);
    merged=true;data=old;id=prior.key;
   }else{
    Date when=new Date(time);
    String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(when);
    data=new JSONObject().put("ref",id).put("channel",ch).put("date",day)
      .put("time",new SimpleDateFormat("HH:mm:ss",Locale.US).format(when)).put("type","支出")
      .put("merchant",merchant).put("category",category).put("note","").put("project",Topics.activeFor(db,day)).put("amount",f[0]).put("cents",cents);
    if(transfer)data.put("personalTransfer",true);
    if(prior!=null){
     // A weak match is a separate draft with its own ref. Never mutate the
     // original, enqueue a sync, or count it before a person decides.
     data.put("similarPayment",prior.comparison());
     if(prior.amountConflict)data.put("amountConflict",true);
     pending=true;
    }
    if(!pending)sql.execSQL("INSERT INTO entries(id,stamp,data,state,day) VALUES(?,?,?,?,?)",new Object[]{id,now,data.toString(),"本机",data.optString("date")});
    sql.execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{id,now,ch,cents,pending?data.toString():null});
    sql.execSQL("INSERT INTO pay_match(id,stamp,merchant,txn,transfer,unclassified) VALUES(?,?,?,?,?,?)",
      new Object[]{id,now,payee,txn,transfer?1:0,unknown(category)?1:0});
   }
   sql.setTransactionSuccessful();
  }finally{sql.endTransaction();}
  changed(db);
  if(reconciled){manager(db).cancel(id,502);return;}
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
  boolean similar=d.has("similarPayment");
  Notification.Builder b=notice(db).setContentTitle(d.optString("channel")+(similar?" · 疑似重复，请核对":" · 要记这笔吗？"))
   .setContentText(summary(d)).setContentIntent(edit);
  if(similar)b.addAction(0,"去核对",edit);
  else{
   if(d.optLong("cents")>0)b.addAction(0,"确认记账",action(db,id,"save"));
   b.addAction(0,"修改",edit).addAction(0,"忽略",action(db,id,"skip"));
  }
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
    d.remove("similarPayment");d.remove("amountConflict");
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
  openDialogs++;
  Dialog dlg=a.editDraft(x,()->{
   try{
    d.put("project",x.project).put("amount",x.amount).put("cents",x.cents()).put("merchant",x.title).put("category",x.cat)
     .put("date",x.date).put("time",x.time).put("note",x.memo).put("type",x.kind).put("reimbursable",x.reimbursable);
    boolean saved=finish(a.db,id,d,false);
    a.say(saved?"已记账":"这笔已处理");a.draw();
    if(saved)a.autoSend();
   }catch(Exception bad){a.say("未能保存，请在待确认中重试");}
  },d.has("similarPayment")?"另记一笔":"确认记账");
  if(dlg!=null)dlg.setOnDismissListener(dialog->{
   openDialogs=Math.max(0,openDialogs-1);
   if(!a.isDestroyed()&&a.db.visible&&a.addStep==0&&!a.selecting&&!a.busy&&openDialogs==0)a.draw();
  });else openDialogs=Math.max(0,openDialogs-1);
 }
 static void loadPending(Store db,List<String> ids,Map<String,JSONObject> items){
  ids.clear();items.clear();
  try(Cursor c=table(db).rawQuery("SELECT id,data FROM pay_review WHERE data IS NOT NULL ORDER BY at DESC,rowid DESC",null)){
   while(c.moveToNext())try{
    String key=c.getString(0);
    items.put(key,new JSONObject(c.getString(1)));ids.add(key);
   }catch(JSONException ignored){}
  }
 }
 static TextView subtitleOf(LinearLayout header){
  for(int i=0;i<header.getChildCount();i++){
   View ch=header.getChildAt(i);
   if(ch instanceof LinearLayout&&((LinearLayout)ch).getChildCount()>=3&&((LinearLayout)ch).getChildAt(2) instanceof TextView)
    return (TextView)((LinearLayout)ch).getChildAt(2);
  }
  return null;
 }
 static void list(Main a){
  List<String> ids=new ArrayList<>();
  Map<String,JSONObject> items=new HashMap<>();
  Set<String> resolving=new HashSet<>();
  loadPending(a.db,ids,items);
  if(ids.isEmpty()){a.say("暂无待确认付款");return;}
  ListView list=new ListView(a);list.setDivider(null);
  list.setPadding(a.dp(14),0,a.dp(14),0);
  Sheet panel=new Sheet(a,"待确认付款","共 "+ids.size()+" 笔 · 确认后才会计入账本",list);
  TextView subtitle=subtitleOf(panel.header);
  final BaseAdapter[] adapterRef={null};
  Runnable reload=()->{
   if(!panel.dialog.isShowing()||a.isDestroyed())return;
   int firstPos=list.getFirstVisiblePosition();
   String anchorId=firstPos>=0&&firstPos<ids.size()?ids.get(firstPos):null;
   int top=list.getChildCount()>0?list.getChildAt(0).getTop()-list.getListPaddingTop():0;
   loadPending(a.db,ids,items);
   resolving.retainAll(ids);
   if(subtitle!=null)subtitle.setText("共 "+ids.size()+" 笔 · 确认后才会计入账本");
   if(adapterRef[0]!=null)adapterRef[0].notifyDataSetChanged();
   if(ids.isEmpty()){panel.dialog.dismiss();return;}
   if(anchorId!=null){
    int nextIdx=ids.indexOf(anchorId);
    if(nextIdx<0)nextIdx=Math.min(firstPos,ids.size()-1);
    list.setSelectionFromTop(nextIdx,top);
   }
  };
  Handler mainHandler=new Handler(Looper.getMainLooper());
  SharedPreferences.OnSharedPreferenceChangeListener listener=(prefs,key)->{
   if(!"reviewChanged".equals(key))return;
   mainHandler.removeCallbacks(reload);
   mainHandler.post(reload);
  };
  BaseAdapter adapter=new BaseAdapter(){
   public int getCount(){return ids.size();}
   public JSONObject getItem(int n){return items.get(ids.get(n));}
   public long getItemId(int n){return n;}
   void resolve(String id,boolean skip){
    if(!resolving.add(id))return;
    boolean ok=finish(a.db,id,null,skip);
    if(!ok)a.say("这笔已处理");
    else if(!skip)a.autoSend();
    reload.run();
   }
   public View getView(int n,View old,ViewGroup parent){
    String id=ids.get(n);JSONObject item=getItem(n);
    LinearLayout card=a.layout(false);
    card.setPadding(a.dp(12),a.dp(14),a.dp(12),a.dp(12));card.setBackground(a.cardBg(16));
    boolean similar=item.has("similarPayment");
    if(similar){
     card.addView(a.label(item.optBoolean("amountConflict")?"单号相同，金额不同 · 请核对":"疑似重复 · 60 秒内有同额记录",13,SPENT_TEXT,true));
     a.space(card,5);
    }
    card.addView(a.num(a.label(summary(item),16,INK,true)));
    a.space(card,5);
    card.addView(a.num(a.label(item.optString("date")+" "+item.optString("time")+" · "+item.optString("channel")+(item.optBoolean("personalTransfer")?" · 个人转账":""),12,SUB,false)));
    if(similar){
     a.space(card,5);
     card.addView(a.num(a.label("对照记录 · "+item.optString("similarPayment"),12,SUB,true)));
     card.addView(a.label("同一笔请忽略，确实又付了一次再另记。",12,SUB,false));
    }
    LinearLayout actions=a.layout(true);a.space(card,12);card.addView(actions);
    TextView ignore=a.amountLabel(similar?"重复，忽略":"忽略",14,SUB),modify=a.amountLabel("修改",14,GREEN);
    ignore.setBackground(a.pressFillBg(SUBTLE,0x180d6b5d,14));
    modify.setBackground(a.ripple(a.strokeBox(WHITE,LINE,1,14),0x180d6b5d,14));
    ignore.setOnClickListener(v->resolve(id,true));
    modify.setOnClickListener(v->{panel.dialog.dismiss();edit(a,id);});
    for(TextView button:new TextView[]{ignore,modify}){
     button.setGravity(Gravity.CENTER);a.pressable(button);
     actions.addView(button,new LinearLayout.LayoutParams(0,a.dp(42),similar&&button==ignore?1.65f:1));a.space(actions,6);
    }
    boolean valid=item.optLong("cents")>0&&!resolving.contains(id);
    TextView save=a.amountLabel(similar?"另记一笔":"确认记账",14,valid?WHITE:MUTED);
    save.setGravity(Gravity.CENTER);save.setBackground(a.pressFillBg(valid?GREEN:SUBTLE,0x30ffffff,14));
    save.setOnClickListener(v->resolve(id,false));save.setEnabled(valid);a.pressable(save);
    actions.addView(save,new LinearLayout.LayoutParams(0,a.dp(42),1.55f));
    LinearLayout row=a.layout(false);row.addView(card);a.space(row,10);return row;
   }
  };
  adapterRef[0]=adapter;
  list.setAdapter(adapter);
  openDialogs++;
  a.db.prefs.registerOnSharedPreferenceChangeListener(listener);
  panel.dialog.setOnDismissListener(dialog->{
   a.db.prefs.unregisterOnSharedPreferenceChangeListener(listener);
   mainHandler.removeCallbacks(reload);
   openDialogs=Math.max(0,openDialogs-1);
   if(!a.isDestroyed()&&a.db.visible&&a.addStep==0&&!a.selecting&&!a.busy&&openDialogs==0)a.draw();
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
  String hint="支付页仅在支付成功页本地识别，不读取聊天与输入内容。通知可补充免密扣款和自动续费。"+(on?"请在明细页核对后入账。":"疑似重复的付款仍需核对。");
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
