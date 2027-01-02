package cn.qingjian.book;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.app.job.*;
import java.text.*;
import java.util.*;
import org.json.*;
class Store extends LocalStore{
 volatile boolean meshUsed;
 Store(Context c){super(c);
  // 旧包的公共凭证已撤销。保留本地数据库、同步进度和未提交的修改。
  if(prefs.contains("pair")&&!prefs.getBoolean("devicePair",false))
   prefs.edit().remove("pair").remove("update").remove("pull").remove("msg").apply();
 }
 @Override void includeReimbursable(boolean include){super.includeReimbursable(include);TodayWidget.changed(ctx);}
 boolean syncEnabled(){return prefs.contains("pair");}
 synchronized void pauseSync(){
  String key=prefs.getString("pair","");
  if(key.isEmpty())return;
  prefs.edit().putString("pausedPair",key).remove("pair").remove("msg").remove("update").remove("updateRetry").apply();
  periodic();
  ctx.getSystemService(android.app.NotificationManager.class).cancel(9);
 }
 synchronized void resumeSync(){
  String key=prefs.getString("pausedPair","");
  if(key.isEmpty())return;
  prefs.edit().putString("pair",key).remove("pausedPair").remove("msg").apply();
  periodic();
 }
 long seq(){return DatabaseUtils.longForQuery(getReadableDatabase(),"SELECT coalesce(max(seq),0) FROM checkpoint",null);}
 JSONObject mirrorRow(long id){
  try(Cursor c=getReadableDatabase().rawQuery("SELECT id,day,clock,merchant,category,kind,cents,channel,project,memo,reimbursable FROM mirror WHERE id=?",new String[]{""+id})){
   if(!c.moveToFirst())return null;
   return new JSONObject().put("id",c.getLong(0)).put("date",c.getString(1)).put("time",c.isNull(2)?"":c.getString(2)).put("merchant",c.getString(3)).put("category",c.getString(4)).put("type",c.getString(5)).put("cents",c.getLong(6)).put("channel",c.isNull(7)?"":c.getString(7)).put("project",c.isNull(8)?"":c.getString(8)).put("note",c.isNull(9)?"":c.getString(9)).put("reimbursable",c.getInt(10)!=0);
  }catch(Exception e){return null;}
 }
 void applyFields(SQLiteDatabase d,long pc,JSONObject f){
  JSONObject r=mirrorRow(pc);if(r==null)return;
  try{
   if(f.has("reimbursable"))r.put("reimbursable",f.optBoolean("reimbursable"));
   if(f.has("note"))r.put("note",f.optString("note"));
   if(f.has("merchant"))r.put("merchant",f.optString("merchant"));
   if(f.has("category"))r.put("category",f.optString("category"));
   if(f.has("type"))r.put("type",f.optString("type"));
   if(f.has("project"))r.put("project",f.optString("project"));
   if(f.has("channel"))r.put("channel",f.optString("channel"));
   if(f.has("date"))r.put("date",f.optString("date"));
   if(f.has("time"))r.put("time",f.optString("time"));
   if(f.has("amount"))r.put("cents",cents(f.optString("amount")));
   d.execSQL("UPDATE mirror SET day=?,clock=?,merchant=?,category=?,kind=?,cents=?,channel=?,project=?,memo=?,reimbursable=? WHERE id=?",new Object[]{r.getString("date"),r.optString("time"),r.getString("merchant"),r.getString("category"),r.optString("type","支出"),r.getLong("cents"),r.optString("channel"),r.optString("project"),r.optString("note"),reimbursable(r)?1:0,pc});
  }catch(JSONException ex){throw new IllegalStateException("账单内容格式错误",ex);}
 }
 void applyOverride(long pc){
  try(Cursor c=getReadableDatabase().rawQuery("SELECT op,fields FROM edits WHERE pc=?",new String[]{""+pc})){
   if(!c.moveToFirst())return;
   if("remove".equals(c.getString(0)))getWritableDatabase().execSQL("DELETE FROM mirror WHERE id=?",new Object[]{pc});
   else applyFields(getWritableDatabase(),pc,new JSONObject(c.getString(1)));
   TodayWidget.changed(ctx);
  }catch(Exception ignored){}
 }
 void applyPage(JSONObject page,boolean last)throws Exception{
  SQLiteDatabase db=getWritableDatabase();db.beginTransactionNonExclusive();
  try{
   JSONArray a=page.getJSONArray("rows");
   for(int i=0;i<a.length();i++){
    JSONObject x=a.getJSONObject(i);long id=x.getLong("id");
    if(x.optBoolean("removed")){db.execSQL("DELETE FROM mirror WHERE id=?",new Object[]{id});db.execSQL("DELETE FROM edits WHERE pc=?",new Object[]{id});}
    else{
     boolean removing=false;
     try(Cursor e=db.rawQuery("SELECT op FROM edits WHERE pc=?",new String[]{""+id})){if(e.moveToFirst()&&"remove".equals(e.getString(0)))removing=true;}
     if(removing)continue;
     // Older desktop services omit this field. Preserve the local flag on their echoes.
     if(!x.has("reimbursable")&&"支出".equals(x.optString("type","支出"))){
      JSONObject existing=mirrorRow(id);
      if(existing!=null&&reimbursable(existing))x.put("reimbursable",true);
     }
     db.execSQL("INSERT OR REPLACE INTO mirror VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{id,x.getString("date"),x.optString("time"),x.getString("merchant"),x.getString("category"),x.optString("type","支出"),x.getLong("cents"),x.optString("channel"),x.optString("project"),x.optString("note"),reimbursable(x)?1:0});
     JSONObject pending=null;
     try(Cursor e=db.rawQuery("SELECT fields FROM edits WHERE pc=? AND op='edit'",new String[]{""+id})){if(e.moveToFirst())pending=new JSONObject(e.getString(0));}
     if(pending!=null)applyFields(db,id,pending);
    }
   }
   db.execSQL("DELETE FROM checkpoint");db.execSQL("INSERT INTO checkpoint VALUES(?)",new Object[]{page.getLong("next")});
   if(last)db.execSQL("UPDATE entries SET state='已同步' WHERE state='已上传'");
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
  TodayWidget.changed(ctx);
 }
 void set(String id,String state){getWritableDatabase().execSQL("UPDATE entries SET state=? WHERE id=?",new Object[]{state,id});TodayWidget.changed(ctx);}
 // ---- 手机账单 ----
 void confirmLocal(String id,long pc,JSONObject data,String sent)throws Exception{
  SQLiteDatabase db=getWritableDatabase();db.beginTransactionNonExclusive();
  try{
   db.execSQL("INSERT OR REPLACE INTO mirror VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{pc,data.getString("date"),data.optString("time"),data.optString("merchant"),data.optString("category","待分类"),data.optString("type","支出"),data.optLong("cents",cents(data.optString("amount"))),data.optString("channel"),data.optString("project"),data.optString("note"),reimbursable(data)?1:0});
   JSONObject current=local(id);
   if(current==null)editMirror(pc,null,true);
   else if(!current.toString().equals(sent))editMirror(pc,current,false);
   db.execSQL("DELETE FROM entries WHERE id=?",new Object[]{id});
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
  TodayWidget.changed(ctx);
 }
 void dropLocal(String id){deleteLocal(id);}
 // ---- 对电脑已有记录的修改/删除（离线排队） ----
 void editMirror(long pc,JSONObject fields,boolean remove){
  SQLiteDatabase db=getWritableDatabase();
  db.beginTransactionNonExclusive();
  try{
   JSONObject merged=new JSONObject();
   try(Cursor c=db.rawQuery("SELECT op,fields FROM edits WHERE pc=?",new String[]{""+pc})){
    if(c.moveToFirst()){
     if("remove".equals(c.getString(0))){
      if(!remove)throw new IllegalStateException("账单已删除");
      db.setTransactionSuccessful();return;
     }
     if(!remove)merged=new JSONObject(c.getString(1));
    }
   }
   if(!remove&&fields!=null&&(fields.has("category")||fields.has("note")))fields=Topics.editLabels(mirrorRow(pc),fields);
   if(!remove&&fields!=null)for(Iterator<String> it=fields.keys();it.hasNext();){
    String k=it.next();merged.put(k,fields.get(k));
   }
   if(merged.has("type")&&!"支出".equals(merged.optString("type")))merged.remove("reimbursable");
   db.execSQL("INSERT OR REPLACE INTO edits VALUES(?,?,?,?)",new Object[]{pc,remove?"remove":"edit",merged.toString(),System.currentTimeMillis()});
   if(remove)db.execSQL("DELETE FROM mirror WHERE id=?",new Object[]{pc});else applyFields(db,pc,merged);
   db.setTransactionSuccessful();
  }catch(JSONException ex){throw new IllegalStateException("修改内容格式错误",ex);}
  finally{db.endTransaction();}
  schedule();
 }
 void deleteLocal(String id){super.deleteLocal(id);TodayWidget.changed(ctx);}
 void schedule(){
  TodayWidget.changed(ctx);
  if(!syncEnabled())return;
  JobScheduler js=ctx.getSystemService(JobScheduler.class);
  if(js.getPendingJob(71)==null)js.schedule(new JobInfo.Builder(71,new ComponentName(ctx,Sync.class))
    .setRequiredNetworkType(prefs.getBoolean("remote",true)?JobInfo.NETWORK_TYPE_ANY:JobInfo.NETWORK_TYPE_UNMETERED)
    .setPersisted(true).setBackoffCriteria(300000,JobInfo.BACKOFF_POLICY_LINEAR).build());
 }
 void periodic(){
  JobScheduler js=ctx.getSystemService(JobScheduler.class);
  if(!syncEnabled()){js.cancel(72);js.cancel(71);return;}
  int net=prefs.getBoolean("remote",true)?JobInfo.NETWORK_TYPE_ANY:JobInfo.NETWORK_TYPE_UNMETERED;
  JobInfo old=js.getPendingJob(72);
  if(old==null||old.getIntervalMillis()!=900000L){js.cancel(72);js.schedule(new JobInfo.Builder(72,new ComponentName(ctx,Sync.class)).setRequiredNetworkType(net).setPeriodic(900000L).setPersisted(true).build());}
 }
 boolean pending(){
  return syncEnabled()&&count("SELECT EXISTS(SELECT 1 FROM entries WHERE "+LOCAL_ROWS+") OR EXISTS(SELECT 1 FROM edits)")!=0;
 }
}
