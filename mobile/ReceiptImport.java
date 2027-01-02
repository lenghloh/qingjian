package cn.qingjian.book;

import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.json.*;

// A new paste or a new screenshot is a distinct task. A matching transaction
// is only a warning, never permission to silently drop or overwrite a bill.
final class ReceiptImport {
 private static final class Match {
  final String source,merchant,minute;
  Match(String source,String merchant,String clock){
   this.source=source;
   String name=merchant==null?"":merchant.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s　]+","");
   this.merchant=Arrays.asList("未标明商户","微信支付","支付宝","三星钱包","云闪付").contains(name)?"":name;
   minute=clock==null||clock.length()<5?"":clock.substring(0,5);
  }
  boolean similar(Match other){
   boolean haveTime=!minute.isEmpty()&&!other.minute.isEmpty();
   if(haveTime&&!minute.equals(other.minute))return false;
   if(merchant.isEmpty()||other.merchant.isEmpty())return haveTime||merchant.equals(other.merchant);
   return merchant.equals(other.merchant);
  }
 }

 private static String group(String date,String type,long cents){return date+"|"+type+"|"+cents;}
 private static void add(Map<String,List<Match>> index,String source,String date,String type,long cents,String merchant,String time){
  List<Match> rows=index.get(group(date,type,cents));
  if(rows!=null)rows.add(new Match(source,merchant,time));
 }
 private static void addJson(Map<String,List<Match>> index,String source,String raw)throws JSONException{
  JSONObject o=new JSONObject(raw);
  long cents=o.has("cents")?o.optLong("cents"):Store.cents(o.optString("amount"));
  add(index,source,o.optString("date"),o.optString("type","支出"),cents,o.optString("merchant"),o.optString("time"));
 }
 // Keep queries restricted to input days. Offline builds need no pay_review table.
 static Map<Journal.Item,String> inspect(Store db,List<Journal.Item> items)throws JSONException{
  Map<String,List<Match>> index=new HashMap<>();
  Set<String> days=new HashSet<>();
  for(Journal.Item item:items){
   days.add(item.date);
   index.put(group(item.date,item.kind,Store.cents(item.amount)),new ArrayList<>());
  }
  for(String day:days){
   if(day==null||day.length()!=10)continue;
   try(Cursor c=LedgerExport.open(db,day,day)){
    while(c.moveToNext()){
     if(c.isNull(9))add(index,"电脑镜像",c.getString(0),c.getString(2),c.getLong(3),c.getString(5),c.getString(1));
     else addJson(index,"本机账单",c.getString(9));
    }
   }
  }
  SQLiteDatabase sql=db.getReadableDatabase();
  if(DatabaseUtils.longForQuery(sql,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name='pay_review'",null)>0){
   try(Cursor c=sql.rawQuery("SELECT data FROM pay_review WHERE data IS NOT NULL",null)){
    while(c.moveToNext())addJson(index,"待确认付款",c.getString(0));
   }
  }
  Map<Journal.Item,String> warnings=new IdentityHashMap<>();
  for(Journal.Item item:items){
   List<Match> group=index.get(group(item.date,item.kind,Store.cents(item.amount)));
   Match row=new Match("本次导入",item.title,item.time);
   for(Match other:group)if(other.similar(row)){warnings.put(item,other.source);break;}
   group.add(row);
  }
  return warnings;
 }

 static JSONObject data(Journal.Item item,String source)throws JSONException{
  String note=item.memo;
  if(note==null||note.isEmpty())note=Topics.placeholder(item.title,item.cat)||Topics.leaf(item.cat).equals(item.title)?"":item.title;
  return new JSONObject().put("date",item.date).put("time",item.time==null?"":item.time)
    .put("merchant",item.title).put("category",item.cat).put("type",item.kind).put("amount",item.amount)
    .put("channel",source).put("project",item.project).put("note",note).put("reimbursable",item.reimbursable);
 }
 static final class Result {
  String error="",first="";
  boolean recheck,closed;
  int count;
 }
 // Weak keys identify an already submitted in-memory task without retaining
 // pasted text. For screenshots the durable task token is the shots row itself.
 private final Set<Journal.Item> submitted=Collections.newSetFromMap(new WeakHashMap<>());
 Result save(Store db,List<Journal.Item> items,String source,String shotId,Map<Journal.Item,String> approved){
  Result result=new Result();
  List<JSONObject> records=new ArrayList<>();
  try{
   for(Journal.Item item:items){
    if(submitted.contains(item)){result.closed=true;return result;}
    if(!item.selected)continue;
    JSONObject row=data(item,source);
    result.error=SyncFields.error(row);
    if(!result.error.isEmpty())return result;
    long cents=item.cents();
    row.put("ref",UUID.randomUUID().toString()).put("cents",cents)
      .put("amount",java.math.BigDecimal.valueOf(cents,2).toPlainString());
    records.add(row);
   }
   if(records.isEmpty()){result.error="请先勾选要入账的记录";return result;}
   SQLiteDatabase sql=db.getWritableDatabase();
   sql.beginTransactionNonExclusive();
   try{
    if(shotId!=null&&!ReceiptFiles.markComplete(sql,shotId)){result.closed=true;return result;}
    // An automatic payment can arrive while the preview is open. Recheck
    // under the writer lock before inserting even the first selected item.
    Map<Journal.Item,String> now=inspect(db,items);
    for(Map.Entry<Journal.Item,String> match:now.entrySet()){
     if(match.getKey().selected&&!match.getValue().equals(approved.get(match.getKey()))){
      result.recheck=true;return result;
     }
    }
    for(JSONObject row:records)db.insertLocal(row.getString("ref"),row);
    sql.setTransactionSuccessful();
   }finally{sql.endTransaction();}
  }catch(Exception failed){result.error="本次未入账，请检查后重试";return result;}
  submitted.addAll(items);
  result.first=records.get(0).optString("date");
  result.count=records.size();
  if(shotId!=null)ReceiptFiles.cleanup(db,shotId);
  return result;
 }
}
