package cn.qingjian.book;
import java.io.*;
import java.math.BigDecimal;

final class BillCsv{
 static void header(Writer out)throws IOException{
  out.write("\ufeff日期,时间,类型,金额,分类,商户,备注,渠道,可报销,项目\r\n");
 }
 static String field(String s){
  if(s==null)return "\"\"";
  int i=0;
  while(i<s.length()&&(s.charAt(i)<=' '||Character.isWhitespace(s.charAt(i))))i++;
  if(i<s.length()&&"=+-@＝＋－＠".indexOf(s.charAt(i))>=0)s="'"+s;
  return "\""+s.replace("\"","\"\"")+"\"";
 }
 static void row(Writer out,String day,String time,String kind,long cents,String category,
                 String merchant,String note,String channel,String project)throws IOException{
  row(out,day,time,kind,cents,category,merchant,note,channel,project,false);
 }
 static void row(Writer out,String day,String time,String kind,long cents,String category,
                 String merchant,String note,String channel,String project,boolean eligible)throws IOException{
  out.write(field(day)+","+field(time)+","+field(kind)+","+BigDecimal.valueOf(cents,2).toPlainString()
   +","+field(category)+","+field(merchant)+","+field(note)+","+field(channel)+","+field(eligible?"是":"否")+","+field(project)+"\r\n");
 }
}
