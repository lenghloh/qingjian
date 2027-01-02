package cn.qingjian.book;

import android.database.*;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import java.util.*;
import java.util.function.Consumer;
import org.json.*;
import static cn.qingjian.book.Screen.Entry;

// Both representations of a bill must be selected by one SQLite statement.
// A window may be refilled after an acknowledgement. For oversized results,
// copy only the raw rows under a short snapshot and decode outside the lock.
final class LedgerRows {
 private static final String SQL=
  "SELECT id,day,clock,merchant,category,kind,cents,channel,project,memo,reimbursable,NULL FROM mirror WHERE day>=? AND day<=? "+
  "UNION ALL SELECT id,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,data FROM ("+Screen.LOCAL_RANGE+")";
 static boolean large(Store store,String[] dates){
  SQLiteDatabase db=store.getReadableDatabase();
  // Stop on the first excess row. No unbounded COUNT, and no JSON on the UI thread.
  return DatabaseUtils.longForQuery(db,
    "SELECT EXISTS(SELECT 1 FROM mirror WHERE day>=? AND day<=? LIMIT 1 OFFSET 399) OR "+
    "EXISTS(SELECT 1 FROM entries WHERE day>=? AND day<=? LIMIT 1 OFFSET 399)",
    args(dates))!=0;
 }
 private static String[] args(String[] range){return new String[]{range[0],range[1],range[0],range[1]};}
 private static Entry copy(Cursor c){
  Entry e=new Entry();
  if(c.isNull(1)){
   e.localId=c.getString(0);e.id="L:"+e.localId;e.note=c.getString(11);
  }else{
   e.pc=c.getLong(0);e.id="#"+e.pc;e.date=c.getString(1);e.time=c.getString(2);
   e.merchant=c.getString(3);e.category=c.getString(4);e.kind=c.getString(5);
   e.cents=c.getLong(6);e.channel=c.getString(7);e.project=c.getString(8);e.note=c.getString(9);
   e.reimbursable="支出".equals(e.kind)&&c.getInt(10)!=0;
  }
  return e;
 }
 private static void consume(Entry e,String[] dates,Consumer<Entry> sink){
  if(e.localId!=null){
   if(e.note==null)return;
   try{
    JSONObject v=new JSONObject(e.note);
    e.date=v.optString("date","");
    if(e.date.compareTo(dates[0])<0||e.date.compareTo(dates[1])>0)return;
    e.cents=v.has("cents")?v.getLong("cents"):Store.cents(v.optString("amount"));
    if(e.cents<=0)return;
    e.time=v.optString("time");e.kind=v.optString("type","支出");e.category=v.optString("category","待分类");
    e.merchant=v.optString("merchant");if(e.merchant.isEmpty())e.merchant=e.cat();
    e.channel=v.optString("channel");e.note=v.optString("note");e.project=v.optString("project");e.reimbursable=Store.reimbursable(v);
   }catch(JSONException invalid){return;}
  }
  sink.accept(e);
 }
 static void visit(Store store,String[] range,Consumer<Entry> sink){
  SQLiteDatabase db=store.getReadableDatabase();String[] bind=args(range);
  try(Cursor c=db.rawQuery(SQL,bind)){
   int count=c.getCount();
   if(count==0)return;
   CursorWindow window=c instanceof AbstractWindowedCursor?((AbstractWindowedCursor)c).getWindow():null;
   if(window!=null&&window.getNumRows()==count){
    while(c.moveToNext())consume(copy(c),range,sink);
    return;
   }
  }
  ArrayList<Entry> rows=new ArrayList<>();
  if(Build.VERSION.SDK_INT>=35)db.beginTransactionReadOnly();else db.beginTransactionNonExclusive();
  try(Cursor c=db.rawQuery(SQL,bind)){
   while(c.moveToNext())rows.add(copy(c));
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
  for(Entry row:rows)consume(row,range,sink);
 }
}
