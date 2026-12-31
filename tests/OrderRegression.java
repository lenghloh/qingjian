package cn.qingjian.book;
import android.view.*;
import android.app.*;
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
public class OrderRegression {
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
 @Test public void portableQr()throws Exception{
  byte[] der=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("desktop.cer"));
  String cert=android.util.Base64.encodeToString(der,2);
  String payload="127.0.0.1~"+Scan.pin(der)+"~"+String.format("%048d",1);
  Scan scanner=Robolectric.buildActivity(Scan.class).get();
  JSONObject parsed=scanner.connect("QJ8~"+payload+"~"+cert);
  assertEquals(cert,parsed.getString("cert"));assertEquals(64,parsed.getString("token").length());
  try{scanner.connect("QJ7~"+payload);fail();}catch(Scan.Invalid expected){}
  try{scanner.connect("QJ8~"+payload+"~AQID");fail();}catch(Scan.Invalid expected){}
  s.db.prefs.edit().putString("identity",cert).apply();
  assertEquals(cert,scanner.connect("QJ7~"+payload).getString("cert"));
 }
 @Test public void personalSettings(){
  s.home(3);assertNull(text(root(),"分类管理"));
  assertNotNull(text(root(),"导出账单到手机"));assertNotNull(text(root(),"将账单同步到电脑"));
 }
 @Test public void openOrder(){
  s.reorderCategories();
  Dialog d=ShadowDialog.getLatestDialog();
  ListView l=find(d.getWindow().getDecorView(),ListView.class,null);
  assertNotNull(l);
  View row=l.getAdapter().getView(0,null,l);
  assertNotNull(row);
 }

 static void waitMs(long ms){
  Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,java.util.concurrent.TimeUnit.MILLISECONDS);
 }
 View root(){return s.getWindow().getDecorView();}
 Dialog dialog(){return ShadowDialog.getLatestDialog();}
 void tap(View v){assertNotNull(v);assertTrue(v.performClick());waitMs(100);}
 TextView text(View v,String title){return find(v,TextView.class,title);}
 @Test public void orderFromManagement(){
  tap((View)text(root(),"记一笔").getParent());
  tap(text(root(),"管理"));
  tap(text(dialog().getWindow().getDecorView(),"调整顺序"));
  View panel=dialog().getWindow().getDecorView();
  ListView list=find(panel,ListView.class,null);assertNotNull(list);
  View row=list.getAdapter().getView(0,null,list);
  assertFalse(text(row,"▲").isEnabled());tap(text(row,"▼"));
  assertEquals("交通",s.allCats()[0]);assertEquals("餐饮",s.allCats()[1]);
  row=list.getAdapter().getView(1,row,list);
  tap(text(row,"▲"));assertEquals("餐饮",s.allCats()[0]);
  row=list.getAdapter().getView(list.getCount()-1,row,list);
  assertFalse(text(row,"▼").isEnabled());
  tap(((AlertDialog)dialog()).getButton(Dialog.BUTTON_NEGATIVE));
  assertNotNull(text(dialog().getWindow().getDecorView(),"调整顺序"));
 }
 View grid;View parent;int[] xy=new int[2];long down;
 void setupGrid(){
  s.addStep=1;s.draw();waitMs(550);
  View first=text(root(),"餐饮");
  assertNotNull(first);parent=(View)first.getParent();grid=(View)parent.getParent();
  grid.getLocationOnScreen(xy);
  assertTrue("grid layout "+grid.getWidth(),grid.getWidth()>0);
 }
 void event(int action,float x,float y){
  MotionEvent e=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);
  try{root().dispatchTouchEvent(e);}finally{e.recycle();}
 }
 void point(int action,int slot){
  event(action,xy[0]+(slot%4+.5f)*parent.getWidth(),xy[1]+(slot/4+.5f)*parent.getHeight());
 }
 void hold(int slot){down=SystemClock.uptimeMillis();point(0,slot);waitMs(750);}
 @Test public void dragAndPersist(){
  setupGrid();
  String[] original=s.allCats();
  hold(0);assertTrue("lift",parent.getTranslationZ()>0);
  point(2,6);waitMs(250);View next=(View)text(root(),original[1]).getParent();
  assertEquals(parent.getLeft(),next.getX(),2f);
  point(1,6);waitMs(380);
  assertEquals(original[0],s.allCats()[6]);assertEquals(original[1],s.allCats()[0]);
  assertEquals(1,s.addStep);
  assertEquals(2*parent.getWidth(),parent.getX(),2f);
  hold(6);point(2,1);waitMs(40);point(2,3);waitMs(40);point(1,3);waitMs(300);
  assertEquals(original[0],s.allCats()[3]);
  s.addStep=0;s.draw();setupGrid();
  assertEquals(3*parent.getWidth(),parent.getX(),2f);
  down=SystemClock.uptimeMillis();point(0,3);point(1,3);waitMs(200);
  assertEquals(2,s.addStep);assertEquals(original[0],s.addCat);
 }
 @Test public void cancelAndEdit(){
  setupGrid();String[] original=s.allCats();
  hold(0);point(2,5);waitMs(50);point(3,5);waitMs(340);
  assertArrayEquals(original,s.allCats());assertEquals(0f,parent.getTranslationZ(),0f);
  hold(0);point(1,0);waitMs(200);
  assertEquals("edit dialog",true,dialog()!=null&&dialog().isShowing());
  assertNotNull(text(dialog().getWindow().getDecorView(),"编辑分类"));
 }
 @Test public void scrollWithCustom(){
  s.db.prefs.edit().putString("customCats","[\"测试猫\",\"试用\",\"纸袋\",\"外卖\",\"测试5\",\"测试6\",\"测试7\",\"测试8\",\"测试9\",\"测试A\",\"测试B\",\"测试C\",\"测试D\",\"测试E\",\"测试F\",\"测试G\"]").apply();
  setupGrid();
  ScrollView sc=find(root(),ScrollView.class,null);
  int[] loc=new int[2];sc.getLocationOnScreen(loc);int bottom=loc[1]+sc.getHeight()-10;
  hold(0);event(2,xy[0]+3.5f*parent.getWidth(),bottom);waitMs(2000);
  assertTrue("scroll",sc.getScrollY()>0);
  event(1,xy[0]+3.5f*parent.getWidth(),bottom);waitMs(350);
  assertEquals("餐饮",s.allCats()[s.allCats().length-1]);
  assertNotNull(text(root(),"添加分类"));
 }

 void motion(float scale){
  org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,"setDurationScale",org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class,scale));
 }
 void frames(int ms){for(int i=0;i<ms;i+=10)waitMs(10);}
 @Test public void motionAndReversal(){
  setupGrid();
  try{
   View neighbor=(View)text(root(),"交通").getParent();
   for(int factor:new int[]{1,10}){
    motion(1);hold(0);
    ShadowChoreographer.setPaused(true);
    ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));motion(factor);
    float w=parent.getWidth();assertTrue(parent.getTranslationZ()>0);
    point(2,1);frames(70*factor);
    float mid=neighbor.getX()/w;
    System.out.println("Motion "+factor+"x duration, neighboring icon x="+mid+" cell");
    assertTrue("in motion",mid>0&&mid<1);
    point(2,0);
    float reversed=neighbor.getX()/w;assertEquals(mid,reversed,.04f);
    frames(240*factor);assertEquals(1,neighbor.getX()/w,.01f);
    point(2,4);frames(40*factor);point(1,4);frames(300*factor);
    assertEquals(0,neighbor.getX()/w,.01f);
    motion(1);ShadowChoreographer.setPaused(false);hold(4);ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));motion(factor);point(2,0);frames(65*factor);point(1,0);frames(320*factor);
    assertEquals("餐饮",s.allCats()[0]);assertEquals(w,neighbor.getX(),1f);ShadowChoreographer.setPaused(false);
   }
  }finally{motion(1);ShadowChoreographer.setPaused(false);}
 }
 @Test public void noAnimation(){
  setupGrid();
  try{
   motion(0);assertFalse(s.animEnabled());hold(1);
   point(2,0);assertEquals(parent.getWidth(),parent.getX(),1f);point(1,0);
   assertEquals("交通",s.allCats()[0]);assertEquals(1f,parent.getScaleX(),0f);
  }finally{motion(1);ShadowChoreographer.setPaused(false);}
 }
 @Test public void normalSwipeAndMultipleMoves(){
  setupGrid();
  down=SystemClock.uptimeMillis();point(0,3);waitMs(20);point(2,7);waitMs(600);point(1,7);
  assertEquals(1,s.addStep);assertEquals("餐饮",s.allCats()[0]);
  for(int i=0;i<8;i++){
   hold(i%2==0?0:5);point(2,i%2==0?5:0);point(1,i%2==0?5:0);waitMs(360);
   assertEquals("餐饮",s.allCats()[i%2==0?5:0]);
  }
 }
 @Test public void emptyCategories(){
  s.db.prefs.edit().putStringSet("removedCategories",new java.util.HashSet<>(java.util.Arrays.asList(s.allCats()))).apply();
  s.addStep=1;s.draw();waitMs(300);
  assertNotNull(text(root(),"添加分类"));s.reorderCategories();waitMs(250);
  assertNotNull(text(dialog().getWindow().getDecorView(),"已删除"));
 }

 @Test public void savedOrderAndSeparatePicker(){
  setupGrid();hold(0);point(2,5);point(1,5);waitMs(380);
  String[] moved=s.allCats();
  assertEquals("餐饮",moved[5]);assertFalse(s.db.prefs.getString("categoryOrder","").contains("添加分类"));
  tap(text(root(),"收入"));waitMs(240);
  assertNull(text(root(),"餐饮"));assertNotNull(text(root(),"生活费"));assertNotNull(text(root(),"工资"));
  grid=find(root(),CategoryGrid.class,null);parent=((ViewGroup)grid).getChildAt(0);
  grid.getLocationOnScreen(xy);
  hold(0);point(2,2);point(1,2);waitMs(380);
  assertEquals("生活费",s.allCats()[0]);
  tap(text(root(),"支出"));waitMs(240);assertNull(text(root(),"生活费"));
  View dining=(View)text(root(),"餐饮").getParent();
  assertEquals(dining.getWidth(),dining.getLeft());assertEquals(dining.getHeight(),dining.getTop());
  s.pickCategory("交通",false,(n,income)->{});
  waitMs(220);
  View first=text(dialog().getWindow().getDecorView(),moved[0]);assertNotNull(first);
  assertEquals(0,((View)first.getParent()).getLeft());
  dialog().dismiss();
  s.db.prefs.edit().putStringSet("removedCategories",java.util.Collections.singleton(moved[0])).apply();
  assertEquals("餐饮",s.allCats()[4]);
 }

 // 模拟手机私有目录与电脑回执，不读取正式配对信息，不发送网络请求。
 class Stub extends Sync.Link{
  boolean update,downloadAttempted,failEdit;
  Stub()throws Exception{
   super(s.db,new JSONObject().put("cert",android.util.Base64.encodeToString(
    java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("desktop.cer")),2)),"127.0.0.1");
   db.prefs.edit().putString("pair",pair.toString()).apply();
  }
  @Override String post(String path,String body)throws Exception{
   if(path.equals("/changes")){
    JSONObject page=new JSONObject().put("more",false).put("rows",new JSONArray()).put("next",9);
    if(update)page.put("update",new JSONObject().put("version",9999).put("sha256","invalid"));
    return page.toString();
   }
   if(path.equals("/apk")){downloadAttempted=true;throw new java.io.IOException();}
   if(path.equals("/edit")){
    long id=new JSONObject(body).getLong("id");
    if(id==3)db.getWritableDatabase().execSQL("UPDATE edits SET stamp=777 WHERE pc=3");
    if(failEdit&&id==2)throw new java.io.IOException();
    return id==1?"{\"ok\":false}":"{\"ok\":true}";
   }
   throw new AssertionError(path);
  }
 }
 @Test public void updateFailure()throws Exception{
  Stub link=new Stub();link.update=true;
  assertTrue(Sync.push(s.db,link));assertEquals(9,s.db.seq());assertTrue(link.downloadAttempted);
  assertTrue(s.db.prefs.getBoolean("updateRetry",false));assertFalse(s.db.prefs.contains("update"));
  s.openEdition();assertNotNull(text(root(),"更新待重试"));
  link.update=false;assertTrue(Sync.push(s.db,link));assertFalse(s.db.prefs.getBoolean("updateRetry",false));
 }
 @Test public void meshDownload()throws Exception{
  java.io.File tmp=new java.io.File(s.getDir("mesh",0),"update.apk");
  java.nio.file.Files.write(tmp.toPath(),new byte[]{7,5});
  java.nio.file.Files.write(Inbox.apk(s.db).toPath(),new byte[]{3});
  Inbox.acceptMeshApk(s.db);
  assertFalse(tmp.exists());assertArrayEquals(new byte[]{7,5},java.nio.file.Files.readAllBytes(Inbox.apk(s.db).toPath()));
 }
 @Test public void partialRejection()throws Exception{
  Stub link=new Stub();
  for(int i=1;i<=3;i++)s.db.getWritableDatabase().execSQL("INSERT INTO edits VALUES(?,'edit','{}',?)",new Object[]{i,i});
  try{Sync.push(s.db,link);fail();}catch(Sync.EditRejected expected){}
  assertEquals(9,s.db.seq());
  assertEquals(1,s.db.count("SELECT count(*) FROM edits WHERE pc=1"));
  assertEquals(0,s.db.count("SELECT count(*) FROM edits WHERE pc=2"));
  assertEquals(1,s.db.count("SELECT count(*) FROM edits WHERE pc=3 AND stamp=777"));
 }
 @Test public void interruptedBatch()throws Exception{
  Stub link=new Stub();link.failEdit=true;
  s.db.getWritableDatabase().execSQL("INSERT INTO edits VALUES(4,'remove','{}',1),(2,'edit','{}',2)");
  try{Sync.push(s.db,link);fail();}catch(java.io.IOException expected){}
  assertEquals(1,s.db.count("SELECT count(*) FROM edits"));
  assertEquals(1,s.db.count("SELECT count(*) FROM edits WHERE pc=2"));
 }
}
