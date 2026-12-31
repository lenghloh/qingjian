package cn.qingjian.book;
import java.util.Calendar;

// 按自然日汇总，用分计算。退款冲减支出，转账等只计笔数。
final class DayBook{
 final int selected,offset,length;
 final long[] net=new long[32],income=new long[32];
 final int[] count=new int[32];
 final boolean[] spent=new boolean[32];
 DayBook(Calendar month){
  selected=month.get(Calendar.DAY_OF_MONTH);
  length=month.getActualMaximum(Calendar.DAY_OF_MONTH);
  Calendar first=(Calendar)month.clone();first.set(Calendar.DAY_OF_MONTH,1);
  offset=(first.get(Calendar.DAY_OF_WEEK)+5)%7;
 }
 boolean add(String date,String kind,long cents){
  int d=Integer.parseInt(date.substring(8));
  if(d<1||d>length)return false;
  count[d]++;
  if("收入".equals(kind))income[d]+=cents;
  if("支出".equals(kind)||"退款".equals(kind)){
   net[d]+="退款".equals(kind)?-cents:cents;
   spent[d]=true;
  }
  return d==selected;
 }
 static Calendar forEntry(Calendar selected,Calendar now){
  Calendar result=(Calendar)now.clone();
  result.set(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH),selected.get(Calendar.DAY_OF_MONTH));
  return result;
 }
}
