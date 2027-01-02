package cn.qingjian.book;
import android.database.Cursor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

final class LedgerExport{
 static final class Summary{int count;long spentCents,incomeCents;String minDay,maxDay;}
 // 一个查询同时读取两种账单，避免同步切换记录时分别查表造成漏记或重复。
 static final String QUERY=
  "SELECT day,clock,kind,cents,category,merchant,memo,channel,project,NULL AS data,reimbursable FROM mirror "+
  "UNION ALL SELECT day,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,data,NULL FROM entries WHERE "+Store.LOCAL_ROWS+
  " ORDER BY day DESC";
 static Cursor open(Store db,String fromDay,String toDay){
  if(fromDay==null&&toDay==null)return db.getReadableDatabase().rawQuery(QUERY,null);
  String lo=fromDay==null?"0000-00-00":fromDay,hi=toDay==null?"9999-99-99":toDay;
  String q=
   "SELECT day,clock,kind,cents,category,merchant,memo,channel,project,NULL AS data,reimbursable FROM mirror WHERE day>=? AND day<=? "+
   "UNION ALL SELECT day,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,data,NULL FROM entries WHERE "+Store.LOCAL_ROWS+" AND day>=? AND day<=? "+
   "ORDER BY day DESC";
  return db.getReadableDatabase().rawQuery(q,new String[]{lo,hi,lo,hi});
 }
 static Summary summarize(Store db,String fromDay,String toDay){
  Summary s=new Summary();boolean include=db.includeReimbursable();
  try(Cursor c=open(db,fromDay,toDay)){
   while(c.moveToNext()){
    String day,kind;long cents;boolean eligible=c.getInt(10)!=0;
    if(c.isNull(9)){day=c.getString(0);kind=c.getString(2);cents=c.getLong(3);}
    else{
     JSONObject o=new JSONObject(c.getString(9));
     eligible=Store.reimbursable(o);
     day=o.optString("date",c.getString(0));
     kind=o.optString("type","支出");
     cents=o.has("cents")?o.getLong("cents"):Store.cents(o.optString("amount"));
    }
    s.count++;
    if("支出".equals(kind)&&(include||!eligible))s.spentCents+=cents;
    else if("退款".equals(kind))s.spentCents-=cents;
    else if("收入".equals(kind))s.incomeCents+=cents;
    if(day!=null&&day.length()==10){
     if(s.maxDay==null||day.compareTo(s.maxDay)>0)s.maxDay=day;
     if(s.minDay==null||day.compareTo(s.minDay)<0)s.minDay=day;
    }
   }
  }catch(Exception ignored){}
  return s;
 }
 static int write(Store db,OutputStream dest)throws Exception{return write(db,dest,null,null);}
 static int write(Store db,OutputStream dest,String fromDay,String toDay)throws Exception{
  Writer out=new BufferedWriter(new OutputStreamWriter(dest,StandardCharsets.UTF_8));
  BillCsv.header(out);
  int count=0;
  try(Cursor c=open(db,fromDay,toDay)){
   while(c.moveToNext()){
    if(c.isNull(9)){
     BillCsv.row(out,c.getString(0),c.getString(1),c.getString(2),c.getLong(3),c.getString(4),
      c.getString(5),c.getString(6),c.getString(7),c.getString(8),c.getInt(10)!=0);
    }else{
     JSONObject o=new JSONObject(c.getString(9));
     long cents=o.has("cents")?o.getLong("cents"):Store.cents(o.optString("amount"));
     BillCsv.row(out,o.getString("date"),o.optString("time"),o.optString("type","支出"),cents,
      o.optString("category","待分类"),o.optString("merchant"),o.optString("note"),o.optString("channel"),o.optString("project"),Store.reimbursable(o));
    }
    count++;
   }
  }
  out.flush();return count;
 }
}
