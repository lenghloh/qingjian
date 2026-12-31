package cn.qingjian.book;
import android.database.Cursor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

final class LedgerExport{
 // 一个查询同时读取两种账单，避免同步切换记录时分别查表造成漏记或重复。
 static final String QUERY=
  "SELECT day,clock,kind,cents,category,merchant,memo,channel,project,NULL AS data FROM mirror "+
  "UNION ALL SELECT day,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,data FROM entries WHERE "+Store.LOCAL_ROWS+
  " ORDER BY day DESC";
 static int write(Store db,OutputStream dest)throws Exception{
  Writer out=new BufferedWriter(new OutputStreamWriter(dest,StandardCharsets.UTF_8));
  BillCsv.header(out);
  int count=0;
  try(Cursor c=db.getReadableDatabase().rawQuery(QUERY,null)){
   while(c.moveToNext()){
    if(c.isNull(9)){
     BillCsv.row(out,c.getString(0),c.getString(1),c.getString(2),c.getLong(3),c.getString(4),
      c.getString(5),c.getString(6),c.getString(7),c.getString(8));
    }else{
     JSONObject o=new JSONObject(c.getString(9));
     long cents=o.has("cents")?o.getLong("cents"):Store.cents(o.optString("amount"));
     BillCsv.row(out,o.getString("date"),o.optString("time"),o.optString("type","支出"),cents,
      o.optString("category","待分类"),o.optString("merchant"),o.optString("note"),o.optString("channel"),o.optString("project"));
    }
    count++;
   }
  }
  out.flush();return count;
 }
}
