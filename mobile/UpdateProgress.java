package cn.qingjian.book;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.LongSupplier;

// One meter per check. The four range workers share it, never a View or Activity.
final class UpdateProgress {
 enum Stage { QUERY, CONNECT, TRANSFER, VERIFY }
 static final String GITHUB="GitHub",API="GitHub API",DIRECT="备用直连";
 private static final int SLICE=250,WINDOW=2000;
 private final long[] buckets=new long[WINDOW/SLICE];
 private final LongSupplier clock;
 private Stage stage=Stage.QUERY;
 private String channel=API,version="";
 private long total,received,firstByte,lastByte,tick;
 UpdateProgress(){this(()->System.nanoTime()/1000000L);}
 UpdateProgress(LongSupplier clock){this.clock=clock;}

 synchronized void query(String route){
  stage=Stage.QUERY;channel=route;version="";total=received=0;
 }
 synchronized void begin(String route,String name,long expected){
  channel=route;version=name;stage=Stage.CONNECT;
  total=Math.max(0,expected);received=0;
  Arrays.fill(buckets,0);
 }
 synchronized void length(long length){
  if(total<=0&&length>0)total=length;
 }
 private void advance(long now){
  long current=now/SLICE;
  if(current-tick>=buckets.length)Arrays.fill(buckets,0);
  else for(long i=tick+1;i<=current;i++)buckets[(int)Math.floorMod(i,(long)buckets.length)]=0;
  tick=current;
 }
 // File length is misleading for sparse, out-of-order writes. Count each
 // successful write once and keep the window when a range resumes in place.
 synchronized void wrote(int n){
  if(n<=0)return;
  long now=clock.getAsLong();
  if(received==0){firstByte=now;tick=now/SLICE;}
  advance(now);buckets[(int)Math.floorMod(tick,(long)buckets.length)]+=n;
  received+=n;lastByte=now;stage=Stage.TRANSFER;
 }
 synchronized void verify(String name,boolean cached){
  stage=Stage.VERIFY;version=name;
  if(cached){channel="本机缓存";total=received=0;}
  else if(total<=0)total=received;
 }
 synchronized Snapshot snapshot(){
  long rate=0,now=clock.getAsLong();
  boolean stalled=false;
  if(stage==Stage.TRANSFER){
   advance(now);
   long recent=0;for(long size:buckets)recent+=size;
   rate=recent*1000/Math.max(SLICE,Math.min(WINDOW,now-firstByte));
   stalled=now-lastByte>=3000;
  }
  return new Snapshot(stage,channel,version,received,total,rate,stalled);
 }
 static final class Snapshot{
  final Stage stage;
  final String channel,version;
  final long received,total,rate;
  final boolean stalled;
  Snapshot(Stage stage,String channel,String version,long received,long total,long rate,boolean stalled){
   this.stage=stage;this.channel=channel;this.version=version;this.received=received;this.total=total;
   this.rate=rate;this.stalled=stalled;
  }
  String title(){
   switch(stage){
    case CONNECT:return "连接中";
    case TRANSFER:return stalled?"等待数据":"下载中";
    case VERIFY:return "校验中";
    default:return "查询中";
   }
  }
  int percent(){
   if(total<=0)return -1;
   return (int)Math.min(100,received*100/total);
  }
  String amount(){return total>0?bytes(received)+" / "+bytes(total):"已下载 "+bytes(received);}
 }
 static String bytes(long size){
  if(size<1024)return size+" B";
  if(size<1024*1024)return String.format(Locale.US,"%.1f KB",size/1024.0);
  return String.format(Locale.US,"%.2f MB",size/1048576.0);
 }
}
