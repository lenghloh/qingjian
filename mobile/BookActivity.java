package cn.qingjian.book;
import android.app.*;
import android.app.job.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.widget.*;
import android.view.*;
import android.provider.Settings;
import android.database.Cursor;
import java.io.InputStream;
import java.util.*;
import org.json.*;
// 两个安装包共用的本机账本与设置。发行版单独提供更新入口。
abstract class BookActivity extends Screen{
 boolean ocrBusy;
 abstract void editionSettings();
 abstract void editionRow(LinearLayout card);
 abstract void autoSend();
 String deletionWarning(boolean single){return "删除后不可恢复。";}
 protected void onCreate(Bundle b){
  super.onCreate(b);db=Store.get(this);pad=(int)(16*getResources().getDisplayMetrics().density);
  if(b==null)receiveIntent();
 }
 void receiveIntent(){
  if(Intent.ACTION_SEND.equals(getIntent().getAction())){
   String type=getIntent().getType();
   if(type!=null&&type.startsWith("text/")){CharSequence cs=getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);if(cs!=null&&cs.length()>0)pendingText=cs.toString();}
   else receive((android.net.Uri)getIntent().getParcelableExtra(Intent.EXTRA_STREAM));
  }
 }
 String pendingText;
 protected void onStart(){super.onStart();db.visible=true;}
 protected void onStop(){db.hiddenAt=SystemClock.elapsedRealtime();db.visible=false;super.onStop();}
 protected void onResume(){
  super.onResume();draw();
  if(pendingText!=null){String t=pendingText;pendingText=null;if(!t.trim().isEmpty())parseText(t);}
 }
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receiveIntent();}
 void settings(){
  // 通知自动记账（可选）
  boolean auth=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,Listen.class));
  boolean active=db.prefs.getBoolean("active",false);
  space(col,6);txt("支付通知",17);
  txt((!active?"采集已暂停":!auth?"等待通知授权":db.prefs.getBoolean("live",false)?"通知监听已连接":"等待系统连接"),14);
  button(active&&auth?"暂停自动记账":"开启自动记账",v->{
   if(active&&auth){db.prefs.edit().putBoolean("active",false).apply();draw();return;}
   new AlertDialog.Builder(this).setTitle("允许处理支付通知？").setMessage("系统通知使用权可以读取其他应用通知。青简只处理微信支付、支付宝、三星钱包和自选银行，对支付通知只保存提取的交易字段。通知可能误判，请定期核对。可随时在系统设置撤销。").setNegativeButton("取消",null).setPositiveButton("继续",(d,i)->{db.prefs.edit().putBoolean("active",true).apply();if(!auth)startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));else draw();}).show();
  });
  if(active)button("选择银行 App",v->banks());
  space(col,16);txt("账单管理",17);
  LinearLayout card=layout(false);card.setBackground(cardBg(18));elevate(card,1.5f);
  settingsRow(card,"导出账单到手机",v->chooseExport());
  View divider=new View(this);divider.setBackgroundColor(SUBTLE);
  LinearLayout.LayoutParams lp=size(-1,Math.max(1,dp(1)));lp.leftMargin=pad;lp.rightMargin=pad;card.addView(divider,lp);
  editionRow(card);
  col.addView(card);
 }
 void settingsRow(LinearLayout card,String text,View.OnClickListener click){
  LinearLayout line=layout(true);line.setPadding(pad,dp(14),pad,dp(14));line.setMinimumHeight(dp(54));
  line.setBackground(pressFillBg(0x00000000,0x140d6b5d,14));
  fill(line,label(text,15,INK,false));line.addView(label("›",20,MUTED,false));
  line.setOnClickListener(click);pressable(line);card.addView(line);
 }
 void chooseExport(){
  Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv")
   .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,"青简账单-"+fmt("yyyyMMdd-HHmm",new Date())+".csv");
  try{startActivityForResult(i,6);}catch(ActivityNotFoundException e){say("请先启用系统文件管理器");}
 }
 void saveExport(android.net.Uri uri){
  if(uri==null||!"content".equals(uri.getScheme()))return;
  new Thread(()->{
   try{
    int count;
    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
     if(out==null)throw new java.io.IOException();
     count=LedgerExport.write(db,out);
    }
    runOnUiThread(()->say("已导出 "+count+" 笔账单"));
   }catch(Exception e){runOnUiThread(()->say("导出未完成，请检查保存位置和可用空间"));}
  }).start();
 }
 void banks(){
  PackageManager pm=getPackageManager();TreeMap<String,String> choices=new TreeMap<>();
  for(ResolveInfo info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   String pkg=info.activityInfo.packageName;
   if(!pkg.equals(getPackageName()))choices.put(info.loadLabel(pm)+"\n"+pkg,pkg);
  }
  String[] labels=choices.keySet().toArray(new String[0]);boolean[] selected=new boolean[labels.length];
  for(int i=0;i<labels.length;i++)selected[i]=db.prefs.contains("bank."+choices.get(labels[i]));
  new AlertDialog.Builder(this).setTitle("仅勾选自己的银行应用").setMultiChoiceItems(labels,selected,(d,i,on)->selected[i]=on).setNegativeButton("取消",null).setPositiveButton("保存",(d,k)->{
   SharedPreferences.Editor e=db.prefs.edit();for(int i=0;i<labels.length;i++){String key="bank."+choices.get(labels[i]);if(selected[i])e.putString(key,labels[i].split("\n")[0]);else e.remove(key);}e.apply();say("已保存");
  }).show();
 }
 void recentShots(){
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,state,detail FROM shots ORDER BY stamp DESC LIMIT 12",null)){
   if(c.getCount()==0)return;
   space(col,8);txt("未入账的截图",16);
   while(c.moveToNext()){
    final String id=c.getString(0);String st=c.getString(1),detail=c.getString(2);
    boolean has=ReceiptFiles.file(db,id).isFile();
    TextView r=txt(st+" · "+detail+(has&&!ocrBusy?"\n点此项重新识别":""),15);
    if(has&&!ocrBusy)r.setOnClickListener(v->startOcrId(id));
   }
  }catch(Exception ignored){}
 }
 void selectImage(){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),4);}
 void receive(android.net.Uri u){
  if(u==null)return;
  startOcr(u);
 }
 void startOcr(android.net.Uri u){
  if(ocrBusy){say("正在识别上一张，请稍候");return;}
  try{String id=ReceiptFiles.save(db,u);startOcrId(id);}
  catch(Exception e){say("请选择 6 MB 内的 PNG 或 JPG 图片");}
 }
 void startOcrId(final String id){
  if(ocrBusy)return;
  ocrBusy=true;addStep=1;draw();
  new Thread(()->{
   String state,detail;List<Journal.Item> items=null;
   try{
    db.getWritableDatabase().execSQL("UPDATE shots SET state='识别中',detail='正在本机识别…' WHERE id=?",new Object[]{id});
    runOnUiThread(()->{if(addStep==1)draw();});
    String text=Ocr.recognize(BookActivity.this,ReceiptFiles.file(db,id));
    items=Journal.parse(text,true);
    if(items.isEmpty()){state="未识别";detail="没有读到金额，可点此项重试或手动记账";}
    else{
     state="已识别";StringBuilder sb=new StringBuilder();
     for(int i=0;i<Math.min(items.size(),3);i++){Journal.Item it=items.get(i);if(i>0)sb.append("；");sb.append(it.title).append(" ¥").append(it.amount).append(" "+it.cat);}
     if(items.size()>3)sb.append(" 等 "+items.size()+" 笔");detail=sb.toString();
    }
   }catch(Throwable e){state="未识别";detail="本机识别失败："+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
   final String fs=state,fd=detail;final List<Journal.Item> fi=items;
   runOnUiThread(()->{
    ocrBusy=false;
    try{db.getWritableDatabase().execSQL("UPDATE shots SET state=?,detail=? WHERE id=?",new Object[]{fs,fd,id});}catch(Exception ignored){}
    if(isDestroyed())return;
    if(addStep!=1){say("截图处理完成，请在记一笔查看");return;}
    if(fi!=null&&!fi.isEmpty()){draw();preview(fi,"截图识别",id);}
    else{draw();say(fd);}
   });
  }).start();
 }
 void pasteText(){
  EditText input=new EditText(this);input.setHint("示例：\n12月29日 午饭25 奶茶15 打车32.5\n定庄定金100 庄尾款280 假发168 地铁4\n也可以粘贴一整段账单文字或聊天记录");input.setTextSize(15);input.setMinLines(6);input.setMaxLines(12);input.setGravity(Gravity.TOP|Gravity.START);input.setPadding(pad,pad,pad,pad);
  new AlertDialog.Builder(this).setTitle("粘贴一长串，自动识别分类").setView(input).setNegativeButton("取消",null).setPositiveButton("识别",(d,i)->parseText(input.getText().toString().trim())).show();
 }
 void parseText(String text){
  List<Journal.Item> items=Journal.parse(text==null?"":text.trim(),false);
  if(items.isEmpty()){say("没有识别到金额，可写成“午饭25 打车32”这样的格式");return;}
  preview(items,"文字识别",null);
 }
 String subText(Journal.Item it){
  String s=it.cat+"\n"+fmt("yyyy年M月d日",calendarFor(it.date).getTime())+" "+clockLabel(it.time);
  if(!it.memo.isEmpty()&&!it.memo.equals(it.title))s+=" · "+it.memo;
  return s;
 }
 interface Done{void run();}
 void editDraft(final Journal.Item it,final Done done){
  LinearLayout body=layout(false);body.setPadding(dp(20),dp(12),dp(20),dp(4));
  EditText title=new EditText(this);title.setHint("说明 / 商户");title.setText(it.title);title.setSingleLine();
  EditText amt=new EditText(this);amt.setHint("金额");amt.setText(it.amount);amt.setSingleLine();amt.setInputType(8194);
  EditText cat=new EditText(this);cat.setHint("分类：餐饮、交通、妆造、Cosplay…");cat.setText(it.cat);cat.setSingleLine();
  EditText memo=new EditText(this);memo.setHint("备注");memo.setText(it.memo);memo.setSingleLine();
  for(EditText e:new EditText[]{title,amt,cat,memo}){e.setTextSize(15);e.setBackground(box(BG,12));e.setPadding(pad,dp(10),pad,dp(10));body.addView(e);space(body,7);}
  TextView choose=chip("从分类中选择",v->pickCategory(cat.getText().toString(),it.kind.equals("收入")||it.kind.equals("退款"),(name,income)->{
   cat.setText(name);it.kind=typeFor(name,income,it.kind);
  }));
  body.addView(choose);space(body,8);
  Calendar date=calendarFor(it.date);String[] clock={it.time};
  body.addView(dateChip(date));space(body,6);body.addView(timeChip(clock));
  ScrollView sv=new ScrollView(this);sv.addView(body);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("修改识别结果").setView(sv).setNegativeButton("取消",null).setPositiveButton("确定",null).create();
  d.show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String a=amt.getText().toString().trim();if(!a.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Double.parseDouble(a)<=0){say("请检查金额");return;}
   try{
    it.date=fmt("yyyy-MM-dd",date.getTime());it.time=clock[0];
    it.amount=a;it.cat=cat.getText().toString().trim().isEmpty()?"待分类":cat.getText().toString().trim();it.title=title.getText().toString().trim().isEmpty()?it.cat:title.getText().toString().trim();it.memo=memo.getText().toString().trim();
    it.cat=it.cat.split("/",2)[0];if(it.title.length()>80)it.title=it.title.substring(0,80);
    d.dismiss();done.run();
   }catch(Exception ex){say("内容太长");}
  });
 }
 void preview(final List<Journal.Item> items,final String source,final String shotId){
  LinearLayout body=layout(false);body.setPadding(dp(18),dp(8),dp(18),dp(4));
  body.addView(label("识别到 "+items.size()+" 笔 · 点一行可修改，不勾选的不入账",13,SUB,false));space(body,4);
  for(final Journal.Item it:items){
   it.cat=db.recognizedCategory(it.cat,"收入".equals(it.kind)||"退款".equals(it.kind));
   LinearLayout row=layout(true);row.setPadding(0,dp(7),0,dp(7));
   CheckBox cb=new CheckBox(this);cb.setChecked(it.selected);cb.setOnCheckedChangeListener((b,on)->it.selected=on);row.addView(cb,size(dp(38),-2));
   Icons.CatIcon categoryIcon=new Icons.CatIcon(this,it.cat,catColor(it.cat));row.addView(categoryIcon,size(dp(38),dp(38)));
   LinearLayout mid=layout(false);mid.setPadding(dp(9),0,dp(6),0);
   final TextView title=label(it.title,15,INK,true);fit(title);
   final TextView sub=label(subText(it),12,SUB,false);sub.setMaxLines(3);
   mid.addView(title);space(mid,3);mid.addView(sub);fill(row,mid);
   final TextView price=label((it.kind.equals("收入")||it.kind.equals("退款")?"+":"")+"¥"+it.amount,15,INK,true);row.addView(price);
   row.setOnClickListener(v->editDraft(it,()->{categoryIcon.setCat(it.cat,catColor(it.cat));title.setText(it.title);sub.setText(subText(it));price.setText((it.kind.equals("收入")||it.kind.equals("退款")?"+":"")+"¥"+it.amount);}));
   body.addView(row);
  }
  ScrollView sv=new ScrollView(this);sv.addView(body);
  new AlertDialog.Builder(this).setTitle("识别结果 · "+source).setView(sv).setNegativeButton("取消",null).setPositiveButton("入账",(x,y)->saveParsed(items,source,shotId)).show();
 }
 void saveParsed(List<Journal.Item> items,String source,String shotId){
  int n=0;
  try{
   for(Journal.Item it:items){
    if(!it.selected)continue;
    long cents=it.cents();if(cents<=0)continue;
    String id=UUID.randomUUID().toString();
    String amount=String.format(Locale.US,"%.2f",cents/100.0);
    String time=it.time==null?"":it.time;
    String noteText=it.memo==null||it.memo.isEmpty()?(it.title.equals("未标明商户")?"":it.title):it.memo;
    JSONObject o=new JSONObject().put("date",it.date).put("time",time).put("merchant",it.title).put("category",it.cat).put("type",it.kind).put("amount",amount).put("cents",cents).put("channel",source).put("project","").put("note",noteText).put("ref",id);
    db.insertLocal(id,o);if(n==0)month=calendarFor(it.date);n++;
   }
  }catch(Exception e){say("入账失败："+e.getMessage());}
  if(n==0){say("没有勾选账目");return;}
  if(shotId!=null)ReceiptFiles.finish(db,shotId);
  addStep=0;filter="";query="";flow="all";limit=40;tab=0;draw();
  say(n==0?"没有勾选账目":"已记入 "+n+" 笔");
  if(n>0)autoSend();
 }
 // ============ 记一笔 / 修改 / 删除 ============
 void saveQuick(String type,String cat,String amount,String note,Calendar day){
  try{
   String raw=amount.endsWith(".")?amount.substring(0,amount.length()-1):amount;
   if(!raw.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Double.parseDouble(raw)<=0)throw new Exception();
   String amt=String.format(Locale.US,"%.2f",Double.parseDouble(raw));long cents=Store.cents(amt);
   if(cents<=0)throw new Exception();
   String id=UUID.randomUUID().toString();
   JSONObject o=new JSONObject().put("date",fmt("yyyy-MM-dd",day.getTime())).put("time",fmt("HH:mm:ss",day.getTime())).put("merchant",note.isEmpty()?cat:note).put("category",cat).put("type",type).put("amount",amt).put("cents",cents).put("channel","手动记账").put("project","").put("note",note).put("ref",id);
   db.insertLocal(id,o);
   addStep=0;addNoteText="";addAmount="0";if(tab!=CALENDAR)tab=0;filter="";query="";flow="all";limit=40;month=(Calendar)day.clone();
   draw();say("已记下 "+cat+" "+money(cents));
   autoSend();
  }catch(Exception e){say("请输入大于 0 的金额");}
 }
 void saveEdit(Entry e,JSONObject f){
  try{
   if(!e.local())db.editMirror(e.pc,f,false);
   else{
    JSONObject o=db.local(e.localId);if(o==null)return;
    for(java.util.Iterator<String> it=f.keys();it.hasNext();){String k=it.next();o.put(k,f.get(k));}
    String amt=f.optString("amount",o.optString("amount","0"));o.put("amount",amt);o.put("cents",Store.cents(amt));
    db.updateLocal(e.localId,o);
   }
   if(f.has("date"))month=calendarFor(f.getString("date"));
   draw();say("已保存修改");
   autoSend();
  }catch(Exception ex){say("保存失败");}
 }
 void saveNote(Entry e,String nt){
  try{
   JSONObject f=new JSONObject().put("note",nt);
   if(e.merchant==null||e.merchant.isEmpty()||e.merchant.equals(e.note)||e.merchant.equals(e.cat()))f.put("merchant",nt.isEmpty()?e.cat():nt);
   saveEdit(e,f);
  }catch(Exception ex){say("保存失败");}
 }
 void deleteEntry(Entry e){
  if(!e.local())db.editMirror(e.pc,null,true);else db.deleteLocal(e.localId);
  draw();say("已删除");
  autoSend();
 }
 protected void onActivityResult(int a,int b,Intent data){
  super.onActivityResult(a,b,data);if(b!=RESULT_OK||data==null)return;
  if(a==4){startOcr(data.getData());return;}
  if(a==6){saveExport(data.getData());return;}
 }
}
