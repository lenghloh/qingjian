package cn.qingjian.book;
import android.view.*;
import android.app.*;
import android.content.Intent;
import android.content.pm.*;
import java.util.*;
import android.widget.*;
import android.os.*;
import org.json.*;
import org.junit.*;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=35,qualifiers="w390dp-h844dp-xxhdpi")
public class OfflineRegression {
 Main s;
 @After public void cleanUp(){if(s!=null&&s.db!=null)s.db.close();Store.instance=null;}
 @Before public void start(){
  Store.instance=null;
  s=Robolectric.buildActivity(Main.class).setup().get();
 }
 static <T extends View> T find(View v,Class<T> t,String text){
  if(t.isInstance(v)&&(text==null||v instanceof TextView&&((TextView)v).getText().toString().equals(text)))return t.cast(v);
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){T match=find(g.getChildAt(i),t,text);if(match!=null)return match;}}
  return null;
 }
 static void waitMs(long ms){
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,java.util.concurrent.TimeUnit.MILLISECONDS);
 }
 View root(){return s.getWindow().getDecorView();}
 Dialog dialog(){return ShadowDialog.getLatestDialog();}
 void tap(View v){assertNotNull(v);assertTrue(v.performClick());waitMs(100);}
 TextView text(View v,String title){return find(v,TextView.class,title);}

 @Test public void localSettings(){
  assertFalse(s.themedLauncher());assertFalse(s.supportsScanReview());
  s.home(3);assertNull(text(root(),"分类管理"));assertNull(text(root(),"电脑同步"));
  assertNull(text(root(),"支付页自动识别"));assertNull(text(root(),"先确认再入账"));assertNull(text(root(),"待确认付款"));
  assertNotNull(text(root(),"支付通知识别"));assertNotNull(text(root(),"导出账单到手机"));
  tap((View)text(root(),"版本更新").getParent());
  assertNotNull(text(root(),"青简记账"));
  tap(text(root(),"选择安装包"));
  Intent i=Shadows.shadowOf(s).getNextStartedActivity();
  assertEquals(Intent.ACTION_OPEN_DOCUMENT,i.getAction());assertTrue(i.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
 }
 @Test public void categoryFlow()throws Exception{
  s.addStep=1;s.draw();waitMs(360);
  tap(text(root(),"收入"));
  tap((View)text(root(),"添加分类").getParent());
  View panel=dialog().getWindow().getDecorView();
  assertNotNull(text(panel,"添加收入分类"));assertNull(text(panel,"归属分类"));
  find(panel,EditText.class,null).setText("稿费");
  tap(text(panel,"保存"));
  assertNotNull(text(root(),"稿费"));assertNull(text(root(),"餐饮"));
  s.db.insertLocal("1",new JSONObject().put("date","2020-12-31").put("type","收入").put("category","稿费").put("amount","1.25").put("merchant","写作"));
  tap(text(root(),"支出"));assertNull(text(root(),"稿费"));
  s.addCustomCat("稿费",false);
  tap(text(root(),"收入"));assertNull(text(root(),"管理"));
  assertTrue(((View)text(root(),"稿费").getParent()).performLongClick());
  tap(text(dialog().getWindow().getDecorView(),"删除分类"));tap(text(dialog().getWindow().getDecorView(),"删除"));
  assertNull(text(root(),"稿费"));assertTrue(Arrays.asList(s.visibleCats(false)).contains("稿费"));
  assertEquals("稿费",s.db.local("1").getString("category"));
  tap((View)text(root(),"添加分类").getParent());tap(text(dialog().getWindow().getDecorView(),"已删除（1）"));
  ListView rows=find(dialog().getWindow().getDecorView(),ListView.class,null);
  View row=rows.getAdapter().getView(0,null,rows);
  tap(text(row,"恢复"));assertTrue(Arrays.asList(s.visibleCats(true)).contains("稿费"));
 }
 @Test public void offlineEntryAndRoleScope()throws Exception{
  s.addStep=1;s.draw();waitMs(350);
  assertEquals(300,s.entryMs());assertEquals(220,s.closeMs());
  TextView cancel=text(s.page,"取消");ViewGroup bar=(ViewGroup)cancel.getParent();
  assertEquals(3,bar.getChildCount());assertSame(cancel,bar.getChildAt(1));
  assertNotNull(text(bar.getChildAt(0),"选择截图"));assertNotNull(text(bar.getChildAt(2),"粘贴文字"));
  assertEquals(bar.getChildAt(0).getWidth(),bar.getChildAt(2).getWidth());
  Topics.put(s.db,"昔涟",false,java.util.Collections.emptyList(),false);
  s.addStep=2;
  for(String cat:new String[]{"餐饮","交通","学习科研","摄影","妆造","Cosplay","cos/假发"}){
   s.addCat=cat;s.draw();boolean cos=cat.equals("Cosplay")||cat.startsWith("cos/");
   assertEquals(cos,text(s.col,"+ 角色")!=null);assertEquals(cos,text(s.col,"昔涟")!=null);
  }
 }
 @Test public void offlinePlanNotes(){
  s.addStep=2;s.addCat="学习科研/AI/ChatGPT";s.addAmount="11";s.draw();waitMs(200);
  tap(text(s.col,"Pro"));tap(text(s.page,"记下这笔"));
  Screen.Entry entry=s.load().list.get(0);assertEquals("ChatGPT Pro",entry.title());
  assertEquals("学习科研/AI/ChatGPT",entry.category);
  assertEquals("",s.addNotePath);
  s.entrySheets.quickNote(entry);assertNotNull(text(dialog().getWindow().getDecorView(),"学习科研 · AI · ChatGPT · "+s.money(1100)));
  dialog().dismiss();
  s.saveNote(entry,"");assertEquals("ChatGPT",s.load().list.get(0).title());
 }
 @Test public void offlineTierToRefund(){
  PlanNote input=new PlanNote(s,"学习科研/AI/ChatGPT","ChatGPT Pro · 退订");
  input.bind("退款",Screen.isIncomeKind("退款"));
  assertEquals("",input.tier);assertEquals("",input.product);
  assertEquals("ChatGPT Pro · 退订",input.getText().toString());
  input.bind("学习科研/AI/ChatGPT",false);assertEquals("Pro",input.tier);
  input.choose("Plus");assertEquals("ChatGPT Plus · 退订",input.value());
 }
 @Test public void offlineTopics()throws Exception{
  assertEquals(8,Topics.subs(s.db,"Cosplay").size());
  assertTrue(Topics.subs(s.db,"学习科研/AI").contains("Gemini"));
  s.addStep=2;s.addCat="学习科研";s.draw();waitMs(160);tap(text(s.col,"AI"));tap(text(s.col,"Gemini"));
  assertEquals("学习科研/AI/Gemini",s.addCat);assertNull(text(s.col,"+ 角色"));
  Topics.put(s.db,"外拍",true,java.util.Collections.emptyList(),false);Topics.activate(s.db,"外拍");
  s.saveQuick("支出","Cosplay/假发","33","",Calendar.getInstance());
  assertEquals(3300,s.topics.load("外拍").totals.get("外拍").cost);
  s.home(3);assertNull(text(root(),"包含个人转账（进待确认）"));
 }
 @Test public void offlineSplit()throws Exception{
  Topics.put(s.db,"甲",false,Collections.emptyList(),false);
  Calendar day=s.calendarFor("2024-02-29");s.addRole="甲";s.addProject="活动";
  s.saveQuick("支出","cos/服饰/外套","33","",day);
  String key=s.load().list.get(0).key();s.selected.add(key);
  s.applyBatchEdit("",null,null,false,Topics.EACH_DAY,null);
  assertEquals("20240229 · 甲",s.load().list.get(0).project);
  s.selected.add(key);s.applyBatchEdit("",null,null,false,"",null);
  assertEquals("甲",s.load().list.get(0).project);
  assertEquals("cos/服饰/外套",s.load().list.get(0).category);
  assertTrue(s.topics.load("甲").events("甲").isEmpty());
 }
 @Test public void localLedger()throws Exception{
  s.saveQuick("支出","餐饮","23.55","午饭",Calendar.getInstance());
  s.saveQuick("收入","生活费","500","本月",Calendar.getInstance());
  java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
  assertEquals(2,LedgerExport.write(s.db,bytes));
  String csv=bytes.toString("UTF-8");assertTrue(csv.contains("午饭"));assertTrue(csv.contains("生活费"));
  assertNull(s.db.prefs.getString("pair",null));
  for(String name:new String[]{"Mesh","Sync","Scan","Inbox"}){
   try{Class.forName("cn.qingjian.book."+name);fail(name);}catch(ClassNotFoundException ok){}
  }
 }
 static PackageInfo pkg(String name,int version,int key){
  PackageInfo p=new PackageInfo();p.packageName=name;p.versionCode=version;
  p.signatures=new Signature[]{new Signature(new byte[]{(byte)key})};return p;
 }
 @Test public void versionGate(){
  String id="cn.qingjian.friends";
  PackageInfo cur=pkg(id,8,7);
  assertNull(Main.problem(cur,pkg(id,9,7)));
  assertNotNull(Main.problem(cur,pkg(id,8,7)));
  assertNotNull(Main.problem(cur,pkg(id,7,7)));
  assertNotNull(Main.problem(cur,pkg(id,9,8)));
  assertNotNull(Main.problem(cur,pkg("cn.qingjian.book",99,7)));
  assertNotNull(Main.problem(cur,null));
  PackageInfo unsigned=pkg(id,9,7);unsigned.signatures=null;assertNotNull(Main.problem(cur,unsigned));
 }
}
