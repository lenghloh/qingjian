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
 @Test public void heroRemainsOpaqueOnRedraw(){
  Screen.HeroDrawable card=s.new HeroDrawable(24);
  android.graphics.Canvas canvas=new android.graphics.Canvas(){
   @Override public void drawRect(android.graphics.RectF bounds,android.graphics.Paint paint){
    if(strokes>0)assertEquals("Gradient inherited border alpha",255,android.graphics.Color.alpha(paint.getColor()));
    assertNotNull(paint.getShader());
    fills++;
   }
   @Override public void drawRoundRect(android.graphics.RectF bounds,float rx,float ry,android.graphics.Paint paint){
    assertEquals(android.graphics.Paint.Style.STROKE,paint.getStyle());
    assertEquals(30,android.graphics.Color.alpha(paint.getColor()));
    strokes++;
   }
  };
  for(int i=0;i<12;i++){
   card.setBounds(0,0,i<6?1000:800,500);
   card.draw(canvas);
  }
  assertEquals(36,fills);assertEquals(12,strokes);
 }
 int fills,strokes;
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
 @Test public void timeSheetDraft(){
  java.util.Calendar date=s.calendarFor("2026-12-31");
  date.set(java.util.Calendar.HOUR_OF_DAY,14);date.set(java.util.Calendar.MINUTE,12);
  String[] value={"14:12:00"};
  TextView chip=s.timeChip(value,date);
  tap(chip);frames(300);
  Dialog d=dialog();View sheet=d.getWindow().getDecorView();
  tap(text(sheet,"手动输入"));frames(250);
  EditText h=find(sheet,EditText.class,null);
  ViewGroup row=(ViewGroup)h.getParent();EditText min=(EditText)row.getChildAt(2);
  assertEquals("14",h.getText().toString());assertEquals("12",min.getText().toString());
  h.setText("24");assertFalse(text(sheet,"确定").isEnabled());
  h.setText("23");min.setText("60");assertFalse(text(sheet,"确定").isEnabled());
  min.setText("59");tap(text(sheet,"滚动选择"));frames(200);
  tap(text(sheet,"手动输入"));assertEquals("23",h.getText().toString());assertEquals("59",min.getText().toString());
  tap(text(sheet,"取消"));assertEquals("14:12:00",value[0]);assertEquals(14,date.get(java.util.Calendar.HOUR_OF_DAY));
  tap(chip);frames(200);sheet=dialog().getWindow().getDecorView();
  tap(text(sheet,"手动输入"));h=find(sheet,EditText.class,null);min=(EditText)((ViewGroup)h.getParent()).getChildAt(2);
  h.setText("0");min.setText("7");tap(text(sheet,"确定"));
  assertEquals("00:07:00",value[0]);assertEquals("00:07",chip.getText().toString());
  assertEquals("2026-12-31 00:07",s.fmt("yyyy-MM-dd HH:mm",date.getTime()));
 }
 @Test @Config(qualifiers="w320dp-h568dp-mdpi") public void compactAmount(){
  s.addStep=2;s.addCat="餐饮";s.addType="支出";s.addAmount="88888888.88";s.draw();frames(300);
  TextView zero=text(s.page,"0");
  int[] key=new int[2],save=new int[2];zero.getLocationOnScreen(key);text(s.page,"记下这笔").getLocationOnScreen(save);
  assertTrue(key[1]+zero.getHeight()<=save[1]);
  assertEquals("88888888.88",s.addAmountView.getText().toString());
 }
 @Test public void wheelAndAmount(){
  int[] result={-1,-1};
  EntryTimeSheet w=new EntryTimeSheet(s,"00:00:00",(h,m)->{result[0]=h;result[1]=m;});w.show();frames(250);
  assertEquals(0,w.hours.value);assertEquals(0,w.minutes.value);
  int hourPos=w.hours.getFirstVisiblePosition()+w.side-1;
  w.hours.performItemClick(w.hours.getChildAt(w.side-1),hourPos,hourPos);
  w.minutes.scrollListBy(-w.row);frames(200);
  assertEquals(23,w.hours.value);assertEquals(59,w.minutes.value);
  tap(w.confirm);
  assertArrayEquals(new int[]{23,59},result);
  s.addStep=2;s.addCat="餐饮";s.addType="支出";s.draw();frames(300);
  for(String digit:new String[]{"2","8",".","5","0","7"})tap(text(s.page,digit));
  assertEquals("28.50",s.addAmount);s.addNote.setText("午饭");assertEquals("午饭",s.addNoteText);
  View b=text(s.page,"0");assertTrue(b.getBottom()<=((View)b.getParent()).getHeight());
  assertTrue(((ViewGroup)b.getParent()).getChildAt(2).performLongClick());assertEquals("0",s.addAmount);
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
 void sample(String id,String date,String kind,String cat,int cents,String clock)throws Exception{
  JSONObject o=new JSONObject().put("merchant","sample").put("date",date).put("time",clock).put("type",kind).put("category",cat).put("cents",cents);
  s.db.insertLocal(id,o);
  if(id.equals("mirror"))s.db.confirmLocal(id,98,o,o.toString());
 }
 View sheetView(){
  Dialog d=dialog();assertFalse(d instanceof AlertDialog);return d.getWindow().getDecorView();
 }
 @Test public void searchScopeAndSummary()throws Exception{
  sample("mirror","2024-12-31","支出","餐饮",3450,"11:00");
  sample("local","2025-01-01","收入","工资",20000,"10:00");
  sample("claim","2025-01-03","支出","交通",900,"12:00");
  s.db.updateLocal("claim",s.db.local("claim").put("reimbursable",true));
  s.month=s.calendarFor("2025-01-01");s.home(0);s.search();frames(250);
  View sheet=sheetView();assertTrue(text(sheet,"全部时间").isSelected());
  find(sheet,EditText.class,null).setText("SAMPLE");tap(text(sheet,"搜索"));
  assertNotNull(text(s.col,"全部时间 · 命中 3 笔"));
  assertNotNull(text(s.col,"¥34.50"));assertNotNull(text(s.col,"¥200.00"));
  s.selectAllMatching();assertEquals(3,s.selected.size());
  s.search();frames(200);sheet=sheetView();tap(text(sheet,"仅当月"));tap(text(find(sheet,HorizontalScrollView.class,null),"SAMPLE"));
  assertEquals(2,s.load().hits);assertEquals(0,s.load().gross);assertTrue(s.selected.isEmpty());
  s.db.includeReimbursable(true);assertEquals(900,s.load().gross);
  s.query="2025年1月3日";assertEquals(1,s.load().hits);
  s.query="9.00";assertEquals(1,s.load().hits);
  s.query="工资";assertEquals(20000,s.load().earn);
  s.draw();tap(text(s.col,"清除 ×"));assertEquals("out",s.flow);assertEquals("",s.query);
 }
 @Test public void editableBudget()throws Exception{
  sample("a","2024-02-29","支出","餐饮",9500,"09:00");
  sample("b","2024-02-29","退款","餐饮",500,"10:00");
  sample("c","2024-02-29","支出","交通",1500,"11:00");
  s.db.updateLocal("c",s.db.local("c").put("reimbursable",true));
  s.month=s.calendarFor("2024-02-29");s.home(0);
  assertFalse(s.db.prefs.contains(Budget.KEY));
  Budget.edit(s);frames(200);View panel=sheetView();
  EditText input=find(panel,EditText.class,null);input.setText("1.234");tap(text(panel,"保存"));
  assertFalse(s.db.prefs.contains(Budget.KEY));input.setText("100");tap(text(panel,"保存"));
  assertEquals(10000L,s.db.prefs.getLong(Budget.KEY,0));
  assertEquals(Screen.TODAY_SPEND,text(s.col,"预算剩 ¥10.00").getCurrentTextColor());
  s.db.includeReimbursable(true);s.draw();
  TextView warning=text(s.col,"已超预算 ¥5.00");
  tap((View)warning.getParent().getParent());tap(text(sheetView(),"关闭预算"));
  assertFalse(s.db.prefs.contains(Budget.KEY));assertNull(text(s.col,"已超预算 ¥5.00"));
 }
 @Test public void calendarPickers(){
  java.util.Calendar date=s.calendarFor("2024-02-01");date.set(java.util.Calendar.HOUR_OF_DAY,19);
  tap(s.dateChip(date));tap(text(sheetView(),"29"));
  assertEquals("2024-02-29 19",s.fmt("yyyy-MM-dd HH",date.getTime()));
  s.month=date;s.period=Screen.YEARLY;s.home(1);s.pickPeriod();frames(200);
  tap(text(sheetView(),"2023 年"));assertEquals("2023",s.fmt("yyyy",s.month.getTime()));
  s.period=Screen.MONTHLY;s.pickPeriod();frames(200);tap(text(sheetView(),"12 月"));
  assertEquals("2023-12",s.ym());
 }
 @Test public void switchDraftAndHideNote()throws Exception{
  sample("a","2024-01-01","支出","餐饮",2000,"12:00");
  s.db.updateLocal("a",s.db.local("a").put("note","午歺"));
  s.addCat="餐饮";s.addType="支出";s.addStep=2;s.addAmount="13.45";s.draw();frames(200);
  s.addNote.setText("保留备注");
  assertTrue(text(s.page,"午歺").performLongClick());frames(200);
  tap(text(sheetView(),"不再推荐"));assertTrue(s.frequentNotes("餐饮",false,10).isEmpty());
  assertEquals("午歺",s.db.local("a").getString("note"));
  tap((View)text(s.page,"▾").getParent());tap(text(sheetView(),"收入"));
  tap((View)text(sheetView(),"工资").getParent());
  assertEquals("工资",s.addCat);assertEquals("收入",s.addType);
  assertEquals("13.45",s.addAmount);assertEquals("保留备注",s.addNote.getText().toString());
 }
 @Test public void drillAndCompare()throws Exception{
  sample("a","2024-02-29","支出","餐饮",2900,"09:00");
  sample("b","2024-01-31","支出","餐饮",5800,"09:00");
  s.month=s.calendarFor("2024-02-29");s.period=Screen.MONTHLY;s.home(1);frames(400);
  assertNotNull(text(s.col,"↓50.0%"));assertNotNull(text(s.col,"日均 ¥1.00"));
  StatsPanel.Plot chart=find(s.col,StatsPanel.Plot.class,null);
  long t=SystemClock.uptimeMillis();
  for(int id:new int[]{0,1})chart.dispatchTouchEvent(MotionEvent.obtain(t,t+id*50,id,chart.getWidth()*.99f,60,0));
  assertEquals(28,chart.selectedBar);tap(chart.info);
  assertEquals(Screen.DAILY,s.period);assertEquals("2024-02-29",s.fmt("yyyy-MM-dd",s.month.getTime()));
  s.period=Screen.YEARLY;s.home(1);frames(250);
  chart=find(s.col,StatsPanel.Plot.class,null);chart.selectBar(1);tap(chart.info);
  assertEquals(Screen.MONTHLY,s.period);assertEquals("2024-02",s.ym());
 }
 @Test public void reviewCards()throws Exception{
  for(String id:new String[]{"save","skip"}){
   JSONObject row=new JSONObject().put("cents",500).put("amount","5.00").put("type","支出").put("date",s.ym()+"-01").put("merchant",id);
   PayReview.table(s.db).execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{id,10,"test",500,row.toString()});
  }
  PayReview.list(s);frames(300);View panel=sheetView();assertNotNull(text(panel,"修改"));
  tap(text(panel,"忽略"));tap(text(panel,"确认记账"));assertEquals(500,s.load().gross);
 }
 @Test public void settingsHierarchyAndModes(){
  s.home(3);frames(250);
  assertNull(text(s.page,"设置"));
  int prev=-1;
  for(String group:new String[]{"软件更新","自动记账","账单与同步","外观与体验"}){
   int i=s.col.indexOfChild(text(s.col,group));assertTrue(i>prev);prev=i;
  }
  assertTrue(text(s.col,"直接入账").isSelected());
  assertNotNull(text(s.col,"支付页自动识别"));assertNotNull(text(s.col,"支付通知识别"));
  tap(text(s.col,"开启"));assertNotNull(text(sheetView(),"授权方式"));
  tap(text(sheetView(),"取消"));assertFalse(PayReview.enabled(s.db));
  tap(text(s.col,"先确认再入账"));assertTrue(s.db.prefs.getBoolean(PayReview.REVIEW,false));
  tap(text(s.col,"直接入账"));assertFalse(s.db.prefs.getBoolean(PayReview.REVIEW,false));
  tap((View)text(s.col,"支出统计包含可报销").getParent());assertTrue(s.db.includeReimbursable());
  for(int code:new int[]{91,9}){
   View before=s.page;s.onRequestPermissionsResult(code,new String[0],new int[0]);assertNotSame(before,s.page);
  }
  s.openMotion();s.openShots(false);assertFalse(s.motionPage);assertTrue(s.shotsPage);
  s.onBackPressed();assertFalse(s.shotsPage);assertEquals(3,s.tab);
  s.openEdition();s.openMotion();assertFalse(s.editionPage);assertTrue(s.motionPage);
  s.onBackPressed();assertFalse(s.motionPage);assertEquals(3,s.tab);
 }
 @Test public void unlinkNeedsConfirmation()throws Exception{
  sample("keep","2026-12-01","支出","交通",200,"");
  s.db.prefs.edit().putString("pausedPair","{}").apply();
  s.openEdition();frames(250);assertNotNull(text(s.col,"已暂停"));
  tap(text(s.col,"取消配对"));tap(text(sheetView(),"取消"));
  assertTrue(s.db.prefs.contains("pausedPair"));
  tap(text(s.col,"取消配对"));tap(text(sheetView(),"取消配对"));
  assertFalse(s.db.prefs.contains("pausedPair"));assertNotNull(s.db.local("keep"));
  assertNotNull(text(s.col,"未配对"));
 }
 @Test public void preserveDraftPayment()throws Exception{
  JSONObject data=new JSONObject().put("merchant","样例").put("note","报酬").put("category","工资")
    .put("type","收入").put("date","2024-02-29").put("time","").put("cents",1234);
  PayReview.table(s.db).execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{"draft",1,"test",1234,data.toString()});
  PayReview.edit(s,"draft");frames(250);
  assertNotNull(text(sheetView(),"报酬"));tap(text(sheetView(),"确认记账"));
  JSONObject saved=s.db.local("draft");assertEquals("报酬",saved.getString("note"));
  assertEquals("收入",saved.getString("type"));assertEquals(1234,saved.getLong("cents"));
 }
 @Test public void batchAndExportBoundaries()throws Exception{
  sample("mirror","2023-12-31","支出","餐饮",100,"");
  sample("local","2024-02-29","支出","餐饮",300,"");
  sample("after","2024-03-01","收入","工资",500,"00:00");
  s.db.updateLocal("local",s.db.local("local").put("note","午餐"));
  s.selected.add("#98");s.selected.add("L:local");s.applyBatchEdit("",null,"交通",false);
  assertEquals("午餐",s.db.local("local").getString("note"));
  s.month=s.calendarFor("2024-02-29");s.home(0);s.saveNote(s.load().list.get(0),"晚餐");
  assertEquals(300,s.db.local("local").getLong("cents"));
  LedgerExport.Summary total=LedgerExport.summarize(s.db,"2023-12-31","2024-02-29");
  assertEquals(2,total.count);assertEquals(400,total.spentCents);
  java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
  assertEquals(2,LedgerExport.write(s.db,bytes,"2023-12-31","2024-02-29"));
  assertTrue(bytes.toString("UTF-8").contains("2024-02-29"));
  s.db.editMirror(98,null,true);
  try{s.db.editMirror(98,new JSONObject().put("note","过时编辑"),false);fail();}catch(IllegalStateException expected){}
  assertEquals(1,s.db.count("SELECT count(*) FROM edits WHERE pc=98 AND op='remove'"));
 }
 @Test public void widgetColdStart(){
  try{
   for(AppTheme.Spec spec:new AppTheme.Spec[]{AppTheme.SPEC_CYRENE,AppTheme.SPEC_CASTORICE}){
    AppTheme.set(s,AppTheme.QINGJIAN);
    int neutral=TodayWidget.otherColor();
    s.db.prefs.edit().putString(AppTheme.PREF,spec.id).apply();
    assertSame(AppTheme.SPEC_QINGJIAN.palette,Screen.PALETTE);
    TodayWidget.refresh(s,android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID,null);
    assertSame(spec.palette,Screen.PALETTE);
    assertEquals(spec.palette[0],TodayWidget.catColor(s,Journal.categories[0][0]));
    assertNotEquals(neutral,TodayWidget.otherColor());
   }
  }finally{AppTheme.set(s,AppTheme.QINGJIAN);}
 }
 @Test public void updatePermissionClosesPanel(){
  assertTrue(s.themedLauncher());assertTrue(s.supportsScanReview());
  Shadows.shadowOf(s.getApplication()).denyPermissions("android.permission.POST_NOTIFICATIONS");
  ReleaseUpdates.panel(s);frames(250);
  Dialog d=dialog();tap(text(sheetView(),"允许更新提醒"));frames(250);
  assertFalse(d.isShowing());
 }
 @Test public void loginRestoresSyncActions(){
  s.db.prefs.edit().putString("pair","{}").apply();
  s.busy=true;s.openEdition();frames(200);
  assertFalse(text(s.col,"立即同步").isEnabled());
  s.finishLogin("{}","");frames(200);
  assertTrue(text(s.col,"立即同步").isEnabled());
  assertNotNull(text(s.col,"已登录"));
 }
 @Test public void allThemeSurfaces()throws Exception{
  for(String theme:new String[]{AppTheme.QINGJIAN,AppTheme.CYRENE,AppTheme.CASTORICE}){
   AppTheme.set(s,theme);s.home(3);frames(200);
   assertNotNull(text(s.col,AppTheme.labelOf(s)));
   TextView danger=Sheet.control(s,"删除",true);
   assertEquals(Screen.SPENT_TEXT,danger.getCurrentTextColor());
   assertEquals(Screen.SUB,Sheet.control(s,"取消",false).getCurrentTextColor());
   assertNotNull(WidgetTheme.quick(s,40,0));assertNotNull(WidgetTheme.today(s,40,0));
   s.home(0);s.flow="all";s.query="样例";s.draw();tap(text(s.col,"样例"));
   EditText input=find(sheetView(),EditText.class,null);assertEquals(Screen.MUTED,input.getCurrentHintTextColor());
   assertEquals("样例",input.getText().toString());dialog().dismiss();
  }
  AppTheme.set(s,AppTheme.QINGJIAN);
 }
 @Test public void themeLauncherAndSharedIntent()throws Exception{
  android.content.pm.PackageManager pm=s.getPackageManager();
  for(AppTheme.Spec spec:AppTheme.ALL){
   AppTheme.set(s,spec.id);AppTheme.syncLauncherIcon(s);
   for(AppTheme.Spec other:AppTheme.ALL){
    android.content.ComponentName cn=new android.content.ComponentName(s.getPackageName(),s.getPackageName()+other.alias);
    assertEquals(spec==other?1:2,pm.getComponentEnabledSetting(cn));
   }
  }
  AppTheme.set(s,AppTheme.QINGJIAN);AppTheme.syncLauncherIcon(s);
  android.content.Intent share=new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
   .putExtra(android.content.Intent.EXTRA_TEXT,"午餐 25");
  s.onNewIntent(share);
  assertEquals("午餐 25",s.pendingText);
  assertEquals(android.content.Intent.ACTION_MAIN,s.getIntent().getAction());
  s.pendingText=null;
  s.onNewIntent(new android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/png"));
  assertFalse(s.ocrBusy);
  String key=java.util.UUID.randomUUID().toString();
  android.content.Intent edit=Shadows.shadowOf(PayReview.action(s.db,key,PayReview.EDIT)).getSavedIntent();
  assertEquals(Main.class.getName(),edit.getComponent().getClassName());
  assertEquals(key,edit.getData().getLastPathSegment());
 }
 @Test public void reimbursementUpgrade(){
  try(android.database.sqlite.SQLiteDatabase sql=android.database.sqlite.SQLiteDatabase.create(null)){
   sql.execSQL("CREATE TABLE mirror(id INTEGER PRIMARY KEY,day TEXT,clock TEXT,merchant TEXT,category TEXT,kind TEXT,cents INTEGER,channel TEXT,project TEXT,memo TEXT)");
   sql.execSQL("INSERT INTO mirror(id,kind,cents,memo) VALUES(1,'支出',1200,'原备注')");
   s.db.onUpgrade(sql,5,6);
   try(android.database.Cursor c=sql.rawQuery("SELECT cents,memo,reimbursable FROM mirror",null)){
    assertTrue(c.moveToFirst());assertEquals(1200,c.getLong(0));assertEquals("原备注",c.getString(1));assertEquals(0,c.getInt(2));
   }
  }
 }
 @Test public void reimbursementDraft(){
  Journal.Item item=new Journal.Item();item.title="测试";item.amount="12.00";item.cat="交通";
  s.editDraft(item,()->{});frames(250);View d=dialog().getWindow().getDecorView();
  CheckBox box=(CheckBox)text(d,"可报销");assertFalse(box.isChecked());box.toggle();
  tap(text(d,"保存修改"));assertTrue(item.reimbursable);
  s.editDraft(item,()->{});frames(250);d=dialog().getWindow().getDecorView();
  tap(text(d,"收入"));assertEquals(View.GONE,text(d,"可报销").getVisibility());
  tap(text(d,"保存修改"));assertFalse(item.reimbursable);
 }
 void toggleSpending(){
  assertNull(text(s.col,"计入可报销支出"));
  tap(text(s.col,"⋯"));
  Dialog d=dialog();
  ((CheckBox)text(d.getWindow().getDecorView(),"计入可报销支出")).toggle();
  assertFalse(d.isShowing());frames(250);
 }
 void monthDrag(boolean up,boolean cancel){
  View list=s.currentList;
  long time=android.os.SystemClock.uptimeMillis();
  for(int i=0;i<=12;i++){
   float y=list.getHeight()*(up?.88f-i*.06f:.12f+i*.06f);
   int action=i==0?MotionEvent.ACTION_DOWN:i==12?(cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP):MotionEvent.ACTION_MOVE;
   MotionEvent ev=MotionEvent.obtain(time,time+20*i,action,s.dp(5),y,0);
   list.dispatchTouchEvent(ev);ev.recycle();
  }
  frames(600);
 }
 void pullEvent(View list,int action,float x,float y){
  long t=android.os.SystemClock.uptimeMillis();
  MotionEvent ev=MotionEvent.obtain(t,t,action,x,y,0);
  try{list.dispatchTouchEvent(ev);}finally{ev.recycle();}
 }
 @Test public void monthTouchSafety()throws Exception{
  s.month=s.calendarFor("2020-01-01");
  sample("tap","2020-01-01","支出","测试",1200,"11:00");
  s.home(0);frames(350);
  Screen.MonthList list=(Screen.MonthList)s.currentList;
  View row=text(list,"sample");assertNotNull(row);
  int[] l=new int[2],b=new int[2];list.getLocationOnScreen(l);row.getLocationOnScreen(b);
  float x=b[0]-l[0]+s.dp(6),y=b[1]-l[1]+row.getHeight()/2f;
  assertTrue(y>list.threshold());
  pullEvent(list,0,x,y);
  for(int i=0;i<80;i++)pullEvent(list,2,x,y+s.dp(i%2==0?5:0));
  assertEquals(0f,list.progress,0);assertFalse(list.claimed);
  pullEvent(list,2,x,y+s.dp(24));assertTrue(list.progress<.1f);
  pullEvent(list,1,x,y+s.dp(24));frames(300);
  assertEquals("2020-01",s.ym());assertEquals(0f,list.progress,.001f);
  // Missing DOWN and cancelled pulls cannot reuse a previous gesture.
  pullEvent(list,2,x,y);pullEvent(list,1,x,y);assertEquals("2020-01",s.ym());
  y=s.dp(30);float drag=list.threshold();
  pullEvent(list,0,x,y);pullEvent(list,2,x,y+drag*.6f);
  assertTrue(list.progress>.4f&&list.progress<.7f);assertEquals("2019年12月",list.target);
  pullEvent(list,2,x,y+drag+10);assertEquals(1f,list.progress,0);
  pullEvent(list,2,x,y+drag*.3f);pullEvent(list,1,x,y+drag*.3f);
  frames(300);assertEquals("2020-01",s.ym());assertEquals(0f,list.progress,.001f);
  pullEvent(list,0,x,y);pullEvent(list,2,x+s.dp(80),y+s.dp(30));
  pullEvent(list,2,x,y+drag+10);pullEvent(list,1,x,y+drag+10);frames(300);
  assertEquals("2020-01",s.ym());
 }
 @Test public void swipeMonthWithAndWithoutAnimation(){
  try{
   for(int mode:new int[]{1,0}){
    motion(mode);s.month=s.calendarFor("2020-01-01");s.home(0);frames(500);
    monthDrag(false,true);assertEquals("2020-01",s.ym());
    monthDrag(false,false);assertEquals("2019-12",s.ym());assertNotNull(text(s.col,"今日支出"));
    monthDrag(true,false);assertEquals("2020-01",s.ym());assertNotNull(text(s.col,"1月收入"));
    assertEquals(1f,s.currentList.getAlpha(),.001f);
   }
  }finally{motion(1);}
 }
 @Test public void monthCardAndToday()throws Exception{
  java.util.Calendar now=java.util.Calendar.getInstance();
  String date=s.fmt("yyyy-MM-dd",now.getTime());
  sample("today",date,"支出","测试",1234,"08:00");
  sample("refund",date,"退款","测试",200,"11:00");
  sample("eligible",date,"支出","交通",500,"09:00");
  s.db.updateLocal("eligible",s.db.local("eligible").put("reimbursable",true));
  s.month=s.calendarFor((now.get(java.util.Calendar.YEAR)-2)+"-01-01");
  String dec=(s.month.get(java.util.Calendar.YEAR)-1)+"-12";
  sample("dec",dec+"-31","支出","测试",8301,"19:00");
  s.home(0);s.stepMonth(-1);frames(300);
  assertEquals(dec,s.ym());assertNotNull(text(s.col,"12月总支出"));assertNotNull(text(s.col,"12月收入"));
  assertNotNull(text(s.col,"12月结余"));assertNotNull(text(s.col,"12月支出最多的分类"));
  assertNotNull(text(s.col,"今日支出"));assertNotNull(text(s.col,"¥12.34"));
  assertEquals(8301,s.load().gross);
  s.stepMonth(1);s.stepMonth(1);frames(300);
  assertNotNull(text(s.col,"2月总支出"));assertNotNull(text(s.col,"2月还没有账单"));
  assertEquals(0,s.load().gross);assertNotNull(text(s.col,"¥12.34"));
  toggleSpending();assertEquals(0,s.load().gross);
  tap(text(s.col,"¥17.34"));assertEquals(1,s.tab);assertEquals(Screen.DAILY,s.period);assertEquals(1734,s.load().gross);
 }
 @Test public void reimbursementTotals()throws Exception{
  String date=s.fmt("yyyy-MM-dd",new java.util.Date());
  sample("regular",date,"支出","餐饮",1200,"08:00");
  sample("income",date,"收入","工资",50000,"08:00");
  s.addStep=2;s.addType="支出";s.addCat="交通";s.addAmount="38.50";s.draw();frames(300);
  CheckBox mark=(CheckBox)text(s.page,"可报销");assertFalse(mark.isChecked());
  mark.toggle();tap(text(s.page,"记下这笔"));frames(200);
  assertFalse(s.addReimbursable);assertFalse(s.db.includeReimbursable());
  Screen.Report r=s.load();assertEquals(1200,r.gross);assertEquals(1200,r.cost);
  assertEquals(3850,r.eligible);assertEquals(2,r.hits);assertEquals(50000,r.earn);
  assertEquals(1200L,(long)r.dailySpend.get(date));assertFalse(r.groups.containsKey("交通"));
  assertEquals(1200,TodayWidget.read(s.db,date).total);
  assertEquals(1200,LedgerExport.summarize(s.db,null,null).spentCents);
  java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
  assertEquals(3,LedgerExport.write(s.db,out));assertTrue(out.toString("UTF-8").contains("可报销"));
  assertTrue(out.toString("UTF-8").contains("是"));
  s.home(Screen.CALENDAR);assertEquals(1200,s.load().calendar.net[s.month.get(java.util.Calendar.DAY_OF_MONTH)]);
  for(int p=0;p<3;p++){s.period=p;s.home(1);assertEquals(1200,s.load().gross);assertFalse(s.load().groups.containsKey("交通"));}
  toggleSpending();assertEquals(5050,s.load().gross);
  assertEquals(5050,TodayWidget.read(s.db,date).total);
  s.home(0);assertEquals(5050L,(long)s.load().dailySpend.get(date));
  toggleSpending();
  Screen.Entry claim=null;for(Screen.Entry e:r.list)if(e.reimbursable)claim=e;
  assertNotNull(claim);s.editEntry(claim);frames(200);
  Dialog edit=dialog();assertFalse(edit instanceof AlertDialog);mark=(CheckBox)text(edit.getWindow().getDecorView(),"可报销");
  assertTrue(mark.isChecked());mark.toggle();tap(text(edit.getWindow().getDecorView(),"保存"));
  assertEquals(5050,s.load().gross);assertEquals(0,s.load().eligible);
 }
 @Test public void reimbursableSync()throws Exception{
  String date=s.fmt("yyyy-MM-dd",new java.util.Date());
  JSONObject row=new JSONObject().put("merchant","sample").put("category","交通").put("type","支出")
    .put("amount","12.34").put("cents",1234).put("date",date).put("reimbursable",true);
  s.db.insertLocal("test",row);s.db.confirmLocal("test",12,row,row.toString());
  assertEquals(0,s.load().gross);assertEquals(1234,s.load().eligible);assertTrue(s.db.mirrorRow(12).getBoolean("reimbursable"));
  row.put("id",12);row.remove("reimbursable");
  JSONObject page=new JSONObject().put("rows",new JSONArray().put(row)).put("next",1);
  s.db.applyPage(page,true);assertEquals(1234,s.load().eligible);
  s.db.editMirror(12,new JSONObject().put("reimbursable",false),false);
  row.put("reimbursable",true);s.db.applyPage(page,true);
  assertEquals(1234,s.load().gross);assertEquals(1234,TodayWidget.read(s.db,date).total);
  s.db.editMirror(12,new JSONObject().put("reimbursable",true),false);
  assertEquals(0,TodayWidget.read(s.db,date).total);
  s.db.editMirror(12,new JSONObject().put("type","收入"),false);
  assertEquals(0,s.load().eligible);assertEquals(1234,s.load().earn);
  s.db.editMirror(12,new JSONObject().put("type","支出"),false);
  assertEquals(1234,s.load().gross);
 }
 @Test public void periodsAndGroups()throws Exception{
  sample("mirror","2024-02-29","支出","餐饮/午饭",1234,"12:20");
  sample("food","2024-02-29","支出","餐饮",200,"");
  sample("refund","2024-02-29","退款","餐饮",120,"12:30");
  sample("income","2024-02-29","收入","工资",5000,"09:00");
  sample("transfer","2024-02-29","转账","其他",3000,"09:00");
  sample("other","2024-02-18","支出","交通",800,"08:00");
  sample("year","2024-12-31","收入","工资",9000,"11:00");
  sample("later","2025-01-01","收入","工资",30000,"11:00");
  s.month=s.calendarFor("2024-02-29");s.tab=1;s.period=Screen.DAILY;
  Screen.Report a=s.load();
  assertEquals(1434,a.gross);assertEquals(1314,a.cost);assertEquals(120,a.refund);assertEquals(5000,a.earn);
  assertEquals(1234,a.days[12]);assertEquals(200,a.unknownTime);assertEquals(1434L,(long)a.groups.get("餐饮"));
  s.period=Screen.MONTHLY;a=s.load();assertEquals(2234,a.gross);assertEquals(1434,a.days[28]);assertEquals(800,a.days[17]);
  s.period=Screen.YEARLY;s.statsIncome=true;s.filter="工资";a=s.load();
  assertEquals(14000,a.earn);assertEquals(2,a.hits);assertEquals(5000,a.days[1]);assertEquals(9000,a.days[11]);
  assertEquals(14000L,(long)a.groups.get("工资"));assertEquals(1,a.groups.size());
  s.stepPeriod(1);assertEquals(30000,s.load().earn);
 }
 @Test public void dailyDetailAndPagination()throws Exception{
  String date=s.fmt("yyyy-MM-dd",new java.util.Date());
  for(int i=0;i<43;i++)sample("x"+i,date,"支出","交通",100,"12:00");
  sample("extra",date,"退款","交通",400,"13:00");
  s.home(0);Screen.Report a=s.load();
  assertEquals(40,a.list.size());assertEquals(4300L,(long)a.dailySpend.get(date));
  assertNotNull(text(s.col,"本月总支出"));assertNotNull(text(s.col,"今日支出"));
  assertEquals(Screen.TODAY_SPEND,text(s.col,"今日支出").getCurrentTextColor());
  ViewGroup sums=(ViewGroup)((ViewGroup)text(s.col,"今日支出").getParent()).getParent();
  TextView today=(TextView)((ViewGroup)sums.getChildAt(2)).getChildAt(2);
  assertEquals(Screen.TODAY_SPEND,today.getCurrentTextColor());
  assertNotEquals(Screen.LIME,today.getCurrentTextColor());
  assertNotEquals(Screen.WHITE,today.getCurrentTextColor());
  Screen.Transactions tx=s.new Transactions(a);
  View line=tx.getView(0,null,null);assertNotNull(text(line,"当日支出 ¥43.00"));
  tap((View)text(line,"当日支出 ¥43.00").getParent());assertEquals(1,s.tab);assertEquals(Screen.DAILY,s.period);
 }
 @Test public void statsNavigation()throws Exception{
  sample("a","2024-05-02","收入","工资",10000,"13:15");
  sample("b","2024-05-02","支出","工资",2000,"10:15");
  sample("c","2024-05-02","收入","工资补贴",3400,"10:20");
  s.month=s.calendarFor("2024-05-02");s.home(1);tap(text(s.col,"每年"));
  tap((View)text(s.col,"总收入").getParent());assertNotNull(text(s.col,"收入构成"));
  tap((View)text(s.col,"工资").getParent());assertEquals(1,s.load().hits);assertEquals("a",s.load().list.get(0).localId);
  s.onBackPressed();assertEquals(1,s.tab);assertTrue(s.filter.isEmpty());
  tap(text(s.col,"每月"));assertEquals(1,s.categoryIds("工资",true).size());assertEquals("L:a",s.categoryIds("工资",true).get(0));
  tap((View)text(s.col,"总支出").getParent());assertNotNull(text(s.col,"支出构成"));assertEquals("L:b",s.categoryIds("工资",true).get(0));
 }
 @Test public void dailyTotals()throws Exception{
  String day="2026-03-20";
  JSONObject x=new JSONObject().put("date",day).put("category","餐饮/午餐").put("cents",2400).put("merchant","sample");
  s.db.insertLocal("a",x);
  s.db.insertLocal("b",new JSONObject(x.toString()).put("type","退款").put("cents",500));
  s.db.insertLocal("c",new JSONObject(x.toString()).put("type","收入"));
  s.db.insertLocal("d",new JSONObject(x.toString()).put("type","转账"));
  s.db.insertLocal("e",new JSONObject(x.toString()).put("date","2026-03-19"));
  s.db.confirmLocal("a",91,x,x.toString());
  s.db.insertLocal("f",new JSONObject(x.toString()).put("category","交通").put("cents",2000));
  TodayWidget.Summary t=TodayWidget.read(s.db,day);
  assertEquals(3900,t.total);assertEquals(2,t.count);assertEquals("交通",t.order.get(0));
  assertEquals(1900L,(long)t.groups.get("餐饮"));
  s.db.deleteLocal("f");assertEquals(1900,TodayWidget.read(s.db,day).total);
  assertEquals(0,TodayWidget.read(s.db,"2026-03-21").total);
 }
 @Test public void dailySizes(){
  TodayWidget.Summary t=new TodayWidget.Summary();t.add("支出","餐饮",2100,"12:00","店铺","");t.rank();
  Bundle options=new Bundle();
  options.putParcelableArrayList(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_SIZES,new java.util.ArrayList<>(java.util.Arrays.asList(new android.util.SizeF(260,140),new android.util.SizeF(390,220))));
  assertNotNull(TodayWidget.layout(s,t,"2026-03-20",options,1));
  s.home(3);s.onNewIntent(new android.content.Intent(TodayWidget.OPEN));s.draw();assertEquals(0,s.tab);
 }
 @Test public void transparency(){
  assertEquals(0,QuickWidget.alpha(100));assertEquals(255,QuickWidget.alpha(0));assertEquals(128,QuickWidget.alpha(50));
  s.home(3);tap((View)text(root(),"桌面小组件").getParent());
  find(dialog().getWindow().getDecorView(),SeekBar.class,null).setProgress(64);
  tap(text(dialog().getWindow().getDecorView(),"应用到全部"));assertEquals(64,s.db.prefs.getInt("todayTransparency",-1));
 }
 @Test public void payTriggers(){
  assertNull(PayAssist.channel("other"));assertEquals("支付宝",PayAssist.channel("com.eg.android.AlipayGphone"));
  assertEquals("三星钱包",PayAssist.channel("com.samsung.android.spaymini"));
  assertEquals("云闪付",PayAssist.channel("com.unionpay"));
  assertTrue(PayAssist.blocked("com.tencent.mm.ui.chatting.ChattingUI"));
  assertTrue(PayAssist.resultClass("WalletOrderInfoUI"));
  assertFalse(PayReview.enabled(s.db));
  PayAssist.Page visit=new PayAssist.Page(1,1,"微信支付",false);
  assertTrue(visit.matches(1,"微信支付",false,1200,"",""));
  assertFalse(visit.matches(2,"微信支付",false,1200,"",""));
  assertFalse(PayAssist.allowShot(3,3,9000,1000));
  assertFalse(PayAssist.allowShot(4,3,3999,1000));
  assertTrue(PayAssist.allowShot(4,3,4000,1000));
 }
 @Test public void pageAmounts(){
  String[] wx=PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功","¥25.00","瑞幸咖啡","立减 ¥3","余额 ¥999","积分 80","广告","¥999"));
  assertArrayEquals(new String[]{"25.00","瑞幸咖啡","餐饮"},wx);
  String[] ali=PagePayParser.parse("支付宝",java.util.Arrays.asList("付款成功","原价￥80","优惠","¥5","实付","75.00","收款方","地铁","红包抵扣￥1","完成"));
  assertArrayEquals(new String[]{"75.00","地铁","交通"},ali);
  String[] spay=PagePayParser.parse("三星钱包",java.util.Arrays.asList("交易成功","￥","32.50","商户名称：便利店","可用额度：¥1200"));
  assertArrayEquals(new String[]{"32.50","便利店","购物"},spay);
  assertEquals("",PagePayParser.parse("支付宝",java.util.Arrays.asList("付款完成","立减","￥8","余额 300元"))[0]);
  assertEquals("13.00",PagePayParser.parse("云闪付",java.util.Arrays.asList("支付完成","支付给：咖啡店","付款金额：13.00元"))[0]);
 }
 @Test public void unsafePages(){
  for(String bad:new String[]{"聊天","待支付","支付失败","账单明细列表","转账","红包","本月支出","验证码","收款码","退款成功","输入密码","确认付款","未支付","待付款","交易关闭"}){
   assertNull(bad,PagePayParser.parse("微信支付",java.util.Arrays.asList(bad,"支付成功 ¥25","商户名称：咖啡店")));
  }
  assertNull(PagePayParser.parse("微信支付",java.util.Arrays.asList("小明说支付成功 ¥25","完成")));
 }
 @Test public void privateNodes(){
  PayAssist svc=Robolectric.buildService(PayAssist.class).create().get();
  android.view.accessibility.AccessibilityNodeInfo n=android.view.accessibility.AccessibilityNodeInfo.obtain();
  n.setText("支付成功 ¥25");n.setVisibleToUser(false);
  java.util.List<String> lines=new java.util.ArrayList<>();
  assertTrue(svc.collect(n,lines,0,new int[]{10}));assertTrue(lines.isEmpty());
  n.setVisibleToUser(true);n.setPassword(true);
  assertFalse(svc.collect(n,lines,0,new int[]{10}));assertTrue(lines.isEmpty());
  n.setPassword(false);n.setEditable(true);
  assertFalse(svc.collect(n,lines,0,new int[]{10}));assertTrue(lines.isEmpty());
  n.setEditable(false);n.setClassName("android.widget.TextView");
  assertTrue(svc.collect(n,lines,0,new int[]{10}));assertEquals(1,lines.size());
  svc.onServiceConnected();assertTrue(s.db.prefs.getBoolean("pageLive",false));
  svc.onDestroy();assertFalse(s.db.prefs.getBoolean("pageLive",true));
 }
 @Test public void pageOnly()throws Exception{
  Store d=s.db;long now=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",false).apply();
  String[] f=PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功","¥25","瑞幸咖啡"));
  PayReview.accept(d,false,"ignore","微信支付",now,now,f);
  assertNull(d.local("ignore"));
  PayReview.accept(d,true,"direct","微信支付",now,now,f);
  PayReview.accept(d,true,"direct","微信支付",now,now,f); // Same page re-render, same event ID.
  assertEquals("餐饮",d.local("direct").getString("category"));
  assertEquals(1,d.count("SELECT count(*) FROM entries"));assertEquals(0,PayReview.count(d));
  d.add("empty",now,"银行",new String[]{"","","待分类"},false);assertNull(d.local("empty"));
 }
 @Test public void pageReviewBanner()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,true).putBoolean("active",false).apply();
  s.home(0);String banner="有 1 笔自动识别账单待确认 · 去核对 ›";
  assertNull(text(s.col,banner));
  PayReview.accept(d,true,"page","支付宝",t,t,new String[]{"26","面馆","餐饮"});
  frames(300);assertNull(d.local("page"));tap(text(s.col,banner));frames(250);
  tap(text(sheetView(),"确认记账"));frames(250);
  assertNull(text(s.col,banner));assertNotNull(d.local("page"));
  PayReview.accept(d,true,"page","支付宝",t,t,new String[]{"26","面馆","餐饮"});
  assertEquals(0,PayReview.count(d));
 }
 @Test public void sourceOrder()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();int i=0;
  for(boolean review:new boolean[]{false,true})for(boolean page:new boolean[]{true,false}){
   d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,review).putBoolean("active",true).apply();
   String key="k"+(++i),amount=""+(10+i);
   PayReview.accept(d,page,key,"支付宝",t,t,PagePayParser.identify(new String[]{amount,"","待分类"},"交易单号："+"600100"+i));
   PayReview.accept(d,!page,key+"2","支付宝",t,t,PagePayParser.identify(new String[]{amount,"面馆","餐饮"},"交易单号："+"600100"+i));
   PayReview.accept(d,page,key+"3","微信支付",t,t,PagePayParser.identify(new String[]{amount,"面馆","餐饮"},"交易单号："+"600100"+i));
   JSONObject item=review?PayReview.get(d,key):d.local(key);
   assertEquals("面馆",item.getString("merchant"));assertEquals("餐饮",item.getString("category"));
  }
  assertEquals(2,d.count("SELECT count(*) FROM entries"));assertEquals(2,PayReview.count(d));
 }
 @Test public void payServiceFlow()throws Exception{
  Store d=s.db;d.prefs.edit().putBoolean("active",true).putBoolean("scanReview",true).apply();
  Shadows.shadowOf(s.getApplication()).grantPermissions("android.permission.POST_NOTIFICATIONS");
  Listen service=Robolectric.buildService(Listen.class).create().get();
  Notification n=new Notification.Builder(s,"test").setContentTitle("支付宝").setContentText("支付成功 ¥29.90，商户：咖啡店").build();
  service.onNotificationPosted(new android.service.notification.StatusBarNotification("com.eg.android.AlipayGphone","com.eg.android.AlipayGphone",1,null,1000,1,0,n,android.os.Process.myUserHandle(),System.currentTimeMillis()));
  service.worker.submit(()->{}).get();service.worker.shutdown();
  assertEquals(0,d.count("SELECT count(*) FROM entries"));assertEquals(1,d.count("SELECT count(*) FROM pay_review WHERE cents=2990 AND data IS NOT NULL"));
  NotificationManager nm=s.getSystemService(NotificationManager.class);
  for(android.service.notification.StatusBarNotification posted:nm.getActiveNotifications())if(posted.getId()==502){
   assertEquals(3,posted.getNotification().actions.length);return;
  }
  fail("Missing confirmation notification");
 }
 @Test public void payConfirmOnce()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();d.prefs.edit().putBoolean("active",true).putBoolean("scanReview",true).apply();
  String[] f=Parse.read("微信支付","付款成功 ¥12.30，商家：瑞幸咖啡，交易单号：60999123");
  PayReview.accept(d,false,"one","微信支付",t,t,f);PayReview.accept(d,false,"two","银行",t+100,t,f);
  assertNull(d.local("one"));assertNull(PayReview.get(d,"two"));
  assertEquals(1230,PayReview.get(d,"one").getLong("cents"));
  assertTrue(PayReview.finish(d,"one",null,false));assertFalse(PayReview.finish(d,"one",null,false));
  assertEquals(1230,d.local("one").getLong("cents"));assertEquals(1,d.count("SELECT count(*) FROM entries"));
 }
 @Test public void paySkipAndUpdate()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();d.prefs.edit().putBoolean("active",true).putBoolean("scanReview",true).apply();
  PayReview.accept(d,false,"x","支付宝",t,t,new String[]{"","","待分类"});
  assertFalse(PayReview.finish(d,"x",null,false));
  PayReview.accept(d,false,"y","支付宝",t+500,t,new String[]{"23","店铺","购物"});
  assertEquals(2300,PayReview.get(d,"x").getLong("cents"));
  assertTrue(PayReview.finish(d,"x",null,true));assertNull(d.local("x"));assertNull(PayReview.get(d,"x"));
 }
 @Test public void widgetRoutes(){
  s.home(3);
  for(boolean income:new boolean[]{true,false,true}){
   PendingIntent p=QuickWidget.shortcut(s,income);
   android.content.Intent i=new android.content.Intent(Shadows.shadowOf(p).getSavedIntent());
   assertEquals(Main.class.getName(),i.getComponent().getClassName());
   s.onNewIntent(i);s.draw();
   assertEquals(1,s.addStep);assertEquals(income?"收入":"支出",s.addType);
   assertNotNull(text(root(),income?"工资":"餐饮"));assertNull(text(root(),income?"餐饮":"工资"));
  }
 }
 @Test public void widgetDraft(){
  s.addStep=2;s.addAmount="89";s.addNoteText="午饭";s.addCat="餐饮";s.draw();
  s.onNewIntent(new android.content.Intent(QuickWidget.IN));
  tap(text(sheetView(),"继续编辑"));assertEquals("餐饮",s.addNotePath);assertEquals("89",s.addAmount);assertEquals("午饭",s.addNoteText);
  s.onNewIntent(new android.content.Intent(QuickWidget.IN));
  tap(text(sheetView(),"放弃并新建"));assertEquals("",s.addNotePath);assertEquals("收入",s.addType);assertEquals("0",s.addAmount);assertEquals("",s.addNoteText);
 }
 @Test public void githubUI(){
  s.home(3);tap((View)text(root(),"GitHub 更新").getParent());
  View v=dialog().getWindow().getDecorView();
  assertNull(find(v,EditText.class,null));
  assertNotNull(text(v,"每天自动检查并下载"));
  assertFalse(ReleaseUpdates.auto(s.db));
 }
 @Test public void githubJob(){
  Store db=s.db;android.app.job.JobScheduler js=s.getSystemService(android.app.job.JobScheduler.class);
  assertNull(js.getPendingJob(78));
  db.prefs.edit().remove("publicUpdatesV1").putBoolean("ghAuto",true).putString("ghSecret","test").putString("ghStatus","old").apply();
  ReleaseUpdates.schedule(db);
  assertFalse(db.prefs.contains("ghSecret"));assertFalse(db.prefs.contains("ghStatus"));
  assertNotNull(js.getPendingJob(78));assertFalse(db.syncEnabled());
  db.prefs.edit().putBoolean("ghAuto",false).apply();ReleaseUpdates.schedule(db);assertNull(js.getPendingJob(78));
  db.prefs.edit().remove("publicUpdatesV1").putString("ghSecret","test").apply();
  ReleaseUpdates.schedule(db);assertFalse(ReleaseUpdates.auto(db));assertFalse(db.prefs.contains("ghSecret"));
 }
 @Test public void githubPolicy()throws Exception{
  assertTrue(ReleaseUpdates.newer("1.10.0","1.9.1"));assertFalse(ReleaseUpdates.newer("1.3.2","1.3.2"));
  assertFalse(ReleaseUpdates.newer("1.2.9","1.3.2"));assertFalse(ReleaseUpdates.newer("2.0-beta","1.3.2"));
  assertTrue(ReleaseUpdates.allowed(new java.net.URL("https://release-assets.githubusercontent.com/test")));
  assertFalse(ReleaseUpdates.allowed(new java.net.URL("http://release-assets.githubusercontent.com/test")));
  assertFalse(ReleaseUpdates.allowed(new java.net.URL("https://release-assets.githubusercontent.com.example.com/test")));
  assertEquals("release.apk",ReleaseUpdates.apk(s.db).getName());
  JSONObject file=new JSONObject().put("id",123).put("name","Qingjian.apk").put("digest","sha256:"+String.format("%064d",1));
  JSONObject release=new JSONObject().put("tag_name","v1.4").put("assets",new JSONArray().put(file));
  assertEquals(123,ReleaseUpdates.asset(release).getLong("id"));
  for(String k:new String[]{"draft","prerelease"}){
   release.put(k,true);try{ReleaseUpdates.asset(release);fail();}catch(ReleaseUpdates.Problem ok){}release.put(k,false);
  }
  file.put("name","Qingjian-1.4.apk");try{ReleaseUpdates.asset(release);fail();}catch(ReleaseUpdates.Problem ok){}
  file.put("name","Qingjian.apk").remove("digest");try{ReleaseUpdates.asset(release);fail();}catch(ReleaseUpdates.Problem ok){}
 }
 @Test public void personalSettings(){
  s.home(3);assertNull(text(root(),"分类管理"));
  assertNotNull(text(root(),"导出账单到手机"));assertNotNull(text(root(),"电脑同步"));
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
 @Test public void circularEntryAndCancel()throws Exception{
  motion(1);
  String date=s.fmt("yyyy-MM-dd",new java.util.Date());
  for(int k=0;k<30;k++)sample("scroll"+k,date,"支出","交通",100,"12:00");
  s.home(0);frames(300);
  s.currentList.setSelectionFromTop(7,-22);frames(120);
  int first=s.currentList.getFirstVisiblePosition(),top=s.currentList.getChildAt(0).getTop();
  assertTrue(first>0);
  Screen.EntryPage original=s.page;
  View slot=(View)text(s.page,"记一笔").getParent();
  int[] loc=new int[2];original.getLocationOnScreen(loc);
  float x=original.getWidth()*.47f,y=original.getHeight()*.93f;
  ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));
  try{
  s.openEntry(slot,new android.graphics.PointF(loc[0]+x,loc[1]+y));
  Screen.EntryPage entry=s.page;
  assertEquals(.47f,entry.xRatio,.001f);assertEquals(.93f,entry.yRatio,.001f);
  assertTrue(Screen.EntryPage.radius(x,y,original.getWidth(),original.getHeight())>=Math.hypot(original.getWidth()-x,y)-.01);
  frames(120);assertTrue(entry.progress>0&&entry.progress<1);assertNotNull(original.getParent());
  frames(650);assertNull(original.getParent());assertEquals(1f,entry.progress,0);
  assertTrue(text(s.page,"取消").performClick());frames(90);assertTrue(s.closingEntry);assertTrue(entry.progress<1);
  assertEquals(.47f,entry.xRatio,.001f);assertEquals(.93f,entry.yRatio,.001f);
  frames(650);assertNull(entry.getParent());assertNull(s.reveal);assertFalse(s.closingEntry);
  assertEquals(first,s.currentList.getFirstVisiblePosition());assertEquals(top,s.currentList.getChildAt(0).getTop());
  }finally{ShadowChoreographer.setPaused(false);}
 }
 @Test public void customTiming(){
  assertEquals(300,s.entryMs());assertEquals(220,s.closeMs());
  for(int[] pair:new int[][]{{1500,600},{200,200},{350,360},{0,160}}){
   s.db.prefs.edit().putInt(Screen.ENTRY_MS,pair[0]).apply();assertEquals(pair[1],s.entryMs());
  }
  s.home(3);tap((View)text(s.page,"交互动效").getParent());
  SeekBar bar=find(s.page,SeekBar.class,null);assertEquals(22,bar.getMax());
  for(int n=0;n<=22;n++){bar.setProgress(n);assertEquals(160+20*n,s.entryMs());}
  tap(text(s.page,"恢复默认"));assertEquals(300,s.entryMs());assertEquals(220,s.closeMs());
 }
 void checkBar(View entry,View anchor,boolean preview){
  TextView cancel=text(entry,"取消");
  ViewGroup bar=(ViewGroup)cancel.getParent();
  assertEquals(3,bar.getChildCount());assertSame(cancel,bar.getChildAt(1));
  assertEquals(bar.getChildAt(0).getWidth(),bar.getChildAt(2).getWidth());
  assertTrue(cancel.getWidth()>0);assertEquals(anchor.getWidth(),cancel.getWidth());
  assertEquals(anchor.getHeight(),cancel.getHeight());
  assertEquals(((View)anchor.getParent()).getHeight(),bar.getHeight());
  int[] a=new int[2],b=new int[2];anchor.getLocationInWindow(a);cancel.getLocationInWindow(b);
  assertArrayEquals(a,b);assertEquals(bar.getWidth(),2*cancel.getLeft()+cancel.getWidth());
  for(String name:new String[]{"选择截图","粘贴文字"}){
   TextView label=text(bar,name);assertTrue(label.isShown());assertTrue(label.getWidth()>0);
   assertEquals(TextView.AUTO_SIZE_TEXT_TYPE_NONE,label.getAutoSizeTextType());
   assertEquals(14*s.getResources().getDisplayMetrics().scaledDensity,label.getTextSize(),1);
   View button=(View)label.getParent();assertEquals(!preview,button.isEnabled());assertEquals(!preview,button.hasOnClickListeners());
   assertEquals(1f,((LinearLayout.LayoutParams)button.getLayoutParams()).weight,0);
  }
 }
 @Test @Config(qualifiers="w320dp-h640dp-xhdpi") public void compactEntryBarThemes(){
  motion(1);
  ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));
  try{
   for(AppTheme.Spec spec:AppTheme.ALL){
    AppTheme.set(s,spec.id);s.home(0);frames(250);
    View slot=(View)text(s.page,"记一笔").getParent();
    entryTouch(slot,MotionEvent.ACTION_DOWN,.5f);
    assertEquals(0f,s.staged.progress,0);assertNotNull(s.staged.barBackground);
    assertEquals(0,s.staged.barBackground.getAlpha());
    frames(100);assertTrue(s.staged.barBackground.getAlpha()>0);checkBar(s.staged,slot,false);
    for(String name:new String[]{"选择截图","粘贴文字"}){
     TextView label=text(s.staged,name);assertEquals(Screen.GREEN,label.getCurrentTextColor());
     assertEquals(0,label.getLayout().getEllipsisCount(0));
    }
    entryTouch(slot,MotionEvent.ACTION_CANCEL,.5f);frames(150);
    assertNull(s.staged);assertNull(s.pressAnimator);
   }
  }finally{ShadowChoreographer.setPaused(false);AppTheme.set(s,AppTheme.QINGJIAN);}
 }
 @Test public void quickTapInsetsAndAmountBoundary(){
  motion(1);s.home(0);frames(300);
  ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));
  try{
   View button=(View)text(s.page,"记一笔").getParent();
   s.page.setPadding(7,89,12,60);
   entryTouch(button,MotionEvent.ACTION_DOWN,.5f);
   assertEquals(7,s.staged.getPaddingLeft());assertEquals(89,s.staged.getPaddingTop());
   assertEquals(12,s.staged.getPaddingRight());assertEquals(60,s.staged.getPaddingBottom());
   entryTouch(button,MotionEvent.ACTION_UP,.5f);assertEquals(300,s.reveal.getDuration());
   frames(180);assertNotNull(s.reveal);assertTrue(s.page.visibleFraction()>=.85f);
   View category=(View)text(s.page,"餐饮").getParent();int[] loc=new int[2];category.getLocationInWindow(loc);
   long t=android.os.SystemClock.uptimeMillis();
   for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
    MotionEvent e=MotionEvent.obtain(t,t+action,action,loc[0]+category.getWidth()/2f,loc[1]+category.getHeight()/2f,0);
    assertTrue(s.dispatchTouchEvent(e));e.recycle();
   }
   frames(100);assertEquals(2,s.addStep);assertNull(s.reveal);assertNotNull(text(s.page,"记下这笔"));
   tap(text(s.page,"取消"));assertFalse(s.closingEntry);assertEquals(0,s.addStep);assertNull(s.reveal);
   assertEquals(1,((ViewGroup)s.page.getParent()).getChildCount());
  }finally{ShadowChoreographer.setPaused(false);}
 }
 void entryTouch(View button,int action,float x){
  int[] loc=new int[2];button.getLocationOnScreen(loc);
  long now=android.os.SystemClock.uptimeMillis();
  MotionEvent event=MotionEvent.obtain(now,now,action,loc[0]+button.getWidth()*x,loc[1]+button.getHeight()*.5f,0);
  event.offsetLocation(-loc[0],-loc[1]);
  assertTrue(button.dispatchTouchEvent(event));event.recycle();
 }
 @Test public void windowTouchRevealsRealEntry(){
  motion(1);s.home(0);frames(300);
  View button=(View)text(s.page,"记一笔").getParent();
  int[] loc=new int[2];button.getLocationInWindow(loc);
  float x=loc[0]+button.getWidth()*.5f,y=loc[1]+button.getHeight()*.5f;
  long t=android.os.SystemClock.uptimeMillis();
  MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0);
  assertTrue(s.dispatchTouchEvent(down));down.recycle();frames(300);
  Screen.EntryPage next=s.staged;
  assertNotNull(next);assertTrue(next.getWidth()>0);
  View cancel=text(next,"取消");cancel.getLocationInWindow(loc);
  checkBar(next,button,false);
  float radius=next.visibleFraction()*next.reach();assertEquals(s.dp(60),radius,1);
  assertTrue(next.getBackground().getAlpha()>=217&&next.getBackground().getAlpha()<240);
  assertTrue(Math.hypot(loc[0]+cancel.getWidth()*.5f-x,loc[1]+cancel.getHeight()*.5f-y)<radius);
  int[] draws={0};
  cancel.setForeground(new android.graphics.drawable.ColorDrawable(){
   @Override public void draw(android.graphics.Canvas canvas){draws[0]++;}
  });
  next.draw(new android.graphics.Canvas());assertTrue(draws[0]>0);
  MotionEvent up=MotionEvent.obtain(t,t+300,MotionEvent.ACTION_UP,x,y,0);
  assertTrue(s.dispatchTouchEvent(up));up.recycle();frames(700);
  assertSame(next,s.page);assertNull(s.staged);assertEquals(1,s.addStep);
  assertEquals(1,((ViewGroup)s.page.getParent()).getChildCount());
 }
 @Test public void entryDownHoldReleaseAndCancel(){
  motion(1);s.home(0);frames(300);
  ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));
  try{
   Screen.EntryPage base=s.page;
   View button=(View)text(base,"记一笔").getParent();
   entryTouch(button,MotionEvent.ACTION_DOWN,.3f);frames(800);
   assertSame(base,s.page);assertEquals(0,s.addStep);Screen.EntryPage next=s.staged;
   assertNotNull(next);assertSame(base.getParent(),next.getParent());
   assertEquals(55/300f,next.progress,.001f);assertTrue(next.staging);
   assertNotNull(text(next,"选择截图"));assertNotNull(text(next,"取消"));
   assertNotNull(text(next,"粘贴文字"));assertNull(text(next,"管理"));assertNotNull(text(next,"添加分类"));
   float before=next.xRatio;
   entryTouch(button,MotionEvent.ACTION_MOVE,.55f);frames(60);
   assertTrue(next.xRatio>before);assertTrue(next.xRatio<=next.targetX);
   float x=next.xRatio,y=next.yRatio;
   entryTouch(button,MotionEvent.ACTION_UP,.55f);
   assertSame(next,s.page);assertFalse(next.staging);assertNull(s.staged);
   assertEquals(1,s.addStep);assertEquals(55/300f,s.page.progress,.001f);
   assertEquals(x,s.page.xRatio,.001f);assertEquals(y,s.page.yRatio,.001f);
   assertEquals(245,s.reveal.getDuration());frames(650);
   s.cancelEntry();frames(700);
   button=(View)text(s.page,"记一笔").getParent();
   entryTouch(button,MotionEvent.ACTION_DOWN,.5f);frames(100);
   entryTouch(button,MotionEvent.ACTION_MOVE,1.2f);entryTouch(button,MotionEvent.ACTION_UP,.5f);frames(200);
   assertEquals(0,s.addStep);assertNull(s.heldButton);assertNull(s.staged);assertEquals(1,((ViewGroup)s.page.getParent()).getChildCount());
   s.home(3);frames(300);tap((View)text(s.page,"交互动效").getParent());frames(300);
   button=text(s.page,"记一笔");
   entryTouch(button,MotionEvent.ACTION_DOWN,.5f);frames(40);entryTouch(button,MotionEvent.ACTION_CANCEL,.5f);
   frames(200);assertNull(s.pressAnimator);assertNull(s.staged);assertEquals(1,((ViewGroup)s.page.getParent()).getChildCount());
   entryTouch(button,MotionEvent.ACTION_DOWN,.5f);frames(40);float partial=s.staged.progress;assertNotNull(text(s.staged,"仅预览"));
   assertTrue(partial>0&&partial<55/300f);
   entryTouch(button,MotionEvent.ACTION_UP,.5f);assertEquals(partial,s.page.progress,.001f);
   frames(650);assertNotNull(text(s.page,"仅预览"));
  }finally{ShadowChoreographer.setPaused(false);}
 }
 @Test public void bubbleAndReleaseCurve(){
  for(int ms=160;ms<=600;ms+=20){
   float first=55f/ms,small=.075f;
   assertEquals(0,Screen.EntryPage.radiusFraction(0,first,small),0);
   assertEquals(small,Screen.EntryPage.radiusFraction(first,first,small),.0001);
   assertEquals(1,Screen.EntryPage.radiusFraction(1,first,small),0);
   float prev=small;
   for(int n=1;n<=100;n++){
    float value=Screen.EntryPage.radiusFraction(first+(1-first)*n/100f,first,small);
    assertTrue(value>=prev-.0001&&value<=1);prev=value;
    if(n==50)assertTrue(value>.9f);
   }
  }
 }
 @Test public void entryTimingPreview(){
  motion(1);s.home(3);frames(300);tap((View)text(s.page,"交互动效").getParent());frames(300);
  assertEquals(300,s.entryMs());
  SeekBar first=find(s.page,SeekBar.class,null);
  first.setProgress(14);
  assertNotNull(text(s.page,"440 毫秒"));
  s.draw();frames(300);
  assertNotNull(text(s.page,"440 毫秒"));assertNotNull(text(s.page,"展开总时长"));
  ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));
  try{
   View previewButton=text(s.page,"记一笔");assertTrue(previewButton.performClick());assertEquals(440,s.reveal.getDuration());
   frames(240);assertTrue(s.page.progress>0&&s.page.progress<1);checkBar(s.page,previewButton,true);
   assertFalse(((View)text(s.page,"餐饮").getParent()).performClick());
   assertEquals(1,s.addStep);frames(350);
   assertNotNull(text(s.page,"仅预览"));assertNull(text(s.page,"管理"));assertNull(text(s.page,"记下这笔"));

   assertTrue(text(s.page,"取消").performClick());assertEquals(323,s.reveal.getDuration());
   frames(1000);assertEquals(0,s.addStep);assertNull(s.reveal);assertNotNull(text(s.page,"动画时长"));
   s.onBackPressed();frames(300);assertFalse(s.motionPage);
   assertTrue(((View)text(s.page,"记一笔").getParent()).performClick());
   assertEquals(440,s.reveal.getDuration());frames(1000);assertNull(text(s.page,"管理"));assertNotNull(text(s.page,"添加分类"));
   s.onBackPressed();assertEquals(323,s.reveal.getDuration());frames(1000);
   tap((View)text(s.page,"交互动效").getParent());tap(text(s.page,"恢复默认"));
   assertEquals(300,s.entryMs());
  }finally{ShadowChoreographer.setPaused(false);}
 }
 @Test public void circularBackAndReducedMotion(){
  motion(1);s.home(3);frames(300);
  ShadowChoreographer.setPaused(true);ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(10));
  try{
  assertTrue(((View)text(s.page,"记一笔").getParent()).performClick());frames(100);float partial=s.page.progress;
  assertTrue(partial>0&&partial<1);
  Screen.EntryPage entry=s.page;s.onBackPressed();assertEquals(partial,entry.progress,.01f);
  frames(500);assertEquals(3,s.tab);assertEquals(0,s.addStep);
  assertNull(s.reveal);assertEquals(1,((ViewGroup)s.page.getParent()).getChildCount());
  }finally{ShadowChoreographer.setPaused(false);}
  try{
   motion(0);tap((View)text(s.page,"记一笔").getParent());assertNull(s.reveal);
   tap(text(s.page,"取消"));assertNull(s.reveal);assertEquals(0,s.addStep);
  }finally{motion(1);}
 }
 Dialog dialog(){return ShadowDialog.getLatestDialog();}
 void tap(View v){assertNotNull(v);assertTrue(v.performClick());waitMs(100);}
 TextView text(View v,String title){return find(v,TextView.class,title);}
 @Test public void restoreFromAdd(){
  s.addStep=1;s.draw();frames(240);assertNull(text(s.page,"管理"));
  s.categoryForm("餐饮",false,s::draw);tap(text(sheetView(),"删除分类"));tap(text(sheetView(),"删除"));
  tap((View)text(root(),"添加分类").getParent());Dialog add=dialog();tap(text(sheetView(),"已删除（1）"));
  ListView list=find(sheetView(),ListView.class,null);tap(text(list.getAdapter().getView(0,null,list),"恢复"));
  assertTrue(java.util.Arrays.asList(s.visibleCats(false)).contains("餐饮"));
  assertTrue(add.isShowing());assertNotNull(text(add.getWindow().getDecorView(),"添加支出分类"));
 }
 @Test public void childCats()throws Exception{
  assertEquals(8,Topics.subs(s.db,"Cosplay").size());assertEquals(6,Topics.subs(s.db,"餐饮").size());
  s.topics.subForm("Cosplay","",n->{});find(sheetView(),EditText.class,null).setText("道具");tap(text(sheetView(),"保存"));
  assertTrue(Topics.subs(s.db,"Cosplay").contains("道具"));
  s.topics.subForm("Cosplay","道具",n->{});tap(text(sheetView(),"删除"));
  assertTrue(Topics.subs(s.db,"Cosplay").contains("道具"));tap(text(sheetView(),"删除"));
  assertFalse(Topics.subs(s.db,"Cosplay").contains("道具"));
  for(boolean choose:new boolean[]{true,false}){
   s.addStep=2;s.addCat="Cosplay";s.addAmount="12";s.draw();frames(100);
   tap(text(s.col,"假发"));if(!choose)tap(text(s.col,"假发"));
   assertEquals(choose?"Cosplay/假发":"Cosplay",s.addCat);
   tap(text(s.page,"记下这笔"));frames(200);
  }
  s.home(1);s.filter="Cosplay";s.draw();frames(120);
  assertEquals(2400L,(long)s.load().groups.get("Cosplay"));assertEquals(2,s.load().parts.size());
  assertNotNull(text(s.col,"细分构成"));tap(text(s.col,"假发 "+s.money(1200)));assertEquals(1,s.load().hits);
  Screen.Entry e=s.load().list.get(0);assertEquals("Cosplay/假发",e.category);
  s.entrySheets.editEntry(e);tap(text(sheetView(),"保存"));assertEquals("Cosplay/假发",s.db.local(e.localId).getString("category"));
  Journal.Item item=new Journal.Item();item.title="道具";item.cat=e.category;item.amount="33";item.project="测试";
  s.editDraft(item,()->{});tap(text(sheetView(),"保存修改"));assertEquals(e.category,item.cat);assertEquals("测试",item.project);
  Topics.setSubs(s.db,"Cosplay",java.util.Collections.emptyList());assertTrue(Topics.subs(s.db,"Cosplay").isEmpty());
 }
 @Test public void topicBooks()throws Exception{
  Store d=s.db;
  Topics.put(d,"角色甲",false,java.util.Collections.emptyList(),false);
  for(String n:new String[]{"漫展","外拍"})Topics.put(d,n,true,java.util.Arrays.asList("角色甲"),false);
  sample("gear","2024-02-29","支出","Cosplay/假发",68000,"10:00");
  sample("mirror","2025-03-02","支出","交通",2100,"10:00");
  s.selected.add("L:gear");s.applyBatchEdit("",null,null,false,"角色甲");
  s.selected.add("#98");s.applyBatchEdit("",null,null,false,"漫展");
  assertEquals("漫展",d.mirrorRow(98).getString("project"));
  s.selected.add("#98");s.applyBatchEdit("",null,null,false,"");assertEquals("",d.mirrorRow(98).getString("project"));
  s.selected.add("#98");s.applyBatchEdit("",null,null,false,"漫展");
  Topics.activate(d,"漫展");
  s.saveQuick("支出","餐饮","19","午餐",java.util.Calendar.getInstance());
  d.prefs.edit().putBoolean(PayReview.PAGE,true).apply();long t=System.currentTimeMillis();
  PayReview.accept(d,true,"p","支付宝",t,t,new String[]{"10","地铁","交通"});
  assertEquals("漫展",d.local("p").getString("project"));
  Topics.Book book=s.topics.load("漫展");assertEquals(5000L,book.totals.get("漫展").cost);
  assertEquals(68000L,book.totals.get("角色甲").cost);assertEquals(34000L,book.perUse("角色甲"));
  assertEquals(2,book.events("角色甲").size());assertEquals(3,book.rows.size());
  java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
  LedgerExport.write(d,out);String csv=out.toString("UTF-8");
  assertTrue(csv.contains("角色甲")&&csv.contains("Cosplay/假发")&&csv.contains("漫展"));
  s.topics.detail("角色甲");assertNotNull(text(sheetView(),"已出 2 次 · 装备单次摊薄 "+s.money(34000)+"/次"));dialog().dismiss();
  d.prefs.edit().putString("activeProjectDay","1999-01-01").apply();assertEquals("",Topics.active(d));
 }
 @Test public void tagDefaults()throws Exception{
  Store d=s.db;
  assertTrue(Topics.subs(d,"餐饮").contains("午饭"));assertTrue(Topics.subs(d,"交通").contains("打车"));
  for(String name:new String[]{"饮料","饮品"})assertTrue(Topics.subs(d,name).contains("奶茶"));
  for(String name:new String[]{"学习科研","软件"}){
   assertTrue(Topics.subs(d,name).contains("AI"));
   assertEquals(java.util.Arrays.asList("Gemini","ChatGPT","Claude","算力"),Topics.subs(d,name+"/AI"));
  }
  for(String name:new String[]{"Cosplay","cos","COS"})assertEquals(8,Topics.subs(d,name).size());
  Topics.setSubs(d,"交通",java.util.Arrays.asList("骑行"));assertEquals(1,Topics.subs(d,"交通").size());
  Topics.setSubs(d,"软件/AI",java.util.Collections.emptyList());assertTrue(Topics.subs(d,"软件/AI").isEmpty());
  sample("meal",s.ym()+"-01","支出","餐饮/午饭",1800,"12:00");
  d.updateLocal("meal",d.local("meal").put("note","午饭"));
  assertTrue(s.frequentNotes("餐饮",false,10).isEmpty());
  assertFalse(Topics.showRoleRow(d,"餐饮/午饭",""));
  s.addStep=2;s.addCat="餐饮";s.draw();frames(220);
  assertNull(text(s.col,"+ 角色"));assertFalse(text(s.col,"+").isLongClickable());assertNull(text(s.col,"+ 角色"));
 }
 void tagInput(String value){
  find(sheetView(),EditText.class,null).setText(value);tap(text(sheetView(),"保存"));
 }
 @Test public void tagTree(){
  s.addStep=2;s.addCat="自设";s.draw();frames(200);
  tap(text(s.col,"+ 子标签"));tagInput("工具");
  assertTrue(text(s.col,"工具").performLongClick());tap((View)text(sheetView(),"添加下一级").getParent());tagInput("笔");
  assertEquals("自设/工具/笔",s.addCat);
  assertTrue(text(s.col,"工具").performLongClick());tap((View)text(sheetView(),"重命名").getParent());tagInput("文具");
  assertEquals("自设/文具/笔",s.addCat);assertTrue(Topics.subs(s.db,"自设/工具").isEmpty());
  assertTrue(text(s.col,"笔").performLongClick());assertNull(text(sheetView(),"添加下一级"));
  tap((View)text(sheetView(),"重命名").getParent());tagInput("钢笔");assertEquals("自设/文具/钢笔",s.addCat);
  for(String n:new String[]{"钢笔","文具"}){
   assertTrue(text(s.col,n).performLongClick());tap((View)text(sheetView(),"删除").getParent());tap(text(sheetView(),"删除"));
  }
  assertEquals("自设",s.addCat);assertTrue(Topics.subs(s.db,"自设").isEmpty());
 }
 @Test public void leafTitleAcrossViews()throws Exception{
  String path="学习科研/AI/ChatGPT";
  s.saveQuick("支出",path,"21","",java.util.Calendar.getInstance());frames(220);
  Screen.Entry bill=s.load().list.get(0);
  assertEquals("ChatGPT",bill.title());assertEquals("",bill.note);assertEquals("ChatGPT",bill.merchant);
  assertEquals(path,bill.category);assertEquals("学习科研 · AI",Topics.badge(path,bill.title()));
  assertTrue(SearchPanel.matches(bill,path));assertTrue(SearchPanel.matches(bill,"ChatGPT"));
  for(int tab:new int[]{0,Screen.CALENDAR,1}){
   s.home(tab);
   if(tab==1){
    s.filter="学习科研";s.draw();tap(text(s.col,"AI "+s.money(2100)));tap(text(s.col,"ChatGPT "+s.money(2100)));
    assertEquals("ChatGPT",s.thirdFilter);assertEquals(2100L,(long)s.load().thirds.get("ChatGPT"));
   }
   Screen.Report r=s.load();assertEquals(1,r.list.size());
   View row=s.new Transactions(r).getView(0,null,null);
   assertNotNull(text(row,"ChatGPT"));assertNotNull(text(row,"学习科研 · AI"));assertNull(text(row,"加备注"));
  }
  assertEquals("午饭",Topics.title("餐饮/午饭","餐饮",""));
  assertEquals("午饭",Topics.title("餐饮/午饭","餐饮/午饭","餐饮/午饭"));
  assertEquals("打车",Topics.title("交通/打车","未标明商户",""));
  assertEquals("假发",Topics.title("cos/假发","",""));
  assertEquals("工资",Topics.title("工资","工资",""));
  assertEquals("餐厅甲",Topics.title("餐饮/午饭","餐厅甲",""));
  assertEquals("聚会",Topics.title("餐饮/午饭","餐厅甲","聚会"));
  TodayWidget.Summary widget=new TodayWidget.Summary();
  widget.add("支出",path,800,"12:00",path,"");
  assertEquals("ChatGPT",widget.txs.get(0).label);assertEquals("学习科研",widget.txs.get(0).cat);
 }
 @Test public void tierAcrossIncomeAndRefund()throws Exception{
  String path="学习科研/AI/ChatGPT";
  for(String next:new String[]{path,"工资","退款"}){
   PlanNote field=new PlanNote(s,path,"ChatGPT Pro · 月付");
   assertEquals("Pro",field.tier);field.bind(next,true);field.bind(next,true);
   assertEquals("",field.tier);assertEquals("",field.product);
   assertEquals("ChatGPT Pro · 月付",field.getText().toString());assertEquals("ChatGPT Pro · 月付",field.value());
  }
  s.addStep=2;s.addCat=path;s.addAmount="140";s.draw();frames(180);
  tap(text(s.col,"Pro"));assertEquals(path,s.addNotePath);
  tap((View)text(s.page,"▾").getParent());tap(text(sheetView(),"收入"));
  tap((View)text(sheetView(),"工资").getParent());
  assertEquals("工资",s.addNotePath);assertEquals("ChatGPT Pro",s.addNoteText);
  assertEquals("ChatGPT Pro",s.addNote.getText().toString());assertNull(text(s.col,"档位"));
  s.home(0);s.saveQuick("支出",path,"140","ChatGPT Plus · 退订",java.util.Calendar.getInstance());
  Screen.Entry bill=s.load().list.get(0);s.entrySheets.editEntry(bill);View edit=sheetView();
  tap((View)text(edit,"  学习科研  ▾").getParent());tap(text(sheetView(),"收入"));
  tap((View)text(sheetView(),"退款").getParent());
  assertEquals("ChatGPT Plus · 退订",find(edit,PlanNote.class,null).getText().toString());
  assertNull(text(edit,"档位"));tap(text(edit,"保存"));
  assertEquals("退款",s.db.local(bill.localId).getString("type"));
  assertEquals("ChatGPT Plus · 退订",s.db.local(bill.localId).getString("note"));
 }
 @Test public void freshNotePathAndReadableReceipt()throws Exception{
  String path="学习科研/AI/ChatGPT",label="学习科研 · AI · ChatGPT";
  s.home(0);frames(250);s.addNotePath=path;s.addNoteText="ChatGPT Pro";
  tap((View)text(s.page,"记一笔").getParent());frames(350);
  assertEquals("",s.addNotePath);assertEquals("",s.addNoteText);
  s.addStep=2;s.addCat=path;s.addAmount="140";s.draw();frames(120);
  assertEquals(path,s.addNotePath);
  tap(text(s.page,"记下这笔"));assertEquals("",s.addNotePath);
  assertEquals("已记下 "+label+" "+s.money(14000),ShadowToast.getTextOfLatestToast());
  Screen.Entry bill=s.load().list.get(0);assertEquals(path,bill.category);
  s.entrySheets.quickNote(bill);assertNotNull(text(sheetView(),label+" · "+s.money(14000)));dialog().dismiss();
  s.addNotePath=path;s.addNoteText="ChatGPT Plus";
  s.onNewIntent(new android.content.Intent(TodayWidget.OPEN));
  assertEquals("",s.addNotePath);assertEquals("",s.addNoteText);
 }
 @Test public void automaticReceiptAndSummary()throws Exception{
  String path="学习科研/AI/ChatGPT",label="学习科研 · AI · ChatGPT";
  Store d=s.db;long time=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,false).apply();
  PayReview.accept(d,true,"tier","微信支付",time,time,new String[]{"140.00","",path});frames(80);
  assertEquals("已自动记账："+label+" ¥140.00",ShadowToast.getTextOfLatestToast());
  JSONObject bill=d.local("tier");assertEquals(path,bill.getString("category"));
  for(String fallback:new String[]{"","未标明商户","微信支付","学习科研",path})
   assertEquals("¥140.00 · ChatGPT · "+label,PayReview.summary(bill.put("merchant",fallback)));
  assertEquals("¥140.00 · 商家 · "+label,PayReview.summary(bill.put("merchant","商家")));
  assertEquals("待补金额 · ChatGPT Pro · "+label,PayReview.summary(bill.put("note","ChatGPT Pro").put("cents",0)));
 }
 @Test public void renameCategoryCarriesRolePreference()throws Exception{
  Store d=s.db;
  s.categoryForm("Cosplay",false,s::draw);assertNull(text(sheetView(),"启用角色子标签"));
  tagInput("演出造型");
  assertTrue(d.prefs.getBoolean(Topics.roleKey("演出造型"),false));assertTrue(Topics.supportsRole(d,"演出造型/假发"));
  assertFalse(d.prefs.contains(Topics.roleKey("Cosplay")));
  s.categoryForm("演出造型",false,s::draw);
  assertTrue(find(sheetView(),CheckBox.class,"启用角色子标签").isChecked());
  tagInput("造型开销");
  assertFalse(d.prefs.contains(Topics.roleKey("演出造型")));assertTrue(Topics.supportsRole(d,"造型开销"));
  s.categoryForm("造型开销",false,s::draw);find(sheetView(),CheckBox.class,"启用角色子标签").setChecked(false);
  tagInput("演出造型");assertFalse(Topics.supportsRole(d,"演出造型"));
  assertFalse(d.prefs.contains(Topics.roleKey("造型开销")));
 }
 @Test public void selectPlanAndKeepFreeText()throws Exception{
  s.addStep=2;s.addCat="学习科研";s.addAmount="22";s.draw();frames(180);assertNull(text(s.col,"档位"));
  tap(text(s.col,"AI"));assertNull(text(s.col,"档位"));
  tap(text(s.col,"ChatGPT"));assertEquals("留空显示 ChatGPT",s.addNote.getHint());
  tap(text(s.col,"Pro"));assertEquals("ChatGPT Pro",s.addNoteText);
  s.addNote.setText("月付");tap(text(s.col,"Plus"));assertEquals("ChatGPT Plus · 月付",s.addNoteText);
  s.draw();frames(200);assertEquals("月付",s.addNote.getText().toString());assertTrue(text(s.col,"Plus").isSelected());
  tap(text(s.col,"Plus"));assertEquals("月付",s.addNoteText);
  tap(text(s.col,"Pro"));tap(text(s.col,"Gemini"));assertEquals("月付",s.addNoteText);
  assertFalse(text(s.col,"Pro").isSelected());assertNotNull(text(s.col,"Ultra"));
  tap(text(s.col,"ChatGPT"));tap(text(s.col,"Pro"));tap(text(s.page,"记下这笔"));
  Screen.Entry bill=s.load().list.get(0);assertEquals("ChatGPT Pro · 月付",bill.title());
  assertEquals("学习科研/AI/ChatGPT",bill.category);assertTrue(SearchPanel.matches(bill,"ChatGPT Pro"));
  assertEquals(2200,s.load().cost);assertTrue(s.frequentNotes("学习科研/AI/Claude",false,10).isEmpty());
  s.entrySheets.editEntry(bill);View edit=sheetView();assertTrue(text(edit,"Pro").isSelected());
  assertEquals("月付",find(edit,PlanNote.class,null).getText().toString());tap(text(edit,"Plus"));tap(text(edit,"保存"));
  bill=s.load().list.get(0);assertEquals("ChatGPT Plus · 月付",bill.title());
  s.entrySheets.quickNote(bill);tap(text(sheetView(),"清空"));
  bill=s.load().list.get(0);assertEquals("ChatGPT",bill.title());assertEquals("",bill.note);
 }
 @Test public void customPlansAndDraft()throws Exception{
  String path="软件/AI/Claude";
  s.addStep=2;s.addCat=path;s.addAmount="11";s.draw();frames(190);tap(text(s.col,"+ 档位"));tagInput("年付");
  assertEquals("Claude 年付",s.addNoteText);tap(text(s.page,"记下这笔"));
  Screen.Entry bill=s.load().list.get(0);assertEquals("Claude 年付",bill.note);assertEquals(path,bill.category);
  s.entrySheets.quickNote(bill);View edit=sheetView();assertTrue(text(edit,"年付").isSelected());
  assertTrue(text(edit,"年付").performLongClick());tap(text(sheetView(),"移除"));assertNull(text(edit,"年付"));
  assertEquals("Claude 年付",s.load().list.get(0).note);
  Journal.Item item=new Journal.Item();item.cat="学习科研/AI/ChatGPT";item.title="商户甲";item.amount="16";item.memo="发票";
  s.editDraft(item,()->{});tap(text(sheetView(),"Pro"));tap(text(sheetView(),"保存修改"));
  assertEquals("商户甲",item.title);assertEquals("ChatGPT Pro · 发票",item.memo);
 }
 @Test public void historicalTitleAndMirrorEdits()throws Exception{
  String path="学习科研/AI/ChatGPT";
  sample("mirror",s.ym()+"-01","支出",path,1100,"12:00");
  s.db.editMirror(98,new JSONObject().put("channel","手动记账").put("merchant",path),false);
  s.home(0);Screen.Entry bill=s.load().list.get(0);assertEquals("ChatGPT",bill.title());
  s.entrySheets.quickNote(bill);View edit=sheetView();assertEquals("",find(edit,EditText.class,null).getText().toString());
  tap(text(edit,"Pro"));tap(text(edit,"保存"));
  bill=s.load().list.get(0);assertEquals("ChatGPT Pro",bill.note);assertEquals(path,bill.category);
  s.saveNote(bill,"");assertEquals("ChatGPT",s.db.mirrorRow(98).getString("merchant"));
  sample("food",s.ym()+"-02","支出","餐饮/午饭",2000,"13:00");
  s.selected.add("L:food");s.selected.add("#98");s.applyBatchEdit("",null,"交通/打车",false);
  assertEquals("打车",s.db.mirrorRow(98).getString("merchant"));assertEquals("sample",s.db.local("food").getString("merchant"));
  assertEquals("交通/打车",s.db.local("food").getString("category"));
 }
 @Test public void threeLevels()throws Exception{
  s.addStep=2;s.addCat="学习科研";s.addAmount="16";s.draw();frames(180);
  tap(text(s.col,"AI"));tap(text(s.col,"Gemini"));tap(text(s.page,"记下这笔"));frames(250);
  Screen.Entry e=s.load().list.get(0);assertEquals("学习科研/AI/Gemini",e.category);
  assertEquals("学习科研 · AI · Gemini",Topics.display(e.category));
  s.entrySheets.editEntry(e);tap(text(sheetView(),"保存"));assertEquals(e.category,s.db.local(e.localId).getString("category"));
  Journal.Item item=new Journal.Item();item.cat=e.category;item.title="月费";item.amount="16";
  s.editDraft(item,()->{});tap(text(sheetView(),"保存修改"));assertEquals(e.category,item.cat);
  sample("other",s.ym()+"-01","支出","学习科研/AI/ChatGPT",850,"10:00");
  sample("plain",s.ym()+"-02","支出","学习科研",200,"10:00");
  sample("middle",s.ym()+"-03","支出","学习科研/AI",300,"10:00");
  s.home(1);s.filter="学习科研";s.draw();frames(120);
  assertEquals(2950L,(long)s.load().groups.get("学习科研"));
  tap(text(s.col,"AI "+s.money(2750)));assertEquals(3,s.load().hits);
  assertNotNull(text(s.col,"ChatGPT "+s.money(850)));
  tap(text(s.col,"Gemini "+s.money(1600)));assertEquals(1,s.load().hits);
  assertEquals(e.category,s.load().list.get(0).category);assertNotNull(text(s.col,s.money(1600)));
  tap(text(s.col,"学习科研 › AI › Gemini ×"));assertEquals(3,s.load().hits);s.onBackPressed();assertEquals(4,s.load().hits);
 }
 @Test public void mixedDayAndSync()throws Exception{
  Store d=s.db;
  String cat="学习科研/AI/Gemini";
  sample("mirror","2024-12-31","支出",cat,1400,"12:00");
  sample("local","2025-01-01","支出",cat,1600,"11:00");
  sample("other","2025-01-01","支出","学习科研/AI/Claude",700,"11:00");
  Topics.put(d,"甲",false,java.util.Collections.emptyList(),false);
  Topics.activate(d,"今天的活动");
  d.editMirror(98,new JSONObject().put("project","甲").put("reimbursable",true),false);
  s.query="学习科研 · AI · Gemini";s.allTime=true;
  assertEquals(2,s.load().hits);s.selectAllMatching();assertEquals(2,s.selected.size());
  s.batchEdit();View edit=sheetView();tap(text(edit,"归入活动 · 不改"));
  assertNull(text(sheetView(),"今日自动归入"));tap(text(sheetView(),"按各笔日期归入"));
  tap(text(edit,"应用"));
  assertEquals("今天的活动",Topics.active(d));
  assertEquals("20241231 · 甲",d.mirrorRow(98).getString("project"));
  assertEquals("20250101",d.local("local").getString("project"));
  assertEquals("",d.local("other").optString("project"));
  JSONObject old=d.mirrorRow(98).put("project","旧活动").put("reimbursable",false);
  d.applyPage(new JSONObject().put("rows",new org.json.JSONArray().put(old)).put("next",15),true);
  assertEquals("20241231 · 甲",d.mirrorRow(98).getString("project"));
  assertTrue(d.mirrorRow(98).getBoolean("reimbursable"));assertEquals(cat,d.mirrorRow(98).getString("category"));
  assertEquals(1600,s.load().gross);assertEquals(2,s.load().hits);
 }
 @Test public void roleOrderAndEdit()throws Exception{
  Store d=s.db;
  sample("mirror",s.ym()+"-02","支出","cos/服饰/外套",1400,"12:00");
  sample("local",s.ym()+"-01","支出","cos/服饰/鞋子",1600,"11:00");
  d.editMirror(98,new JSONObject().put("project","甲"),false);
  d.updateLocal("local",d.local("local").put("project","拍摄 · 甲"));
  Topics.Book b=s.topics.load("甲");assertEquals(2,b.rows.size());assertFalse(b.event("甲"));
  assertEquals(1400L,(long)b.totals.get("甲").groups.get("cos · 服饰 · 外套"));
  assertEquals(1600L,(long)b.totals.get("拍摄").groups.get("cos"));assertEquals(3000,b.perUse("甲"));
  s.entrySheets.editEntry(b.rows.get(1));View edit=sheetView();
  tap(text((View)text(edit,"# 拍摄").getParent(),"×"));assertTrue(dialog().isShowing());assertNotNull(text(edit,"# 活动"));
  CheckBox box=(CheckBox)text(edit,"可报销");assertFalse(box.isChecked());box.toggle();assertTrue(box.isChecked());tap(text(edit,"保存"));
  assertEquals("甲",d.local("local").getString("project"));assertTrue(d.local("local").getBoolean("reimbursable"));
  b=s.topics.load("甲");assertEquals(2,b.totals.get("甲").count);assertEquals(1400,b.totals.get("甲").cost);
  assertEquals(0,b.events("甲").size());assertEquals(0,b.perUse("甲"));
 }
 @Test public void rollbackDateConflict()throws Exception{
  Store d=s.db;
  sample("mirror","2024-02-28","支出","交通",200,"12:00");
  sample("local","2024-02-29","支出","交通",300,"10:00");
  Topics.put(d,"20240229",false,java.util.Collections.emptyList(),false);
  java.util.List<String> ids=java.util.Arrays.asList("#98","L:local");
  assertEquals(-1,s.mutateRows(ids,new JSONObject().put("note","调整"),false,Topics.EACH_DAY,null,true));
  assertEquals("",d.mirrorRow(98).optString("project"));assertEquals("",d.mirrorRow(98).optString("note"));
  assertEquals("",d.local("local").optString("note"));assertEquals(0,d.count("SELECT count(*) FROM edits"));
 }
 @Test public void incomeDrillDays()throws Exception{
  sample("mirror","2024-02-29","收入","稿费/漫画/短篇",1200,"12:00");
  sample("long","2024-02-29","收入","稿费/漫画/长篇",2000,"10:00");
  sample("plain","2024-02-29","收入","稿费/漫画",700,"10:00");
  sample("charge","2024-02-29","支出","稿费/漫画/短篇",500,"10:00");
  sample("next","2024-03-01","收入","稿费/漫画/短篇",400,"09:00");
  s.month=s.calendarFor("2024-02-29");s.home(1);s.statsIncome=true;
  for(int period:new int[]{Screen.DAILY,Screen.MONTHLY,Screen.YEARLY}){
   s.period=period;s.filter="稿费";s.subFilter="漫画";s.thirdFilter="短篇";
   Screen.Report a=s.load();boolean year=period==Screen.YEARLY;
   assertEquals(year?1600:1200,(long)a.thirds.get("短篇"));assertEquals(year?2:1,a.hits);
   assertEquals(year?4300:3900,(long)a.parts.get("漫画"));assertEquals(700,(long)a.thirds.get(Topics.NONE));
   assertEquals(500,a.gross);
  }
 }
 @Test public void autoLinksFollowRows()throws Exception{
  Store d=s.db;
  for(String r:new String[]{"甲","乙"})Topics.put(d,r,false,java.util.Collections.emptyList(),false);
  Topics.put(d,"展会",true,java.util.Collections.singletonList("乙"),false);
  sample("gear",s.ym()+"-01","支出","cos/服饰/外套",1600,"10:00");
  d.updateLocal("gear",d.local("gear").put("project","展会 · 甲"));
  Topics.Book book=s.topics.load("展会");assertEquals(2,book.roles("展会").size());
  s.topics.form(book,"展会",n->{});tap(text(sheetView(),"保存"));
  s.selected.add("L:gear");s.applyBatchEdit("",null,null,false,"外拍",null);
  book=s.topics.load("甲");assertEquals(java.util.Collections.singletonList("外拍"),book.events("甲"));
  assertEquals(1600,book.perUse("甲"));assertEquals(java.util.Collections.singletonList("乙"),book.roles("展会"));
 }
 @Test public void batchDateCard()throws Exception{
  sample("mirror","2024-02-29","支出","cos/假发",1400,"12:00");
  sample("local","2024-02-29","支出","cos/服饰/外套",1600,"11:00");
  s.selected.add("#98");s.selected.add("L:local");s.batchEdit();View edit=sheetView();
  tap(text(edit,"归入活动 · 不改"));tap(text(sheetView(),"20240229"));tap(text(edit,"应用"));
  assertEquals("20240229",s.db.local("local").getString("project"));
  assertEquals("20240229",s.db.mirrorRow(98).getString("project"));
  assertEquals("cos/服饰/外套",s.db.local("local").getString("category"));
 }
 @Test public void partialProject()throws Exception{
  Store d=s.db;
  sample("mirror",s.ym()+"-01","支出","cos/道具/杖",2100,"12:00");
  sample("local",s.ym()+"-02","支出","cos/服饰/外套",1600,"11:00");
  d.editMirror(98,new JSONObject().put("project","外拍 · 甲"),false);
  d.updateLocal("local",d.local("local").put("project","乙场 · 乙"));
  s.selected.add("#98");s.selected.add("L:local");s.applyBatchEdit("",null,null,false,"",null);
  assertEquals("甲",d.mirrorRow(98).getString("project"));assertEquals("乙",d.local("local").getString("project"));
  assertFalse(s.topics.load("甲").event("甲"));assertFalse(s.topics.load("乙").event("乙"));
  s.selected.add("#98");s.selected.add("L:local");s.applyBatchEdit("",null,null,false,"新场",null);
  assertEquals("新场 · 甲",d.mirrorRow(98).getString("project"));assertEquals("新场 · 乙",d.local("local").getString("project"));
 }
 @Test public void batchKeepTransfer()throws Exception{
  sample("mirror",s.ym()+"-01","转账","其他",2100,"12:00");
  sample("local",s.ym()+"-01","还款","其他",1600,"11:00");
  sample("expense",s.ym()+"-01","支出","交通",900,"11:00");
  s.selected.add("#98");s.selected.add("L:local");s.selected.add("L:expense");
  s.applyBatchEdit("",null,"其他/资金/往来",false);
  assertEquals("还款",s.db.local("local").getString("type"));assertEquals("转账",s.db.mirrorRow(98).getString("type"));
  assertEquals("其他/资金/往来",s.db.mirrorRow(98).getString("category"));assertEquals(900,s.load().cost);
 }
 @Test public void drillAfterEdit()throws Exception{
  sample("mirror",s.ym()+"-01","支出","软件/AI/Gemini",2100,"12:00");
  sample("local",s.ym()+"-01","支出","软件/AI/Claude",1600,"11:00");
  sample("cloud",s.ym()+"-02","支出","软件/云盘",900,"11:00");
  s.home(1);s.filter="软件";s.subFilter="AI";s.thirdFilter="Gemini";
  s.saveEdit(s.load().list.get(0),new JSONObject().put("reimbursable",true));
  assertEquals("",s.thirdFilter);assertEquals("AI",s.subFilter);assertEquals(1,s.load().hits);
  s.saveEdit(s.load().list.get(0),new JSONObject().put("category","交通/公交"));
  assertEquals("",s.subFilter);assertEquals("软件",s.filter);assertEquals(1,s.load().hits);
  s.saveEdit(s.load().list.get(0),new JSONObject().put("category","交通/公交"));
  assertEquals("",s.filter);assertEquals(2500,s.load().gross);
 }
 @Test public void distinctNoTag()throws Exception{
  sample("plain",s.ym()+"-02","收入","稿酬",800,"11:00");
  sample("named",s.ym()+"-02","收入","稿酬/未细分",100,"10:00");
  s.home(1);s.statsIncome=true;s.filter="稿酬";s.draw();
  assertEquals(2,s.load().parts.size());tap(text(s.col,"未细分 "+s.money(800)));
  assertEquals(1,s.load().hits);assertEquals(800,s.load().list.get(0).cents);
 }
 @Test public void preventRoleCollision()throws Exception{
  for(String r:new String[]{"甲","乙"})Topics.put(s.db,r,false,java.util.Collections.emptyList(),false);
  s.topics.roleForm("甲",n->{});tagInput("乙");
  assertTrue(Topics.activeRoles(s.db).contains("甲"));assertTrue(dialog().isShowing());dialog().dismiss();
  sample("mirror",s.ym()+"-01","支出","摄影",2100,"12:00");
  s.db.editMirror(98,new JSONObject().put("project","外拍"),false);
  s.topics.roleForm("",n->{});tagInput("外拍");
  assertTrue(s.topics.load("外拍").event("外拍"));
 }
 @Test public void autoTodayOnly()throws Exception{
  Topics.activate(s.db,"展会");s.addDate=s.calendarFor("2024-02-29");s.addRole="甲";
  assertEquals("甲",s.chosenProject());s.addProject="展会";assertEquals("展会 · 甲",s.chosenProject());
  s.addProject=null;s.addDate=java.util.Calendar.getInstance();assertEquals("展会 · 甲",s.chosenProject());
  String code=Topics.todayCode();Topics.put(s.db,code,true,java.util.Collections.singletonList("甲"),true);
  s.topics.pick(false,null);tap(text(sheetView(),"今日 "+code+" 自动归入"));
  assertEquals(code,Topics.active(s.db));assertEquals(1,s.topics.load(code).roles(code).size());
 }
 @Test public void keepTaggedPayment()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,false).putBoolean("active",true).apply();
  PayReview.accept(d,true,"pay","支付宝",t,t,PagePayParser.identify(new String[]{"26","","待分类"},"交易单号："+"61002522"));
  d.updateLocal("pay",d.local("pay").put("category","餐饮/午饭/面食").put("project","外拍 · 甲"));
  PayReview.accept(d,false,"late","支付宝",t,t,PagePayParser.identify(new String[]{"26","面馆","餐饮"},"交易单号："+"61002522"));
  assertEquals("面馆",d.local("pay").getString("merchant"));assertEquals("餐饮/午饭/面食",d.local("pay").getString("category"));
  assertEquals("外拍 · 甲",d.local("pay").getString("project"));assertEquals(1,s.load().count);
 }
 @Test public void presetDeletionSticks(){
  Store d=s.db;
  Topics.setSubs(d,"cos",java.util.Collections.singletonList("假发"));
  Topics.setSubs(d,"cos/假发",java.util.Collections.singletonList("造型"));
  Topics.copyTree(d,"cos","Cosplay");
  assertEquals(java.util.Collections.singletonList("假发"),Topics.subs(d,"Cosplay"));
  assertEquals(java.util.Collections.singletonList("造型"),Topics.subs(d,"Cosplay/假发"));
  Topics.setSubs(d,"饮品",java.util.Collections.singletonList("奶茶"));
  Topics.copyTree(d,"饮料","饮品");
  assertEquals(java.util.Collections.singletonList("奶茶"),Topics.subs(d,"饮品"));
  Topics.setSubs(d,"学习科研/AI",java.util.Collections.emptyList());
  Topics.copyTree(d,"学习科研","软件");
  assertTrue(Topics.subs(d,"软件/AI").isEmpty());
 }
 @Test public void tagRestoreAndRename(){
  Topics.copyTree(s.db,"自设","饮品");
  assertTrue(Topics.subs(s.db,"饮品").contains("咖啡"));
  Topics.setSubs(s.db,"饮品",java.util.Collections.singletonList("茶"));
  Topics.setSubs(s.db,"饮品/茶",java.util.Collections.emptyList());
  Topics.setSubs(s.db,"茶铺",java.util.Arrays.asList("茶","奶盖"));
  Topics.setSubs(s.db,"茶铺/茶",java.util.Collections.singletonList("红茶"));
  Topics.copyTree(s.db,"茶铺","饮品");
  assertTrue(Topics.subs(s.db,"饮品/茶").isEmpty());assertTrue(Topics.subs(s.db,"饮品").contains("奶盖"));
 }
 void noRoles(View root){
  for(String token:new String[]{"角色","+ 角色","昔涟","清除角色"})assertNull(token,text(root,token));
 }
 @Test public void roleScopeAndOptIn()throws Exception{
  s.topics.pick(false,null);assertNull(text(sheetView(),"Cos 角色"));dialog().dismiss();
  Topics.put(s.db,"昔涟",false,java.util.Collections.emptyList(),false);
  s.topics.pick(false,null);assertNotNull(text(sheetView(),"Cos 角色"));dialog().dismiss();
  s.addStep=2;s.addDate=s.calendarFor("2027-02-02");
  for(String name:new String[]{"cos","Cosplay","CoSpLaY/后期"}){
   assertTrue(Topics.supportsRole(s.db,name));s.addCat=name;s.addRole="";s.addProject="";s.draw();
   tap(text(s.col,"昔涟"));tap(text(s.col,"# 活动"));tap(text(sheetView(),"20270202"));
   assertEquals("20270202 · 昔涟",s.chosenProject());
  }
  for(String name:new String[]{"餐饮","交通","学习科研","购物","妆造","摄影"}){
   s.addCat=name;s.draw();noRoles(s.col);assertEquals("20270202",s.chosenProject());
   Journal.Item draft=new Journal.Item();draft.cat=name;draft.amount="12";draft.title="sample";
   s.editDraft(draft,()->{});noRoles(sheetView());dialog().dismiss();
  }
  for(boolean val:new boolean[]{true,false}){
   s.categoryForm("摄影",false,s::draw);
   CheckBox toggle=find(sheetView(),CheckBox.class,"启用角色子标签");assertNotNull(toggle);assertEquals(!val,toggle.isChecked());
   toggle.performClick();assertEquals(val,toggle.isChecked());tap(text(sheetView(),"保存"));assertEquals(val,Topics.supportsRole(s.db,"摄影/外景"));
   assertEquals(val,text(s.col,"+ 角色")!=null);
  }
 }
 @Test public void plainEntryRoleTransitions()throws Exception{
  Store d=s.db;
  sample("local",s.ym()+"-02","支出","交通/地铁",300,"12:00");
  Topics.put(d,"昔涟",false,java.util.Collections.emptyList(),false);
  s.home(0);s.entrySheets.editEntry(s.load().list.get(0));View form=sheetView();
  noRoles(form);
  TextView category=text(form,"  交通  ▾");
  tap((View)category.getParent());tap((View)text(sheetView(),"Cosplay").getParent());
  tap(text(form,"昔涟"));
  tap((View)category.getParent());tap((View)text(sheetView(),"餐饮").getParent());
  noRoles(form);tap(text(form,"保存"));assertEquals("",d.local("local").getString("project"));
  Journal.Item draft=new Journal.Item();draft.cat="摄影";draft.amount="26";draft.title="sample";draft.project="20270202 · 昔涟";
  s.editDraft(draft,()->{});assertNotNull(text(sheetView(),"昔涟"));tap(text(sheetView(),"保存修改"));
  assertEquals("20270202 · 昔涟",draft.project);
 }
 @Test public void batchRoleScopeAndHistoricalEdits()throws Exception{
  Store d=s.db;Topics.put(d,"昔涟",false,java.util.Collections.emptyList(),false);
  sample("mirror",s.ym()+"-01","支出","餐饮/午饭",100,"08:00");
  sample("gear",s.ym()+"-02","支出","Cosplay/假发",2500,"12:00");
  s.selected.add("#98");s.batchEdit();View form=sheetView();noRoles(form);
  TextView target=text(form,"不改  ▾");tap(target);tap((View)text(sheetView(),"Cosplay").getParent());
  tap(text(form,"昔涟"));tap(target);tap((View)text(sheetView(),"交通").getParent());noRoles(form);
  tap(text(form,"应用"));assertEquals("",d.mirrorRow(98).optString("project"));
  s.selected.add("#98");s.selected.add("L:gear");s.batchEdit();form=sheetView();
  assertNotNull(text(form,"角色"));tap(text(form,"昔涟"));tap(text(form,"应用"));
  assertEquals("",d.mirrorRow(98).optString("project"));assertEquals("昔涟",d.local("gear").getString("project"));
  d.editMirror(98,new JSONObject().put("project","原活动 · 昔涟"),false);
  s.selected.add("#98");s.batchEdit();assertNotNull(text(sheetView(),"角色"));dialog().dismiss();
  s.home(0);for(Screen.Entry item:s.load().list)if(item.project.equals("原活动 · 昔涟")){
   s.entrySheets.editEntry(item);assertNotNull(text(sheetView(),"昔涟"));tap(text(sheetView(),"保存"));
   assertEquals("原活动 · 昔涟",d.mirrorRow(98).getString("project"));return;
  }
  fail("missing historical bill");
 }
 @Test public void batchRoles()throws Exception{
  Store d=s.db;
  for(String r:new String[]{"甲","乙"})Topics.put(d,r,false,java.util.Collections.emptyList(),false);
  sample("mirror","2027-02-02","支出","摄影",1000,"10:00");sample("gear","2027-02-02","支出","cos/假发",2500,"12:00");
  d.updateLocal("gear",d.local("gear").put("project","甲"));d.editMirror(98,new JSONObject().put("project","旧活动 · 乙"),false);
  s.selected.add("#98");s.selected.add("L:gear");s.applyBatchEdit("",null,null,false,"20270202",null);
  assertEquals("20270202 · 甲",d.local("gear").getString("project"));assertEquals("20270202 · 乙",d.mirrorRow(98).getString("project"));
  Topics.Book book=s.topics.load("20270202");assertEquals(3500,book.totals.get("20270202").cost);
  assertEquals(2500,book.perUse("甲"));assertEquals(2,book.roles("20270202").size());
  s.topics.pick(false,null);frames(220);Topics.FlowWrap roles=find(sheetView(),Topics.FlowWrap.class,null);
  assertTrue(roles.getChildCount()>=2);assertTrue(roles.getChildAt(1).getLeft()>roles.getChildAt(0).getLeft());dialog().dismiss();
  s.selected.add("#98");s.selected.add("L:gear");s.applyBatchEdit("",null,null,false,null,"");
  assertEquals("20270202",d.local("gear").getString("project"));assertEquals("20270202",d.mirrorRow(98).getString("project"));
 }
 @Test public void pickTopic()throws Exception{
  s.addDate=s.calendarFor("2027-02-02");
  s.addStep=2;s.addCat="Cosplay";s.draw();frames(200);
  // 角色直接在子标签区添加并选中，且可与默认日期活动（20270202）同时选择
  tap(text(s.col,"+ 角色"));
  find(sheetView(),EditText.class,null).setText("昔涟");tap(text(sheetView(),"保存"));
  assertEquals("昔涟",s.chosenProject());
  tap(text(s.col,"# 活动"));tap(text(sheetView(),"20270202"));
  assertEquals("20270202 · 昔涟",s.chosenProject());
  tap(text(s.col,"×"));assertEquals("昔涟",s.chosenProject());
  // 自定义活动留空默认使用当天日期格式
  tap(text(s.col,"# 活动"));tap(text(sheetView(),"+ 自定义活动"));tap(text(sheetView(),"保存"));
  assertEquals("20270202 · 昔涟",s.chosenProject());
  // 修改账单选活动后「可报销」勾选框保持可见
  s.saveQuick("支出","Cosplay/假发","88","测",s.addDate);
  s.entrySheets.editEntry(s.load().list.get(0));frames(200);
  View editSheet=sheetView();
  assertNotNull(text(editSheet,"可报销"));
  LinearLayout slot=(LinearLayout)text(editSheet,"# 20270202").getParent();
  tap(text(slot,"×"));assertTrue(dialog().isShowing());
  tap(text(editSheet,"# 活动"));tap(text(sheetView(),"20270202"));
  assertTrue(text(editSheet,"可报销").isShown());
  assertEquals("20270202 · 昔涟",s.load().list.get(0).project);
  tap(text(editSheet,"保存"));
  assertEquals("20270202 · 昔涟",s.load().list.get(0).project);
 }
 @Test public void transferReview()throws Exception{
  String[] wx=PagePayParser.parse("微信支付",java.util.Arrays.asList("转账成功","向小青转账","¥25.00","待对方收款"));
  assertTrue(PagePayParser.transfer(wx));assertEquals("小青",wx[1]);assertEquals("25.00",wx[0]);
  String[] al=PagePayParser.parse("支付宝",java.util.Arrays.asList("支付成功","转账金额：36.00元","待小简确认收款"));
  String[] both=PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功 ¥12.00","待对方收款","收款方","小青"));
  assertTrue(PagePayParser.transfer(both));assertEquals("12.00",both[0]);assertEquals("小青",both[1]);
  assertTrue(PagePayParser.transfer(al));assertEquals("小简",al[1]);assertEquals("36.00",al[0]);
  assertTrue(PagePayParser.transfer(PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功","￥80","收款方","小青"),true)));
  assertFalse(PayAssist.blocked("a.RemittanceResultUI"));assertFalse(PayAssist.blocked("a.TransferResultActivity"));assertTrue(PayAssist.blocked("a.TransferInputActivity"));
  for(String bad:new String[]{"聊天","群聊","输入消息","收款成功","已收款","立即转账","验证码","退回","确认转账","红包","已收钱"})
   assertNull(PagePayParser.parse("微信支付",java.util.Arrays.asList("转账成功","¥25",bad)));
  Store d=s.db;long t=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,false).apply();
  Topics.put(d,"今日",true,java.util.Collections.emptyList(),false);Topics.activate(d,"今日");
  PayReview.accept(d,true,"wx","微信支付",t,t,wx);assertNull(d.local("wx"));
  assertEquals("今日",PayReview.get(d,"wx").getString("project"));assertTrue(PayReview.get(d,"wx").getBoolean("personalTransfer"));
  d.prefs.edit().putBoolean("includeTransfers",false).apply();PayReview.accept(d,true,"ali","支付宝",t,t,al);
  assertNull(PayReview.get(d,"ali"));assertNull(d.local("ali"));
 }
 @Test public void orderFromManagement(){
  tap((View)text(root(),"记一笔").getParent());
  assertNull(text(root(),"管理"));s.manageCategories(false);frames(300);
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
  tap(text(dialog().getWindow().getDecorView(),"完成"));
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
 @Test public void ignoreDesktopUpdate()throws Exception{
  Stub link=new Stub();link.update=true;
  assertTrue(Sync.push(s.db,link));assertEquals(9,s.db.seq());assertFalse(link.downloadAttempted);
  assertFalse(s.db.prefs.contains("updateRetry"));assertFalse(s.db.prefs.contains("update"));
  s.home(3);assertNull(text(s.page,"电脑推送更新"));assertNotNull(text(s.page,"GitHub 更新"));
  assertTrue(s.col.indexOfChild(text(s.col,"软件更新"))<s.col.indexOfChild(text(s.col,"自动记账")));
  link.update=false;assertTrue(Sync.push(s.db,link));
 }
 void swipe(float dx,float dy){
  View v=s.currentList;
  long t=android.os.SystemClock.uptimeMillis();
  for(int i=0;i<3;i++){
   MotionEvent e=MotionEvent.obtain(t,t+50*i,i==0?0:i==1?2:1,v.getWidth()/2f+dx*i/2,v.getHeight()/2f+dy*i/2,0);
   v.dispatchTouchEvent(e);e.recycle();
  }
  frames(300);
 }
 @Test public void periodSwipe(){
  s.period=Screen.MONTHLY;s.statsIncome=true;s.home(1);frames(300);
  swipe(-s.dp(90),0);assertEquals(Screen.YEARLY,s.period);assertTrue(s.statsIncome);
  swipe(-s.dp(90),0);assertEquals(Screen.YEARLY,s.period);
  swipe(s.dp(90),0);assertEquals(Screen.MONTHLY,s.period);
  swipe(s.dp(90),s.dp(180));assertEquals(Screen.MONTHLY,s.period);
  swipe(s.dp(25),0);assertEquals(Screen.MONTHLY,s.period);
  swipe(s.dp(90),0);assertEquals(Screen.DAILY,s.period);
  swipe(s.dp(90),0);assertEquals(Screen.DAILY,s.period);
 }
 @Test public void expenseDefault()throws Exception{
  String date=s.fmt("yyyy-MM-dd",new java.util.Date());
  sample("salary",date,"收入","工资",5000,"09:00");
  sample("meal",date,"支出","餐饮",1500,"12:00");
  assertEquals("out",s.flow);s.home(0);assertEquals(1,s.load().hits);assertEquals(5000,s.load().earn);
  assertNotNull(text(s.col,"交易明细 · 支出"));
  s.home(Screen.CALENDAR);assertEquals("all",s.flow);assertEquals(2,s.load().hits);
  s.home(0);assertEquals("out",s.flow);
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

 @Test public void refundAndRetirePlan()throws Exception{
  String path="学习科研/AI/ChatGPT";
  PlanNote field=new PlanNote(s,path,"ChatGPT Pro · 月付");
  field.bind("退款",true);field.bind(path,false);
  assertEquals("Pro",field.tier);assertEquals("月付",field.getText().toString());
  assertEquals("ChatGPT Pro · 月付",field.value());
  s.addStep=2;s.addCat=path;s.addAmount="11";s.draw();frames(190);
  tap(text(s.col,"+ 档位"));tagInput("年付");s.addNote.setText("账期");
  assertTrue(text(s.col,"年付").performLongClick());tap(text(sheetView(),"移除"));
  assertEquals("ChatGPT 年付 · 账期",s.addNoteText);
  tap(text(s.col,"Pro"));assertEquals("ChatGPT Pro · 账期",s.addNoteText);
 }
 @Test public void renamedCategoryKeepsGridSlot(){
  String[] order=s.visibleCats(false),other=s.visibleCats(true);
  int i=java.util.Arrays.asList(order).indexOf("餐饮");assertTrue(i>=0);
  s.categoryForm("餐饮",false,s::draw);tagInput("日常餐食");
  order[i]="日常餐食";assertArrayEquals(order,s.visibleCats(false));assertArrayEquals(other,s.visibleCats(true));
  assertTrue(Topics.subs(s.db,"日常餐食").contains("午饭"));
 }
 @Test public void detachArchivedRole()throws Exception{
  Store d=s.db;
  Topics.put(d,"甲",false,java.util.Collections.emptyList(),false);
  Topics.put(d,"外拍",true,java.util.Collections.singletonList("甲"),false);
  Topics.removeMeta(d,"甲");
  s.topics.form(s.topics.load("外拍"),"外拍",n->{});
  tap(text(sheetView(),"甲 · 已归档"));tap(text(sheetView(),"保存"));
  assertTrue(s.topics.load("外拍").manualRoles("外拍").isEmpty());
  assertFalse(Topics.activeRoles(d).contains("甲"));
 }
 @Test public void rememberSyncedRole()throws Exception{
  JSONObject row=new JSONObject().put("date","2027-02-02").put("category","cos/假发").put("merchant","店").put("cents",1200);
  JSONArray rows=new JSONArray().put(new JSONObject(row.toString()).put("id",12).put("project","外拍 · 甲"))
    .put(row.put("id",13).put("project","甲"));
  s.db.applyPage(new JSONObject().put("rows",rows).put("next",2),true);
  s.db.applyPage(new JSONObject().put("rows",new JSONArray().put(new JSONObject().put("id",12).put("removed",true))).put("next",3),true);
  assertTrue(Topics.activeRoles(s.db).contains("甲"));assertFalse(s.topics.load("甲").event("甲"));
 }
 @Test public void retapDuringBubbleRetraction(){
  motion(1);s.home(0);frames(300);
  View button=(View)text(s.page,"记一笔").getParent();
  entryTouch(button,MotionEvent.ACTION_DOWN,.5f);frames(100);Screen.EntryPage first=s.staged;
  entryTouch(button,MotionEvent.ACTION_CANCEL,.5f);
  int[] loc=new int[2];button.getLocationInWindow(loc);long t=android.os.SystemClock.uptimeMillis();
  for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
   MotionEvent e=MotionEvent.obtain(t,t,action,loc[0]+button.getWidth()*.5f,loc[1]+button.getHeight()*.5f,0);
   s.dispatchTouchEvent(e);e.recycle();
  }
  frames(500);assertEquals(1,s.addStep);assertNull(s.staged);assertNull(first.getParent());
 }
 @Test public void manyEdits()throws Exception{
  Stub link=new Stub();
  for(int i=10;i<77;i++)s.db.getWritableDatabase().execSQL("INSERT INTO edits VALUES(?,'edit','{}',?)",new Object[]{i,5});
  assertTrue(Sync.push(s.db,link));assertFalse(s.db.pending());
 }
 class LostReply extends Stub{
  boolean first=true;
  JSONObject edit;
  LostReply()throws Exception{}
  @Override String post(String path,String body)throws Exception{
   assertFalse(body.contains("_pendingUpload"));
   if(path.equals("/append")){
    if(first){first=false;throw new java.io.IOException();}
    return "[{\"r\":\"ok\",\"id\":90}]";
   }
   if(path.equals("/edit")){edit=new JSONObject(body);return "{\"ok\":true}";}
   return super.post(path,body);
  }
 }
 String loseReply(LostReply link)throws Exception{
  String ref=java.util.UUID.randomUUID().toString();
  sample("retry","2027-02-02","支出","软件/AI/ChatGPT",1200,"10:15");
  s.db.updateLocal("retry",s.db.local("retry").put("ref",ref).put("note","ChatGPT Plus"));
  try{Sync.push(s.db,link);fail();}catch(java.io.IOException expected){}
  return ref;
 }
 @Test public void editAfterLostAppendReply()throws Exception{
  LostReply link=new LostReply();loseReply(link);
  s.db.updateLocal("retry",s.db.local("retry").put("note","ChatGPT Pro").put("project","外拍 · 甲"));
  assertTrue(Sync.push(s.db,link));assertNotNull(link.edit);
  assertEquals(90,link.edit.getLong("id"));assertEquals("ChatGPT Pro",link.edit.getString("note"));
  assertEquals("外拍 · 甲",link.edit.getString("project"));assertFalse(link.edit.has("amount"));
  assertFalse(s.db.pending());
 }
 @Test public void deleteAfterLostAppendReply()throws Exception{
  LostReply link=new LostReply();String ref=loseReply(link);
  s.db.deleteLocal("retry");assertNull(s.db.local("retry"));assertTrue(s.db.pending());
  assertTrue(Sync.push(s.db,link));assertNotNull(link.edit);
  assertEquals(ref,link.edit.getString("ref"));assertEquals("remove",link.edit.getString("op"));
  assertFalse(link.edit.has("note"));assertFalse(s.db.pending());
 }
 @Test public void renamePlanProduct()throws Exception{
  s.addStep=2;s.addCat="学习科研/AI/ChatGPT";s.addAmount="10";s.draw();frames(190);
  tap(text(s.col,"+ 档位"));tagInput("团队版");s.addNote.setText("月付");
  assertTrue(text(s.col,"ChatGPT").performLongClick());
  tap((View)text(sheetView(),"重命名").getParent());tagInput("GPT");
  assertEquals("学习科研/AI/GPT",s.addCat);
  assertEquals("GPT 团队版 · 月付",s.addNoteText);
  assertTrue(PlanNote.choices(s.db,"ChatGPT").contains("团队版"));
  s.draw();frames(200);assertTrue(text(s.col,"团队版").isSelected());
  tap(text(s.col,"Claude"));assertEquals("月付",s.addNoteText);
 }
 @Test public void renamingBackKeepsNewLeaves(){
  Topics.setSubs(s.db,"甲类",java.util.Collections.singletonList("第二级"));
  Topics.setSubs(s.db,"甲类/第二级",java.util.Collections.singletonList("旧项"));
  Topics.copyTree(s.db,"甲类","乙类");
  Topics.setSubs(s.db,"乙类/第二级",java.util.Arrays.asList("旧项","新增"));
  Topics.copyTree(s.db,"乙类","甲类");
  assertEquals(java.util.Arrays.asList("旧项","新增"),Topics.subs(s.db,"甲类/第二级"));
 }
 @Test public void drawDuringHoldKeepsTouchTarget(){
  motion(1);s.home(0);frames(300);
  View button=(View)text(s.page,"记一笔").getParent();
  entryTouch(button,MotionEvent.ACTION_DOWN,.5f);frames(110);
  Screen.EntryPage bubble=s.staged;s.draw();assertSame(bubble,s.staged);
  entryTouch(button,MotionEvent.ACTION_UP,.5f);frames(500);
  assertEquals(1,s.addStep);assertSame(bubble,s.page);assertNull(s.staged);
  s.onBackPressed();frames(350);assertEquals(0,s.addStep);assertNull(bubble.getParent());
 }
 @Test public void retryEnrichedRefund()throws Exception{
  LostReply link=new LostReply();loseReply(link);
  s.db.enrichLocal("retry",s.db.local("retry").put("merchant","真实商户"));
  s.db.updateLocal("retry",s.db.local("retry").put("amount","25.20").put("cents",2520).put("reimbursable",true));
  s.db.updateLocal("retry",s.db.local("retry").put("type","退款"));
  assertTrue(Sync.push(s.db,link));assertEquals("真实商户",link.edit.getString("merchant"));
  assertEquals("25.20",link.edit.getString("amount"));assertEquals("退款",link.edit.getString("type"));
  assertFalse(link.edit.optBoolean("reimbursable"));assertFalse(link.edit.has("note"));
 }
 @Test public void olderDesktopWithdrawal()throws Exception{
  LostReply link=new LostReply(){
   @Override String post(String path,String body)throws Exception{
    if(path.equals("/edit"))throw new Sync.Rejected(400);
    return super.post(path,body);
   }
  };
  loseReply(link);s.db.deleteLocal("retry");
  try{Sync.push(s.db,link);fail();}catch(Sync.UpgradeRequired expected){}
  assertTrue(s.db.pending());assertEquals(0,s.db.seq());assertNull(s.db.local("retry"));
  LostReply updated=new LostReply();assertTrue(Sync.push(s.db,updated));
  assertFalse(s.db.pending());assertNull(s.db.mirrorRow(90));
 }

 @Test public void latestViaWebWhenApiFails()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",123);
  int[] calls={0};
  ReleaseUpdates.Source web=new ReleaseUpdates.Source(){
   @Override String request(String url,java.io.File file)throws java.io.IOException{
    assertNull(file);
    if(url.equals(ReleaseUpdates.API+"latest"))throw new java.net.SocketTimeoutException();
    if(url.equals(ReleaseUpdates.DIRECT+"latest.json"))throw new java.net.UnknownHostException();
    if(url.equals(ReleaseUpdates.WEB+"latest"))return "1.3.49";
    assertEquals(ReleaseUpdates.WEB+"download/v1.3.49/SHA256SUMS.txt",url);
    calls[0]++;return hash+"  Qingjian.apk\r\n";
   }
  };
  assertEquals("1.3.49",web.latest("1.3.49").getString("name"));assertEquals(0,calls[0]);
  assertEquals(hash,web.latest("1.3.48").getString("sha256"));assertEquals(1,calls[0]);
 }
 @Test public void updateGuardrails()throws Exception{
  String tag=ReleaseUpdates.WEB+"tag/v1.3.49";
  assertEquals("1.3.49",ReleaseUpdates.tag(new java.net.URL(tag)));
  for(String bad:new String[]{tag+"-beta",tag+"?next=other",tag.replace("https:","http:"),tag.replace("qingjian","other"),tag.replace("github.com","github.com.example.org")}){
   try{ReleaseUpdates.tag(new java.net.URL(bad));fail(bad);}catch(ReleaseUpdates.Problem expected){}
  }
  String hash=String.format(java.util.Locale.US,"%064d",98);
  for(String value:new String[]{hash,hash+"  other.apk",hash+"  Qingjian.apk\n"+hash+"  Qingjian.apk","<html>login</html>"}){
   try{ReleaseUpdates.checksum(value);fail(value);}catch(ReleaseUpdates.Problem expected){}
  }
  int[] count={0};
  ReleaseUpdates.Source blocked=new ReleaseUpdates.Source(){
   @Override String request(String url,java.io.File file)throws java.io.IOException{
    count[0]++;throw new ReleaseUpdates.Problem("拒绝不受信任的跳转");
   }
  };
  try{blocked.latest("1.0");fail();}catch(ReleaseUpdates.Problem ok){}
  assertEquals(1,count[0]);
  try{blocked.download(new JSONObject().put("name","1.3.49").put("id",33),new java.io.File(s.getCacheDir(),"test.apk"));fail();}
  catch(ReleaseUpdates.Problem ok){}
  assertEquals(2,count[0]);
 }
 @Test public void updateAssetFallback()throws Exception{
  java.io.File file=new java.io.File(s.getCacheDir(),"partial.apk");
  ReleaseUpdates.Source api=new ReleaseUpdates.Source(){
   @Override String request(String url,java.io.File out)throws java.io.IOException{
    assertSame(file,out);
    if(url.equals(ReleaseUpdates.WEB+"download/v1.3.49/Qingjian.apk")){
     java.nio.file.Files.write(out.toPath(),new byte[]{1,2,3,4});
     throw new java.io.EOFException();
    }
    if(url.startsWith(ReleaseUpdates.DIRECT))throw new java.net.SocketTimeoutException();
    assertEquals(ReleaseUpdates.API+"assets/33",url);
    java.nio.file.Files.write(out.toPath(),new byte[]{7,8});
    return "";
   }
  };
  api.download(new JSONObject().put("name","1.3.49").put("id",33),file);
  assertArrayEquals(new byte[]{7,8},java.nio.file.Files.readAllBytes(file.toPath()));
 }
 @Test public void updateDiagnosisAndRetry()throws Exception{
  assertTrue(ReleaseUpdates.failure("查询版本",new java.net.SocketTimeoutException()).contains("超时"));
  assertTrue(ReleaseUpdates.failure("下载",new java.net.UnknownHostException()).contains("解析"));
  assertTrue(ReleaseUpdates.failure("下载",new ReleaseUpdates.Status(429)).contains("限制"));
  assertTrue(ReleaseUpdates.failure("下载",new javax.net.ssl.SSLException("internal")).contains("安全连接"));
  assertFalse(ReleaseUpdates.failure("下载",new java.io.IOException("private")).contains("private"));
  long last=1000;
  s.db.prefs.edit().putLong("ghLast",last).putBoolean("ghFailed",true).apply();
  assertFalse(ReleaseUpdates.due(s.db,last+120000));assertTrue(ReleaseUpdates.due(s.db,last+3600000));
  s.db.prefs.edit().putBoolean("ghFailed",false).apply();
  assertFalse(ReleaseUpdates.due(s.db,last+3600000));assertTrue(ReleaseUpdates.due(s.db,last+86400000));
  // This suite uses Config.NONE, so explicitly supply the installed version.
  android.content.pm.PackageInfo installed=s.getPackageManager().getPackageInfo(s.getPackageName(),0);
  installed.versionName="1.3.49";Shadows.shadowOf(s.getPackageManager()).installPackage(installed);
  s.db.prefs.edit().putString("ghCheckedBuild","0.9").putString("ghStatus","旧提示").apply();
  ReleaseUpdates.foreground(s);assertFalse(s.db.prefs.contains("ghStatus"));
  ReleaseUpdates.panel(s);frames(160);
  tap(text(sheetView(),"浏览器下载最新版"));
  assertEquals(ReleaseUpdates.WEB+"latest/download/Qingjian.apk",Shadows.shadowOf(s).getNextStartedActivity().getDataString());
  dialog().dismiss();
 }
 @Test public void updateStorageAndErrors()throws Exception{
  android.content.pm.PackageInfo pi=s.getPackageManager().getPackageInfo(s.getPackageName(),0);
  pi.versionName="1.3.48";Shadows.shadowOf(s.getPackageManager()).installPackage(pi);
  String hash=String.format(java.util.Locale.US,"%064d",42);
  JSONObject info=new JSONObject().put("name","1.3.49").put("sha256",hash);
  s.db.prefs.edit().putString("ghReady","1.3.49").putString("ghInfo",info.toString()).apply();
  java.nio.file.Files.write(ReleaseUpdates.apk(s.db).toPath(),new byte[]{1});
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override JSONObject latest(String v){return info;}
   @Override void download(JSONObject meta,java.io.File file)throws Exception{throw new java.net.SocketTimeoutException();}
  };
  try{ReleaseUpdates.check(s.db,src);fail();}catch(ReleaseUpdates.Problem expected){
   assertTrue(expected.getMessage(),expected.getMessage().contains("下载 1.3.49")&&expected.getMessage().contains("超时"));
  }
  assertFalse(s.db.prefs.contains("ghReady"));assertFalse(ReleaseUpdates.apk(s.db).exists());
  ReleaseUpdates.Source down=new ReleaseUpdates.Source(){
   @Override String request(String url,java.io.File file)throws java.io.IOException{throw new java.net.UnknownHostException();}
  };
  try{ReleaseUpdates.check(s.db,down);fail();}catch(ReleaseUpdates.Problem expected){
   assertTrue(expected.getMessage(),expected.getMessage().contains("查询版本")&&expected.getMessage().contains("解析"));
  }
 }

 @Test public void staticUpdatesWithoutGitHub()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",98);
  String manifest=new JSONObject().put("name","1.3.50").put("sha256",hash).put("size",2)
    .put("url","https://example.invalid/wrong.apk").toString();
  int[] calls={0};
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override String request(String address,java.io.File out)throws java.io.IOException{
    calls[0]++;
    if(address.equals(ReleaseUpdates.API+"latest"))throw new ReleaseUpdates.Status(429);
    if(address.equals(ReleaseUpdates.DIRECT+"latest.json")){assertNull(out);return manifest;}
    assertEquals(ReleaseUpdates.DIRECT+"v1.3.50/Qingjian.apk",address);
    java.nio.file.Files.write(out.toPath(),new byte[]{2,3});return "";
   }
  };
  JSONObject info=src.latest("1.3.49");
  assertTrue(info.getBoolean("direct"));assertFalse(info.has("url"));
  assertEquals(hash,info.getString("sha256"));assertEquals("1.3.50",info.getString("name"));
  java.io.File file=new java.io.File(s.getCacheDir(),"mirror.apk");
  src.download(info,file);assertEquals(3,calls[0]);assertEquals(2,file.length());
 }
 @Test public void staticDownloadPinsGitHubVersion()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",42);
  JSONObject info=new JSONObject().put("name","1.3.50").put("id",17).put("sha256",hash).put("size",3);
  java.io.File file=new java.io.File(s.getCacheDir(),"mirror.apk");
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override String request(String address,java.io.File out)throws java.io.IOException{
    if(address.equals(ReleaseUpdates.WEB+"download/v1.3.50/Qingjian.apk")){
     java.nio.file.Files.write(out.toPath(),new byte[]{4});return "";
    }
    assertEquals(ReleaseUpdates.DIRECT+"v1.3.50/Qingjian.apk",address);
    java.nio.file.Files.write(out.toPath(),new byte[]{1,2,3});return "";
   }
  };
  src.download(info,file);
  assertArrayEquals(new byte[]{1,2,3},java.nio.file.Files.readAllBytes(file.toPath()));
  assertEquals(hash,info.getString("sha256"));
 }
 @Test public void staticManifestGuardrails()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",1);
  JSONObject valid=new JSONObject().put("name","1.3.50").put("sha256",hash).put("size",5);
  for(JSONObject invalid:new JSONObject[]{new JSONObject(valid.toString()).put("name","../1.0"),
     new JSONObject(valid.toString()).put("sha256",""),new JSONObject(valid.toString()).put("size",0),
     new JSONObject(valid.toString()).put("size",70L<<20)}){
   try{ReleaseUpdates.directInfo(invalid.toString());fail();}catch(ReleaseUpdates.Problem expected){}
  }
  ReleaseUpdates.panel(s);frames(150);tap(text(sheetView(),"打开备用下载站"));
  assertEquals(ReleaseUpdates.DIRECT,Shadows.shadowOf(s).getNextStartedActivity().getDataString());
  dialog().dismiss();
 }

 @Test public void directRangeRetry()throws Exception{
  byte[] original=new byte[403];
  for(int i=0;i<original.length;i++)original[i]=(byte)i;
  java.util.Set<String> requests=java.util.concurrent.ConcurrentHashMap.newKeySet();
  boolean[] bad={false};
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override javax.net.ssl.HttpsURLConnection open(java.net.URL url){
    return new javax.net.ssl.HttpsURLConnection(url){
     int first,last;
     public int getResponseCode(){
      assertFalse(getInstanceFollowRedirects());
      String value=getRequestProperty("Range");requests.add(value);
      String[] parts=value.substring(6).split("-");
      first=Integer.parseInt(parts[0]);last=Integer.parseInt(parts[1]);return 206;
     }
     public String getHeaderField(String key){
      assertEquals("Content-Range",key);
      return "bytes "+first+"-"+last+"/"+(bad[0]?402:403);
     }
     public java.io.InputStream getInputStream(){
      int limit=first==0?19:last+1;
      return new java.io.ByteArrayInputStream(original,first,limit-first);
     }
     public String getCipherSuite(){return "";}
     public java.security.cert.Certificate[] getLocalCertificates(){return null;}
     public java.security.cert.Certificate[] getServerCertificates(){return null;}
     public void disconnect(){}
     public void connect(){}
     public boolean usingProxy(){return false;}
    };
   }
  };
  java.io.File file=new java.io.File(s.getCacheDir(),"parts.apk");
  String url=ReleaseUpdates.DIRECT+"v1.3.50/Qingjian.apk";
  src.progress.begin(UpdateProgress.DIRECT,"1.3.50",original.length);
  src.parallel(url,file,original.length);
  assertEquals(original.length,src.progress.snapshot().received);
  assertEquals(100,src.progress.snapshot().percent());
  assertArrayEquals(original,java.nio.file.Files.readAllBytes(file.toPath()));
  assertTrue(requests.contains("bytes=19-99"));assertEquals(5,requests.size());
  bad[0]=true;
  try{src.parallel(url,file,original.length);fail();}catch(ReleaseUpdates.Problem expected){}
 }
 @Test public void directRangeUnsupported()throws Exception{
  int size=4*1024*1024;
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override void parallel(String address,java.io.File target,long length)throws java.io.IOException{
    throw new NoRanges();
   }
   @Override String request(String address,java.io.File target)throws java.io.IOException{
    assertEquals(ReleaseUpdates.DIRECT+"v1.3.50/Qingjian.apk",address);
    try(java.io.RandomAccessFile out=new java.io.RandomAccessFile(target,"rw")){out.setLength(size);}
    return "";
   }
  };
  java.io.File file=new java.io.File(s.getCacheDir(),"single.apk");
  src.download(new JSONObject().put("name","1.3.50").put("size",size).put("direct",true),file);
  assertEquals(size,file.length());
 }

 @Test public void updateProgressWindow(){
  long[] clock={1000};UpdateProgress meter=new UpdateProgress(()->clock[0]);
  meter.begin("GitHub","1.3.51",4<<20);
  assertEquals(0,meter.snapshot().percent());
  meter.wrote(1<<20);clock[0]+=500;
  assertEquals(2<<20,meter.snapshot().rate);assertEquals(25,meter.snapshot().percent());
  meter.wrote(1<<20);clock[0]+=500;
  assertEquals(2<<20,meter.snapshot().rate);assertEquals("2.00 MB / 4.00 MB",meter.snapshot().amount());
  clock[0]+=3000;
  assertEquals(0,meter.snapshot().rate);assertTrue(meter.snapshot().stalled);
  meter.wrote(512);assertFalse(meter.snapshot().stalled);
  meter.begin(UpdateProgress.DIRECT,"1.3.51",0);
  assertEquals(-1,meter.snapshot().percent());assertEquals(0,meter.snapshot().received);assertEquals(0,meter.snapshot().rate);
  meter.wrote(4096);assertEquals("已下载 4.0 KB",meter.snapshot().amount());
  meter.length(8192);assertEquals(50,meter.snapshot().percent());
  meter.wrote(4096);meter.verify("1.3.51",false);
  assertEquals(100,meter.snapshot().percent());assertEquals(0,meter.snapshot().rate);
 }
 @Test public void updateRouteRestarts()throws Exception{
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override String request(String url,java.io.File file)throws java.io.IOException{
    assertEquals(0,progress.snapshot().received);
    assertEquals(UpdateProgress.Stage.CONNECT,progress.snapshot().stage);
    if(url.startsWith(ReleaseUpdates.WEB)){
     assertEquals("GitHub",progress.snapshot().channel);
     progress.wrote(70);throw new java.net.SocketTimeoutException();
    }
    if(url.startsWith(ReleaseUpdates.DIRECT)){
     assertEquals("备用直连",progress.snapshot().channel);
     progress.wrote(5);throw new java.io.EOFException();
    }
    assertEquals("GitHub API",progress.snapshot().channel);
    try(java.io.OutputStream out=new java.io.FileOutputStream(file)){
     copyApk(new java.io.ByteArrayInputStream(new byte[100]),out);
    }
    return "";
   }
  };
  src.download(new JSONObject().put("name","1.3.51").put("size",100).put("id",32),new java.io.File(s.getCacheDir(),"route.apk"));
  assertEquals(100,src.progress.snapshot().received);
  assertEquals(100,src.progress.snapshot().percent());
 }
 @Test public void progressFollowsCard(){
  long[] clock={500};UpdateProgress p=new UpdateProgress(()->clock[0]);
  s.home(3);frames(150);
  Main.UpdateCard card=find(s.col,Main.UpdateCard.class,null);
  assertNotNull(card);assertEquals(View.GONE,card.transfer.getVisibility());assertTrue(card.check.isEnabled());
  try{
   ReleaseUpdates.active.set(p);ReleaseUpdates.refreshCards();frames(80);
   assertEquals("查询中",card.badge.getText().toString());assertFalse(card.check.isEnabled());
   assertEquals(View.GONE,card.transfer.getVisibility());
   p.begin("GitHub","1.3.51",8<<20);p.wrote(2<<20);clock[0]+=1000;frames(450);
   assertSame(card,find(s.col,Main.UpdateCard.class,null));assertEquals("下载中",card.badge.getText().toString());
   assertEquals("GitHub · 1.3.51",card.channel.getText().toString());assertEquals("25%",card.percent.getText().toString());
   assertEquals("2.00 MB / 8.00 MB",card.amount.getText().toString());assertEquals("2.00 MB/s",card.speed.getText().toString());
   assertEquals(250,card.bar.getProgress());
   android.graphics.drawable.LayerDrawable track=(android.graphics.drawable.LayerDrawable)card.bar.getProgressDrawable();
   assertEquals(2500,track.findDrawableByLayerId(android.R.id.progress).getLevel());
   assertTrue(card.bar.getWidth()>0&&card.bar.getHeight()>0);
   s.home(0);frames(200);assertFalse(ReleaseUpdates.listeners.contains(card));
   p.begin("备用直连","1.3.51",8<<20);p.wrote(4<<20);clock[0]+=1000;
   s.home(3);frames(200);card=find(s.col,Main.UpdateCard.class,null);
   assertEquals("备用直连 · 1.3.51",card.channel.getText().toString());assertEquals("50%",card.percent.getText().toString());
   clock[0]+=3500;frames(450);assertEquals("0 B/s",card.speed.getText().toString());
   assertEquals("等待数据",card.badge.getText().toString());
   p.wrote(4<<20);p.verify("1.3.51",false);frames(450);
   assertEquals("100%",card.percent.getText().toString());assertEquals("校验中",card.badge.getText().toString());
   assertEquals(1000,card.bar.getProgress());
   p.verify("1.3.51",true);frames(450);assertEquals(View.GONE,card.transfer.getVisibility());
  }finally{ReleaseUpdates.active.set(null);ReleaseUpdates.refreshCards();frames(80);}
  assertEquals(View.GONE,card.transfer.getVisibility());assertTrue(card.check.isEnabled());
  assertEquals("检查更新",card.check.getText().toString());
 }
 @Test @Config(qualifiers="w320dp-h640dp-xhdpi") public void compactDownloadPanel(){
  long[] clock={0};UpdateProgress p=new UpdateProgress(()->clock[0]);
  ReleaseUpdates.active.set(p);
  try{
   p.begin("备用直连","1.3.51",32<<20);p.wrote(16<<20);clock[0]+=1000;
   for(AppTheme.Spec theme:AppTheme.ALL){
    AppTheme.set(s,theme.id);s.home(3);frames(180);
    Main.UpdateCard card=find(s.col,Main.UpdateCard.class,null);
    assertEquals(Screen.GREEN,card.percent.getCurrentTextColor());
    assertTrue(card.bar.getWidth()>0);assertTrue(card.bar.getWidth()<=card.getWidth());
    for(TextView t:new TextView[]{card.channel,card.percent,card.amount,card.speed})t.setTextSize(25);
    frames(140);
    for(TextView t:new TextView[]{card.channel,card.percent,card.amount,card.speed}){
     assertTrue(t.getWidth()>0);assertTrue(t.getRight()<=((View)t.getParent()).getWidth());
     assertNotNull(t.getLayout());assertEquals(0,t.getLayout().getEllipsisCount(0));
    }
    assertTrue(card.speed.getTop()>=card.amount.getBottom());
    p.begin("GitHub","1.3.51",0);p.wrote(2048);frames(420);
    assertEquals("",card.percent.getText().toString());assertEquals("已下载 2.0 KB",card.amount.getText().toString());
    p.begin("备用直连","1.3.51",32<<20);p.wrote(16<<20);clock[0]+=1000;
   }
  }finally{ReleaseUpdates.active.set(null);ReleaseUpdates.refreshCards();AppTheme.set(s,AppTheme.QINGJIAN);frames(100);}
 }

 @Test public void manualRefundAndSevenFlows()throws Exception{
  s.addStep=1;s.addType="支出";s.draw();frames(160);
  tap(text(s.col,"收入"));tap((View)text(s.col,"退款").getParent());
  s.addAmount="20";tap(text(s.page,"记下这笔"));frames(100);
  s.flow="all";assertEquals("退款",s.load().list.get(0).kind);
  String today=s.fmt("yyyy-MM-dd",s.month.getTime());
  int i=0;
  for(String type:new String[]{"支出","收入","转账","收回","还款","垫付"}){
   sample("row"+i,today,type,"示例",i==0?10000:i==1?5000:3000,"12:00");i++;
  }
  Screen.Report r=s.load();assertEquals(7,r.count);assertEquals(10000,r.gross);
  assertEquals(8000,r.cost);assertEquals(2000,r.refund);assertEquals(5000,r.earn);assertEquals(-3000,r.earn-r.cost);
  for(String side:new String[]{"out","in"}){
   s.flow=side;assertEquals(1,s.load().hits);s.selected.clear();s.selectAllMatching();assertEquals(1,s.selected.size());
  }
  assertEquals("退款",Screen.typeFor("退款/订阅",true,"收入"));
  s.home(Screen.CALENDAR);assertEquals(8000,s.load().cost);
  s.home(1);assertEquals(10000,s.load().gross);assertEquals(8000,s.load().cost);
 }
 @Test public void olderDirectMetadataRequiresBoundedCheck()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",1);
  int[] calls={0};
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override String request(String u,java.io.File out)throws java.io.IOException{
    calls[0]++;
    if(u.startsWith(ReleaseUpdates.API))throw new ReleaseUpdates.Status(403);
    if(u.startsWith(ReleaseUpdates.DIRECT))return "{\"name\":\"1.3.51\",\"size\":2,\"sha256\":\""+hash+"\"}";
    if(u.equals(ReleaseUpdates.WEB+"latest"))return "1.3.52";
    return hash+"  Qingjian.apk\n";
   }
  };
  JSONObject info=src.latest("1.3.51");assertEquals("1.3.52",info.getString("name"));
  assertEquals(4,calls[0]);assertEquals(hash,info.getString("sha256"));
 }
 @Test public void staleMetadataTimeoutNotUpToDate()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",1);
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override String request(String u,java.io.File out)throws java.io.IOException{
    if(u.startsWith(ReleaseUpdates.API))throw new ReleaseUpdates.Status(429);
    if(u.startsWith(ReleaseUpdates.DIRECT))return "{\"name\":\"1.3.50\",\"size\":2,\"sha256\":\""+hash+"\"}";
    throw new java.net.SocketTimeoutException();
   }
  };
  try{src.latest("1.3.51");fail();}catch(ReleaseUpdates.Problem e){assertTrue(e.getMessage(),e.getMessage().contains("暂未"));}
 }
 @Test public void staleMetadataRejectsCorruptChecksum()throws Exception{
  String hash=String.format(java.util.Locale.US,"%064d",1);
  ReleaseUpdates.Source src=new ReleaseUpdates.Source(){
   @Override String request(String u,java.io.File out)throws java.io.IOException{
    if(u.startsWith(ReleaseUpdates.API))throw new ReleaseUpdates.Status(403);
    if(u.startsWith(ReleaseUpdates.DIRECT))return "{\"name\":\"1.3.51\",\"size\":2,\"sha256\":\""+hash+"\"}";
    return u.endsWith("latest")?"1.3.52":"not a digest";
   }
  };
  try{src.latest("1.3.51");fail();}catch(ReleaseUpdates.Problem e){assertTrue(e.getMessage().contains("校验"));}
 }

 @Test public void snapshotSurvivesSynchronousAck()throws Exception{
  String day="2024-02-29";s.month=s.calendarFor(day);s.home(0);
  sample("mirror",day,"支出","餐饮",1500,"10:10");
  sample("migrate",day,"支出","餐饮",2000,"10:11");
  JSONObject before=s.db.local("migrate");
  java.util.List<Screen.Entry> seen=new java.util.ArrayList<>();
  LedgerRows.visit(s.db,new String[]{day,day},e->{
   seen.add(e);
   if(seen.size()==1)try{s.db.confirmLocal("migrate",102,before,before.toString());}catch(Exception failure){throw new AssertionError(failure);}
  });
  assertEquals(2,seen.size());assertEquals(3500,seen.get(0).cents+seen.get(1).cents);
  s.query="餐饮";s.allTime=true;
  assertEquals(3500,s.load().gross);assertEquals(2,s.load().hits);
  s.selectAllMatching();assertEquals(2,s.selected.size());assertTrue(s.selected.contains("#102"));
  assertEquals(2,s.categoryIds("餐饮",true).size());
 }
 @Test public void updateRetryOnceOnly()throws Exception{
  Store d=s.db;d.prefs.edit().putBoolean("publicUpdatesV1",true).putBoolean("ghAuto",true).apply();
  android.app.job.JobScheduler js=s.getSystemService(android.app.job.JobScheduler.class);
  ReleaseUpdates.followUp(d,true,false);
  android.app.job.JobInfo retry=js.getPendingJob(ReleaseUpdates.RETRY_JOB);
  assertNotNull(retry);assertEquals(ReleaseUpdates.RETRY,retry.getMinLatencyMillis());
  js.cancel(ReleaseUpdates.RETRY_JOB);ReleaseUpdates.followUp(d,true,true);
  assertNull(js.getPendingJob(ReleaseUpdates.RETRY_JOB));
  ReleaseUpdates.followUp(d,true,false);d.prefs.edit().putBoolean("ghAuto",false).apply();ReleaseUpdates.schedule(d);
  assertNull(js.getPendingJob(ReleaseUpdates.RETRY_JOB));
  assertTrue(ReleaseUpdates.failure("下载",new ReleaseUpdates.Status(404),"备用直连").contains("备用直连"));
 }
 @Test public void oversizeDraftIsNotLost()throws Exception{
  String longNote=String.join("",java.util.Collections.nCopies(513,"字"));
  s.addStep=2;s.addCat="餐饮";s.addAmount="10";s.addNoteText=longNote;
  s.saveQuick("支出","餐饮","10",longNote,s.addDate);
  assertEquals(2,s.addStep);assertEquals(longNote,s.addNoteText);assertEquals(0,s.load().count);
  s.saveQuick("支出","餐饮","10",longNote.substring(1),s.addDate);
  assertEquals(1,s.load().count);
 }

 @Test public void largeQueryIgnoresStaleResult()throws Exception{
  String date=s.fmt("yyyy-MM-dd",s.month.getTime());
  android.database.sqlite.SQLiteDatabase sql=s.db.getWritableDatabase();
  sql.beginTransaction();
  try{
   for(int n=0;n<600;n++)sample("demo"+n,date,"支出",n<350?"餐饮":"交通",2500,"11:24");
   sql.setTransactionSuccessful();
  }finally{sql.endTransaction();}
  java.util.concurrent.CountDownLatch start=new java.util.concurrent.CountDownLatch(1);
  Screen.REPORTS.execute(()->{try{start.await(10,java.util.concurrent.TimeUnit.SECONDS);}catch(InterruptedException ignored){}});
  try{
   s.query="餐饮";s.allTime=true;s.flow="all";s.draw();
   assertNotNull(s.pendingReport);
   s.query="交通";s.draw();assertNotNull(s.pendingReport);
  }finally{start.countDown();}
  Screen.REPORTS.submit(()->{}).get(10,java.util.concurrent.TimeUnit.SECONDS);
  frames(160);
  assertNull(s.pendingReport);
  assertNotNull(text(s.col,"全部时间 · 命中 250 笔"));
  assertNull(text(s.col,"全部时间 · 命中 350 笔"));
  assertEquals(625000,s.load().gross);
  s.query="";s.home(1);s.home(3);
  Screen.REPORTS.submit(()->{}).get(10,java.util.concurrent.TimeUnit.SECONDS);
  frames(160);assertEquals(3,s.tab);assertNotNull(text(s.col,"软件更新"));
 }

 @Test public void pay52MoneyEvidence(){
  for(boolean ocr:new boolean[]{false,true}){
   String[][] samples={
    {"12.00","支付成功","1234","¥12.00","商户名称：面馆"},
    {"15.00","交易成功","取餐号","856","订单尾号","7741","￥","15.00"},
    {"19","付款完成","实付","¥","19","原价","¥25","余额","¥999","积分","888","优惠","6元"},
    {"9.00","付款成功","原价 ￥39.00","支付金额：9.00元","赚取积分 10"},
    {"","支付成功","1234","商户名称：面馆"},
    {"","支付成功","订单编号","250001","尾号 1234"},
    {"","支付完成","取餐号","666","积分","¥99"}
   };
   for(String[] row:samples){
    java.util.List<String> lines=java.util.Arrays.asList(row).subList(1,row.length);
    if(ocr)lines=java.util.Arrays.asList(String.join("\n",lines).split("\\r?\\n"));
    String[] result=PagePayParser.parse("微信支付",lines);
    assertNotNull(lines.toString(),result);assertEquals(lines.toString(),row[0],result[0]);
   }
  }
  assertNull(PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功","¥11","¥12")));
  assertNull(PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功","实付 11元","付款金额 ￥12")));
 }
 @Test public void pay52SameClassifier()throws Exception{
  Store d=s.db;long now=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",true).apply();
  int i=0;
  for(String[] example:new String[][]{{"夕颜妆造","妆造"},{"星巴克","餐饮"}})for(boolean pageFirst:new boolean[]{false,true}){
   String name=example[0],category=example[1],amount=(++i+20)+".00",key="m"+i;
   String[] page=PagePayParser.parse("微信支付",java.util.Arrays.asList("支付成功","¥"+amount,"商户："+name));
   String[] notice=Parse.read("微信支付","支付成功 ¥"+amount+"，商户："+name);
   assertEquals(category,page[2]);assertEquals(category,notice[2]);
   assertEquals(category,Journal.parse("商户名称："+name+"\n实付 ¥"+amount,true).get(0).cat);
   PayReview.accept(d,pageFirst,key,"微信支付",now,now,pageFirst?page:notice);
   PayReview.accept(d,!pageFirst,key+"-later","微信支付",now,now,pageFirst?notice:page);
   assertEquals(category,d.local(key).getString("category"));
  }
  assertEquals(4,d.count("SELECT count(*) FROM entries"));
 }
 @Test public void pay52ReceiptAfterSync()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",true).apply();
  for(boolean page:new boolean[]{true,false}){
   String key=page?"scan":"notice",ch=page?"微信支付":"银行卡";
   String[] bill=PagePayParser.identify(new String[]{page?"25":"26","面馆","餐饮"},"交易单号："+(page?"61800001":"61800002"));
   PayReview.accept(d,page,key,ch,t,t,bill);JSONObject row=d.local(key);assertNotNull(row);
   d.confirmLocal(key,page?27:28,row,row.toString());
   PayReview.accept(d,!page,key+"2",page?"银行卡":"微信支付",t,t,bill);
   assertNull(d.local(key+"2"));
   PayReview.accept(d,page,key,ch,t,t,bill);
   assertNull(d.local(key));assertEquals(0,PayReview.count(d));
  }
  assertEquals(2,d.count("SELECT count(*) FROM mirror"));assertEquals(0,d.count("SELECT count(*) FROM entries"));
 }
 @Test public void pay52ProtectEditedRowsAndDeletedReceipts()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();String c="微信支付";
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",true).apply();
  PayReview.accept(d,true,"before",c,t,t,PagePayParser.identify(new String[]{"24","","待分类"},"交易单号："+"61002400"));
  JSONObject row=d.local("before");d.confirmLocal("before",21,row,row.toString());
  d.editMirror(21,new JSONObject().put("category","其他").put("note","手动备注"),false);
  PayReview.accept(d,false,"later",c,t,t,PagePayParser.identify(new String[]{"24","面馆","餐饮"},"交易单号："+"61002400"));
  assertEquals("面馆",d.mirrorRow(21).getString("merchant"));
  assertEquals("其他",d.mirrorRow(21).getString("category"));assertEquals("手动备注",d.mirrorRow(21).getString("note"));
  d.editMirror(21,null,true);
  PayReview.accept(d,false,"after-delete","银行",t,t,PagePayParser.identify(new String[]{"24","面馆","餐饮"},"交易单号："+"61002400"));
  assertNull(d.local("after-delete"));assertNull(d.mirrorRow(21));
  d.prefs.edit().putBoolean(PayReview.REVIEW,true).apply();
  PayReview.accept(d,true,"pending",c,t,t,PagePayParser.identify(new String[]{"32","面馆","餐饮"},"交易单号："+"61003200"));
  assertTrue(PayReview.finish(d,"pending",null,true));
  PayReview.accept(d,false,"late","银行卡",t,t,PagePayParser.identify(new String[]{"32","面馆","餐饮"},"交易单号："+"61003200"));
  assertEquals(0,PayReview.count(d));
 }
 @Test public void pay52SeparatePurchases()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();String c="支付宝";
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",true).apply();
  PayReview.accept(d,true,"restaurant",c,t,t,new String[]{"16","面馆","餐饮"});
  PayReview.accept(d,true,"shop",c,t,t,new String[]{"16","超市","购物"});
  assertNotNull(d.local("shop"));
  for(String number:new String[]{"77777771","77777772"}){
   String[] f=PagePayParser.parse(c,java.util.Arrays.asList("支付成功","¥39","商户：面馆","交易单号："+number));
   PayReview.accept(d,true,"p"+number,c,t,t,f);
   PayReview.accept(d,false,"n"+number,c,t,t,Parse.read("支付宝","支付成功 ¥39，商户：面馆，交易单号："+number));
   assertNotNull(d.local("p"+number));assertNull(d.local("n"+number));
  }
  assertEquals(4,d.count("SELECT count(*) FROM entries"));
  d.getWritableDatabase().execSQL("UPDATE pay_review SET at=? WHERE id='shop'",new Object[]{t-61000});
  PayReview.accept(d,false,"outside",c,t,t,new String[]{"16","超市","购物"});
  assertNotNull(d.local("outside"));
 }
 @Test public void pay52KeepLongMerchant(){
  String name=new String(new char[513]).replace('\0','青');
  Journal.Item pasted=Journal.parse(name+" 23.00元",false).get(0);
  assertEquals(name,pasted.title);assertEquals(name,pasted.memo);
  assertEquals(name,Journal.parse("商户名称："+name+"\n¥23.00",true).get(0).title);
  assertEquals(name,Journal.parse(name+"\n¥23.00",true).get(0).title);
 }
 String[] pay52WebView(PayAssist svc,String heading,String body){
  android.view.accessibility.AccessibilityWindowInfo w=android.view.accessibility.AccessibilityWindowInfo.obtain();
  ShadowAccessibilityWindowInfo window=Shadows.shadowOf(w);
  window.setTitle(heading);window.setActive(true);window.setFocused(true);window.setId(42);
  window.setType(android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION);
  android.view.accessibility.AccessibilityNodeInfo root=android.view.accessibility.AccessibilityNodeInfo.obtain();
  root.setVisibleToUser(true);root.setPackageName("com.tencent.mm");root.setClassName("android.webkit.WebView");
  root.setText(body);root.setBoundsInScreen(new android.graphics.Rect(0,0,500,1000));
  Shadows.shadowOf(root).setAccessibilityWindowInfo(w);
  svc.pkg="com.tencent.mm";svc.activity="com.tencent.mm.WebViewUI";svc.window=root.getWindowId();
  return svc.readRoot(svc.generation,root);
 }
 @Test public void pay52TransferTitleOnly()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,false).putBoolean("includeTransfers",false).apply();
  PayAssist svc=Robolectric.buildService(PayAssist.class).create().get();
  try{
   assertNull(pay52WebView(svc,"转账成功","小青\n¥25"));
   assertEquals(0,PayReview.count(d));
   d.prefs.edit().putBoolean("includeTransfers",true).apply();
   String[] transfer=pay52WebView(svc,"转账成功","小青\n¥25");
   assertTrue(PagePayParser.transfer(transfer));assertEquals("25",transfer[0]);
   PayReview.accept(d,true,"web","微信支付",t,t,transfer);
   assertNull(d.local("web"));assertTrue(PayReview.get(d,"web").getBoolean("personalTransfer"));
   String[] empty=pay52WebView(svc,"转账成功","小青");
   assertTrue(PagePayParser.transfer(empty));assertEquals("",empty[0]);
   String[] ocr=PayAssist.parseResult("微信支付",java.util.Arrays.asList("小青","￥25"),PayAssist.Result.TRANSFER,false);
   assertTrue(PagePayParser.transfer(ocr));PayReview.accept(d,true,"web","微信支付",t,t,ocr); // OCR and tree share a visit.
   assertEquals(1,PayReview.count(d));assertEquals(0,d.count("SELECT count(*) FROM entries"));
   for(String text:new String[]{"支付失败","收款成功","输入密码","聊天","交易列表"}){
    assertNull(pay52WebView(svc,text,"小青\n￥25"));
    assertNull(pay52WebView(svc,"转账成功",text+"\n￥25"));
   }
   svc.announced=PayAssist.Result.PAYMENT;
   assertNull(pay52WebView(svc,"转账成功","小青\n￥25"));
   long token=svc.generation;svc.onInterrupt();
   assertFalse(svc.active(token));assertEquals(PayAssist.Result.NONE,svc.announced);
   assertNull(pay52WebView(svc,"微信","小青\n￥25"));
  }finally{svc.onDestroy();}
 }
 @Test public void pay52RenameAndHide(){
  Store d=s.db;
  s.addCustomCat("食物",false);s.addCustomCat("用餐",false);
  android.content.SharedPreferences.Editor e=d.prefs.edit();
  LocalStore.categoryAlias(e,"餐饮","食物",false,false);
  LocalStore.categoryAlias(e,"食物","用餐",false,false);
  e.putStringSet(LocalStore.removedKey(false),new java.util.HashSet<>(java.util.Arrays.asList("餐饮","食物"))).apply();
  assertEquals("用餐/早饭",d.recognizedCategory("餐饮/早饭",false));
  assertEquals("餐饮",d.recognizedCategory("餐饮",true));
  assertEquals("用餐",d.recognizedCategory(Journal.classify("星巴克"),false));
  d.prefs.edit().putStringSet(LocalStore.removedKey(false),new java.util.HashSet<>(java.util.Arrays.asList("餐饮","食物","用餐"))).apply();
  assertEquals("待分类",d.recognizedCategory(Journal.classify("星巴克"),false));
  e=d.prefs.edit();LocalStore.categoryAlias(e,null,"餐饮",false,false);
  e.putStringSet(LocalStore.removedKey(false),java.util.Collections.emptySet()).apply();
  assertEquals("餐饮",d.recognizedCategory(Journal.classify("星巴克"),false));
 }
 @Test public void pay52ReceiptWindowAndLegacySchema()throws Exception{
  Store d=s.db;long now=System.currentTimeMillis();
  android.database.sqlite.SQLiteDatabase sql=d.getWritableDatabase();
  sql.execSQL("CREATE TABLE IF NOT EXISTS pay_review(id TEXT PRIMARY KEY,at INTEGER,source TEXT,cents INTEGER,data TEXT)");
  JSONObject legacy=new JSONObject().put("type","支出").put("merchant","面馆").put("cents",1200).put("category","餐饮");
  sql.execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{"legacy",now,"微信支付",1200,legacy.toString()});
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,true).apply();
  PayReview.accept(d,true,"seen","微信支付",now,now,new String[]{"12","面馆","餐饮"});
  assertEquals(2,PayReview.count(d));assertNotNull(PayReview.get(d,"legacy"));
  assertTrue(PayReview.get(d,"seen").has("similarPayment"));
  sql.execSQL("UPDATE pay_review SET at=? WHERE id='seen'",new Object[]{now});
  String who=PayReview.merchantKey("微信支付","面馆");
  assertNotNull(PayReview.find(d,sql,"微信支付",who,"",1200,false,now+60000));
  assertNull(PayReview.find(d,sql,"微信支付",who,"",1200,false,now+60001));
  // Rolling back to a reader with the old five-column schema still works.
  sql.execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{"second",now,"微信支付",1200,legacy.toString()});
  assertEquals(3,d.count("SELECT count(*) FROM pay_review WHERE data IS NOT NULL"));
  sql.execSQL("UPDATE pay_match SET stamp=?",new Object[]{now-700000});
  PayReview.accept(d,true,"new","微信支付",now,now,new String[]{"33","书店","学习科研"});
  assertEquals(0,d.count("SELECT count(*) FROM pay_match WHERE id='seen'"));
 }

 JSONObject removed52(long id)throws Exception{
  return new JSONObject().put("rows",new JSONArray().put(new JSONObject().put("id",id).put("removed",true))).put("next",63);
 }
 @Test public void desktopDeleteAfterLostAck()throws Exception{
  LostReply link=new LostReply(){
   @Override String post(String path,String body)throws Exception{
    if(!first&&path.equals("/append"))return "[{\"r\":\"removed\",\"id\":90}]";
    return super.post(path,body);
   }
  };
  loseReply(link);
  assertTrue(Sync.push(s.db,link));assertTrue(Sync.push(s.db,link));
  assertNull(s.db.local("retry"));assertNull(s.db.mirrorRow(90));assertFalse(s.db.pending());
  assertEquals(0,s.db.count("SELECT count(*) FROM sync_issues"));
  link.first=true;loseReply(link);
  s.db.updateLocal("retry",s.db.local("retry").put("note","我改过"));
  assertTrue(Sync.push(s.db,link));assertFalse(s.db.pending());
  assertEquals("我改过",s.db.issueRow("D:90").getString("note"));
  assertTrue(s.db.resolveDeletion("D:90",false));s.db.applyPage(removed52(90),true);
  assertNull(s.db.issueRow("D:90"));assertFalse(s.db.pending());
 }
 @Test public void durableDeletionConflict()throws Exception{
  sample("mirror","2028-02-29","支出","交通/地铁",300,"08:11");
  s.db.editMirror(98,new JSONObject().put("note","未上传").put("project","外拍 · 甲").put("reimbursable",true),false);
  s.db.applyPage(removed52(98),true);
  s.db.close();s.db.getWritableDatabase();
  s.db.applyPage(removed52(98),true);
  assertEquals(63,s.db.seq());assertNull(s.db.mirrorRow(98));
  assertEquals(1,s.db.count("SELECT count(*) FROM sync_issues"));
  assertEquals(0,s.db.count("SELECT count(*) FROM edits"));
  assertEquals(0,LedgerExport.summarize(s.db,null,null).count);
  JSONObject snapshot=s.db.issueRow("D:98");
  assertEquals("未上传",snapshot.getString("note"));assertEquals("外拍 · 甲",snapshot.getString("project"));
  assertTrue(snapshot.getBoolean("reimbursable"));
  assertTrue(s.db.resolveDeletion("D:98",true));assertFalse(s.db.resolveDeletion("D:98",true));
  s.db.applyPage(removed52(98),true);
  assertEquals(0,s.db.count("SELECT count(*) FROM sync_issues"));
  assertEquals(1,LedgerExport.summarize(s.db,null,null).count);
  JSONArray next=Sync.prepare(s.db,new java.util.ArrayList<>(),new java.util.ArrayList<>());
  assertEquals(1,next.length());assertEquals("未上传",next.getJSONObject(0).getString("note"));
  assertEquals(36,next.getJSONObject(0).getString("ref").length());assertFalse(next.getJSONObject(0).has("id"));
 }
 @Test public void bothDeleteNoConflict()throws Exception{
  sample("mirror","2028-02-29","支出","交通",300,"08:11");
  s.db.editMirror(98,null,true);s.db.applyPage(removed52(98),true);
  assertEquals(0,s.db.count("SELECT count(*) FROM sync_issues"));
  assertEquals(0,s.db.count("SELECT count(*) FROM edits"));
 }
 String fakeSync52(String note)throws Exception{
  String id=java.util.UUID.randomUUID().toString();
  s.db.insertLocal(id,new JSONObject().put("ref",id).put("date","2028-02-29").put("type","支出")
    .put("merchant","样例").put("category","餐饮").put("cents",1200).put("note",note));
  return id;
 }
 class MixedSync52 extends Stub{
  int count,withdrawn,edited,attempts;
  boolean legacy;
  MixedSync52()throws Exception{}
  @Override String post(String path,String body)throws Exception{
   if(path.equals("/append")){
    assertTrue(body.getBytes("UTF-8").length<=65536);
    attempts++;
    JSONArray batch=new JSONArray(body),ack=new JSONArray();
    if(legacy)for(int i=0;i<batch.length();i++)if("旧版拒绝".equals(batch.getJSONObject(i).optString("note")))throw new Sync.Rejected(400);
    for(int i=0;i<batch.length();i++)ack.put(new JSONObject().put("r","ok").put("id",200+(++count)));
    return ack.toString();
   }
   if(path.equals("/edit")){
    if("remove".equals(new JSONObject(body).getString("op")))withdrawn++;else edited++;
    return "{\"ok\":true}";
   }
   return super.post(path,body);
  }
 }
 @Test public void syncQuarantineAndRepair()throws Exception{
  MixedSync52 link=new MixedSync52();
  String good=new String(new char[512]).replace('\0','例'),bad=fakeSync52(good+"超");
  s.db.getWritableDatabase().execSQL("UPDATE entries SET stamp=0 WHERE id=?",new Object[]{bad});
  for(int i=0;i<30;i++){
   String id=fakeSync52(good);
   s.db.updateLocal(id,s.db.local(id).put("merchant",good));
  }
  sample("mirror","2028-02-29","支出","交通",400,"10:20");
  s.db.editMirror(98,new JSONObject().put("note","排队编辑"),false);
  s.db.getWritableDatabase().execSQL("INSERT INTO entries VALUES('withdraw52',1,?,'撤回中','')",new Object[]{new JSONObject().put("ref",java.util.UUID.randomUUID().toString()).put("_withdraw",true).toString()});
  assertTrue(Sync.push(s.db,link));assertEquals(30,link.count);assertEquals(1,link.edited);assertEquals(1,link.withdrawn);
  assertEquals(9,s.db.seq());assertEquals(1,s.db.count("SELECT count(*) FROM sync_issues"));
  assertFalse(s.db.pending());assertEquals(good+"超",s.db.local(bad).getString("note"));
  int attempts=link.attempts;assertTrue(attempts>=2);
  Sync.push(s.db,link);assertEquals(attempts,link.attempts);
  s.db.updateLocal(bad,s.db.local(bad).put("note",good));assertTrue(s.db.pending());Sync.push(s.db,link);
  assertEquals(31,link.count);assertEquals(0,s.db.count("SELECT count(*) FROM sync_issues"));
 }
 @Test public void legacyRejectIsolated()throws Exception{
  MixedSync52 link=new MixedSync52();link.legacy=true;
  String id=fakeSync52("旧版拒绝");for(int i=0;i<30;i++)fakeSync52("正常");
  assertTrue(Sync.push(s.db,link));assertEquals(30,link.count);assertFalse(s.db.pending());
  assertTrue(link.attempts<=14);assertNotNull(s.db.local(id));assertEquals(9,s.db.seq());
  link.legacy=false;s.db.updateLocal(id,s.db.local(id).put("note","修正"));
  assertTrue(Sync.push(s.db,link));assertEquals(31,link.count);
 }
 @Test public void syncAuthErrorNotQuarantined()throws Exception{
  Stub link=new Stub(){@Override String post(String path,String body)throws Exception{throw new Sync.Rejected(403);}};
  fakeSync52("有效");
  try{Sync.push(s.db,link);fail();}catch(Sync.Rejected denied){assertEquals(403,denied.status);}
  assertTrue(s.db.pending());assertEquals(0,s.db.count("SELECT count(*) FROM sync_issues"));
 }
 @Test public void syncFieldBoundaries()throws Exception{
  String max=new String(new char[512]).replace('\0','字');
  JSONObject row=new JSONObject().put("merchant",max).put("note",max).put("date","2028-02-29")
     .put("time","23:59:59").put("category","学习科研/AI/ChatGPT").put("amount","999999999.99");
  assertEquals("",SyncFields.error(row));
  for(String key:new String[]{"merchant","note","project","channel","category"}){
   int len=key.equals("merchant")||key.equals("note")?512:200;
   JSONObject fields=new JSONObject().put(key,max.substring(0,len));
   assertEquals("",SyncFields.error(fields,true));
   assertFalse(SyncFields.error(fields.put(key,max.substring(0,len)+"超"),true).isEmpty());
  }
  for(String[] bad:new String[][]{{"time","24:00"},{"date","2027-02-29"},{"type","未知"},{"amount","0"},{"amount","1.234"},{"amount","1000000000"}})
   assertFalse(SyncFields.error(new JSONObject().put(bad[0],bad[1]),true).isEmpty());
 }
 @Test public void editRejectedThenRemoved()throws Exception{
  Stub link=new Stub(){
   @Override String post(String path,String body)throws Exception{
    if(path.equals("/edit"))throw new Sync.Rejected(400);
    if(path.equals("/changes"))return removed52(98).put("more",false).toString();
    return super.post(path,body);
   }
  };
  sample("mirror","2028-02-29","支出","交通",400,"10:20");
  s.db.editMirror(98,new JSONObject().put("note","保留我"),false);
  Sync.push(s.db,link);Sync.push(s.db,link);
  assertEquals(1,s.db.issueCount());assertNotNull(s.db.issueRow("D:98"));assertNull(s.db.issueRow("#98"));
  assertEquals("保留我",s.db.issueRow("D:98").getString("note"));
  assertFalse(s.db.pending());
 }
 @Test public void legacyQuarantineRepairedInSheet()throws Exception{
  MixedSync52 link=new MixedSync52();link.legacy=true;
  String id=fakeSync52("旧版拒绝");
  Sync.push(s.db,link);
  JSONObject original=s.db.issueRow("L:"+id);
  assertNotNull(original);
  JSONObject fixed=new JSONObject(original.toString()).put("note","已核对").put("amount","12.00");
  assertTrue(SyncIssues.repair(s.db,"L:"+id,original,fixed));
  assertFalse(SyncIssues.repair(s.db,"L:"+id,original,fixed));
  assertTrue(Sync.push(s.db,link));assertEquals(1,link.count);assertEquals(0,s.db.issueCount());
 }
 @Test public void syncSideTableLazyUpgrade()throws Exception{
  sample("seed","2028-02-29","支出","交通",500,"11:12");
  int version=s.db.getReadableDatabase().getVersion();
  s.db.getWritableDatabase().execSQL("DROP TABLE sync_issues");
  assertEquals(1,LedgerExport.summarize(s.db,null,null).count);
  s.db.close();
  assertEquals(0,s.db.issueCount());assertEquals(version,s.db.getReadableDatabase().getVersion());
  assertEquals(1,LedgerExport.summarize(s.db,null,null).count);
 }

 Journal.Item importItem(String merchant,String clock){
  Journal.Item i=new Journal.Item();i.date="2024-02-29";i.time=clock;i.amount="12.50";i.cat="餐饮";i.title=merchant;return i;
 }
 @Test public void importTaskDoesNotSubmitTwice(){
  java.util.List<Journal.Item> task=java.util.Arrays.asList(importItem("甲面馆","10:05:00"),importItem("乙面馆","10:10:00"));
  task.get(1).selected=false;
  s.saveParsed(task,"文字识别",null);s.saveParsed(task,"文字识别",null);
  assertEquals(1,s.db.count("SELECT count(*) FROM entries"));
  java.util.List<Journal.Item> next=java.util.Arrays.asList(importItem("甲面馆","10:05:00"),importItem("乙面馆","10:10:00"));
  s.preview(next,"文字识别",null);
  assertFalse(next.get(0).selected);assertTrue(next.get(1).selected);
  View prompt=dialog().getWindow().getDecorView();
  TextView warn=find(prompt,TextView.class,"疑似重复 · 本机账单");
  assertNotNull(warn);tap(warn);assertTrue(next.get(0).selected);
  tap(find(prompt,TextView.class,"确认入账（2 笔）"));
  assertEquals(3,s.db.count("SELECT count(*) FROM entries"));
 }
 @Test public void importShotRetryAndAtomicCleanup()throws Exception{
  String id=java.util.UUID.randomUUID().toString();
  java.io.File f=ReceiptFiles.file(s.db,id);
  assertTrue(f.createNewFile());
  android.database.sqlite.SQLiteDatabase sql=s.db.getWritableDatabase();
  sql.execSQL("INSERT INTO shots VALUES(?,?,?,?)",new Object[]{id,1,"已识别","test"});
  java.util.List<Journal.Item> batch=java.util.Arrays.asList(importItem("甲面馆","10:05:00"),importItem("乙面馆","10:10:00"));
  sql.execSQL("CREATE TRIGGER fail_import BEFORE INSERT ON entries WHEN (SELECT COUNT(*) FROM entries)>0 BEGIN SELECT RAISE(ABORT,'fail'); END");
  s.saveParsed(batch,"截图识别",id);
  assertEquals(0,s.db.count("SELECT count(*) FROM entries"));assertTrue(f.exists());assertEquals(1,s.shotCount());
  sql.execSQL("DROP TRIGGER fail_import");
  batch.get(1).selected=false;
  s.saveParsed(batch,"截图识别",id);assertFalse(f.exists());assertEquals(0,s.shotCount());
  s.saveParsed(java.util.Arrays.asList(importItem("甲面馆","10:05:00"),importItem("乙面馆","10:10:00")),"截图识别",id);
  assertEquals(1,s.db.count("SELECT count(*) FROM entries"));
  // Simulate process death after SQLite committed, before deleting the private image.
  assertTrue(f.createNewFile());
  sql.execSQL("INSERT INTO shots VALUES(?,?,?,?)",new Object[]{id,1,"已入账",""});
  s.saveParsed(java.util.Collections.singletonList(importItem("丙面馆","10:20:00")),"截图识别",id);
  assertEquals(1,s.db.count("SELECT count(*) FROM entries"));
  Main restored=Robolectric.buildActivity(Main.class).setup().get();
  assertFalse(f.exists());assertEquals(0,restored.db.count("SELECT count(*) FROM shots"));
 }

 @Test public void importNewScreenshotAfterPaymentAndEditLongName()throws Exception{
  JSONObject pay=new JSONObject().put("date","2024-02-29").put("time","15:18:02").put("merchant","面馆")
    .put("category","餐饮").put("type","支出").put("cents",1250).put("channel","微信支付");
  s.db.insertLocal("payment",pay);
  String id=java.util.UUID.randomUUID().toString();
  s.db.getWritableDatabase().execSQL("INSERT INTO shots VALUES(?,?,?,?)",new Object[]{id,1,"已识别","test"});
  Journal.Item copy=importItem("面馆","15:18:00");
  s.preview(java.util.Collections.singletonList(copy),"截图识别",id);
  assertFalse(copy.selected);dialog().dismiss();assertEquals(1,s.shotCount());
  String label=java.lang.String.join("",java.util.Collections.nCopies(600,"乙"));
  Journal.Item original=importItem(label,"18:45:00");boolean[] saved={false};
  s.editDraft(original,()->saved[0]=true);
  View sheet=dialog().getWindow().getDecorView();
  EditText name=find(sheet,EditText.class,label);
  assertNotNull(name);tap(text(sheet,"保存修改"));
  assertFalse(saved[0]);assertEquals(label,name.getText().toString());
  String valid=label.substring(0,120);name.setText(valid);tap(text(sheet,"保存修改"));
  assertTrue(saved[0]);assertEquals(valid,original.title);
  s.saveParsed(java.util.Collections.singletonList(original),"截图识别",id);
  assertEquals(0,s.shotCount());assertEquals(2,s.db.count("SELECT count(*) FROM entries"));
 }

 @Test public void importsCheckBatchMirrorPendingAndLocal()throws Exception{
  sample("mirror","2024-02-29","支出","餐饮",1250,"10:10:00");
  sample("local","2024-02-29","支出","餐饮",1250,"11:11:00");
  JSONObject row=new JSONObject().put("date","2024-02-29").put("time","12:12:14").put("type","支出").put("cents",1250).put("merchant","待核对");
  PayReview.table(s.db).execSQL("INSERT INTO pay_review VALUES(?,?,?,?,?)",new Object[]{"q",1,"test",1250,row.toString()});
  java.util.List<Journal.Item> batch=java.util.Arrays.asList(importItem("sample","10:10:00"),importItem("sample","11:11:00"),importItem("待核对","12:12:00"),importItem("新商户",""),importItem("新商户",""),importItem("sample","18:10:00"));
  s.preview(batch,"截图识别",null);
  for(int i:new int[]{0,1,2,4})assertFalse(batch.get(i).selected);
  assertTrue(batch.get(3).selected);assertTrue(batch.get(5).selected);
  for(String where:new String[]{"本机账单","电脑镜像","待确认付款","本次导入"})assertNotNull(text(sheetView(),"疑似重复 · "+where));
  tap(text(sheetView(),"确认入账（2 笔）"));assertEquals(3,s.db.count("SELECT count(*) FROM entries WHERE "+Store.LOCAL_ROWS));
  assertEquals(1,PayReview.count(s.db));
 }
 @Test public void importsRecheckBeforeCommitAndKeepInvalidText()throws Exception{
  Journal.Item item=importItem("sample","10:10:00");
  s.preview(java.util.Collections.singletonList(item),"文字识别",null);assertTrue(item.selected);
  sample("automatic","2024-02-29","支出","餐饮",1250,"10:10:00");
  tap(text(sheetView(),"确认入账（1 笔）"));
  assertFalse(item.selected);assertTrue(dialog().isShowing());dialog().dismiss();
  String original=java.lang.String.join("",java.util.Collections.nCopies(600,"甲"));
  item=importItem(original,"18:00:00");
  s.preview(java.util.Collections.singletonList(item),"文字识别",null);
  tap(text(sheetView(),"确认入账（1 笔）"));assertTrue(dialog().isShowing());
  assertEquals(original,item.title);assertEquals(1,s.db.count("SELECT count(*) FROM entries"));
  item.title="新商户";tap(text(sheetView(),"确认入账（1 笔）"));
  assertEquals(2,s.db.count("SELECT count(*) FROM entries"));
 }

 int exportPicker(Main main,String from,String to){
  main.launchExportPicker(from,to);
  ShadowActivity.IntentForResult pending=Shadows.shadowOf(main).getNextStartedActivityForResult();
  assertEquals(android.content.Intent.ACTION_CREATE_DOCUMENT,pending.intent.getAction());return pending.requestCode;
 }
 void exportCheck(Main main,int code,String... dates)throws Exception{
  java.io.File temp=java.io.File.createTempFile("exportCheck",".csv",main.getCacheDir());
  java.nio.file.Files.write(temp.toPath(),java.util.Collections.singletonList("keep"));
  android.net.Uri uri=android.net.Uri.parse("content://test/"+temp.getName());
  java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
  java.util.concurrent.atomic.AtomicInteger writes=new java.util.concurrent.atomic.AtomicInteger();
  Shadows.shadowOf(main.getContentResolver()).registerOutputStreamSupplier(uri,()->{
   writes.incrementAndGet();
   try{return new java.io.FileOutputStream(temp){
    @Override public void close()throws java.io.IOException{super.close();done.countDown();}
   };}catch(java.io.IOException ex){throw new RuntimeException(ex);}
  });
  main.onActivityResult(code,Activity.RESULT_OK,new android.content.Intent().setData(uri));
  if(dates.length==0){
   assertFalse(done.await(150,java.util.concurrent.TimeUnit.MILLISECONDS));assertEquals(0,writes.get());
   assertEquals(java.util.Collections.singletonList("keep"),java.nio.file.Files.readAllLines(temp.toPath()));return;
  }
  assertTrue(done.await(3,java.util.concurrent.TimeUnit.SECONDS));assertEquals(1,writes.get());
  java.util.List<String> rows=java.nio.file.Files.readAllLines(temp.toPath());
  assertEquals(1+dates.length,rows.size());assertTrue(rows.get(0).startsWith("\ufeff日期,时间,类型"));
  for(int i=0;i<dates.length;i++)assertTrue(rows.get(i+1),rows.get(i+1).startsWith("\""+dates[i]+"\","));
 }
 @Test public void exportOneShotSurvivesRotationAndRebuild()throws Exception{
  sample("first","2023-12-31","支出","餐饮",300,"10:00:00");
  sample("second","2024-01-01","收入","工资",1500,"11:00:00");
  sample("mirror","2024-02-29","支出","交通",600,"12:00:00");
  org.robolectric.android.controller.ActivityController<Main> ctl=Robolectric.buildActivity(Main.class).setup();
  int leap=exportPicker(ctl.get(),"2024-02-29","2024-02-29");
  Main rotated=ctl.recreate().get();
  exportCheck(rotated,leap,"2024-02-29");exportCheck(rotated,leap);
  int cross=exportPicker(rotated,"2023-12-31","2024-01-01");
  Bundle state=new Bundle();ctl.pause().saveInstanceState(state).stop().destroy();
  s.db.close();Store.instance=null;
  Main next=Robolectric.buildActivity(Main.class).create(state).start().restoreInstanceState(state).resume().visible().get();
  s=next;
  exportCheck(next,cross,"2024-01-01","2023-12-31");
  Main stale=Robolectric.buildActivity(Main.class).create(state).start().restoreInstanceState(state).resume().visible().get();
  exportCheck(stale,cross);
 }
 @Test public void exportCancelLossAndExplicitAll()throws Exception{
  sample("old","2023-12-31","收入","工资",1500,"10:00:00");
  sample("mirror","2024-02-29","支出","交通",600,"12:00:00");
  int first=exportPicker(s,"2024-02-29","2024-02-29");
  s.onActivityResult(first,Activity.RESULT_CANCELED,null);
  int next=exportPicker(s,"2023-12-31","2023-12-31");
  assertNotEquals(first,next);exportCheck(s,first);exportCheck(s,next,"2023-12-31");
  int lost=exportPicker(s,"2023-12-31","2023-12-31");
  exportCheck(Robolectric.buildActivity(Main.class).setup().get(),lost);
  int invalid=exportPicker(s,"2023-12-31","2023-12-31");
  s.onActivityResult(invalid,Activity.RESULT_OK,new android.content.Intent().setData(android.net.Uri.parse("file:///bad")));
  exportCheck(s,invalid);
  int all=exportPicker(s,null,null);exportCheck(s,all,"2024-02-29","2023-12-31");
 }

 @Test public void exportInvalidRangeAndStreamFailureNeverReplay()throws Exception{
  sample("first","2023-12-31","支出","餐饮",300,"10:00:00");
  assertNull(LedgerExport.Request.begin(s.db,"2023-02-29","2023-02-29"));
  assertNull(LedgerExport.Request.begin(s.db,"2024-01-01",null));
  assertNull(LedgerExport.Request.begin(s.db,"2024-01-01","2023-12-31"));
  int failCode=exportPicker(s,"2023-12-31","2023-12-31");
  android.net.Uri uri=android.net.Uri.parse("content://test/unwritable");
  java.util.concurrent.CountDownLatch fail=new java.util.concurrent.CountDownLatch(1);
  Shadows.shadowOf(s.getContentResolver()).registerOutputStreamSupplier(uri,()->{
   fail.countDown();throw new SecurityException("denied");
  });
  s.onActivityResult(failCode,Activity.RESULT_OK,new android.content.Intent().setData(uri));
  assertTrue(fail.await(3,java.util.concurrent.TimeUnit.SECONDS));exportCheck(s,failCode);
  int lost=exportPicker(s,"2023-12-31","2023-12-31");
  Bundle state=new Bundle();s.pendingExport.save(state);
  state.getBundle(LedgerExport.Request.KEY).remove("from");
  s.pendingExport=LedgerExport.Request.restore(state);
  assertNull(s.pendingExport);exportCheck(s,lost);
  int fresh=exportPicker(s,"2023-12-31","2023-12-31");
  exportCheck(s,fresh,"2023-12-31");
 }

 // ==================== F01-F09 前端界面与交互回归测试 ====================

 @Test public void f01DraftLifecycleAndProtection()throws Exception{
  Topics.put(s.db,"昔涟",false,java.util.Collections.emptyList(),false);
  Topics.put(s.db,"CP31",true,java.util.Collections.emptyList(),false);

  // 1) AI 档位 + 补写备注 + 金额 + 日期时间 + 可报销：重建 Activity 后原样恢复
  org.robolectric.android.controller.ActivityController<Main> ctl=Robolectric.buildActivity(Main.class).setup();
  Main a=ctl.get();
  a.openEntry(a.page,new android.graphics.PointF(-1,-1));frames(250);
  a.addCat="学习科研/AI/ChatGPT";a.addStep=2;a.addAmount="99.99";a.addReimbursable=true;
  a.addDate=a.calendarFor("2026-06-15");
  a.addDate.set(java.util.Calendar.HOUR_OF_DAY,19);a.addDate.set(java.util.Calendar.MINUTE,42);
  a.draftDateEdited=true;
  a.draw();frames(160);
  tap(text(a.col,"Pro"));
  a.addNote.setText("年付");frames(80);
  assertTrue(a.hasModifiedDraft());

  Bundle saved=new Bundle();
  ctl.pause().saveInstanceState(saved).stop().destroy();
  Main restored=Robolectric.buildActivity(Main.class).create(saved).start().restoreInstanceState(saved).resume().visible().get();
  frames(160);
  assertEquals(2,restored.addStep);
  assertEquals("99.99",restored.addAmount);
  assertEquals("支出",restored.addType);
  assertEquals("学习科研/AI/ChatGPT",restored.addCat);
  assertTrue(restored.addReimbursable);
  assertEquals("Pro",restored.addNote.tier);
  assertEquals("年付",restored.addNote.getText().toString());
  assertEquals("ChatGPT Pro · 年付",restored.addNote.value());
  assertEquals("2026-06-15 19:42",restored.fmt("yyyy-MM-dd HH:mm",restored.addDate.getTime()));

  // 2) Cos 角色与活动恢复
  restored.addCat="Cosplay/假发";restored.addRole="昔涟";restored.addProject="CP31";restored.draw();frames(120);
  Bundle cosSaved=new Bundle();
  restored.onSaveInstanceState(cosSaved);
  Main cosRestored=Robolectric.buildActivity(Main.class).create(cosSaved).start().restoreInstanceState(cosSaved).resume().visible().get();
  frames(120);
  assertEquals("Cosplay/假发",cosRestored.addCat);
  assertEquals("昔涟",cosRestored.addRole);
  assertEquals("CP31",cosRestored.addProject);

  // 3) 仅改报销或仅改日期均有保护；默认未改草稿不拦截
  cosRestored.cancelEntry();frames(120);
  assertEquals(0,cosRestored.addStep);
  // 取消后重建不复活
  Bundle afterCancel=new Bundle();
  cosRestored.onSaveInstanceState(afterCancel);
  Main cleanAfterCancel=Robolectric.buildActivity(Main.class).create(afterCancel).start().restoreInstanceState(afterCancel).resume().visible().get();
  assertEquals(0,cleanAfterCancel.addStep);

  cleanAfterCancel.openEntry(cleanAfterCancel.page,new android.graphics.PointF(-1,-1));frames(200);
  cleanAfterCancel.addCat="餐饮";cleanAfterCancel.addStep=2;cleanAfterCancel.draw();frames(100);
  assertFalse(cleanAfterCancel.hasModifiedDraft());
  cleanAfterCancel.addReimbursable=true;
  assertTrue(cleanAfterCancel.hasModifiedDraft());
  cleanAfterCancel.onNewIntent(new android.content.Intent(QuickWidget.IN));
  assertNotNull(text(sheetView(),"当前账单还没保存"));
  tap(text(sheetView(),"继续编辑"));
  assertEquals(2,cleanAfterCancel.addStep);

  // 仅改日期也有保护
  cleanAfterCancel.addReimbursable=false;
  assertFalse(cleanAfterCancel.hasModifiedDraft());
  cleanAfterCancel.addDate.add(java.util.Calendar.DATE,-1);
  assertTrue(cleanAfterCancel.hasModifiedDraft());
  cleanAfterCancel.onNewIntent(new android.content.Intent(TodayWidget.OPEN));
  assertNotNull(text(sheetView(),"当前账单还没保存"));
  tap(text(sheetView(),"继续编辑"));

  // 保存后重建不复活
  cleanAfterCancel.addAmount="18.00";
  cleanAfterCancel.saveQuick("支出","餐饮","18.00","午饭",cleanAfterCancel.addDate);frames(100);
  assertEquals(0,cleanAfterCancel.addStep);
  Bundle afterSave=new Bundle();
  cleanAfterCancel.onSaveInstanceState(afterSave);
  Main cleanAfterSave=Robolectric.buildActivity(Main.class).create(afterSave).start().restoreInstanceState(afterSave).resume().visible().get();
  assertEquals(0,cleanAfterSave.addStep);

  // 分享入口重建不重复导入
  android.content.Intent share=new android.content.Intent(android.content.Intent.ACTION_SEND)
    .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,"午饭 25元");
  org.robolectric.android.controller.ActivityController<Main> shareCtl=Robolectric.buildActivity(Main.class,share).setup();
  frames(160);
  Dialog firstShareDlg=dialog();assertNotNull(firstShareDlg);firstShareDlg.dismiss();
  Bundle shareState=new Bundle();
  shareCtl.pause().saveInstanceState(shareState).stop().destroy();
  Main shareRecreated=Robolectric.buildActivity(Main.class,share).create(shareState).start().restoreInstanceState(shareState).resume().visible().get();
  frames(160);
  assertNull(shareRecreated.pendingText);
  assertFalse(dialog()!=null&&dialog().isShowing()&&text(dialog().getWindow().getDecorView(),"核对识别结果")!=null);
 }

 @Test public void f02CategoryDeleteTwoStepAndVerification()throws Exception{
  sample("m1","2026-05-01","支出","餐饮",2000,"12:00");
  sample("m2","2026-05-02","支出","餐饮",3000,"12:30");
  sample("prev","2026-04-15","支出","餐饮",4000,"12:00");
  sample("inc","2026-05-03","收入","餐饮",5000,"12:00");
  s.db.insertLocal("claim1",new JSONObject().put("date","2026-05-04").put("time","13:00")
    .put("type","支出").put("category","餐饮").put("amount","60.00").put("cents",6000)
    .put("merchant","差旅餐").put("reimbursable",true));
  s.db.includeReimbursable(false);
  s.month=s.calendarFor("2026-05-01");s.statsIncome=false;s.home(1);frames(200);

  // 打开删除弹窗：默认选中本月，只有 取消 + 单一危险按钮，点选范围不会立即删除
  s.deleteCategory("餐饮");frames(160);
  View sheet=sheetView();
  assertNotNull(text(sheet,"取消"));
  assertNotNull(text(sheet,"删除本月 2 笔"));
  assertNull(text(sheet,"删除全部 3 笔"));
  tap((View)text(sheet,"全部时间（含历史月份）").getParent().getParent());frames(80);
  assertNotNull(text(sheet,"继续确认全部 3 笔"));
  assertEquals(5,s.db.count("SELECT count(*) FROM entries"));
  tap(text(sheet,"取消"));frames(80);
  assertEquals(5,s.db.count("SELECT count(*) FROM entries"));

  // 确认仅删本月：保留上月、报销项与收入方向
  s.deleteCategory("餐饮");frames(120);
  tap(text(sheetView(),"删除本月 2 笔"));frames(120);
  assertNull(s.db.local("m1"));assertNull(s.db.local("m2"));
  assertNotNull(s.db.local("prev"));
  assertNotNull(s.db.local("claim1"));
  assertNotNull(s.db.local("inc"));

  // 全部时间需二次确认，且确认前检测 ID 集合变化
  sample("m3","2026-05-06","支出","餐饮",1500,"12:00");
  s.deleteCategory("餐饮");frames(120);
  View step1=sheetView();
  tap((View)text(step1,"全部时间（含历史月份）").getParent().getParent());frames(80);
  tap(text(step1,"继续确认全部 2 笔"));frames(120);
  View step2=sheetView();
  assertNotNull(text(step2,"确认删除全部时间的「餐饮」支出？"));
  assertNotNull(text(step2,"删除全部 2 笔"));
  // 在二次确认前插入新账单 -> 应拦截并重新展示
  sample("m4","2026-05-07","支出","餐饮",1000,"12:00");
  tap(text(step2,"删除全部 2 笔"));frames(120);
  assertNotNull(s.db.local("prev"));assertNotNull(s.db.local("m3"));assertNotNull(s.db.local("m4"));
  // 重新走完整二次确认删除全部 3 笔支出，仍不误伤收入与被排除的报销项
  View refreshed=sheetView();
  tap((View)text(refreshed,"全部时间（含历史月份）").getParent().getParent());frames(80);
  tap(text(refreshed,"继续确认全部 3 笔"));frames(120);
  tap(text(sheetView(),"删除全部 3 笔"));frames(120);
  assertNull(s.db.local("prev"));assertNull(s.db.local("m3"));assertNull(s.db.local("m4"));
  assertNotNull(s.db.local("inc"));
  assertNotNull(s.db.local("claim1"));
 }

 @Test public void f03PayReviewLiveRefreshAndNoLeak()throws Exception{
  Store d=s.db;long t=System.currentTimeMillis();
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",true).putBoolean(PayReview.REVIEW,true).apply();
  PayReview.accept(d,false,"miss","支付宝",t,t,new String[]{"","瑞幸","餐饮"});
  PayReview.accept(d,false,"other","微信支付",t+100,t+100,new String[]{"15.00","超市","购物"});
  PayReview.list(s);frames(200);
  Dialog dlg=dialog();assertTrue(dlg.isShowing());
  ListView lv=find(dlg.getWindow().getDecorView(),ListView.class,null);assertNotNull(lv);
  assertEquals(2,lv.getAdapter().getCount());
  assertNotNull(text(dlg.getWindow().getDecorView(),"共 2 笔 · 确认后才会计入账本"));
  View missCard=lv.getAdapter().getView(1,null,lv);
  assertFalse(text(missCard,"确认记账").isEnabled());

  // 另一渠道补齐 ¥29.50 -> 弹窗原地刷新，无需重开即可确认
  PayReview.accept(d,false,"fill","支付宝",t+200,t,new String[]{"29.50","瑞幸","餐饮"});
  frames(200);
  assertTrue(dlg.isShowing());
  View updatedCard=lv.getAdapter().getView(1,null,lv);
  assertTrue(text(updatedCard,"确认记账").isEnabled());
  assertTrue(text(updatedCard,PayReview.summary(PayReview.get(d,"miss")))!=null);

  // 通知栏外部处理 other -> 原卡自动移除且数量更新
  assertTrue(PayReview.finish(d,"other",null,true));
  frames(200);
  assertEquals(1,lv.getAdapter().getCount());
  assertNotNull(text(dlg.getWindow().getDecorView(),"共 1 笔 · 确认后才会计入账本"));

  // 快速连点确认记账 -> 只入账一次并自动关闭弹窗
  View lastCard=lv.getAdapter().getView(0,null,lv);
  TextView saveBtn=text(lastCard,"确认记账");
  assertTrue(saveBtn.performClick());
  saveBtn.performClick();
  frames(200);
  assertEquals(1,d.count("SELECT count(*) FROM entries"));
  assertFalse(dlg.isShowing());
  assertEquals(0,PayReview.openDialogs);
  // 关闭后再次触发 reviewChanged 不崩溃、不残留打开弹窗
  PayReview.changed(d);frames(120);
  assertFalse(dlg.isShowing());
 }

 @Test public void f04StatsPlotKeyboardAndA11y()throws Exception{
  sample("d1","2026-05-01","支出","餐饮",1200,"08:15");
  sample("d31","2026-05-31","支出","餐饮",3400,"20:00");
  s.month=s.calendarFor("2026-05-10");s.period=Screen.YEARLY;s.statsIncome=false;s.home(1);frames(250);
  StatsPanel.Plot yearPlot=find(s.col,StatsPanel.Plot.class,null);assertNotNull(yearPlot);
  assertTrue(yearPlot.isFocusable());
  // 模拟退款柱值以验证读屏描述覆盖零值、普通与退款
  yearPlot.a.days[0]=1000;yearPlot.a.days[1]=0;yearPlot.a.days[2]=-500;
  android.view.accessibility.AccessibilityNodeProvider provider=yearPlot.getAccessibilityNodeProvider();
  assertNotNull(provider);
  android.view.accessibility.AccessibilityNodeInfo n0=provider.createAccessibilityNodeInfo(0);
  android.view.accessibility.AccessibilityNodeInfo n1=provider.createAccessibilityNodeInfo(1);
  android.view.accessibility.AccessibilityNodeInfo n2=provider.createAccessibilityNodeInfo(2);
  android.view.accessibility.AccessibilityNodeInfo n11=provider.createAccessibilityNodeInfo(11);
  assertTrue(n0.getContentDescription().toString().contains("¥10.00"));
  assertTrue(n1.getContentDescription().toString().contains("无支出"));
  assertTrue(n2.getContentDescription().toString().contains("退款 ¥5.00"));
  assertTrue(n11.getContentDescription().toString().contains("12月"));

  // 键盘选择首尾及下钻：年 -> 月 -> 日
  assertTrue(yearPlot.onKeyDown(KeyEvent.KEYCODE_MOVE_HOME,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MOVE_HOME)));
  assertEquals(0,yearPlot.selectedBar);
  assertTrue(yearPlot.onKeyDown(KeyEvent.KEYCODE_MOVE_END,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MOVE_END)));
  assertEquals(11,yearPlot.selectedBar);
  yearPlot.selectBar(4); // 2026年5月
  assertTrue(yearPlot.onKeyDown(KeyEvent.KEYCODE_ENTER,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER)));
  frames(200);
  assertEquals(Screen.MONTHLY,s.period);assertEquals("2026-05",s.ym());

  StatsPanel.Plot monthPlot=find(s.col,StatsPanel.Plot.class,null);assertNotNull(monthPlot);
  assertTrue(monthPlot.onKeyDown(KeyEvent.KEYCODE_MOVE_HOME,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MOVE_HOME)));
  assertEquals(0,monthPlot.selectedBar);
  assertTrue(monthPlot.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT)));
  assertEquals(1,monthPlot.selectedBar); // 0 值日期
  assertTrue(monthPlot.getContentDescription().toString().contains("无支出"));
  assertTrue(monthPlot.onKeyDown(KeyEvent.KEYCODE_MOVE_END,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MOVE_END)));
  assertEquals(30,monthPlot.selectedBar); // 5月31日
  assertTrue(monthPlot.onKeyDown(KeyEvent.KEYCODE_ENTER,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_ENTER)));
  frames(200);
  assertEquals(Screen.DAILY,s.period);assertEquals("2026-05-31",s.fmt("yyyy-MM-dd",s.month.getTime()));

  // 日视图选中柱子不出现无效“查看明细”入口
  StatsPanel.Plot dayPlot=find(s.col,StatsPanel.Plot.class,null);assertNotNull(dayPlot);
  dayPlot.selectBar(20);
  assertFalse(dayPlot.info.getText().toString().contains("查看明细"));
  assertFalse(dayPlot.info.isClickable());
 }

 @Test @Config(qualifiers="w320dp-h568dp-mdpi") public void f06TagContrastAndNarrowReimbursableRow()throws Exception{
  try{
   for(AppTheme.Spec spec:AppTheme.ALL){
    AppTheme.set(s,spec.id);
    assertSame(spec.palette,Screen.PALETTE);
    for(int c:spec.palette){
     int bg=AppTheme.tagBg(c),fg=AppTheme.tagText(c,bg);
     double ratio=AppTheme.contrast(fg,bg);
     assertTrue(spec.name+" contrast="+ratio,ratio>=4.5);
    }
    int mutedBg=AppTheme.tagBg(Screen.MUTED),mutedFg=AppTheme.tagText(Screen.MUTED,mutedBg);
    assertTrue(spec.name+" muted contrast",AppTheme.contrast(mutedFg,mutedBg)>=4.5);
   }
   // 320dp 窄屏检查三级分类带报销与大金额不被挤掉
   AppTheme.set(s,AppTheme.CYRENE);
   s.db.insertLocal("ai3",new JSONObject().put("date",s.ym()+"-08").put("time","14:30")
     .put("type","支出").put("category","学习科研/AI/ChatGPT").put("amount","1234.56").put("cents",123456)
     .put("merchant","ChatGPT Pro · 年度订阅").put("note","ChatGPT Pro · 年度订阅").put("reimbursable",true));
   s.db.includeReimbursable(true);
   s.home(0);frames(200);
   Screen.Transactions ad=(Screen.Transactions)s.currentAdapter;
   View row=ad.getView(0,null,s.currentList);
   int w=View.MeasureSpec.makeMeasureSpec(s.dp(288),View.MeasureSpec.EXACTLY);
   row.measure(w,View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
   row.layout(0,0,row.getMeasuredWidth(),row.getMeasuredHeight());
   Screen.Holder h=(Screen.Holder)row.getTag();
   assertEquals(View.VISIBLE,h.claim.getVisibility());
   assertTrue(h.claim.getWidth()>0);
   assertTrue(h.side.getWidth()>0);
   assertTrue(h.side.getRight()<=h.row.getWidth());
   assertTrue(AppTheme.contrast(h.note.getCurrentTextColor(),AppTheme.tagBg(s.catColor("学习科研")))>=4.5);
  }finally{AppTheme.set(s,AppTheme.QINGJIAN);}
 }

 @Test public void f07MultiSelectAnchorAndDockedBar()throws Exception{
  String ym=s.ym();
  android.database.sqlite.SQLiteDatabase sql=s.db.getWritableDatabase();
  sql.beginTransaction();
  try{
   for(int i=0;i<80;i++){
    int day=1+(i%28);
    sample("b"+i,String.format(java.util.Locale.US,"%s-%02d",ym,day),"支出","餐饮",100+i,String.format(java.util.Locale.US,"%02d:%02d",i/60,i%60));
   }
   sql.setTransactionSuccessful();
  }finally{sql.endTransaction();}
  s.limit=80;s.draw();frames(200);
  s.currentList.setSelectionFromTop(60,0);frames(120);
  int beforePos=s.currentList.getFirstVisiblePosition();
  assertTrue("Expected scrolled position >= 55, got "+beforePos,beforePos>=55);

  // 长按进入多选：不跳回 0，且选择栏固定在列表外（selectionDock），不在滚动头 col 内
  Screen.Entry target=s.currentAdapter.getItem(59);
  s.enterSelection(target);frames(120);
  assertTrue(s.selecting);
  assertEquals(View.VISIBLE,s.selectionDock.getVisibility());
  assertNotNull(text(s.selectionDock,"已选 1 笔"));
  assertNull(text(s.col,"已选 1 笔"));
  assertTrue(s.currentList.getFirstVisiblePosition()>=55);

  // 全选与取消均保持当前滚动位置
  tap(text(s.selectionDock,"全选"));frames(80);
  assertEquals(80,s.selected.size());
  assertTrue(s.currentList.getFirstVisiblePosition()>=55);
  tap(text(s.selectionDock,"取消"));frames(80);
  assertFalse(s.selecting);
  assertEquals(View.GONE,s.selectionDock.getVisibility());
  assertTrue(s.currentList.getFirstVisiblePosition()>=55);

  // 删除锚点记录后，刷新仍停留在原位置附近，不回顶
  int anchorIdx=s.currentList.getFirstVisiblePosition()-s.currentList.getHeaderViewsCount();
  Screen.Entry anchorEntry=s.currentAdapter.getItem(anchorIdx);
  s.enterSelection(anchorEntry);frames(80);
  s.performBatchDelete();frames(200);
  assertFalse(s.selecting);
  assertTrue("After deleting anchor row, pos should stay near "+anchorIdx+" got "+s.currentList.getFirstVisiblePosition(),
    s.currentList.getFirstVisiblePosition()>=50);

  // 日历列表多选同样使用固定选择栏
  s.home(Screen.CALENDAR);frames(160);
  if(s.currentAdapter.getCount()>0){
   s.enterSelection(s.currentAdapter.getItem(0));frames(80);
   assertEquals(View.VISIBLE,s.selectionDock.getVisibility());
   assertNotNull(text(s.selectionDock,"已选 1 笔"));
   s.exitSelection();assertEquals(View.GONE,s.selectionDock.getVisibility());
  }
 }

 @Test public void f08PreserveContextOnDateSwitch()throws Exception{
  sample("apr","2026-04-05","支出","学习科研/AI/ChatGPT",14000,"10:00");
  sample("may","2026-05-05","支出","学习科研/AI/ChatGPT",15000,"10:00");
  sample("jun","2026-06-05","支出","学习科研/AI/Gemini",16000,"10:00");
  sample("jul","2026-07-05","支出","餐饮/午饭",2500,"12:00");

  s.month=s.calendarFor("2026-04-01");s.period=Screen.MONTHLY;s.statsIncome=false;s.home(1);
  s.filter="学习科研";s.subFilter="AI";s.thirdFilter="ChatGPT";s.draw();frames(160);

  // 4月 -> 5月：均有 学习科研 › AI › ChatGPT，保持完整路径
  s.stepPeriod(1);frames(160);
  assertEquals("2026-05",s.ym());
  assertEquals("学习科研",s.filter);assertEquals("AI",s.subFilter);assertEquals("ChatGPT",s.thirdFilter);
  assertEquals(15000,s.load().thirds.get("ChatGPT").longValue());

  // 5月 -> 6月：缺 ChatGPT 但有 AI/Gemini，回退至最近有效父级 学习科研 › AI 并提示
  s.stepPeriod(1);frames(160);
  assertEquals("2026-06",s.ym());
  assertEquals("学习科研",s.filter);assertEquals("AI",s.subFilter);assertEquals("",s.thirdFilter);
  assertTrue(ShadowToast.getTextOfLatestToast().contains("ChatGPT"));
  assertEquals(16000,s.load().parts.get("AI").longValue());

  // 6月 -> 7月：缺学习科研，回退至总览并提示
  s.stepPeriod(1);frames(160);
  assertEquals("2026-07",s.ym());
  assertEquals("",s.filter);assertEquals("",s.subFilter);assertEquals("",s.thirdFilter);
  assertTrue(ShadowToast.getTextOfLatestToast().contains("学习科研"));
  assertEquals(2500,s.load().gross);

  // 明细页“仅当月”搜索换月保留关键词和收支方向；全时间搜索不受影响
  s.month=s.calendarFor("2026-04-01");s.home(0);
  s.query="ChatGPT";s.allTime=false;s.flow="all";s.draw();frames(120);
  assertEquals(1,s.load().hits);
  s.stepMonth(1);frames(120);
  assertEquals("2026-05",s.ym());
  assertEquals("ChatGPT",s.query);assertFalse(s.allTime);assertEquals("all",s.flow);
  assertEquals(1,s.load().hits);
  // 全时间搜索仍覆盖 4月+5月 共 2 笔
  s.allTime=true;assertEquals(2,s.load().hits);
 }

 static java.util.Map<Integer,String> remoteClickActions(RemoteViews rv)throws Exception{
  java.util.Map<Integer,String> map=new java.util.HashMap<>();
  java.lang.reflect.Field f=RemoteViews.class.getDeclaredField("mActions");f.setAccessible(true);
  java.util.List<?> actions=(java.util.List<?>)f.get(rv);
  if(actions==null)return map;
  for(Object act:actions){
   if(!act.getClass().getSimpleName().contains("Click"))continue;
   java.lang.reflect.Field vf=null;
   for(Class<?> c=act.getClass();c!=null&&vf==null;c=c.getSuperclass()){
    // Android 15's RemoteViews.Action stores the target in mViewId.
    for(String idField:new String[]{"mViewId","viewId"}){
     try{vf=c.getDeclaredField(idField);break;}catch(NoSuchFieldException ignored){}
    }
   }
   if(vf==null)continue;
   vf.setAccessible(true);int vid=vf.getInt(act);
   PendingIntent pi=null;
   for(java.lang.reflect.Field af:act.getClass().getDeclaredFields()){
    af.setAccessible(true);Object val=af.get(act);
    if(val instanceof PendingIntent){pi=(PendingIntent)val;break;}
    if(val instanceof RemoteViews.RemoteResponse){
     java.lang.reflect.Field pf=RemoteViews.RemoteResponse.class.getDeclaredField("mPendingIntent");
     pf.setAccessible(true);pi=(PendingIntent)pf.get(val);break;
    }
   }
   if(pi!=null)map.put(vid,Shadows.shadowOf(pi).getSavedIntent().getAction());
  }
  return map;
 }

 @Test public void f09TodayWidgetEmptyQuickEntryAndRestore()throws Exception{
  String day="2026-05-20";
  TodayWidget.Summary empty=new TodayWidget.Summary();empty.rank();
  TodayWidget.Summary filled=new TodayWidget.Summary();
  filled.add("支出","餐饮",2800,"12:10","面馆","");filled.rank();

  int[][] sizes={{160,160},{320,150},{380,260}}; // 2x2, 4x2, 5x3
  for(int[] sz:sizes){
   // 空态：today_empty 单独绑定 QuickWidget.OUT，today_card 绑定 TodayWidget.OPEN
   java.util.Map<Integer,String> emptyClicks=remoteClickActions(TodayWidget.render(s,empty,day,sz[0],sz[1],1,1));
   assertEquals("size "+sz[0]+"x"+sz[1],TodayWidget.OPEN,emptyClicks.get(R.id.today_card));
   assertEquals("size "+sz[0]+"x"+sz[1],QuickWidget.OUT,emptyClicks.get(R.id.today_empty));
   if(sz[1]>=195)assertEquals(QuickWidget.OUT,emptyClicks.get(R.id.today_sub));

   // 有账态：显式恢复 today_empty 与 today_sub 点击为 TodayWidget.OPEN，防止 RemoteViews 复用残留
   java.util.Map<Integer,String> filledClicks=remoteClickActions(TodayWidget.render(s,filled,day,sz[0],sz[1],1,1));
   assertEquals(TodayWidget.OPEN,filledClicks.get(R.id.today_card));
   assertEquals(TodayWidget.OPEN,filledClicks.get(R.id.today_empty));
   if(sz[1]>=195)assertEquals(TodayWidget.OPEN,filledClicks.get(R.id.today_sub));

   // 再次清空：重新绑定为 QuickWidget.OUT
   java.util.Map<Integer,String> emptyAgain=remoteClickActions(TodayWidget.render(s,empty,day,sz[0],sz[1],1,1));
   assertEquals(QuickWidget.OUT,emptyAgain.get(R.id.today_empty));
   if(sz[1]>=195)assertEquals(QuickWidget.OUT,emptyAgain.get(R.id.today_sub));
  }

  // 冷启动 QuickWidget.OUT 进入记一笔，已有修改草稿时仍受保护
  Main cold=Robolectric.buildActivity(Main.class,new android.content.Intent(QuickWidget.OUT)).setup().get();
  assertEquals(1,cold.addStep);assertEquals("支出",cold.addType);
  cold.addStep=2;cold.addCat="餐饮";cold.addAmount="45";cold.draw();frames(120);
  cold.onNewIntent(new android.content.Intent(QuickWidget.OUT));
  assertNotNull(text(sheetView(),"当前账单还没保存"));
 }
 // 1.3.53: an independent event is not a replay just because it has the same amount.
 Store pay53(boolean review){
  Store d=s.db;
  d.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean("active",true)
   .putBoolean(PayReview.REVIEW,review).putBoolean("includeTransfers",true).apply();
  return d;
 }
 static String[] bill53(String label,String number){
  return PagePayParser.identify(new String[]{"25.00","面馆","餐饮"},label+"："+number);
 }
 @Test public void pay53SameShopSeparateEvents()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  for(boolean page:new boolean[]{true,false}){
   String channel=page?"微信支付":"支付宝",k=page?"page53":"notice53";
   String[] f={page?"22.00":"27.00","面馆","餐饮"};
   PayReview.accept(d,page,k,channel,t,t,f);
   PayReview.accept(d,page,k,channel,t,t,f);
   PayReview.accept(d,page,k+"b",channel,t+12000,t+12000,f);
   PayReview.accept(d,page,k+"b",channel,t+12000,t+12000,f);
   assertNotNull(d.local(k));assertNull(d.local(k+"b"));assertEquals(1,PayReview.count(d));
   JSONObject candidate=PayReview.get(d,k+"b");assertNotNull(candidate);
   assertTrue(candidate.getString("similarPayment").contains(channel));
   assertFalse(candidate.getString("ref").equals(d.local(k).getString("ref")));
   assertTrue(PayReview.finish(d,k+"b",null,!page));assertFalse(PayReview.finish(d,k+"b",null,false));
   if(page){assertNotNull(d.local(k+"b"));assertFalse(d.local(k+"b").has("similarPayment"));}
   else assertNull(d.local(k+"b"));
   PayReview.accept(d,page,k+"b",channel,t+12000,t+12000,f);
   assertEquals(0,PayReview.count(d));
  }
  assertEquals(3,d.count("SELECT count(*) FROM entries"));assertEquals(7100,s.load().gross);
 }
 @Test public void pay53TransactionProofAndPartialNumbers()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  String[] first=bill53("交易单号","TX00000001"),other=bill53("交易号","TX00000002");
  PayReview.accept(d,true,"a","微信支付",t,t,first);
  PayReview.accept(d,false,"a2","微信支付",t+10,t,first);
  PayReview.accept(d,true,"b","微信支付",t+30,t,other);
  assertNotNull(d.local("b"));assertEquals(0,PayReview.count(d));
  PayReview.accept(d,false,"plain","微信支付",t,t,new String[]{"25","面馆","餐饮"});
  assertNotNull(PayReview.get(d,"plain"));
  PayReview.accept(d,false,"different-bank-ref","银行",t,t,bill53("流水号","00000012"));
  PayReview.accept(d,false,"different-kind","微信支付",t,t,bill53("商户订单号","12345678"));
  assertEquals(3,PayReview.count(d));
  PayReview.accept(d,true,"repeatBank","银行",t,t,bill53("流水号","00000012"));
  assertEquals(3,PayReview.count(d));assertEquals(2,d.count("SELECT count(*) FROM entries"));
  assertEquals("",PagePayParser.reference(bill53("交易单号","123456******")));
  assertEquals("",PagePayParser.reference(bill53("交易单号","123456…")));
 }
 @Test public void pay53AmbiguityAcrossSyncAndRestart()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  String[] f={"21","超市","购物"};
  PayReview.accept(d,true,"first","微信支付",t,t,f);
  JSONObject original=d.local("first");d.confirmLocal("first",45,original,original.toString());
  PayReview.accept(d,false,"maybe","银行卡",t+1000,t+1000,f);
  assertEquals(1,PayReview.count(d));assertEquals(2100,s.load().gross);
  d.close();assertNotNull(PayReview.get(d,"maybe"));
  PayReview.accept(d,false,"maybe","银行卡",t+1000,t+1000,f);
  assertEquals(1,PayReview.count(d));assertTrue(PayReview.finish(d,"maybe",null,false));
  assertEquals(4200,s.load().gross);
  JSONArray batch=Sync.prepare(d,new java.util.ArrayList<>(),new java.util.ArrayList<>());
  assertEquals(1,batch.length());assertFalse(batch.getJSONObject(0).has("similarPayment"));
  assertFalse(original.getString("ref").equals(batch.getJSONObject(0).getString("ref")));
  assertEquals(2100,d.mirrorRow(45).getLong("cents"));
 }
 @Test public void pay53AmbiguousReviewDoesNotMutateFirst()throws Exception{
  Store d=pay53(true);long t=System.currentTimeMillis();String ch="支付宝";
  String[] f={"8.80","便利店","购物"};
  PayReview.accept(d,false,"old",ch,t,t,f);
  PayReview.accept(d,false,"new",ch,t+40,t+40,f);
  assertEquals(2,PayReview.count(d));assertFalse(PayReview.get(d,"old").has("similarPayment"));
  assertTrue(PayReview.get(d,"new").has("similarPayment"));
  assertTrue(PayReview.finish(d,"old",null,true));
  assertTrue(PayReview.finish(d,"new",null,false));
  assertNull(d.local("old"));assertEquals(880,d.local("new").getLong("cents"));
  PayReview.accept(d,true,"third",ch,t+50,t+50,f);
  assertNotNull(PayReview.get(d,"third"));assertEquals(880,s.load().gross);
 }
 @Test public void pay53PendingUiAndIgnore()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  String[] f={"15","面馆","餐饮"};
  PayReview.accept(d,true,"a","微信支付",t,t,f);
  PayReview.accept(d,true,"b","微信支付",t,t,f);
  s.home(0);frames(180);
  tap(text(s.col,"有 1 笔自动识别账单待确认 · 去核对 ›"));frames(180);
  ListView lv=find(sheetView(),ListView.class,null);
  View card=lv.getAdapter().getView(0,null,lv);
  assertNotNull(text(card,"疑似重复 · 60 秒内有同额记录"));
  assertNotNull(text(card,"另记一笔"));assertNotNull(text(card,"修改"));
  tap(text(card,"重复，忽略"));frames(160);
  assertEquals(0,PayReview.count(d));assertEquals(1500,s.load().gross);
  assertNull(d.local("b"));assertNotNull(d.local("a"));
 }
 @Test public void pay53SamePageCanImprovePayee()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  PayReview.accept(d,true,"p","微信支付",t,t,new String[]{"25","","待分类"});
  PayReview.accept(d,true,"p","微信支付",t,t,bill53("交易单号","11111111"));
  assertEquals("面馆",d.local("p").getString("merchant"));
  PayReview.accept(d,false,"echo","微信支付",t,t,bill53("交易单号","11111111"));
  assertEquals(1,d.count("SELECT count(*) FROM entries"));assertEquals(0,PayReview.count(d));
  PayReview.accept(d,true,"later","微信支付",t+1000,t+1000,new String[]{"25","","待分类"});
  assertNotNull(PayReview.get(d,"later"));
  PayReview.accept(d,true,"later","微信支付",t+1000,t+1000,bill53("交易单号","22222222"));
  assertEquals("面馆",PayReview.get(d,"later").getString("merchant"));
  assertEquals(1,PayReview.count(d));assertEquals(2500,s.load().gross);
 }
 PayAssist pay53Service(){
  s.db.prefs.edit().putBoolean(PayReview.PAGE,true).putBoolean(PayReview.REVIEW,false).apply();
  return Robolectric.buildService(PayAssist.class).create().get();
 }
 @Test public void pay53NewWindowSameAmount()throws Exception{
  PayAssist svc=pay53Service();
  try{
   String[] f=pay52WebView(svc,"支付成功","¥25.00\n商户：面馆");
   long token=svc.generation;
   svc.save(token,f);svc.save(token,f);
   assertEquals(1,s.db.count("SELECT count(*) FROM entries"));assertEquals(0,PayReview.count(s.db));
   svc.resetWindow();
   String[] next=pay52WebView(svc,"支付成功","¥25.00\n商户：面馆");
   svc.save(token,next);assertEquals(0,PayReview.count(s.db));
   svc.save(svc.generation,next);svc.save(svc.generation,next);
   assertEquals(1,s.db.count("SELECT count(*) FROM entries"));assertEquals(1,PayReview.count(s.db));
  }finally{svc.onDestroy();}
 }
 @Test public void pay53SameWindowReentry()throws Exception{
  PayAssist svc=pay53Service();
  try{
   String[] first=pay52WebView(svc,"支付成功","￥18\n商户名称：果茶店");
   svc.save(svc.generation,first);
   assertNull(svc.readRoot(svc.generation,null));
   svc.save(svc.generation,PayAssist.parseResult("微信支付",java.util.Arrays.asList("¥18.00","果茶店"),PayAssist.Result.PAYMENT,false));
   assertEquals(0,PayReview.count(s.db));
   assertNull(pay52WebView(svc,"待付款","¥18\n果茶店"));
   String[] second=pay52WebView(svc,"支付成功","￥18\n果茶店");
   svc.save(svc.generation,second);svc.save(svc.generation,second);
   assertEquals(1,s.db.count("SELECT count(*) FROM entries"));assertEquals(1,PayReview.count(s.db));
  }finally{svc.onDestroy();}
 }
 @Test public void pay53SamePageEnrichmentAndNewMerchant()throws Exception{
  PayAssist svc=pay53Service();
  try{
   svc.save(svc.generation,pay52WebView(svc,"支付成功","¥9.00"));
   String[] details=pay52WebView(svc,"支付成功","¥9\n商户名称：星巴克\n交易单号：61002001");
   svc.save(svc.generation,details);svc.save(svc.generation,details);
   svc.save(svc.generation,pay52WebView(svc,"支付成功","￥9.00"));
   assertEquals(1,s.db.count("SELECT count(*) FROM entries"));assertEquals(0,PayReview.count(s.db));
   try(android.database.Cursor rows=s.db.getReadableDatabase().rawQuery("SELECT data FROM entries",null)){
    assertTrue(rows.moveToFirst());assertEquals("星巴克",new JSONObject(rows.getString(0)).getString("merchant"));
   }
   svc.save(svc.generation,pay52WebView(svc,"支付成功","￥9.00\n商户名称：面馆"));
   assertEquals(2,s.db.count("SELECT count(*) FROM entries"));assertEquals(0,PayReview.count(s.db));
  }finally{svc.onDestroy();}
 }
 @Test public void pay53SeparateReferencesOnReusedWebView()throws Exception{
  PayAssist svc=pay53Service();
  try{
   for(String ref:new String[]{"90000001","90000002"}){
    String[] f=pay52WebView(svc,"支付成功","￥35.00\n商户名称：书店\n交易单号："+ref);
    svc.save(svc.generation,f);svc.save(svc.generation,f);
   }
   assertEquals(2,s.db.count("SELECT count(*) FROM entries"));assertEquals(0,PayReview.count(s.db));
   svc.save(svc.generation,pay52WebView(svc,"支付成功","¥12\n书店"));
   assertNull(pay52WebView(svc,"确认付款","¥12"));
   svc.save(svc.generation,pay52WebView(svc,"支付成功","¥12\n书店\n交易单号：90000003"));
   assertEquals(3,s.db.count("SELECT count(*) FROM entries"));assertEquals(1,PayReview.count(s.db));
  }finally{svc.onDestroy();}
 }
 @Test public void pay53SystemNotificationRepostAndNewOrder()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  Shadows.shadowOf(s.getApplication()).grantPermissions("android.permission.POST_NOTIFICATIONS");
  Listen listener=Robolectric.buildService(Listen.class).create().get();
  try{
   String pkg="com.eg.android.AlipayGphone";
   for(String info:new String[]{"","","，交易单号：2301001201","，交易单号：2301001202"}){
    Notification n=new Notification.Builder(s,"test").setContentTitle("支付宝").setContentText("支付成功 ¥"+(info.isEmpty()?"8.00":"16.00")+"，商户：面馆"+info).build();
    long at=t+(info.isEmpty()?0:2000);
    android.service.notification.StatusBarNotification post=new android.service.notification.StatusBarNotification(pkg,pkg,1,null,1000,1,0,n,android.os.Process.myUserHandle(),at);
    listener.onNotificationPosted(post);listener.onNotificationPosted(post);
    if(info.isEmpty())t+=1000;
   }
   listener.worker.submit(()->{}).get();
   assertEquals(3,d.count("SELECT count(*) FROM entries"));assertEquals(1,PayReview.count(d));
   assertEquals(4000,s.load().gross);
   NotificationManager nm=s.getSystemService(NotificationManager.class);
   for(android.service.notification.StatusBarNotification n:nm.getActiveNotifications())if(n.getId()==502){
    assertTrue(n.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE).toString().contains("疑似重复"));
    assertEquals(1,n.getNotification().actions.length);
    assertEquals("去核对",n.getNotification().actions[0].title.toString());
    assertTrue(PayReview.finish(d,n.getTag(),null,true));assertEquals(0,PayReview.count(d));return;
   }
   fail("missing duplicate review notification");
  }finally{listener.worker.shutdown();}
 }
 @Test public void pay53ConfirmCandidateOnceFromSheet()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  String[] f={"19","商店","购物"};
  PayReview.accept(d,true,"old","微信支付",t,t,f);
  PayReview.accept(d,false,"new","银行卡",t+1000,t+1000,f);
  PayReview.list(s);frames(120);
  ListView lv=find(sheetView(),ListView.class,null);
  View card=lv.getAdapter().getView(0,null,lv);
  TextView confirm=text(card,"另记一笔");
  assertTrue(confirm.performClick());confirm.performClick();frames(160);
  assertEquals(3800,s.load().gross);assertEquals(0,PayReview.count(d));
  assertEquals(2,d.count("SELECT count(*) FROM entries"));
  assertFalse(d.local("new").has("similarPayment"));
 }
 @Test public void pay53LateOrderSettlesUnconfirmedEcho()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  String[] identified=bill53("交易单号","TX00000051");
  PayReview.accept(d,false,"n","微信支付",t,t,identified);
  PayReview.accept(d,true,"p","微信支付",t,t,new String[]{"25","面馆","餐饮"});
  assertEquals(1,PayReview.count(d));
  PayReview.accept(d,true,"p","微信支付",t,t,identified);
  assertEquals(0,PayReview.count(d));assertFalse(PayReview.finish(d,"p",null,false));
  assertEquals(2500,s.load().gross);assertNull(d.local("p"));
 }
 @Test public void pay53KnownReceiptOutlivesWeakWindow()throws Exception{
  Store d=pay53(false);long t=System.currentTimeMillis();
  String[] f=bill53("交易单号","TX00000003");
  PayReview.accept(d,true,"a","微信支付",t,t,f);
  d.getWritableDatabase().execSQL("UPDATE pay_review SET at=? WHERE id='a'",new Object[]{t-65000});
  PayReview.accept(d,false,"same","微信支付",t,t,f);
  assertNull(d.local("same"));assertEquals(0,PayReview.count(d));
  PayReview.accept(d,true,"other","微信支付",t,t,new String[]{"25","面馆","餐饮"});
  assertNotNull(d.local("other"));assertEquals(0,PayReview.count(d));
 }
}
