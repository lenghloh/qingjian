package cn.qingjian.book;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.app.job.*;
import java.text.*;
import java.util.*;
import org.json.*;
abstract class LocalStore extends SQLiteOpenHelper{
 static Store instance;
 volatile boolean visible;
 volatile long hiddenAt=android.os.SystemClock.elapsedRealtime();
 void measure(){
  long now=System.currentTimeMillis();
  if(visible||android.os.SystemClock.elapsedRealtime()-hiddenAt<120000||now-prefs.getLong("sampleAt",0)<900000)return;
  android.os.Debug.MemoryInfo info=new android.os.Debug.MemoryInfo();
  android.os.Debug.getMemoryInfo(info);
  if(!visible)prefs.edit().putLong("sampleAt",now).putInt("pss",info.getTotalPss()).apply();
 }
 static synchronized Store get(Context c){if(instance==null)instance=new Store(c.getApplicationContext());return instance;}
 final Context ctx;
 final SharedPreferences prefs;
 LocalStore(Context c){super(c,"book.db",null,6);ctx=c;prefs=c.getSharedPreferences("book",0);
 }
 abstract void schedule();
 boolean includeReimbursable(){return prefs.getBoolean("includeReimbursable",false);}
 void includeReimbursable(boolean include){prefs.edit().putBoolean("includeReimbursable",include).apply();}
 static boolean reimbursable(JSONObject item){
  return "支出".equals(item.optString("type","支出"))&&item.optBoolean("reimbursable",false);
 }
 // 账单一经写入即生效，兼容旧版使用的“待同步”值。
 static final String LOCAL_ROWS="state IN ('本机','待同步')";
 static String removedKey(boolean income){return income?"removedCategories.in":"removedCategories.out";}
 Set<String> hidden(boolean income){
  return prefs.getStringSet(removedKey(income),prefs.getStringSet("removedCategories",Collections.emptySet()));
 }
 static String aliasKey(String root,boolean income){return (income?"categoryAlias.in.":"categoryAlias.out.")+root;}
 static void categoryAlias(SharedPreferences.Editor edit,String current,String name,boolean from,boolean to){
  // Adding/restoring an old name must stop any prior redirection.
  edit.remove(aliasKey(name,to));
  if(current!=null&&!current.equals(name)&&from==to)edit.putString(aliasKey(current,from),name);
  else if(current!=null&&from!=to)edit.remove(aliasKey(current,from));
 }
 String recognizedCategory(String name,boolean income){
  if(name==null||name.isEmpty())return "待分类";
  int slash=name.indexOf('/');
  String root=slash<0?name:name.substring(0,slash);
  Set<String> removed=hidden(income);
  if(!removed.contains(root))return name;
  Set<String> seen=new HashSet<>();
  while(removed.contains(root)){
   if(!seen.add(root))return "待分类";
   root=prefs.getString(aliasKey(root,income),"");
   if(root.isEmpty())return "待分类";
  }
  // A renamed custom category may have since been moved to the other side.
  try{
   JSONArray active=new JSONArray(prefs.getString(income?"customCats.in":"customCats.out","[]"));
   for(int i=0;i<active.length();i++)if(root.equals(active.optString(i)))return slash<0?root:root+name.substring(slash);
  }catch(JSONException ignored){}
  return "待分类";
 }
 static void tables(SQLiteDatabase db){
  db.execSQL("CREATE TABLE IF NOT EXISTS entries(id TEXT PRIMARY KEY,stamp INTEGER, data TEXT,state TEXT,day TEXT)");
  db.execSQL("CREATE TABLE IF NOT EXISTS shots(id TEXT PRIMARY KEY,stamp INTEGER,state TEXT,detail TEXT)");
  db.execSQL("CREATE TABLE IF NOT EXISTS mirror(id INTEGER PRIMARY KEY,day TEXT,clock TEXT,merchant TEXT,category TEXT,kind TEXT,cents INTEGER,channel TEXT,project TEXT,memo TEXT,reimbursable INTEGER NOT NULL DEFAULT 0)");
  db.execSQL("CREATE INDEX IF NOT EXISTS byday ON mirror(day,clock)");
  db.execSQL("CREATE INDEX IF NOT EXISTS queued ON entries(state,stamp)");
  db.execSQL("CREATE TABLE IF NOT EXISTS checkpoint(seq INTEGER)");
  db.execSQL("CREATE TABLE IF NOT EXISTS edits(pc INTEGER PRIMARY KEY,op TEXT,fields TEXT,stamp INTEGER)");
 }
 static void dayIndex(SQLiteDatabase db){
  db.execSQL("CREATE INDEX IF NOT EXISTS localday ON entries(day)");
 }
 public void onCreate(SQLiteDatabase db){tables(db);dayIndex(db);}
 public void onUpgrade(SQLiteDatabase db,int a,int b){
  tables(db);
  if(a<6){
   try(Cursor c=db.rawQuery("SELECT * FROM mirror LIMIT 0",null)){
    if(c.getColumnIndex("reimbursable")<0)db.execSQL("ALTER TABLE mirror ADD COLUMN reimbursable INTEGER NOT NULL DEFAULT 0");
   }
  }
  if(a<5){
   boolean hasDay;
   try(Cursor c=db.rawQuery("SELECT * FROM entries LIMIT 0",null)){hasDay=c.getColumnIndex("day")>=0;}
   if(!hasDay)db.execSQL("ALTER TABLE entries ADD COLUMN day TEXT");
   // Android 各版本的 SQLite 对 JSON 函数支持不同，逐行补日期，保留无法解析的原记录。
   try(Cursor c=db.rawQuery("SELECT id,data FROM entries WHERE day IS NULL ORDER BY rowid",null)){
    while(c.moveToNext()){
     String date;
     try{date=new JSONObject(c.getString(1)).optString("date","");}catch(JSONException bad){continue;}
     db.execSQL("UPDATE entries SET day=? WHERE id=?",new Object[]{date,c.getString(0)});
    }
   }
   dayIndex(db);
  }
  if(a<4){
   // 0.4 之前“已上传”的本地记录重新走一次按 ref 去重上传；缺金额的废弃草稿不再显示
   db.execSQL("UPDATE entries SET state='待同步' WHERE state IN ('已上传','疑似重复')");
   db.execSQL("UPDATE entries SET state='忽略' WHERE state='缺金额'");
  }
 }
 static long cents(String amount){try{return Math.round(Double.parseDouble(amount)*100);}catch(Exception e){return 0;}}
 void insertLocal(String id,JSONObject data){
  long now=System.currentTimeMillis();
  getWritableDatabase().execSQL("INSERT OR REPLACE INTO entries(id,stamp,data,state,day) VALUES(?,?,?,?,?)",new Object[]{id,now,data.toString(),"本机",data.optString("date")});
  schedule();
 }
 JSONObject local(String id){
  try(Cursor c=getReadableDatabase().rawQuery("SELECT data FROM entries WHERE id=?",new String[]{id})){
   return c.moveToFirst()?new JSONObject(c.getString(0)):null;
  }catch(Exception e){return null;}
 }
 void updateLocal(String id,JSONObject data){
  if(!"支出".equals(data.optString("type","支出")))data.remove("reimbursable");
  getWritableDatabase().execSQL("UPDATE entries SET data=?,state='本机',stamp=?,day=? WHERE id=?",new Object[]{data.toString(),System.currentTimeMillis(),data.optString("date"),id});
  schedule();
 }
 // Enrich an automated payment without moving its original detection time.
 void enrichLocal(String id,JSONObject data)throws JSONException{
  getWritableDatabase().execSQL("UPDATE entries SET data=? WHERE id=?",new Object[]{data.toString(),id});
 }
 void deleteLocal(String id){getWritableDatabase().execSQL("DELETE FROM entries WHERE id=?",new Object[]{id});}
 // ---- 通知监听产生的自动记账（旧接口保留） ----
 void add(String id,long t,String channel,String[] fields,boolean manual)throws Exception{
  if(fields==null||fields.length<3||cents(fields[0])<=0)return;
  String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(t));
  String time=new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date(t));
  String merchant=fields[1]==null||fields[1].isEmpty()?channel:fields[1];
  String amount=fields[0]==null?"":fields[0];
  JSONObject o=new JSONObject().put("date",day).put("time",time).put("channel",channel).put("ref",id)
   .put("merchant",merchant).put("category",recognizedCategory(fields[2],false)).put("type","支出").put("amount",amount).put("cents",cents(amount)).put("note","").put("project","");
  String state="本机";
  getWritableDatabase().execSQL("INSERT OR IGNORE INTO entries(id,stamp,data,state,day) VALUES(?,?,?,?,?)",new Object[]{id,t,o.toString(),state,day});
  schedule();
 }
 boolean hasMirrorRow(long id){
  return DatabaseUtils.longForQuery(getReadableDatabase(),"SELECT EXISTS(SELECT 1 FROM mirror WHERE id=?)",new String[]{Long.toString(id)})!=0;
 }
 int count(String sql){return (int)DatabaseUtils.longForQuery(getReadableDatabase(),sql,null);}
}
