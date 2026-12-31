package cn.qingjian.book;
import java.util.*;

final class CategoryOrder{
 static final int COLS=4;
 static String[] visible(String[] available,List<String> saved){
  LinkedHashSet<String> rest=new LinkedHashSet<>(Arrays.asList(available));
  ArrayList<String> sorted=new ArrayList<>();
  for(String name:saved)if(rest.remove(name))sorted.add(name);
  sorted.addAll(rest);
  return sorted.toArray(new String[0]);
 }
 static <T> boolean move(List<T> list,int from,int to){
  if(from==to||from<0||to<0||from>=list.size()||to>=list.size())return false;
  T item=list.remove(from);list.add(to,item);return true;
 }
 // 相邻图标仅在原位置和插入位置之间让出一格。
 static int slot(int index,int from,int to){
  if(index==from)return to;
  if(index>from&&index<=to)return index-1;
  if(index<from&&index>=to)return index+1;
  return index;
 }
 static int target(float cx,float cy,int w,int h,int count,int last){
  if(w<=0||h<=0||count==0)return last;
  int col=Math.max(0,Math.min(COLS-1,(int)(cx/w)));
  int row=Math.max(0,Math.min((count-1)/COLS,(int)(cy/h)));
  // 边界保留少量余量，避免手指在两格中间轻微晃动时反复换位。
  if(Math.abs(cx-(last%COLS+.5f)*w)<.55f*w)col=last%COLS;
  if(Math.abs(cy-(last/COLS+.5f)*h)<.55f*h)row=last/COLS;
  return Math.min(count-1,row*COLS+col);
 }
}
