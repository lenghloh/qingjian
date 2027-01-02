package cn.qingjian.book;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.util.*;
import java.lang.management.*;
import android.database.sqlite.*;
import org.json.JSONObject;
import static org.junit.Assert.*;

// Run with the same JVM and Robolectric dependencies as OrderRegression, in isolation.
// Values describe the desktop test JVM, never a phone's PSS.
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=35,qualifiers="w390dp-h844dp-xxhdpi")
public class LedgerBench{
 Main s;
 static long measure(Runnable op){
  long start=System.nanoTime();op.run();return (System.nanoTime()-start)/1000;
 }
 static long median(Runnable op){
  op.run();long[] times=new long[5];for(int i=0;i<5;i++)times[i]=measure(op);
  Arrays.sort(times);return times[2];
 }
 void settle() throws Exception{
  long until=System.nanoTime()+5_000_000_000L;
  do{
   Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   if(s.currentList!=null&&s.currentList.getAdapter()!=null)return;
   Thread.sleep(2);
  }while(System.nanoTime()<until);
  fail("report was not delivered");
 }
 // Measure synchronous draw work, not the wait for a worker or a later frame.
 long dispatch() throws Exception{
  long[] times=new long[5];
  s.draw();settle();
  for(int i=0;i<times.length;i++){times[i]=measure(s::draw);settle();}
  Arrays.sort(times);return times[2];
 }
 @Test public void sample()throws Exception{
  Store.instance=null;
  Store d=Store.get(RuntimeEnvironment.getApplication());
  SQLiteDatabase db=d.getWritableDatabase();
  String month=new java.text.SimpleDateFormat("yyyy-MM",Locale.US).format(new Date());
  for(int count:new int[]{1000,10000}){
   if(Integer.getInteger("bench.rows",count)!=count)continue;
   db.beginTransaction();
   db.execSQL("DELETE FROM entries");
   try{
    for(int i=0;i<count;i++){
     String day=month+"-"+(10+i%18);
     JSONObject o=new JSONObject().put("date",day).put("type","支出").put("merchant","样本"+i).put("time","10:30:00")
       .put("cents",2100).put("category","餐饮/午饭").put("note",i%4==0?"回归检索":"示例").put("ref",UUID.randomUUID().toString());
     db.execSQL("INSERT INTO entries VALUES(?,?,?,?,?)",new Object[]{"row"+i,i,o.toString(),"本机",day});
    }
    db.setTransactionSuccessful();
   }finally{db.endTransaction();}
   for(MemoryPoolMXBean p:ManagementFactory.getMemoryPoolMXBeans())p.resetPeakUsage();
   long cold=measure(()->s=Robolectric.buildActivity(Main.class).setup().get());
   settle();
   s.tab=0;s.allTime=true;s.query="回归检索";s.flow="all";
   long searchUi=dispatch();
   long search=median(()->assertEquals(count/4,s.load().hits));
   s.tab=1;s.query="";s.period=Screen.MONTHLY;
   long statsUi=dispatch();
   long stats=median(()->assertEquals(2100L*count,s.load().gross));
   long batch=median(()->{try{assertEquals(30,Sync.prepare(d,new ArrayList<>(),new ArrayList<>()).length());}catch(Exception e){throw new AssertionError(e);}});
   long peak=0;for(MemoryPoolMXBean p:ManagementFactory.getMemoryPoolMXBeans())if(p.getType()==MemoryType.HEAP)peak+=p.getPeakUsage().getUsed();
   System.out.println("rows="+count+" firstActivity_us="+cold+" searchDraw_us="+searchUi+" statsDraw_us="+statsUi+" syncSearch_us="+search+" monthStats_us="+stats+" prepare30_us="+batch+" sumPeakHeapPools_MiB="+(peak>>20));
   s.finish();
  }
  d.close();Store.instance=null;
 }
}
