package cn.qingjian.book;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.widget.*;
import java.math.BigDecimal;
import org.json.*;
import static cn.qingjian.book.Screen.*;

// Keep recovery local. Opening this sheet never retries, restores or drops a bill.
final class SyncIssues {
 private SyncIssues(){}
 static void section(Main a){
  int n=a.db.issueCount();
  if(n==0)return;
  LinearLayout card=a.group("需要核对");
  a.settingsRowBadge(card,"同步问题",n+" 笔",true,v->open(a,0));
 }
 static void open(Main a,int position){
  int count=a.db.issueCount();
  if(count==0){a.draw();return;}
  int index=position%count;
  String key,reason;
  try(Cursor c=a.db.getReadableDatabase().rawQuery("SELECT key,reason FROM sync_issues ORDER BY rowid LIMIT 1 OFFSET ?",new String[]{""+index})){
   if(!c.moveToFirst()){a.draw();return;}
   key=c.getString(0);reason=c.getString(1);
  }
  JSONObject row;
  try{row=a.db.issueRow(key);}catch(JSONException ex){row=null;}
  LinearLayout body=a.layout(false);
  body.setPadding(a.pad,0,a.pad,a.pad);
  boolean conflict=key.startsWith("D:");
  Sheet sheet=new Sheet(a,conflict?"保留手机修改？":"核对账单",(index+1)+" / "+count,body);
  body.addView(a.label(reason,14,SUB,true));
  if(count>1)a.settingsRow(body,"下一笔",v->{sheet.dialog.dismiss();open(a,index+1);});
  if(row==null){
   body.addView(a.label("原记录已保留，暂时无法读取。请先核对本机账单。",14,SUB,false));
   sheet.action("关闭",false,null);
  }else if(conflict)deletion(a,key,row,sheet,body);
  else correction(a,key,row,sheet,body);
  sheet.dialog.show();
 }
 static void deletion(Main a,String key,JSONObject row,Sheet sheet,LinearLayout body){
  a.space(body,12);
  body.addView(a.num(a.label(row.optString("date")+"  "+row.optString("time")+"  "+row.optString("type","支出")+"  "+a.money(row.optLong("cents",Store.cents(row.optString("amount")))),15,INK,true)));
  for(String text:new String[]{Topics.display(row.optString("category")),row.optString("merchant"),row.optString("note"),row.optString("project"),row.optString("channel"),Store.reimbursable(row)?"可报销":""}){
   if(!text.isEmpty()){a.space(body,6);body.addView(a.label(text,14,INK,false));}
  }
  a.space(body,12);
  body.addView(a.label("这笔修改暂不计入合计。另存后会以新账单同步。",13,SUB,false));
  sheet.action("接受删除",false,()->Sheet.confirm(a,"接受删除？","将永久放弃手机上的这份修改。","确认删除",()->resolve(a,key,false)));
  sheet.action("另存为新账",true,()->resolve(a,key,true));
 }
 static void resolve(Main a,String key,boolean save){
  try{
   if(!a.db.resolveDeletion(key,save)){a.say("这笔账单已处理");return;}
   if(a.db.issueCount()==0&&"部分账单需要核对".equals(a.db.prefs.getString("msg","")))a.db.prefs.edit().remove("msg").apply();
   a.say(save?"已另存一笔新账":"已接受删除");
   if(save)a.autoSend();
  }catch(Exception ex){a.say("未能处理，原修改仍保留");}
  finally{a.draw();}
 }
 static void correction(Main a,String key,JSONObject row,Sheet sheet,LinearLayout body){
  String[] names={"merchant","note","category","channel","project","date","time","type","amount"};
  String[] labels={"商户","备注","分类","渠道","活动与角色","日期","时间","交易类型","金额"};
  EditText[] fields=new EditText[names.length];
  for(int i=0;i<names.length;i++){
   a.space(body,10);
   body.addView(a.label(labels[i],13,SUB,true));
   String value=row.optString(names[i]);
   if("amount".equals(names[i])&&value.isEmpty())value=BigDecimal.valueOf(row.optLong("cents"),2).toPlainString();
   EditText field=new EditText(a);fields[i]=field;
   field.setTextSize(15);field.setTextColor(INK);field.setText(value);
   field.setMinHeight(a.dp(46));field.setContentDescription(labels[i]);
   body.addView(field,a.size(-1,-2));
  }
  sheet.action("取消",false,null);
  sheet.button("保存并重试",true).setOnClickListener(v->{
   try{
    JSONObject patch=new JSONObject();
    for(int i=0;i<fields.length;i++)patch.put(names[i],fields[i].getText().toString());
    String why=SyncFields.error(patch);
    if(!why.isEmpty()){a.say(why);return;}
    if(!repair(a.db,key,row,patch)){a.say("账单已变化，请重新核对");sheet.dialog.dismiss();a.draw();return;}
    sheet.dialog.dismiss();a.draw();a.autoSend();
   }catch(Exception ex){a.say("修改未保存，原账单仍保留");}
  });
 }
 static boolean repair(Store db,String key,JSONObject original,JSONObject values)throws JSONException{
  SQLiteDatabase sql=db.getWritableDatabase();sql.beginTransactionNonExclusive();
  try{
   JSONObject live=db.issueRow(key);
   if(live==null||!live.toString().equals(original.toString()))return false;
   JSONObject patch=new JSONObject();
   for(java.util.Iterator<String> it=values.keys();it.hasNext();){
    String field=it.next();
    if(key.startsWith("#")&&"amount".equals(field)&&Store.cents(values.optString(field))==live.optLong("cents"))continue;
    if(!values.optString(field).equals(live.optString(field)))patch.put(field,values.get(field));
   }
   if(key.startsWith("L:")){
    for(java.util.Iterator<String> it=patch.keys();it.hasNext();){
     String field=it.next();live.put(field,patch.get(field));
    }
    live.put("cents",Store.cents(live.optString("amount")));
    if(!live.optString("ref").matches("[a-f0-9-]{36}")){
     live.put("ref",java.util.UUID.randomUUID().toString());
    }
    db.updateLocal(key.substring(2),live);
   }else db.editMirror(Long.parseLong(key.substring(1)),patch,false);
   sql.setTransactionSuccessful();return true;
  }finally{sql.endTransaction();}
 }
}
