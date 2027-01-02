package cn.qingjian.book;
import android.app.*;
import android.animation.*;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.graphics.drawable.shapes.RoundRectShape;
import android.view.*;
import android.view.animation.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.*;
import android.text.style.*;
import android.database.*;
import java.util.*;
import java.text.*;
import org.json.*;

abstract class Screen extends Activity{
 Store db;LinearLayout col;TextView status;int pad;boolean busy;
 static final int CALENDAR=2;
 static int TODAY_SPEND=0xffffc18a;
 int tab=0,limit=40,lastScreenKey=-1;
 boolean motionPage,editionPage,shotsPage,shotsFromAdd;
 String filter="",query="",flow="out";
 boolean selecting;final HashSet<String> selected=new HashSet<>();TextView selCount;
 Calendar month=Calendar.getInstance();
 static final int DAILY=0,MONTHLY=1,YEARLY=2;
 int period=MONTHLY;
 boolean statsIncome;
 String periodTitle(){return fmt(period==DAILY?"yyyy年M月d日":period==YEARLY?"yyyy年":"yyyy年M月",month.getTime());}
 void pickPeriod(){
  if(period==MONTHLY){pickMonth();return;}
  m().pickPrettyDate(period==YEARLY?"选择年份":"选择日期",fmt("yyyy-MM-dd",month.getTime()),null,null,true,period,
   date->{month=calendarFor(date);changeDateOnTab();});
 }
 void chooseDate(Calendar day,Runnable update){
  m().pickPrettyDate("选择日期",fmt("yyyy-MM-dd",day.getTime()),null,null,true,date->{
   Calendar picked=calendarFor(date);
   day.set(picked.get(Calendar.YEAR),picked.get(Calendar.MONTH),picked.get(Calendar.DATE));
   update.run();
  });
 }
 void stepPeriod(int delta){
  if(period==YEARLY)month.set(Calendar.DAY_OF_YEAR,1);
  if(period==MONTHLY)month.set(Calendar.DAY_OF_MONTH,1);
  month.add(period==DAILY?Calendar.DATE:period==MONTHLY?Calendar.MONTH:Calendar.YEAR,delta);
  changeDateOnTab();
 }
 boolean dateSwitchNotice;
 void changeDateOnTab(){
  clearSelection();limit=40;
  dateSwitchNotice=tab==1&&!filter.isEmpty();
  draw();
 }
 // 记一笔
 boolean addReimbursable,draftHasNoteState,draftDateEdited;
 final Topics topics=new Topics(this);
 String addProject=null,addRole="",subFilter="",thirdFilter="";
 String draftDateKey="",draftDefaultEvent="",draftTier="",draftExtraNote="";
 String chosenEvent(Calendar day){return addProject==null?Topics.activeFor(db,fmt("yyyy-MM-dd",day.getTime())):addProject;}
 String chosenProject(){return chosenProject(addDate);}
 String chosenProject(Calendar day){return Topics.encode(chosenEvent(day),addRole);}
 int addStep=0;String addCat="",addType="支出",addAmount="0",addNoteText="";Calendar addDate=Calendar.getInstance();PlanNote addNote;String addNotePath="";TextView addAmountView;
 String draftDateStamp(Calendar day){return fmt("yyyy-MM-dd HH:mm",day.getTime());}
 void captureDraftBaseline(){
  draftDateKey=draftDateStamp(addDate);
  draftDefaultEvent=db!=null?Topics.activeFor(db,fmt("yyyy-MM-dd",addDate.getTime())):"";
  draftDateEdited=false;draftTier="";draftExtraNote="";draftHasNoteState=false;
 }
 void resetDraftState(){
  addProject=null;addRole="";addReimbursable=false;addStep=0;addType="支出";addAmount="0";
  addNoteText=addNotePath="";addCat="";addDate=Calendar.getInstance();addNote=null;
  draftDateKey="";draftDefaultEvent="";draftDateEdited=false;draftTier="";draftExtraNote="";draftHasNoteState=false;
 }
 boolean hasModifiedDraft(){
  if(addStep==0)return false;
  String note=addStep==2&&addNote!=null?addNote.value():addNoteText;
  if(!"0".equals(addAmount)&&!addAmount.isEmpty())return true;
  if(note!=null&&!note.trim().isEmpty())return true;
  if(addReimbursable)return true;
  if(addRole!=null&&!addRole.isEmpty())return true;
  if(addProject!=null&&!addProject.equals(draftDefaultEvent))return true;
  if(draftDateEdited)return true;
  if(!draftDateKey.isEmpty()&&!draftDateKey.equals(draftDateStamp(addDate)))return true;
  return false;
 }
 @Override protected void onSaveInstanceState(Bundle out){
  super.onSaveInstanceState(out);
  out.putInt("s.tab",tab);
  out.putInt("s.period",period);
  out.putBoolean("s.statsIncome",statsIncome);
  out.putLong("s.month",month.getTimeInMillis());
  out.putString("s.flow",flow);
  out.putString("s.filter",filter);
  out.putString("s.subFilter",subFilter);
  out.putString("s.thirdFilter",thirdFilter);
  out.putString("s.query",query);
  out.putBoolean("s.allTime",allTime);
  out.putInt("s.addStep",addStep);
  if(addStep>0){
   String noteVal=addStep==2&&addNote!=null?addNote.value():addNoteText;
   String notePath=addStep==2&&addNote!=null?addCat:addNotePath;
   out.putString("s.addType",addType);
   out.putString("s.addCat",addCat);
   out.putString("s.addAmount",addAmount);
   out.putString("s.addNoteText",noteVal);
   out.putString("s.addNotePath",notePath);
   if(addStep==2&&addNote!=null){
    out.putBoolean("s.hasNoteState",true);
    out.putString("s.draftTier",addNote.tier);
    out.putString("s.draftExtraNote",addNote.getText().toString());
   }
   out.putLong("s.addDate",addDate.getTimeInMillis());
   out.putBoolean("s.addProjectSet",addProject!=null);
   if(addProject!=null)out.putString("s.addProject",addProject);
   out.putString("s.addRole",addRole);
   out.putBoolean("s.addReimbursable",addReimbursable);
   out.putString("s.draftDateKey",draftDateKey);
   out.putString("s.draftDefaultEvent",draftDefaultEvent);
   out.putBoolean("s.draftDateEdited",draftDateEdited);
  }
 }
 void restoreState(Bundle b){
  if(b==null)return;
  tab=b.getInt("s.tab",0);
  period=b.getInt("s.period",MONTHLY);
  statsIncome=b.getBoolean("s.statsIncome",false);
  if(b.containsKey("s.month")){month=Calendar.getInstance();month.setTimeInMillis(b.getLong("s.month"));}
  flow=b.getString("s.flow","out");
  filter=b.getString("s.filter","");
  subFilter=b.getString("s.subFilter","");
  thirdFilter=b.getString("s.thirdFilter","");
  query=b.getString("s.query","");
  allTime=b.getBoolean("s.allTime",true);
  addStep=b.getInt("s.addStep",0);
  if(addStep>0){
   addType=b.getString("s.addType","支出");
   addCat=b.getString("s.addCat","");
   addAmount=b.getString("s.addAmount","0");
   addNoteText=b.getString("s.addNoteText","");
   addNotePath=b.getString("s.addNotePath","");
   draftHasNoteState=b.getBoolean("s.hasNoteState",false);
   draftTier=b.getString("s.draftTier","");
   draftExtraNote=b.getString("s.draftExtraNote","");
   if(b.containsKey("s.addDate")){addDate=Calendar.getInstance();addDate.setTimeInMillis(b.getLong("s.addDate"));}
   addProject=b.getBoolean("s.addProjectSet",false)?b.getString("s.addProject",""):null;
   addRole=b.getString("s.addRole","");
   addReimbursable=b.getBoolean("s.addReimbursable",false);
   draftDateKey=b.getString("s.draftDateKey","");
   draftDefaultEvent=b.getString("s.draftDefaultEvent","");
   draftDateEdited=b.getBoolean("s.draftDateEdited",false);
   fromNav=false;
  }
 }
 static int INK=0xff122b27,SUB=0xff4b635e,MUTED=0xff566e69,GREEN=0xff0d6b5d,GREEN_DARK=0xff0a594d,MINT=0xffe4f4ee,MINT_DEEP=0xffd0ebe1,LIME=0xffd4fba8,BG=0xfff4f7f5,SUBTLE=0xffedf3f0,LINE=0xffe1ebe6,SPENT=0xffc85d2c,SPENT_TEXT=0xff9a4018,SPENT_BG=0xfffdf1ea;
 static int HERO_START=0xff0a463e,HERO_MID=0xff0d5b4f,HERO_END=0xff126c5d,HERO_SHADE=0x30012f29,HERO_SUB=0xffe0f3ec;
 static final int WHITE=Color.WHITE;
 static int[] PALETTE={0xff0f8a76,0xff4c6ec9,0xffdf7a3b,0xffc95b84,0xff8162c4,0xff2f8db3,0xff799e44,0xffc9952b};
 static final TimeInterpolator EASE_OUT=new PathInterpolator(0.2f,0f,0f,1f);
 boolean animEnabled(){return ValueAnimator.areAnimatorsEnabled();}
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 abstract String editionTitle();
 abstract boolean isEditionAction(String name);
 boolean isDangerAction(String name){return false;}
 Main m(){return (Main)this;}
 void say(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 String money(long cents){return (cents<0?"−":"")+"¥"+String.format(Locale.US,"%,.2f",Math.abs(cents)/100.0);}
 String fmt(String pat,Date date){return new SimpleDateFormat(pat,Locale.CHINA).format(date);}
 String ym(){return fmt("yyyy-MM",month.getTime());}
 GradientDrawable box(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 GradientDrawable strokeBox(int color,int stroke,float strokeDp,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));
  g.setStroke(Math.max(1,dp(strokeDp)),stroke);return g;
 }
 Drawable ripple(Drawable content,int rippleColor,int radius){
  rippleColor=AppTheme.adaptRipple(rippleColor);
  float r=dp(radius);float[] radii={r,r,r,r,r,r,r,r};
  ShapeDrawable mask=new ShapeDrawable(new RoundRectShape(radii,null,null));
  mask.getPaint().setColor(Color.WHITE);
  return new RippleDrawable(ColorStateList.valueOf(rippleColor),content,mask);
 }
 Drawable cardBg(int radius){return strokeBox(WHITE,LINE,1f,radius);}
 Drawable pressCardBg(int radius){return ripple(cardBg(radius),0x180d6b5d,radius);}
 Drawable pressFillBg(int fill,int rippleColor,int radius){return ripple(box(fill,radius),rippleColor,radius);}
 void elevate(View v,float dpVal){
  v.setElevation(dp(dpVal));
  if(Build.VERSION.SDK_INT>=28){v.setOutlineAmbientShadowColor((INK&0x00ffffff)|0x16000000);v.setOutlineSpotShadowColor((INK&0x00ffffff)|0x22000000);}
 }
 void pressable(View v){
  v.setOnTouchListener((view,ev)->{
   int act=ev.getActionMasked();
   if(!animEnabled())return false;
   if(act==MotionEvent.ACTION_DOWN){
    view.animate().cancel();
    view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(110).setInterpolator(EASE_OUT).start();
   }else if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){
    view.animate().cancel();
    view.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(EASE_OUT).start();
   }
   return false;
  });
 }
 void enterAnim(View v){
  if(!animEnabled())return;
  v.setAlpha(0f);v.setTranslationY(dp(10));
  v.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(EASE_OUT).start();
 }
 TextView num(TextView t){t.setFontFeatureSettings("tnum");return t;}
 final class HeroDrawable extends Drawable{
  final float rad;
  // Keep the translucent outline's alpha off the gradient paint across list redraws.
  final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),border=new Paint(Paint.ANTI_ALIAS_FLAG);
  final RectF area=new RectF(),edge=new RectF();
  final Path clip=new Path();
  Shader base,shade,light;
  HeroDrawable(int radiusDp){
   rad=dp(radiusDp);fill.setColor(Color.WHITE);
   border.setStyle(Paint.Style.STROKE);border.setStrokeWidth(dp(1));border.setColor(0x1effffff);
  }
  @Override protected void onBoundsChange(Rect b){
   area.set(b);clip.rewind();
   if(b.isEmpty())return;
   edge.set(area);edge.inset(.5f,.5f);
   clip.addRoundRect(area,rad,rad,Path.Direction.CW);
   base=new LinearGradient(b.left,b.top,b.right,b.bottom,new int[]{HERO_START,HERO_MID,HERO_END},new float[]{0f,0.52f,1f},Shader.TileMode.CLAMP);
   shade=new RadialGradient(b.left+b.width()*.88f,b.top+b.height()*.06f,Math.max(b.width()*.58f,1f),HERO_SHADE,HERO_SHADE&0x00ffffff,Shader.TileMode.CLAMP);
   light=new RadialGradient(b.left+b.width()*.08f,b.top+b.height()*.98f,Math.max(b.width()*.48f,1f),0x14ffffff,0x00ffffff,Shader.TileMode.CLAMP);
  }
  public void draw(Canvas c){
   if(area.isEmpty())return;
   int save=c.save();c.clipPath(clip);
   fill.setShader(base);c.drawRect(area,fill);
   fill.setShader(shade);c.drawRect(area,fill);
   fill.setShader(light);c.drawRect(area,fill);
   c.drawRoundRect(edge,rad,rad,border);
   c.restoreToCount(save);
  }
  public void setAlpha(int a){}
  public void setColorFilter(ColorFilter cf){}
  public int getOpacity(){return PixelFormat.TRANSLUCENT;}
  public void getOutline(Outline o){o.setRoundRect(getBounds(),rad);}
 }
 LinearLayout layout(boolean row){
  LinearLayout l=new LinearLayout(this);l.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);if(row)l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 LinearLayout.LayoutParams size(int w,int h){return new LinearLayout.LayoutParams(w,h);}
 void fill(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
 void space(LinearLayout l,int h){l.addView(new View(this),l.getOrientation()==LinearLayout.HORIZONTAL?size(dp(h),1):size(-1,dp(h)));}
 TextView label(String s,int sp,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setIncludeFontPadding(false);
  if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL),Typeface.BOLD);
  return t;
 }
 void fit(TextView t){t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);}
 TextView txt(String s,int n){TextView t=label(s,n,n>=17?INK:SUB,n>=17);t.setLineSpacing(dp(3),1f);t.setPadding(dp(2),dp(8),dp(2),dp(8));col.addView(t);return t;}
 void button(String s,View.OnClickListener action){
  boolean primary=s.startsWith("保存")||s.startsWith("记下")||s.startsWith("识别付款")||s.startsWith("选择付款")||isEditionAction(s);
  boolean danger=isDangerAction(s);
  TextView t=label(s,15,primary?WHITE:danger?0xffc43b3b:INK,true);t.setPadding(pad,dp(14),pad,dp(14));
  t.setBackground(primary?pressFillBg(GREEN,0x33ffffff,15):pressCardBg(15));
  if(primary)elevate(t,1.5f);
  t.setOnClickListener(action);pressable(t);
  t.setGravity(Gravity.CENTER_VERTICAL);t.setMinHeight(dp(52));col.addView(t,size(-1,-2));space(col,9);
 }
 TextView chip(String s,View.OnClickListener fn){
  TextView v=label(s,13,GREEN,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(13),dp(9),dp(13),dp(9));
  v.setBackground(pressFillBg(MINT,0x220d6b5d,99));
  if(fn!=null){v.setOnClickListener(fn);pressable(v);}
  return v;
 }
 TextView pillBtn(String s,View.OnClickListener fn){
  TextView v=label(s,13,INK,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(13),dp(9),dp(13),dp(9));
  v.setBackground(pressCardBg(99));
  if(fn!=null){v.setOnClickListener(fn);pressable(v);}
  return v;
 }
 void clearSelection(){selecting=false;selected.clear();selCount=null;}
 void clearSubpages(){editionPage=motionPage=shotsPage=shotsFromAdd=false;}
 void openEdition(){clearSubpages();clearSelection();tab=3;editionPage=true;addStep=0;draw();}
 void openMotion(){clearSubpages();clearSelection();tab=3;motionPage=true;addStep=0;draw();}
 void openShots(boolean fromAdd){
  clearSubpages();clearSelection();shotsPage=true;shotsFromAdd=fromAdd;
  if(!fromAdd){tab=3;addStep=0;}draw();
 }
 void closeShots(){
  boolean entry=shotsFromAdd;clearSubpages();
  if(entry){addStep=1;draw();}else home(3);
 }
 void home(int index){subFilter=thirdFilter="";clearSubpages();clearSelection();tab=index;filter="";query="";flow=index==0?"out":"all";limit=40;addStep=0;draw();}
 void hideSoft(){try{InputMethodManager im=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(im!=null&&getCurrentFocus()!=null)im.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(),0);}catch(Exception ignored){}}
 // Keep the previous page only while the circular transition is visible.
 static final class EntryPage extends LinearLayout{
  static final TimeInterpolator EXPAND=new PathInterpolator(.22f,1f,.36f,1f);
  final Path mask=new Path();
  final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
  final float bubble;
  Drawable barBackground;
  float xRatio,yRatio,progress=1,first=POP_MS/(float)DEFAULT_MS;
  float targetX,targetY,closeScale;
  boolean staging,following;
  EntryPage(Context context){
   super(context);setOrientation(VERTICAL);setClickable(true);
   float density=getResources().getDisplayMetrics().density;
   bubble=60*density;rim.setStrokeWidth(1.2f*density);
   rim.setStyle(Paint.Style.STROKE);rim.setColor(Icons.blend(LIME,WHITE,.35f));
  }
  // Sample the pointer once per frame. A release keeps the last painted center.
  final Runnable followFrame=new Runnable(){
   public void run(){
    float dx=targetX-xRatio,dy=targetY-yRatio;
    following=Math.abs(dx)*getWidth()+Math.abs(dy)*getHeight()>.5f;
    xRatio+=dx*(following?.48f:1);yRatio+=dy*(following?.48f:1);
    invalidate();
    if(following)postOnAnimation(this);
   }
  };
  void follow(float x,float y){
   targetX=x;targetY=y;
   if(!following){following=true;postOnAnimation(followFrame);}
  }
  void freeze(){removeCallbacks(followFrame);following=false;}
  @Override public boolean dispatchTouchEvent(MotionEvent e){
   if(staging||visibleFraction()<.85f)return true;
   return super.dispatchTouchEvent(e);
  }
  static float radiusFraction(float t,float first,float small){
   if(t<=0)return 0;
   if(t>=1)return 1;
   if(t<first){
    float u=t/first;
    return Math.min(1,small*(1-(1-u)*(1-u)*(1-1.75f*u)));
   }
   return small+(1-small)*EXPAND.getInterpolation((t-first)/(1-first));
  }
  static float radius(float x,float y,int w,int h){
   return (float)Math.hypot(Math.max(x,w-x),Math.max(y,h-y));
  }
  float reach(){return radius(xRatio*getWidth(),yRatio*getHeight(),getWidth(),getHeight());}
  float visibleFraction(){
   if(closeScale>0)return Math.min(1,progress*closeScale);
   return radiusFraction(progress,first,Math.min(1,bubble/Math.max(1,reach())));
  }
  void setProgress(float t){
   progress=t;
   float visible=visibleFraction();
   if(getBackground()!=null)getBackground().setAlpha(217+Math.round(38*visible));
   // Let the page tint show through the otherwise solid bar inside the bubble.
   if(barBackground!=null)barBackground.setAlpha(Math.round(255*visible));
   invalidate();
  }
  @Override public boolean isOpaque(){return progress>=1&&super.isOpaque();}
  @Override protected void dispatchDraw(Canvas c){
   if(progress>=1){super.dispatchDraw(c);return;}
   int save=c.save();float scale=.94f+.06f*visibleFraction();
   c.scale(scale,scale,xRatio*getWidth(),yRatio*getHeight());
   super.dispatchDraw(c);c.restoreToCount(save);
  }
  @Override public void draw(Canvas canvas){
   if(progress>=1){super.draw(canvas);return;}
   if(progress<=0)return;
   float x=xRatio*getWidth(),y=yRatio*getHeight(),fraction=visibleFraction(),r=fraction*reach();
   mask.rewind();mask.addCircle(x,y,r,Path.Direction.CW);
   int save=canvas.save();canvas.clipPath(mask);
   super.draw(canvas);canvas.restoreToCount(save);
   rim.setAlpha(Math.round(170*(1-fraction)));
   canvas.drawCircle(x,y,r,rim);
  }
 }
 EntryPage page;
 ValueAnimator reveal;
 boolean closingEntry,fromNav;
 float originX,originY;
 int returnPosition,returnOffset,returnScroll;
 ScrollView settingsScroll;
 static final int MIN_MS=160,STEP_MS=20,MAX_MS=600,DEFAULT_MS=300,POP_MS=55;
 static final String ENTRY_MS="entry.openMs";
 int entryMs(){
  int ms=Math.max(MIN_MS,Math.min(MAX_MS,db.prefs.getInt(ENTRY_MS,DEFAULT_MS)));
  return Math.round(ms/(float)STEP_MS)*STEP_MS;
 }
 int closeMs(){return Math.round(entryMs()*11/15f);}
 void motionSettings(LinearLayout root){
  LinearLayout card=layout(false);card.setBackground(cardBg(22));card.setPadding(pad,pad,pad,pad);
  LinearLayout row=layout(true);fill(row,label("动画时长",18,INK,true));
  row.addView(chip("恢复默认",v->{
   db.prefs.edit().remove(ENTRY_MS).remove("entry.firstPct").remove("entry.lastPct").remove("entry.closeMs").apply();draw();
  }));
  card.addView(row);space(card,16);row=layout(true);fill(row,label("展开总时长",15,INK,true));
  TextView value=num(label("",14,GREEN,true));row.addView(value);card.addView(row);
  SeekBar bar=new SeekBar(this);bar.setMax((MAX_MS-MIN_MS)/STEP_MS);
  ColorStateList tint=ColorStateList.valueOf(GREEN);bar.setThumbTintList(tint);bar.setProgressTintList(tint);
  bar.setProgress((entryMs()-MIN_MS)/STEP_MS);
  Runnable render=()->{
   int ms=MIN_MS+bar.getProgress()*STEP_MS;
   value.setText(ms+" 毫秒");bar.setContentDescription("展开总时长，"+ms+" 毫秒");
  };
  render.run();
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onStartTrackingTouch(SeekBar b){}
   public void onStopTrackingTouch(SeekBar b){}
   public void onProgressChanged(SeekBar b,int progress,boolean user){
    render.run();db.prefs.edit().putInt(ENTRY_MS,MIN_MS+progress*STEP_MS).apply();
   }
  });
  card.addView(bar,size(-1,dp(48)));
  card.addView(label("160 至 600 毫秒，每档 20 毫秒。按下时小圆约 55 毫秒成形，收回比展开更快。",13,SUB,false));
  col.addView(card);space(col,16);txt("记一笔预览",17);
  txt(animEnabled()?"按住下方按钮，轻移可预览，松手展开，滑出取消。预览不会记账。":"系统动画已关闭，切换页面时会跳过动画。",14);
  LinearLayout nav=bottomBar(root);fill(nav,new View(this));
  TextView action=label("记一笔",15,WHITE,true);
  action.setGravity(Gravity.CENTER);action.setBackground(pressFillBg(GREEN,0x22ffffff,18));
  bindEntry(action);fill(nav,action);fill(nav,new View(this));
 }
 void applyInsets(LinearLayout root){
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  root.requestApplyInsets();
 }
 void disablePreviewActions(View view){
  if(view.isClickable()){view.setOnClickListener(null);view.setClickable(false);}
  if(view.isLongClickable()){view.setOnLongClickListener(null);view.setLongClickable(false);}
  if(view instanceof ViewGroup){
   ViewGroup group=(ViewGroup)view;
   for(int i=0;i<group.getChildCount();i++)disablePreviewActions(group.getChildAt(i));
  }
 }
 void entryContent(LinearLayout root,boolean switched){
   LinearLayout head=layout(true);head.setPadding(dp(19),dp(14),pad,dp(10));root.addView(head);
   if(addStep==2&&compactEntry()){
    head.setPadding(pad,dp(3),pad,dp(3));
    fill(head,categoryChip(true));
   }else fill(head,label("记一笔",22,INK,true));
   if(addStep==2){
    TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);
    cancel.setBackground(pressFillBg(Color.TRANSPARENT,0x180d6b5d,14));
    cancel.setOnClickListener(v->cancelEntry());pressable(cancel);head.addView(cancel,size(dp(56),dp(48)));
   }
   if(addStep==1&&tab==CALENDAR)head.addView(chip(fmt("M月d日 E",addDate.getTime()),null));
   boolean preview=motionPage&&tab==3;
   if(preview)head.addView(chip("仅预览",null));
   ScrollView sc=preview?new ScrollView(this){
    @Override public boolean dispatchTouchEvent(MotionEvent event){return true;}
   }:new ScrollView(this);
   sc.setVerticalScrollBarEnabled(false);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
   col=layout(false);col.setPadding(pad,dp(4),pad,pad);sc.addView(col);
   if(preview){
    // Keep the real category layout, with no input path to an actual transaction.
    sc.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    sc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    categoryPicker(sc);disablePreviewActions(col);
    addActions(root);return;
   }
   if(addStep==1)categoryPicker(sc);else{sc.setFillViewport(true);amountEntry(root);}
   if(switched&&addStep==2&&animEnabled()){
    col.setAlpha(.7f);col.setTranslationY(dp(6));
    col.animate().alpha(1).translationY(0).setDuration(145).setInterpolator(EASE_OUT).start();
   }else if(switched)enterAnim(col);
   addActions(root);
 }
 // Stage the real page above the touch target. Commit it only on release.
 ValueAnimator pressAnimator;
 View heldButton;
 boolean refreshAfterPress;
 EntryPage staged;
 LinearLayout stagedCol;
 float pressX,pressY,startX,startY;
 final PointF touchOrigin=new PointF(-1,-1);
 void inheritInsets(EntryPage next,EntryPage source){
  if(source!=null)next.setPadding(source.getPaddingLeft(),source.getPaddingTop(),source.getPaddingRight(),source.getPaddingBottom());
 }
 void stageEntry(){
  EntryPage next=new EntryPage(this);
  int[] pos=new int[2];page.getLocationOnScreen(pos);
  next.xRatio=(touchOrigin.x-pos[0])/page.getWidth();
  next.yRatio=(touchOrigin.y-pos[1])/page.getHeight();
  next.first=POP_MS/(float)entryMs();next.staging=true;
  next.setBackgroundColor(BG);inheritInsets(next,page);next.setProgress(0);
  next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  next.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
  LinearLayout oldCol=col;String oldType=addType;Calendar oldDate=addDate;
  try{
   addStep=1;addType="支出";addDate=entryDate();
   entryContent(next,false);stagedCol=col;
   next.setProgress(0); // The bar background only exists after entryContent.
  }finally{addStep=0;addType=oldType;addDate=oldDate;col=oldCol;}
  staged=next;
  ((ViewGroup)page.getParent()).addView(next,new ViewGroup.LayoutParams(-1,-1));
  applyInsets(next);
  animatePress(next,next.first,POP_MS);
 }
 void discardStage(){
  if(staged!=null&&staged.getParent() instanceof ViewGroup)((ViewGroup)staged.getParent()).removeView(staged);
  staged=null;stagedCol=null;
 }
 void stopPress(boolean retract){
  heldButton=null;touchOrigin.set(-1,-1);
  if(refreshAfterPress){
   refreshAfterPress=false;
   EntryPage original=page;
   if(addStep==0&&original!=null)original.post(()->{
    if(original==page&&addStep==0&&!isDestroyed()&&db.visible)draw();
   });
  }
  if(pressAnimator!=null){ValueAnimator a=pressAnimator;pressAnimator=null;a.cancel();}
  if(staged==null)return;
  staged.freeze();
  if(!retract||!animEnabled()||staged.progress<=0){discardStage();return;}
  staged.closeScale=staged.visibleFraction()/staged.progress;
  animatePress(staged,0,105);
 }
 void animatePress(EntryPage surface,float target,int ms){
  ValueAnimator a=ValueAnimator.ofFloat(surface.progress,target);
  pressAnimator=a;a.setDuration(Math.max(1,ms));a.setInterpolator(target==0?EASE_OUT:new LinearInterpolator());
  a.addUpdateListener(v->surface.setProgress((Float)v.getAnimatedValue()));
  a.addListener(new AnimatorListenerAdapter(){
   @Override public void onAnimationEnd(Animator v){
    if(pressAnimator!=v)return;
    pressAnimator=null;
    if(target==0&&staged==surface)discardStage();
   }
  });
  a.start();
 }
 Calendar entryDate(){return tab==CALENDAR?DayBook.forEntry(month,Calendar.getInstance()):Calendar.getInstance();}
 @Override protected void onPause(){
  if(currentList instanceof MonthList)((MonthList)currentList).resetPull();
  stopPress(false);if(reveal!=null)reveal.end();super.onPause();
 }
 void bindEntry(View button){
  button.setOnClickListener(v->openEntry(v,touchOrigin));
  button.setOnTouchListener((v,e)->{
   int action=e.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    stopPress(false);
    if(addStep!=0||closingEntry)return true;
    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    heldButton=v;touchOrigin.set(e.getRawX(),e.getRawY());
    if(animEnabled()&&page.isAttachedToWindow()&&page.getWidth()>0&&page.getHeight()>0){
     stageEntry();pressX=e.getX();pressY=e.getY();startX=staged.xRatio;startY=staged.yRatio;
    }
   }else if(heldButton==v){
    if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||
       e.getX()<0||e.getX()>=v.getWidth()||e.getY()<0||e.getY()>=v.getHeight()){
     stopPress(true);
    }else if(action==MotionEvent.ACTION_MOVE&&staged!=null){
     staged.follow(startX+(e.getX()-pressX)/page.getWidth(),
                   startY+(e.getY()-pressY)/page.getHeight());
    }else if(action==MotionEvent.ACTION_UP)v.performClick();
   }
   return true;
  });
 }
 void openEntry(View button,PointF press){
  if(addStep!=0||closingEntry)return;
  int[] pos=new int[2];page.getLocationOnScreen(pos);
  int[] btn=new int[2];button.getLocationOnScreen(btn);
  float x=press.x>=0?press.x:btn[0]+button.getWidth()*.5f;
  float y=press.y>=0?press.y:btn[1]+button.getHeight()*.5f;
  press.set(-1,-1);
  originX=page.getWidth()>0?Math.max(0,Math.min(1,(x-pos[0])/page.getWidth())):.5f;
  originY=page.getHeight()>0?Math.max(0,Math.min(1,(y-pos[1])/page.getHeight())):.94f;
  if(staged!=null&&heldButton==button){
   staged.freeze();originX=staged.xRatio;originY=staged.yRatio;
  }
  returnPosition=returnOffset=returnScroll=0;
  if(currentList!=null&&currentList.getChildCount()>0){
   returnPosition=currentList.getFirstVisiblePosition();
   returnOffset=currentList.getChildAt(0).getTop();
  }
  if(settingsScroll!=null)returnScroll=settingsScroll.getScrollY();
  resetDraftState();clearSelection();fromNav=true;addStep=1;addType="支出";
  addDate=entryDate();captureDraftBaseline();
  drawPage(1);
 }
 void cancelEntry(){
  if(addStep==0)return;
  int direction=fromNav&&addStep==1?-1:0;
  boolean restore=fromNav;
  hideSoft();resetDraftState();drawPage(direction,restore);
 }
 @Override public boolean dispatchTouchEvent(MotionEvent event){
  // A returning preview must not consume the next gesture.
  if(event.getActionMasked()==MotionEvent.ACTION_DOWN&&staged!=null&&heldButton==null)stopPress(false);
  if(heldButton!=null&&event.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN)stopPress(true);
  return closingEntry||super.dispatchTouchEvent(event);
 }
 void draw(){
  // Keep the actual touch target attached across a background sync or review update.
  if(heldButton!=null&&addStep==0&&lastScreenKey==screenKey()){refreshAfterPress=true;return;}
  pendingAnchor=tab<=CALENDAR&&lastScreenKey==screenKey()&&addStep==0&&!shotsPage&&!editionPage&&!motionPage?captureListAnchor():null;
  int y=tab==3&&lastScreenKey==screenKey()&&settingsScroll!=null?settingsScroll.getScrollY():0;
  drawPage(0);
  ScrollView restored=settingsScroll;
  if(y>0&&restored!=null)restored.post(()->restored.scrollTo(0,y));
 }
 void drawPage(int direction){drawPage(direction,direction<0);}
 void drawPage(int direction,boolean restore){
  EntryPage previous=page;
  EntryPage ready=direction>0&&heldButton!=null&&animEnabled()?staged:null;
  if(ready!=null){
   col=stagedCol;stagedCol=null;staged=null;
   ready.staging=false;
   ready.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
   ready.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
  }
  float initial=ready!=null?ready.progress:direction<0&&previous!=null?previous.progress:0;
  stopPress(false);
  if(reveal!=null)reveal.cancel();
  if(addStep==0&&!shotsPage)fromNav=false;
  boolean animate=direction!=0&&animEnabled()&&previous!=null&&previous.isAttachedToWindow()
    &&previous.getWidth()>0&&previous.getHeight()>0&&(direction>0||initial>0);
  page=ready!=null?ready:new EntryPage(this);
  if(ready==null){page.setBackgroundColor(BG);inheritInsets(page,previous);}
  if(!animate){page.progress=1;setContentView(page);}
  else{
   ViewGroup host=(ViewGroup)previous.getParent();
   if(ready==null)host.addView(page,direction>0?host.getChildCount():host.indexOfChild(previous),
     new ViewGroup.LayoutParams(-1,-1));
   EntryPage surface=direction>0?page:previous;
   surface.first=POP_MS/(float)entryMs();
   surface.xRatio=originX;surface.yRatio=originY;surface.setProgress(initial);
   closingEntry=direction<0;
   // Closing interpolates the actual visible radius, including mid-open cancellation.
   float visible=surface.visibleFraction();
   if(closingEntry)surface.closeScale=visible/initial;
   ValueAnimator anim=ValueAnimator.ofFloat(initial,closingEntry?0f:1f);
   reveal=anim;
   anim.setDuration(Math.max(1,Math.round(closingEntry?closeMs()*visible:entryMs()*(1-initial))));
   anim.setInterpolator(closingEntry?new PathInterpolator(.4f,0,.6f,1):new LinearInterpolator());
   anim.addUpdateListener(v->surface.setProgress((Float)v.getAnimatedValue()));
   anim.addListener(new AnimatorListenerAdapter(){
    @Override public void onAnimationEnd(Animator a){
     if(reveal!=a)return;
     reveal=null;closingEntry=false;
     if(previous.getParent()==host)host.removeView(previous);
     surface.closeScale=0;surface.setProgress(1);
    }
   });
  }
  settingsScroll=null;
  if(restore)pendingAnchor=null;
  if(ready==null)populatePage(page,direction!=0);
  else{currentList=null;currentAdapter=null;currentReport=null;selectionDock=null;lastScreenKey=screenKey();}
  if(restore){
   if(currentList!=null){
    if(pendingReport!=null)nextRestoreList=currentList;
    else currentList.setSelectionFromTop(returnPosition,returnOffset-currentList.getListPaddingTop());
   }
   if(settingsScroll!=null){
    ScrollView scroll=settingsScroll;int y=returnScroll;
    scroll.post(()->scroll.scrollTo(0,y));
   }
  }
  if(animate)reveal.start();
 }
 int screenKey(){return addStep*10+tab+(editionPage?100:0)+(shotsPage?200:0)+(motionPage?400:0);}
 void populatePage(LinearLayout root,boolean circular){
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(WHITE);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  int screenKey=screenKey();
  boolean switched=!circular&&lastScreenKey!=-1&&lastScreenKey!=screenKey;
  lastScreenKey=screenKey;
  if(pendingReport!=null){pendingReport.cancel(false);pendingReport=null;}
  currentList=nextRestoreList=null;currentAdapter=null;currentReport=null;selectionDock=null;
  applyInsets(root);
  if(shotsPage){
   LinearLayout head=layout(true);head.setPadding(dp(19),dp(14),pad,dp(10));root.addView(head);
   head.addView(chip(shotsFromAdd?"‹  记一笔":"‹  我的",v->closeShots()));space(head,12);
   fill(head,label("未入账截图",22,INK,true));
   if(m().shotCount()>0)head.addView(pillBtn("清空",v->m().confirmClearShots()));
   ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
   col=layout(false);col.setPadding(pad,dp(4),pad,pad);sc.addView(col);
   m().shotsScreen();
   if(switched)enterAnim(col);
   View div=new View(this);div.setBackgroundColor(LINE);root.addView(div,size(-1,Math.max(1,dp(1))));
   LinearLayout bar=layout(true);bar.setPadding(dp(12),dp(10),dp(12),dp(10));bar.setBackgroundColor(WHITE);elevate(bar,4f);
   LinearLayout pick=importButton("识别",m().ocrBusy?"正在识别…":"选择新截图识别",v->m().selectImage());
   pick.setEnabled(!m().ocrBusy);fill(bar,pick);
   root.addView(bar,size(-1,-2));
   return;
  }
  if(addStep>0){entryContent(root,switched);return;}
  LinearLayout head=layout(true);head.setPadding(dp(19),dp(14),pad,dp(12));root.addView(head);
  String[] names={"明细","统计","日历","我的"};
  boolean detailPage=tab==3&&(editionPage||motionPage);
  if(detailPage){head.addView(chip("‹  我的",v->home(3)));space(head,12);}
  TextView title=label(detailPage?(motionPage?"交互动效":editionTitle()):tab==0?"青简":names[tab],23,INK,true);fill(head,title);
  if(tab==1){
   head.addView(pillBtn("专题",v->topics.pick(false,null)));space(head,6);
   head.addView(pillBtn(period==DAILY?"今天":period==YEARLY?"今年":"本月",v->{month=Calendar.getInstance();changeDateOnTab();}));
  }else if(tab<=CALENDAR){
   if(!globalSearch())head.addView(num(chip(fmt("yyyy年M月",month.getTime())+" ▾",v->pickMonth())));
   space(head,7);
   TextView search=pillBtn(tab==0?"搜索":tab==CALENDAR?"今天":"本月",v->{if(tab==0)search();else{month=Calendar.getInstance();changeDateOnTab();}});
   head.addView(search);
  }
  status=label("",14,SUB,false);
  if(tab<=CALENDAR)ledger(root,switched);
  else{
   ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
   col=layout(false);col.setPadding(pad,dp(4),pad,pad);sc.addView(col);
   if(detailPage&&motionPage){
    settingsScroll=sc;motionSettings(root);if(switched)enterAnim(col);return;
   }
   if(detailPage){settingsScroll=sc;m().editionSettings();if(switched)enterAnim(col);return;}
   settingsScroll=sc;m().settings();if(switched)enterAnim(col);
  }
  LinearLayout nav=bottomBar(root);
  for(int k:new int[]{0,CALENDAR,-1,1,3}){
   if(k==-1){
    LinearLayout slot=layout(false);slot.setGravity(Gravity.CENTER);slot.setMinimumHeight(dp(52));
    FrameLayout pill=new FrameLayout(this);pill.setBackground(pressFillBg(GREEN,0x33ffffff,15));elevate(pill,2f);
    Icons.Glyph plus=new Icons.Glyph(this,"plus",WHITE);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(19),dp(19),Gravity.CENTER);pill.addView(plus,pp);
    slot.addView(pill,size(dp(48),dp(30)));space(slot,3);
    TextView tag=label("记一笔",11,GREEN,true);tag.setGravity(Gravity.CENTER);slot.addView(tag);
    slot.setContentDescription("记一笔");
    bindEntry(slot);fill(nav,slot);continue;
   }
   boolean active=tab==k;int color=active?GREEN:MUTED;
   LinearLayout slot=layout(false);slot.setGravity(Gravity.CENTER);slot.setMinimumHeight(dp(52));
   FrameLayout iconWrap=new FrameLayout(this);
   if(active)iconWrap.setBackground(box(MINT,15));
   iconWrap.addView(new Icons.Glyph(this,names[k],color),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
   slot.addView(iconWrap,size(dp(46),dp(28)));space(slot,3);
   TextView navLabel=label(names[k],11,color,active);navLabel.setGravity(Gravity.CENTER);slot.addView(navLabel);
   slot.setContentDescription(names[k]);slot.setSelected(active);slot.setOnClickListener(v->{if(tab==k&&selecting)exitSelection();else if(tab!=k||editionPage||motionPage||!query.isEmpty()||!filter.isEmpty())home(k);});
   pressable(slot);fill(nav,slot);
  }
 }
 // Reserve exactly one fifth for the center hit target on both bars. Round the paired
 // side widths first, leaving even the last odd pixel on the center line.
 LinearLayout bottomBar(LinearLayout root){
  View divider=new View(this);divider.setBackgroundColor(LINE);root.addView(divider,size(-1,Math.max(1,dp(1))));
  int height=Math.max(dp(52),dp(33)+(int)Math.ceil(15*getResources().getDisplayMetrics().scaledDensity));
  LinearLayout bar=new LinearLayout(this){
   @Override protected void onMeasure(int ws,int hs){
    int count=getChildCount(),inner=MeasureSpec.getSize(ws)-getPaddingLeft()-getPaddingRight();
    for(int i=0;i<count;i++){
     LayoutParams lp=(LayoutParams)getChildAt(i).getLayoutParams();
     lp.height=height;
     if(i==count/2){
      lp.weight=0;lp.width=Math.max(0,inner-4*Math.round(inner/5f));
      lp.leftMargin=lp.rightMargin=count==3?dp(6):0;
     }
    }
    super.onMeasure(ws,hs);
   }
  };
  bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBaselineAligned(false);
  bar.setBackgroundColor(WHITE);bar.setPadding(dp(6),dp(6),dp(6),dp(7));elevate(bar,4f);
  if(root instanceof EntryPage)((EntryPage)root).barBackground=bar.getBackground();
  root.addView(bar,size(-1,height+dp(6)+dp(7)));return bar;
 }
 // ================= 记一笔：分类宫格 → 金额/备注 =================
 // 固定在滚动内容下方，根布局负责避让系统手势区。
 void addActions(LinearLayout root){
  if(addStep==1){
   LinearLayout bar=bottomBar(root);boolean preview=motionPage&&tab==3;
   fill(bar,importButton("识别","选择截图",preview||m().ocrBusy?null:v->m().selectImage()));
   TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);
   cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,15));
   cancel.setOnClickListener(v->cancelEntry());pressable(cancel);fill(bar,cancel);
   fill(bar,importButton("粘贴","粘贴文字",preview?null:v->m().pasteText()));return;
  }
  View div=new View(this);div.setBackgroundColor(LINE);root.addView(div,size(-1,Math.max(1,dp(1))));
  LinearLayout bar=layout(true);bar.setPadding(dp(12),dp(10),dp(12),dp(10));bar.setBackgroundColor(WHITE);elevate(bar,4f);
  TextView change=chip("重选分类",v->{hideSoft();addStep=1;draw();});
  change.setBackground(pressFillBg(MINT,0x220d6b5d,15));change.setMinHeight(dp(52));bar.addView(change);space(bar,10);
  TextView save=label("记下这笔",16,WHITE,true);save.setGravity(Gravity.CENTER);save.setBackground(pressFillBg(GREEN,0x33ffffff,15));elevate(save,2f);save.setMinHeight(dp(52));
  save.setOnClickListener(v->{hideSoft();addNoteText=addNote.value();
   m().saveQuick(typeFor(addCat,"收入".equals(addType),addType),addCat,addAmount,addNoteText.trim(),addDate);});
  pressable(save);fill(bar,save);
  root.addView(bar,size(-1,-2));
 }
 void categoryPicker(ScrollView viewport){
  LinearLayout toggle=layout(true);toggle.setBackground(cardBg(18));toggle.setPadding(dp(4),dp(4),dp(4),dp(4));elevate(toggle,1f);
  TextView out=label("支出",14,"支出".equals(addType)?WHITE:SUB,true);out.setGravity(Gravity.CENTER);out.setPadding(0,dp(10),0,dp(10));
  out.setBackground("支出".equals(addType)?pressFillBg(GREEN,0x30ffffff,14):pressFillBg(0x00000000,0x160d6b5d,14));
  out.setOnClickListener(v->{if(!"支出".equals(addType)){addType="支出";addCat="";draw();}});pressable(out);fill(toggle,out);space(toggle,4);
  TextView in=label("收入",14,"收入".equals(addType)?WHITE:SUB,true);in.setGravity(Gravity.CENTER);in.setPadding(0,dp(10),0,dp(10));
  in.setBackground("收入".equals(addType)?pressFillBg(GREEN,0x30ffffff,14):pressFillBg(0x00000000,0x160d6b5d,14));
  in.setOnClickListener(v->{if(!"收入".equals(addType)){addType="收入";addReimbursable=false;addCat="";draw();}});pressable(in);fill(toggle,in);
  col.addView(toggle);space(col,12);
  LinearLayout gridCard=layout(false);gridCard.setBackground(cardBg(22));gridCard.setPadding(dp(6),dp(10),dp(6),dp(10));elevate(gridCard,1f);
  // 支出、收入各自展示默认分类和自定义分类
  CategoryGrid grid=new CategoryGrid(this,viewport,allCats());
  gridCard.addView(grid,size(-1,-2));
  LinearLayout addCell=layout(false);addCell.setGravity(Gravity.CENTER_HORIZONTAL);addCell.setPadding(dp(2),dp(9),dp(2),dp(9));
  addCell.setBackground(pressFillBg(0x00000000,0x140d6b5d,14));
  FrameLayout ph=new FrameLayout(this);ph.setBackground(strokeBox(SUBTLE,LINE,1f,14));
  Icons.Glyph gp=new Icons.Glyph(this,"plus",MUTED);ph.addView(gp,new FrameLayout.LayoutParams(dp(17),dp(17),Gravity.CENTER));
  addCell.addView(ph,size(dp(46),dp(46)));space(addCell,6);
  TextView addL=label("添加分类",12,SUB,false);addL.setGravity(Gravity.CENTER);addL.setSingleLine();addCell.addView(addL);
  addCell.setOnClickListener(v->categoryForm(null,"收入".equals(addType),()->draw()));pressable(addCell);
  grid.addView(addCell);
  col.addView(gridCard);
  m().shotsBanner();
 }
 LinearLayout importButton(String icon,String text,View.OnClickListener action){
  LinearLayout row=layout(true);row.setBackground(pressFillBg(MINT,0x220d6b5d,15));row.setGravity(Gravity.CENTER);
  row.setPadding(dp(8),0,dp(8),0);row.setMinimumHeight(dp(50));
  TextView caption=label(text,14,GREEN,true);fit(caption);
  if(caption.getPaint().measureText(text)+dp(40)<=getResources().getDisplayMetrics().widthPixels*.36f){
   row.addView(new Icons.Glyph(this,icon,GREEN),size(dp(19),dp(19)));space(row,5);
  }
  row.addView(caption);row.setContentDescription(text);
  if(action!=null){row.setOnClickListener(action);pressable(row);}
  else{row.setEnabled(false);row.setAlpha(.48f);}
  return row;
 }
 Calendar calendarFor(String date){
  Calendar day=Calendar.getInstance();
  try{String[] p=date.split("-");day.set(Integer.parseInt(p[0]),Integer.parseInt(p[1])-1,Integer.parseInt(p[2]));}catch(Exception ignored){}
  return day;
 }
 String clockLabel(String time){
  // 统一 24 小时制，精确到分钟；缺失显示“时间待补”
  if(time==null||time.length()<5)return "时间待补";
  try{
   int h=Integer.parseInt(time.substring(0,2)),m=Integer.parseInt(time.substring(3,5));
   if(h<0||h>23||m<0||m>59)return "时间待补";
   return String.format(Locale.US,"%02d:%02d",h,m);
  }catch(Exception e){return "时间待补";}
 }
 TextView dateChip(Calendar day){return dateChip(day,()->{});}
 TextView dateChip(Calendar day,Runnable changed){
  TextView btn=num(chip(fmt("yyyy年M月d日",day.getTime()),null));
  btn.setOnClickListener(v->chooseDate(day,()->{btn.setText(fmt("yyyy年M月d日",day.getTime()));changed.run();}));
  pressable(btn);
  return btn;
 }
 TextView timeChip(String[] value){return timeChip(value,null,null);}
 TextView timeChip(String[] value,Calendar day){return timeChip(value,day,null);}
 TextView timeChip(String[] value,Calendar day,Runnable changed){
  TextView btn=num(chip(clockLabel(value[0]),null));
  btn.setOnClickListener(v->{
   hideSoft();
   new EntryTimeSheet(this,value[0],(hour,min)->{
    if(day!=null){day.set(Calendar.HOUR_OF_DAY,hour);day.set(Calendar.MINUTE,min);day.set(Calendar.SECOND,0);}
    value[0]=String.format(Locale.US,"%02d:%02d:00",hour,min);btn.setText(clockLabel(value[0]));
    if(changed!=null)changed.run();
   }).show();
  });
  pressable(btn);
  return btn;
 }
 void entryLine(LinearLayout panel){
  View line=new View(this);line.setBackgroundColor(LINE);panel.addView(line,size(-1,Math.max(1,dp(.7f))));
 }
 void entryMeta(LinearLayout row,TextView field,String icon,boolean wide){
  field.setTextSize(14);field.setTextColor(INK);field.setGravity(Gravity.CENTER_VERTICAL);
  field.setBackground(pressFillBg(WHITE,0x160d6b5d,12));field.setPadding(0,0,0,0);
  field.setMinHeight(dp(48));field.setSingleLine(true);field.setHorizontallyScrolling(false);
  Icons.Glyph glyph=new Icons.Glyph(this,icon,GREEN);
  glyph.setOnClickListener(v->field.performClick());
  row.addView(glyph,size(dp(19),dp(48)));space(row,7);
  if(wide){
   field.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
   fill(row,field);
  }else row.addView(field);
 }
 boolean compactEntry(){return getResources().getConfiguration().screenHeightDp<700;}
 CheckBox reimbursementBox(boolean eligible,String kind){
  CheckBox box=new CheckBox(this);
  box.setText("可报销");box.setTextSize(14);box.setTextColor(GREEN_DARK);
  box.setButtonTintList(ColorStateList.valueOf(GREEN));box.setMinHeight(dp(48));
  box.setChecked(eligible);box.setVisibility("支出".equals(kind)?View.VISIBLE:View.GONE);
  return box;
 }
 LinearLayout categoryChip(boolean small){
  boolean income="收入".equals(addType);
  LinearLayout top=layout(true);int side=dp(small?30:42);
  top.setBackground(pressFillBg(small?MINT:Color.TRANSPARENT,0x200d6b5d,18));
  top.setPadding(dp(small?6:0),dp(3),dp(8),dp(3));
  top.addView(new Icons.CatIcon(this,addCat,catColor(addCat)),size(side,side));space(top,8);
  TextView name=label(Topics.parent(addCat),small?15:18,INK,true);fit(name);fill(top,name);
  TextView kind=label(addType,13,income?GREEN:SPENT_TEXT,true);
  kind.setBackground(box(income?MINT:SPENT_BG,10));kind.setPadding(dp(9),dp(5),dp(9),dp(5));
  top.addView(kind);space(top,8);top.addView(label("▾",15,MUTED,false));
  top.setContentDescription("切换分类，"+addType+"，"+addCat);
  top.setOnClickListener(v->pickCategory(Topics.parent(addCat),income,(cat,inc)->{
   if(!Topics.parent(addCat).equals(cat))addCat=cat;addType=inc?"收入":"支出";
   if(inc)addReimbursable=false;
   draw();
  }));
  pressable(top);return top;
 }
 void amountEntry(LinearLayout root){
  if(draftDateKey.isEmpty())captureDraftBaseline();
  if(!Topics.supportsRole(db,addCat))addRole="";
  boolean income="收入".equals(addType),small=compactEntry();
  if(small)col.setPadding(pad,0,pad,dp(6));
  LinearLayout panel=layout(false);panel.setBackground(box(WHITE,23));
  panel.setPadding(dp(18),dp(small?4:17),dp(18),dp(small?0:6));
  if(!small){panel.addView(categoryChip(false));space(panel,12);}
  LinearLayout moneyRow=layout(true);moneyRow.setGravity(Gravity.CENTER_VERTICAL);
  TextView yuan=label("¥",26,GREEN,true);moneyRow.addView(yuan);space(moneyRow,10);
  addAmountView=num(label(addAmount,44,INK,true));addAmountView.setSingleLine(true);addAmountView.setHorizontallyScrolling(false);
  addAmountView.setAutoSizeTextTypeUniformWithConfiguration(19,44,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  addAmountView.setGravity(Gravity.CENTER_VERTICAL);addAmountView.setContentDescription("金额 "+addAmount+" 元");
  moneyRow.addView(addAmountView,new LinearLayout.LayoutParams(0,dp(small?52:66),1));
  panel.addView(moneyRow);space(panel,small?0:9);entryLine(panel);
  FrameLayout notes=new FrameLayout(this);
  LinearLayout subRow=layout(false),roleRow=layout(false);topics.subRow(subRow,addCat,false,n->{
   addCat=n;fillNoteSlot(notes,addNote,n,income,true,0);
  });panel.addView(subRow);
  topics.roleRow(roleRow,addCat,addRole,r->addRole=r);panel.addView(roleRow);
  LinearLayout note=layout(true);note.addView(new Icons.Glyph(this,"pencil",GREEN),size(dp(19),dp(19)));space(note,9);
  addNote=new PlanNote(this,addNotePath.isEmpty()?addCat:addNotePath,addNoteText);
  if(draftHasNoteState){
   draftHasNoteState=false;
   if(!income&&!PlanNote.product(addCat).isEmpty()&&PlanNote.product(addCat).equals(addNote.product)){
    addNote.tier=draftTier;
    addNote.setText(draftExtraNote);
   }else if(!draftExtraNote.isEmpty()&&addNote.getText().length()==0&&addNote.tier.isEmpty()){
    addNote.setText(draftExtraNote);
   }
  }
  addNote.setContentDescription("备注");
  addNote.setSingleLine(true);addNote.setTextSize(16);addNote.setTextColor(INK);addNote.setHintTextColor(MUTED);
  addNote.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
  addNote.setBackground(null);addNote.setPadding(0,0,0,0);addNote.setMinHeight(dp(small?48:54));fill(note,addNote);
  addNote.onChange=()->{addNoteText=addNote.value();addNotePath=addCat;};
  addNote.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){addNote.onChange.run();}
   public void afterTextChanged(Editable s){}
  });
  CheckBox claim=reimbursementBox(addReimbursable,addType);
  claim.setOnCheckedChangeListener((v,checked)->addReimbursable=checked);
  note.addView(claim);panel.addView(note);
  fillNoteSlot(notes,addNote,addCat,income,true,0);panel.addView(notes,size(-1,-2));
  entryLine(panel);
  LinearLayout meta=layout(true);
  String[] time={fmt("HH:mm:ss",addDate.getTime())};
  LinearLayout project=layout(true);
  Runnable refreshProject=()->topics.chip(project,chosenEvent(addDate),addDate,false,n->addProject=n);
  entryMeta(meta,dateChip(addDate,()->{draftDateEdited=true;refreshProject.run();}),"日历",true);space(meta,6);entryMeta(meta,timeChip(time,addDate,()->draftDateEdited=true),"clock",false);
  refreshProject.run();
  panel.addView(meta);
  if(getResources().getConfiguration().screenWidthDp<370)panel.addView(project);
  else{space(meta,5);meta.addView(project);}
  col.addView(panel);space(col,small?8:20);
  col.addView(new View(this),new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout keys=layout(false);LinearLayout row=null;String[] ks={"1","2","3","4","5","6","7","8","9",".","0","⌫"};
  for(int i=0;i<ks.length;i++){
   if(i%3==0){if(i>0)space(keys,small?5:9);row=layout(true);row.setBaselineAligned(false);keys.addView(row);}
   final String k=ks[i];boolean back=k.equals("⌫");
   View t;
   if(back){
    FrameLayout erase=new FrameLayout(this);
    erase.addView(new Icons.Glyph(this,"erase",GREEN),new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
    erase.setContentDescription("退格");erase.setOnLongClickListener(v->{addAmount="0";key("⌫");return true;});
    t=erase;
   }else{
    TextView digit=num(label(k,26,INK,false));digit.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    digit.setGravity(Gravity.CENTER);t=digit;
   }
   t.setBackground(pressFillBg(back?MINT:WHITE,0x200d6b5d,17));
   t.setOnClickListener(v->key(k));pressable(t);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(small?48:60),1);if(i%3!=0)lp.leftMargin=dp(9);
   row.addView(t,lp);
  }
  if(small){
   keys.setPadding(pad,dp(4),pad,0);root.addView(keys,size(-1,-2));
  }else col.addView(keys);
 }
 void key(String k){
  hideSoft();
  if(k.equals("⌫")){addAmount=addAmount.length()>1?addAmount.substring(0,addAmount.length()-1):"0";if(addAmount.isEmpty())addAmount="0";}
  else if(k.equals(".")){if(!addAmount.contains("."))addAmount=addAmount+".";}
  else{
   if(addAmount.equals("0"))addAmount=k;
   else{
    int dot=addAmount.indexOf('.');
    if(dot>=0&&addAmount.length()-dot-1>=2)return;
    if(dot<0&&addAmount.length()>=8)return;
    addAmount=addAmount+k;
   }
  }
  if(addAmountView!=null){
   addAmountView.setText(addAmount);addAmountView.setContentDescription("金额 "+addAmount+" 元");
   if(animEnabled()){
    addAmountView.animate().cancel();
    addAmountView.setPivotX(0);addAmountView.setScaleX(1.018f);addAmountView.setScaleY(1.018f);
    addAmountView.animate().scaleX(1f).scaleY(1f).setDuration(120).setInterpolator(EASE_OUT).start();
   }
  }
 }
 // ================= 月份 / 搜索 =================
 void pickMonth(){
  m().pickPrettyDate("选择月份",fmt("yyyy-MM-dd",month.getTime()),null,null,true,MONTHLY,
   date->{month=calendarFor(date);changeDateOnTab();});
 }
 boolean allTime=true;
 boolean globalSearch(){return tab==0&&!query.isEmpty()&&allTime;}
 void search(){SearchPanel.open(this);}
 // ================= 总账单 =================
 static class Entry{
  String date,time,merchant,category,kind,channel,note,project,id,localId;
  long pc,cents;boolean reimbursable;
  String title(){return Topics.title(category,merchant,note);}
  String cat(){
   if(category==null||category.isEmpty())return "待分类";
   int at=category.indexOf('/');
   return at<0?category:category.substring(0,at);
  }
  boolean expense(){return kind.equals("支出")||kind.equals("退款");}
  boolean income(){return kind.equals("收入")||kind.equals("退款")||kind.equals("收回");}
  long net(){return kind.equals("支出")?cents:kind.equals("退款")?-cents:0;}
  boolean local(){return pc<=0;}
  String key(){return local()?"L:"+localId:"#"+pc;}
 }
 static class Report{
  Topics.Book book;
  final Map<String,Long> parts=new LinkedHashMap<>(),thirds=new LinkedHashMap<>();
  DayBook calendar;
  boolean totalsOnly;Long previous;
  long gross,refund,unknownTime,eligible;boolean include;
  final Map<String,Long> dailySpend=new HashMap<>();
  long cost,earn;int count,hits,inCount,outCount;
  TreeMap<String,Long> groups=new TreeMap<>();
  long[] days=new long[31];
  ArrayList<Entry> list=new ArrayList<>();
  ArrayList<String> keys;
 }
 String[] periodRange(Calendar date,int unit){
  String key=fmt(unit==DAILY?"yyyy-MM-dd":unit==YEARLY?"yyyy":"yyyy-MM",date.getTime());
  return unit==YEARLY?new String[]{key+"-01-01",key+"-12-31"}:
    unit==MONTHLY?new String[]{key+"-01",key+"-31"}:new String[]{key,key};
 }
 static final String LOCAL_RANGE="SELECT id,data FROM entries WHERE "+Store.LOCAL_ROWS+" AND day>=? AND day<=?";
 Report load(){
  boolean notify=dateSwitchNotice;dateSwitchNotice=false;
  LedgerQuery request=new LedgerQuery(this);
  Report report=request.read(false);request.applyTo(this);
  if(notify&&!request.fallbackMessage.isEmpty())say(request.fallbackMessage);
  return report;
 }
 void loadRange(Report report,String[] range){new LedgerQuery(this).loadRange(report,range);}
 // Keep today's actual gross spending independent of the selected month and its filters.
 long todayGross(Report selected,String today){
  if(selected.dailySpend.containsKey(today)||today.startsWith(ym()+"-"))return selected.dailySpend.getOrDefault(today,0L);
  Report day=new Report();day.include=selected.include;
  loadRange(day,new String[]{today,today});
  return day.gross;
 }
 int count(String table,String where){return (int)DatabaseUtils.longForQuery(db.getReadableDatabase(),"SELECT count(*) FROM "+table+" WHERE "+where,null);}
 void spendingOptions(LinearLayout row,Report a){
  TextView more=label("⋯",20,MUTED,true);more.setGravity(Gravity.CENTER);
  more.setContentDescription("支出统计设置");
  more.setBackground(pressFillBg(Color.TRANSPARENT,0x180d6b5d,16));
  more.setOnClickListener(v->{
   LinearLayout body=layout(false);
   Dialog d=m().sheetDialog(body,false);
   body.addView(m().sheetHeader(null,"支出统计","设置适用于所有月份",x->d.dismiss()));
   LinearLayout line=layout(true);
   line.setPadding(dp(10),dp(2),dp(18),dp(4));
   CheckBox check=new CheckBox(this);check.setText("计入可报销支出");check.setTextSize(15);
   check.setButtonTintList(ColorStateList.valueOf(GREEN));check.setTextColor(INK);
   check.setMinHeight(dp(48));check.setChecked(a.include);fill(line,check);
   check.setOnCheckedChangeListener((b,on)->{
    db.includeReimbursable(on);d.dismiss();draw();
   });
   body.addView(line);
   String periodName=tab==0&&!query.isEmpty()?"匹配账单":tab==CALENDAR?fmt("M月d日",month.getTime()):tab==1?periodTitle():fmt("yyyy年M月",month.getTime());
   TextView hint=label(periodName+"可报销 "+money(a.eligible)+"，关闭后仍保留全部明细。",13,SUB,false);
   hint.setPadding(dp(18),0,dp(18),dp(10));body.addView(hint);
   TextView budget=pillBtn("月度预算",x->{d.dismiss();Budget.edit(this);});
   LinearLayout.LayoutParams lp=size(-1,dp(46));lp.setMargins(dp(16),0,dp(16),dp(16));body.addView(budget,lp);
   d.show();
  });
  pressable(more);row.addView(more,size(dp(44),dp(46)));
 }
 void monthOverview(Report a){
   LinearLayout hero=layout(false);hero.setPadding(dp(20),dp(19),dp(20),dp(18));
   hero.setBackground(new HeroDrawable(24));elevate(hero,4f);
   LinearLayout hTop=layout(true);
   String currentDay=fmt("yyyy-MM-dd",new Date());
   String monthName=currentDay.startsWith(ym()+"-")?"本月":fmt("M月",month.getTime());
   fill(hTop,label(monthName+"总支出",13,HERO_SUB,true));
   hTop.addView(label("今日支出",13,TODAY_SPEND,true));
   hero.addView(hTop);space(hero,6);
   LinearLayout sums=layout(true);sums.setBaselineAligned(false);
   TextView amt=amountLabel(money(a.gross),32,WHITE);
   sums.addView(amt,new LinearLayout.LayoutParams(0,dp(46),1.3f));
   space(sums,8);
   TextView today=amountLabel(money(todayGross(a,currentDay)),23,TODAY_SPEND);
   today.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
   today.setOnClickListener(v->{month=Calendar.getInstance();period=DAILY;statsIncome=false;home(1);});
   sums.addView(today,new LinearLayout.LayoutParams(0,dp(46),1));
   hero.addView(sums);
   if(a.refund>0)hero.addView(num(label("退款 "+money(a.refund)+"    净支出 "+money(a.cost),12,HERO_SUB,false)));
   space(hero,10);LinearLayout strip=layout(true);
   for(int i=0;i<2;i++){
    if(i==1)space(strip,10);
    LinearLayout part=layout(false);part.setPadding(dp(13),dp(10),dp(12),dp(10));
    part.setBackground(strokeBox(0x17ffffff,0x1effffff,1f,14));
    part.addView(label(monthName+(i==0?"收入":"结余"),11,HERO_SUB,false));space(part,4);
    TextView val=num(label(money(i==0?a.earn:a.earn-a.cost),16,i==0?WHITE:LIME,true));fit(val);part.addView(val);fill(strip,part);
   }
   hero.addView(strip);Budget.attach(this,hero,a.cost);col.addView(hero);
   if(!a.keys.isEmpty()&&a.groups.get(a.keys.get(0))>0){
    space(col,14);LinearLayout quick=layout(true);quick.setPadding(dp(14),dp(12),dp(14),dp(12));quick.setBackground(pressCardBg(20));elevate(quick,1.5f);
    quick.addView(statsPanel.new Plot(a,true),size(dp(52),dp(52)));
    LinearLayout note=layout(false);note.setPadding(dp(13),0,dp(8),0);
    String k=a.keys.get(0);TextView l=num(label(k+"  "+money(a.groups.get(k)),15,INK,true));fit(l);note.addView(l);space(note,4);note.addView(label(monthName+"支出最多的分类",12,MUTED,false));fill(quick,note);
    TextView more=label("统计 ›",13,GREEN,true);quick.addView(more);
    quick.setOnClickListener(v->{period=MONTHLY;statsIncome=false;home(1);});pressable(quick);col.addView(quick);
   }
   space(col,14);flowTabs(a);
   LinearLayout bar=layout(true);String scope=flow.equals("all")?"":(flow.equals("in")?" · 收入":" · 支出");TextView desc=txtHeader(filter.isEmpty()?"交易明细"+scope:filter);fit(desc);fill(bar,desc);
   if(!filter.isEmpty())bar.addView(chip("清除 ×",v->home(0)));else bar.addView(num(label(a.hits+" 笔",13,MUTED,false)));
   spendingOptions(bar,a);col.addView(bar);
   if(a.hits==0){
    LinearLayout emp=layout(false);emp.setBackground(cardBg(18));emp.setPadding(dp(20),dp(28),dp(20),dp(28));emp.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView et=label(a.count==0?monthName+"还没有账单":"没有匹配的记录",15,INK,true);et.setGravity(Gravity.CENTER);emp.addView(et);space(emp,6);
    TextView es=label(a.count==0?"点底部「记一笔」即可手动记录或导入截图":flow.equals("in")?monthName+"还没有收入记录":flow.equals("out")?monthName+"还没有支出记录":"换个关键词或清除筛选再看看",13,MUTED,false);es.setGravity(Gravity.CENTER);emp.addView(es);
    col.addView(emp);
   }
 }
 final StatsPanel statsPanel=new StatsPanel(this);
 static final class ListAnchor{
  final String contextKey;
  final boolean headerOnly;
  final int firstPos,top,dataIndex;
  final ArrayList<String> keys=new ArrayList<>();
  ListAnchor(String ctx,boolean headerOnly,int firstPos,int top,int dataIndex){
   contextKey=ctx;this.headerOnly=headerOnly;this.firstPos=firstPos;this.top=top;this.dataIndex=dataIndex;
  }
 }
 ListAnchor pendingAnchor;
 LinearLayout selectionDock;
 Transactions currentAdapter;
 Report currentReport;
 String listContextKey(){
  return tab+"|"+ym()+"|"+(tab==1?period:MONTHLY)+"|"+(tab==1&&statsIncome)+"|"+filter+"|"+subFilter+"|"+thirdFilter+"|"+query+"|"+allTime+"|"+flow;
 }
 ListAnchor captureListAnchor(){
  if(currentList==null||currentAdapter==null||tab>CALENDAR)return null;
  int first=currentList.getFirstVisiblePosition();
  int headers=currentList.getHeaderViewsCount();
  int top=currentList.getChildCount()>0?currentList.getChildAt(0).getTop()-currentList.getListPaddingTop():0;
  if(first<headers){
   if(first==0&&top==0)return null;
   return new ListAnchor(listContextKey(),true,first,top,-1);
  }
  int dataIdx=first-headers;
  ListAnchor anchor=new ListAnchor(listContextKey(),false,first,top,dataIdx);
  int count=currentAdapter.getCount();
  for(int i=dataIdx;i<Math.min(count,dataIdx+8);i++)anchor.keys.add(currentAdapter.getItem(i).key());
  for(int i=dataIdx-1;i>=Math.max(0,dataIdx-4);i--)anchor.keys.add(currentAdapter.getItem(i).key());
  return anchor;
 }
 void restoreListAnchor(ListView list,Report report,ListAnchor anchor){
  if(anchor==null||!listContextKey().equals(anchor.contextKey))return;
  if(anchor.headerOnly){
   list.setSelectionFromTop(anchor.firstPos,anchor.top);
   return;
  }
  int headers=list.getHeaderViewsCount();
  if(report.list.isEmpty())return;
  int found=-1;
  for(String key:anchor.keys){
   for(int i=0;i<report.list.size();i++){
    if(key.equals(report.list.get(i).key())){found=i;break;}
   }
   if(found>=0)break;
  }
  if(found<0)found=Math.min(anchor.dataIndex,report.list.size()-1);
  list.setSelectionFromTop(headers+Math.max(0,found),anchor.top);
 }
 void syncSelectionDock(Report a){
  if(selectionDock==null)return;
  selectionDock.removeAllViews();
  if(selecting&&(tab==0||tab==CALENDAR)){
   selectionDock.setVisibility(View.VISIBLE);
   selectionDock.addView(selectionBar(a));
  }else{
   selectionDock.setVisibility(View.GONE);
   selCount=null;
  }
 }
 void enterSelection(Entry e){
  selecting=true;selected.clear();selected.add(e.key());
  if(selectionDock!=null&&currentAdapter!=null){
   syncSelectionDock(currentReport);
   currentAdapter.notifyDataSetChanged();
  }else draw();
 }
 void exitSelection(){
  clearSelection();
  if(selectionDock!=null&&currentAdapter!=null){
   syncSelectionDock(currentReport);
   currentAdapter.notifyDataSetChanged();
  }else draw();
 }
 // A single idle-expiring worker. Pending requests are cancelled whenever their page is replaced.
 static final java.util.concurrent.ThreadPoolExecutor REPORTS=new java.util.concurrent.ThreadPoolExecutor(
   0,1,10,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.LinkedBlockingQueue<>(),
   r->{Thread t=new Thread(r,"ledger-read");t.setDaemon(true);return t;});
 java.util.concurrent.Future<?> pendingReport;
 int nextListPosition=-1;
 void ledger(LinearLayout root,boolean switched){
  final ListAnchor anchor=pendingAnchor;pendingAnchor=null;
  final boolean notifyFallback=dateSwitchNotice;dateSwitchNotice=false;
  ListView list=tab==0?new MonthList():tab==1?statsPanel.new StatsList():new ListView(this);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setPadding(pad,dp(2),pad,dp(18));list.setClipToPadding(false);
  list.setSelector(android.R.color.transparent);
  root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  selectionDock=layout(false);
  selectionDock.setPadding(pad,dp(6),pad,dp(8));
  selectionDock.setBackgroundColor(BG);
  selectionDock.setVisibility(View.GONE);
  root.addView(selectionDock,size(-1,-2));
  col=layout(false);currentList=list;
  LedgerQuery request=new LedgerQuery(this);
  int next=nextListPosition;nextListPosition=-1;
  if(!request.large()){
   bindLedger(request,request.read(true),list,switched,next,anchor,notifyFallback);
   return;
  }
  list.setContentDescription("正在汇总账单");
  pendingReport=REPORTS.submit(()->{
   Report report;
   try{report=request.read(true);}
   catch(RuntimeException error){
    runOnUiThread(()->{
     if(currentList!=list||isFinishing()||isDestroyed())return;
     pendingReport=null;list.setContentDescription(null);
     TextView retry=chip("读取未完成，点此重试",v->draw());
     list.addHeaderView(retry);list.setAdapter(new Transactions(new Report()));
    });
    return;
   }
   runOnUiThread(()->{
    if(currentList!=list||root!=page||isFinishing()||isDestroyed())return;
    pendingReport=null;list.setContentDescription(null);
    bindLedger(request,report,list,switched,next,anchor,notifyFallback);
   });
  });
 }
 void bindLedger(LedgerQuery request,Report a,ListView list,boolean switched,int next,ListAnchor anchor,boolean notifyFallback){
  request.applyTo(this);
  if(notifyFallback&&!request.fallbackMessage.isEmpty())say(request.fallbackMessage);
  if(tab==0){
   String active=Topics.active(db);
   if(query.isEmpty()&&!selecting&&!active.isEmpty()){
    col.addView(chip("今日自动归入："+active+" · 结束",v->{Topics.activate(db,"");draw();}));space(col,6);
   }
   if(query.isEmpty()&&!selecting&&m().supportsScanReview()){
    long n=PayReview.count(db);
    if(n>0){
     TextView review=label("有 "+n+" 笔自动识别账单待确认 · 去核对 ›",13,GREEN,true);
     review.setPadding(dp(14),dp(12),dp(14),dp(12));review.setGravity(Gravity.CENTER);
     review.setBackground(pressFillBg(MINT,MINT_DEEP,16));
     review.setOnClickListener(v->PayReview.list(m()));pressable(review);
     col.addView(review,size(-1,-2));space(col,10);
    }
   }
   if(!query.isEmpty())SearchPanel.summary(this,a);else monthOverview(a);
  }else if(tab==CALENDAR){new CalendarPanel(this).calendarView(a);}else statsPanel.stats(a);
  list.addHeaderView(col,null,false);
  if(a.hits>a.list.size()){
   TextView more=label("再看 40 笔",14,SUB,true);
   more.setGravity(Gravity.CENTER);more.setBackground(pressFillBg(SUBTLE,0x180d6b5d,16));
   more.setOnClickListener(v->{nextListPosition=limit+1;limit+=40;draw();});pressable(more);
   LinearLayout footer=layout(false);footer.addView(more,size(-1,dp(50)));list.addFooterView(footer,null,false);
  }
  Transactions adapter=new Transactions(a);
  list.setAdapter(adapter);currentList=list;currentAdapter=adapter;currentReport=a;
  syncSelectionDock(a);
  if(nextRestoreList==list){list.setSelectionFromTop(returnPosition,returnOffset-list.getListPaddingTop());nextRestoreList=null;}
  else if(anchor!=null)restoreListAnchor(list,a,anchor);
  else if(next>=0)list.setSelection(next);
  if(monthAnimDir!=0&&animEnabled()){
   int dir=monthAnimDir;monthAnimDir=0;
   list.setAlpha(0f);list.setTranslationY(dir*dp(56));
   list.animate().alpha(1f).translationY(0f).setDuration(240).setInterpolator(EASE_OUT).start();
  }else if(switched)enterAnim(list);
 }
 // ================= 明细滑动切换月份 =================
 int monthAnimDir;
 void stepMonth(int step){
  month.set(Calendar.DAY_OF_MONTH,1);month.add(Calendar.MONTH,step);
  if(ym().equals(fmt("yyyy-MM",new Date())))month=Calendar.getInstance();
  changeDateOnTab();
 }
 // Observe DOWN before any clickable child can consume it. Never accumulate MOVE deltas.
 final class MonthList extends ListView{
  final int slop=Math.max(dp(18),ViewConfiguration.get(Screen.this).getScaledTouchSlop()*2);
  final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
  float startX,startY,progress;
  int pointer=-1,step;
  boolean top,bottom,claimed;
  String target="";
  ValueAnimator settle;
  MonthList(){super(Screen.this);setOverScrollMode(OVER_SCROLL_NEVER);}
  float threshold(){return Math.max(dp(110),getResources().getDisplayMetrics().heightPixels/3f);}
  boolean available(){return currentList==this&&tab==0&&query.isEmpty()&&!selecting&&addStep==0&&!busy;}
  void resetPull(){
   if(settle!=null){settle.cancel();settle=null;}
   pointer=-1;step=0;claimed=false;progress=0;invalidate();
  }
  void retract(){
   pointer=-1;
   if(progress<=0||!animEnabled()){resetPull();return;}
   settle=ValueAnimator.ofFloat(progress,0);
   settle.setDuration(160);settle.setInterpolator(EASE_OUT);
   settle.addUpdateListener(v->{progress=(float)v.getAnimatedValue();invalidate();});
   settle.start();
  }
  @Override protected void onDetachedFromWindow(){resetPull();super.onDetachedFromWindow();}
  @Override public boolean dispatchTouchEvent(MotionEvent e){
   int action=e.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    resetPull();
    if(available()){
     startX=e.getRawX();startY=e.getRawY();pointer=e.getPointerId(0);
     top=!canScrollVertically(-1);bottom=!canScrollVertically(1);
    }
    return super.dispatchTouchEvent(e);
   }
   if(pointer<0)return claimed||super.dispatchTouchEvent(e);
   if(action==MotionEvent.ACTION_CANCEL||e.getPointerCount()!=1||e.getPointerId(0)!=pointer||!available()){
    boolean consumed=claimed;
    if(consumed)retract();else pointer=-1;
    return consumed||super.dispatchTouchEvent(e);
   }
   float dx=Math.abs(e.getRawX()-startX),dy=e.getRawY()-startY;
   if(action==MotionEvent.ACTION_MOVE&&!claimed&&Math.max(dx,Math.abs(dy))>slop){
    int dir=dy>0?-1:1;
    if(Math.abs(dy)<dx*1.5f||!(dir<0?top:bottom)||canScrollVertically(dir)){
     pointer=-1;return super.dispatchTouchEvent(e);
    }
    // Cancel the row's pending click before taking over the gesture.
    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
    super.dispatchTouchEvent(cancel);cancel.recycle();
    claimed=true;step=dir;
    Calendar next=(Calendar)month.clone();next.set(Calendar.DAY_OF_MONTH,1);next.add(Calendar.MONTH,step);
    target=fmt("yyyy年M月",next.getTime());
   }
   if(!claimed){
    if(action==MotionEvent.ACTION_UP)pointer=-1;
    return super.dispatchTouchEvent(e);
   }
   float distance=-step*dy;
   boolean straight=distance>=dx*1.5f;
   boolean full=progress>=1;
   progress=straight?Math.min(1f,Math.max(0f,(distance-slop)/(threshold()-slop))):0;
   invalidate();
   if(action==MotionEvent.ACTION_UP){
    if(full&&progress>=1){
     int direction=step;resetPull();
     monthAnimDir=animEnabled()?direction:0;stepMonth(direction);
    }else retract();
   }
   return true;
  }
  @Override protected void dispatchDraw(Canvas canvas){
   if(progress<=0){super.dispatchDraw(canvas);return;}
   float gap=dp(64)*(float)Math.sqrt(progress);
   int save=canvas.save();canvas.translate(0,-step*gap);super.dispatchDraw(canvas);canvas.restoreToCount(save);
   // Draw in the revealed space without moving the list's touch coordinates.
   float y=step<0?gap/2:getHeight()-gap/2;
   float scale=Math.min(1f,gap/dp(46));
   save=canvas.save();canvas.translate(getWidth()/2f,y);canvas.scale(scale,scale);
   ink.setTextSize(dp(13));ink.setTypeface(Typeface.DEFAULT_BOLD);
   float r=dp(15),x=-(ink.measureText(target)+dp(10))/2;
   ink.setStyle(Paint.Style.STROKE);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeWidth(dp(3));
   ink.setColor(MINT_DEEP);canvas.drawCircle(x,0,r,ink);
   ink.setColor(GREEN);canvas.drawArc(x-r,-r,x+r,r,-90,360*progress,false,ink);
   ink.setStrokeWidth(dp(2));
   if(progress>=1){
    canvas.drawLine(x-dp(6),0,x-dp(2),dp(4),ink);
    canvas.drawLine(x-dp(2),dp(4),x+dp(6),-dp(4),ink);
   }else{
    float tip=-step*dp(6);
    canvas.drawLine(x,-tip,x,tip,ink);
    canvas.drawLine(x-dp(5),0,x,tip,ink);canvas.drawLine(x+dp(5),0,x,tip,ink);
   }
   ink.setStyle(Paint.Style.FILL);
   canvas.drawText(target,x+r+dp(10),-(ink.ascent()+ink.descent())/2,ink);
   canvas.restoreToCount(save);
  }
 }
 ListView currentList,nextRestoreList;
 TextView txtHeader(String s){TextView v=label(s,18,INK,true);v.setPadding(0,dp(19),0,dp(9));return v;}
 // ================= 自定义分类 =================
 interface Pick{void run(String name);}
 // 自定义分类按 支出/收入 分开保存，互不影响
 ArrayList<String> customCats(boolean income){
  if(db.prefs.contains("customCats")&&!db.prefs.getBoolean("customCatsSplit",false)){
   // 旧版本合并列表一次性迁移到支出侧
   db.prefs.edit().putBoolean("customCatsSplit",true)
    .putString("customCats.out",db.prefs.getString("customCats","[]"))
    .putString("customCats.in","[]").apply();
  }
  ArrayList<String> names=new ArrayList<>();
  try{
   JSONArray a=new JSONArray(db.prefs.getString(income?"customCats.in":"customCats.out","[]"));
   for(int i=0;i<a.length();i++){
    String name=a.optString(i,"").trim();if(!name.isEmpty())names.add(name);
   }
  }catch(JSONException ignored){}
  return names;
 }
 void addCustomCat(String name,boolean income){
  try{
   ArrayList<String> list=customCats(income);
   if(list.contains(name))return;
   list.add(name);
   db.prefs.edit().putString(income?"customCats.in":"customCats.out",new JSONArray(list).toString()).apply();
  }catch(Exception ignored){}
 }
 void removeCustomCat(String name,boolean income){
  try{
   ArrayList<String> list=customCats(income);
   if(list.remove(name))db.prefs.edit().putString(income?"customCats.in":"customCats.out",new JSONArray(list).toString()).apply();
  }catch(Exception ignored){}
 }
 void placeCustom(String name,boolean income){
  // 添加时不占用另一侧的同名分类；两侧允许各自存在同名自定义
  addCustomCat(name,income);
 }
 void moveCustomSide(String name,boolean income){
  removeCustomCat(name,!income);
  addCustomCat(name,income);
 }
 boolean incomeSide(){return "收入".equals(addType);}
 Categories categories(boolean income){
  return new Categories(customCats(false),customCats(true),db.hidden(income));
 }
 String[] allCats(){return visibleCats(incomeSide());}
 String[] visibleCats(boolean income){
  ArrayList<String> order=new ArrayList<>();
  try{
   JSONArray a=new JSONArray(db.prefs.getString(income?"categoryOrder.in":"categoryOrder",db.prefs.getString("categoryOrder","[]")));
   for(int i=0;i<a.length();i++){String n=a.optString(i,"").trim();if(!n.isEmpty())order.add(n);}
  }catch(JSONException ignored){}
  return CategoryOrder.visible(categories(income).list(income,false),order);
 }
 void saveOrder(ArrayList<String> order){
  SharedPreferences.Editor edit=db.prefs.edit();
  putOrder(edit,incomeSide(),order);edit.apply();
 }
 void putOrder(SharedPreferences.Editor edit,boolean income,ArrayList<String> order){
  // 首次修改支出顺序前，保留旧版本合并列表中的收入顺序。
  if(!income&&!db.prefs.contains("categoryOrder.in"))
   edit.putString("categoryOrder.in",db.prefs.getString("categoryOrder","[]"));
  edit.putString(income?"categoryOrder.in":"categoryOrder",new JSONArray(order).toString());
 }
 int catColor(String cat){
  cat=Topics.parent(cat);int i=Journal.index(cat);
  if(i>=0)return PALETTE[i%PALETTE.length];
  return "待分类".equals(cat)?MUTED:PALETTE[Math.floorMod(cat.hashCode(),PALETTE.length)];
 }
 final CategorySheets categorySheets=new CategorySheets(this);
 void categoryForm(String current,boolean incomeDefault,Runnable after){categorySheets.categoryForm(current,incomeDefault,after);}
 void manageCategories(boolean archived){categorySheets.manageCategories(archived);}
 void reorderCategories(){categorySheets.reorderCategories();}
 interface PickType{void run(String name,boolean income);}
 // 支出/收入各自的分类集合：改账单、识别结果都用同一套逻辑
 static String typeFor(String name,boolean income,String original){
  if(income)return "退款".equals(Topics.parent(name))?"退款":"收入";
  return "转账".equals(original)||"还款".equals(original)||"垫付".equals(original)?original:"支出";
 }
 void pickCategory(String current,boolean income,PickType pick){categorySheets.pickCategory(current,income,pick);}
 void flowTabs(Report a){
  LinearLayout seg=layout(true);seg.setBackground(cardBg(16));seg.setPadding(dp(4),dp(4),dp(4),dp(4));elevate(seg,1f);
  String[] keys={"all","out","in"};String[] names={"全部","支出","收入"};
  String[] amounts={"净支出 "+money(a.cost),money(a.gross),money(a.earn)};
  int[] counts={a.count,a.outCount,a.inCount};
  for(int i=0;i<3;i++){
   boolean on=flow.equals(keys[i]);
   LinearLayout t=layout(false);t.setGravity(Gravity.CENTER_HORIZONTAL);
   t.setPadding(dp(2),dp(8),dp(2),dp(7));
   t.setBackground(on?pressFillBg(GREEN,0x30ffffff,12):pressFillBg(0x00000000,0x160d6b5d,12));
   TextView nameV=num(label(names[i]+" "+counts[i],13,on?WHITE:SUB,true));nameV.setGravity(Gravity.CENTER);t.addView(nameV);
   space(t,2);
   TextView amtV=amountLabel(amounts[i],11,on?HERO_SUB:MUTED);amtV.setGravity(Gravity.CENTER);t.addView(amtV,size(-1,dp(17)));
   final String key=keys[i];
   t.setOnClickListener(v->{if(!flow.equals(key)){clearSelection();flow=key;limit=40;draw();}});pressable(t);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=dp(3);
   seg.addView(t,lp);
  }
  col.addView(seg);space(col,2);
 }
 View marker(int color){
  View dot=new View(this);dot.setBackground(box(color,4));return dot;
 }
 // ================= 多选批量删除 =================
 void updateSelCount(){if(selCount!=null)selCount.setText("已选 "+selected.size()+" 笔");}
 View selectionBar(Report a){
  LinearLayout sel=layout(true);sel.setPadding(dp(12),dp(9),dp(12),dp(9));sel.setBackground(cardBg(16));elevate(sel,1.5f);
  selCount=num(label("已选 "+selected.size()+" 笔",14,GREEN,true));fill(sel,selCount);
  sel.addView(chip("全选",v->{selected.clear();selectAllMatching();updateSelCount();if(currentAdapter!=null)currentAdapter.notifyDataSetChanged();else draw();}));
  space(sel,6);
  sel.addView(chip("修改",v->batchEdit()));
  space(sel,6);
  TextView del=chip("删除",v->confirmBatchDelete());del.setTextColor(SPENT_TEXT);del.setBackground(pressFillBg(SPENT_BG,0x20c34a3a,99));sel.addView(del);
  space(sel,6);
  sel.addView(chip("取消",v->exitSelection()));
  return sel;
 }
 boolean matchSel(Entry e){
  if(tab==0&&!flow.equals("all")&&!(flow.equals("in")?"收入":"支出").equals(e.kind))return false;
  if(!filter.isEmpty()&&(!e.expense()||!filter.equals(e.cat())))return false;
  return SearchPanel.matches(e,query);
 }
 void selectAllMatching(){
  String[] bounds=globalSearch()?new String[]{"0000-00-00","9999-99-99"}:periodRange(month,tab==CALENDAR?DAILY:MONTHLY);
  LedgerRows.visit(db,bounds,e->{if(matchSel(e))selected.add(e.key());});
 }
 void confirmBatchDelete(){
  if(selected.isEmpty()){say("先勾选要删除的账单");return;}
  Sheet.confirm(this,"删除选中的 "+selected.size()+" 笔账单？",m().deletionWarning(false),"删除",this::performBatchDelete);
 }
 // Find a shared date without reading every bill or exceeding SQLite's bind limit.
 static final class SelectionInfo{
  Calendar date;boolean roles;
 }
 SelectionInfo selectionInfo(){
  SelectionInfo info=new SelectionInfo();
  String day=null;boolean mixed=false,scanned=false;
  JSONObject meta=Topics.metadata(db);
  for(boolean local:new boolean[]{true,false}){
   List<String> ids=new ArrayList<>();
   String prefix=local?"L:":"#";
   for(String key:selected)if(key.startsWith(prefix))ids.add(key.substring(prefix.length()));
   for(int i=0;i<ids.size();i+=500){
    List<String> chunk=ids.subList(i,Math.min(i+500,ids.size()));
    String sql=(local?"SELECT day,data FROM entries WHERE "+Store.LOCAL_ROWS+" AND ":"SELECT day,category,project FROM mirror WHERE ")+
      "id IN ("+TextUtils.join(",",Collections.nCopies(chunk.size(),"?"))+")";
    try(Cursor c=db.getReadableDatabase().rawQuery(sql,chunk.toArray(new String[0]))){
     while(c.moveToNext()){
      String next=c.getString(0);
      if(TextUtils.isEmpty(next)||day!=null&&!day.equals(next))mixed=true;
      day=next;
      if(!info.roles){
       String cat,project;
       if(local){
        try{
         JSONObject data=new JSONObject(c.getString(1));cat=data.optString("category");project=data.optString("project");
        }catch(JSONException invalid){continue;}
       }else{cat=c.getString(1);project=c.getString(2);}
       if(Topics.supportsRole(db,cat))info.roles=true;
       else if(!TextUtils.isEmpty(project)){
        if(!scanned&&!meta.has(project)&&!project.contains(Topics.SEP)){
         meta=Topics.projectTypes(db);scanned=true;
        }
        info.roles=!Topics.decodeRole(meta,project).isEmpty();
       }
      }
      if(mixed&&info.roles)return info;
     }
    }
   }
  }
  if(!mixed&&day!=null)info.date=calendarFor(day);
  return info;
 }
 // Resolve the visible row and write the change in the same transaction as the sync queue.
 static final class BatchPatch{
  final Store store;
  final JSONObject fields,meta;
  final String event,role;
  BatchPatch(Store db,JSONObject fields,String event,String role){
   store=db;this.fields=fields;this.event=event;this.role=role;
   meta=event==null&&role==null?null:Topics.projectTypes(db);
  }
  JSONObject forRow(String raw,String kind,String day,String category)throws JSONException{
   String event=this.event,role=this.role;
   // In a mixed batch, an activity applies to all rows. A role only applies where supported.
   if(role!=null&&!Topics.showRoleRow(store,fields.optString("category",category),Topics.decodeRole(meta,raw)))role=null;
   // Reclassifying a transfer, repayment or refund must not turn it into ordinary spending.
   boolean keepKind=fields.has("category")&&fields.has("type")&&!"支出".equals(kind)&&!"收入".equals(kind);
   if(!keepKind&&event==null&&role==null)return fields;
   JSONObject patch=new JSONObject(fields.toString());
   if(keepKind)patch.remove("type");
   if(event!=null||role!=null){
    if(Topics.EACH_DAY.equals(event)){
     event=java.time.LocalDate.parse(fields.optString("date",day)).format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
     if(!Topics.decodeRole(meta,event).isEmpty())throw new JSONException("日期已用作角色名");
    }
    String next=Topics.encode(event==null?Topics.decodeEvent(meta,raw):event,role==null?Topics.decodeRole(meta,raw):role);
    patch.put("project",next);
   }
   return patch;
  }
 }
 boolean mutateRow(String key,JSONObject fields,boolean remove,BatchPatch batch)throws JSONException{
  if(key==null||key.length()<2)return false;
  if(key.startsWith("L:")){
   String id=key.substring(2);
   JSONObject data=db.local(id);if(data==null)return false;
   if(remove)db.deleteLocal(id);
   else{
    if(batch!=null)fields=batch.forRow(data.optString("project"),data.optString("type","支出"),data.optString("date"),data.optString("category"));
    if(batch!=null&&fields.length()==0)return false;
    fields=Topics.editLabels(data,fields);
    for(Iterator<String> it=fields.keys();it.hasNext();){
     String k=it.next();data.put(k,fields.get(k));
    }
    if(fields.has("amount"))data.put("cents",Store.cents(fields.getString("amount")));
    if(!SyncFields.error(fields,true).isEmpty())throw new JSONException("修改字段无效");
    db.updateLocal(id,data);
   }
  }else{
   long pc=Long.parseLong(key.substring(1));
   if(batch!=null){
    try(Cursor c=db.getReadableDatabase().rawQuery("SELECT project,kind,day,category FROM mirror WHERE id=?",new String[]{""+pc})){
     if(!c.moveToFirst())return false;
     fields=batch.forRow(c.getString(0),c.getString(1),c.getString(2),c.getString(3));
    }
   }else if(!db.hasMirrorRow(pc))return false;
   if(batch!=null&&fields.length()==0)return false;
   if(!remove&&!SyncFields.error(fields,true).isEmpty())throw new JSONException("修改字段无效");
   db.editMirror(pc,fields,remove);
  }
  return true;
 }
 int mutateRows(Collection<String> keys,JSONObject fields,boolean remove){return mutateRows(keys,fields,remove,null,null,false);}
 int mutateRows(Collection<String> keys,JSONObject fields,boolean remove,String event,String role,boolean batch){
  android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();
  int count=0;
  sql.beginTransactionNonExclusive();
  try{
   BatchPatch patch=batch&&!remove&&(event!=null||role!=null||fields.has("category"))?new BatchPatch(db,fields,event,role):null;
   for(String key:keys)if(mutateRow(key,fields,remove,patch))count++;
   sql.setTransactionSuccessful();
  }catch(Exception ex){return -1;}
  finally{sql.endTransaction();}
  return count;
 }
 void applySelection(Collection<String> ids,JSONObject fields,boolean remove,String date){
  applySelection(ids,fields,remove,date,null,null);
 }
 void applySelection(Collection<String> ids,JSONObject fields,boolean remove,String date,String event,String role){
  int expected=ids.size(),n=mutateRows(ids,fields,remove,event,role,true);
  if(n<0){say("未能保存，本次操作已撤销");return;}
  clearSelection();
  if(date!=null&&n>0&&!globalSearch())month=calendarFor(date);
  draw();
  say((remove?"已删除 ":"已修改 ")+n+" 笔"+(n<expected?(role!=null?"，已跳过不适用或已变更的账单":"，其余账单已变化，请重新核对"):""));
  if(n>0)m().autoSend();
 }
 void performBatchDelete(){applySelection(selected,null,true,null);}
 void batchEdit(){entrySheets.batchEdit();}
 void applyBatchEdit(String note,String date,String cat,boolean income){applyBatchEdit(note,date,cat,income,null);}
 void applyBatchEdit(String note,String date,String cat,boolean income,String project){
  applyBatchEdit(note,date,cat,income,project==null?null:Topics.decodeEvent(db,project),project==null?null:Topics.decodeRole(db,project));
 }
 void applyBatchEdit(String note,String date,String cat,boolean income,String event,String role){
  try{
   JSONObject f=new JSONObject();
   if(date!=null)f.put("date",date);
   if(cat!=null)f.put("category",cat).put("type",typeFor(Topics.parent(cat),income,"支出"));
   if(note!=null&&!note.isEmpty())f.put("note",note);
   if(f.length()>0||event!=null||role!=null)applySelection(selected,f,false,date,event,role);
  }catch(JSONException ex){say("请检查要修改的内容");}
 }
 boolean categoryMatch(String category,String kind,String target,boolean income){
  String name=category==null||category.isEmpty()?"待分类":category.split("/",2)[0];
  return target.equals(name)&&(income?"收入":"支出").equals(kind);
 }
 static final class CategoryScope{
  final ArrayList<String> ids=new ArrayList<>();
  long totalCents;
  int reimbursableCount,excludedReimbursableCount;
  boolean includeReimbursable;
  boolean sameSet(CategoryScope other){
   return other!=null&&totalCents==other.totalCents&&ids.size()==other.ids.size()&&new HashSet<>(ids).equals(new HashSet<>(other.ids));
  }
 }
 CategoryScope categoryScope(String cat,boolean onlyMonth,boolean income,String monthPrefix){
  CategoryScope scope=new CategoryScope();
  boolean include=db.includeReimbursable();
  scope.includeReimbursable=include;
  String[] bounds=onlyMonth?new String[]{monthPrefix+"01",monthPrefix+"31"}:new String[]{"0000-00-00","9999-99-99"};
  LedgerRows.visit(db,bounds,e->{
   if(!categoryMatch(e.category,e.kind,cat,income))return;
   if(e.reimbursable&&!include){scope.excludedReimbursableCount++;return;}
   scope.ids.add(e.key());scope.totalCents+=e.cents;
   if(e.reimbursable)scope.reimbursableCount++;
  });
  return scope;
 }
 ArrayList<String> categoryIds(String cat,boolean onlyMonth){
  return categoryScope(cat,onlyMonth,statsIncome,ym()+"-").ids;
 }
 String categoryDeleteDetail(String cat,String kind,String range,CategoryScope scope,boolean income){
  String claims=income?"":scope.includeReimbursable?"，含可报销 "+scope.reimbursableCount+" 笔":"，已排除可报销 "+scope.excludedReimbursableCount+" 笔";
  return range+" · "+cat+" · "+kind+" "+scope.ids.size()+" 笔，共 "+money(scope.totalCents)+claims+"。"+m().deletionWarning(false);
 }
 void executeCategoryDelete(String cat,boolean onlyMonth,boolean income,String prefix,CategoryScope original){
  CategoryScope current=categoryScope(cat,onlyMonth,income,prefix);
  if(!original.sameSet(current)||original.includeReimbursable!=current.includeReimbursable){
   say("账单已变化，请重新确认删除范围");deleteCategory(cat,income,prefix);return;
  }
  doDeleteCategory(cat,current.ids);
 }
 void deleteCategory(String cat){deleteCategory(cat,statsIncome,ym()+"-");}
 void deleteCategory(String cat,boolean income,String monthPrefix){
  CategoryScope all=categoryScope(cat,false,income,monthPrefix),mon=categoryScope(cat,true,income,monthPrefix);
  if(all.ids.isEmpty()){say("「"+cat+"」名下没有账单");return;}
  String kind=income?"收入":"支出";
  String monthLabel=monthPrefix.length()>=7?monthPrefix.substring(0,4)+"年"+Integer.parseInt(monthPrefix.substring(5,7))+"月":ym();
  boolean hasAll=all.ids.size()>mon.ids.size();
  final boolean[] useAll={mon.ids.isEmpty()};
  LinearLayout body=layout(false);body.setPadding(pad,dp(6),pad,dp(6));
  body.addView(label("选择删除范围",13,MUTED,true));space(body,8);
  LinearLayout[] cards=new LinearLayout[2];
  TextView[] radios=new TextView[2];
  TextView summary=num(label("",13,SUB,false));summary.setLineSpacing(dp(4),1f);
  Runnable[] paint={null};
  for(int i=0;i<2;i++){
   boolean isAll=i==1;
   if(isAll&&!hasAll)continue;
   if(!isAll&&mon.ids.isEmpty())continue;
   CategoryScope sc=isAll?all:mon;
   LinearLayout opt=layout(true);opt.setPadding(dp(14),dp(12),dp(14),dp(12));
   TextView dot=label("",14,GREEN,true);dot.setGravity(Gravity.CENTER);
   opt.addView(dot,size(dp(22),dp(22)));space(opt,10);
   LinearLayout info=layout(false);
   info.addView(label(isAll?"全部时间（含历史月份）":"仅本月（"+monthLabel+"）",15,INK,true));space(info,2);
   info.addView(num(label(sc.ids.size()+" 笔 · 共 "+money(sc.totalCents),13,SUB,false)));
   fill(opt,info);
   opt.setOnClickListener(v->{useAll[0]=isAll;paint[0].run();});
   pressable(opt);
   cards[i]=opt;radios[i]=dot;
   body.addView(opt,size(-1,-2));space(body,8);
  }
  LinearLayout infoBox=layout(false);infoBox.setBackground(box(SUBTLE,14));infoBox.setPadding(dp(14),dp(12),dp(14),dp(12));
  infoBox.addView(summary);
  body.addView(infoBox,size(-1,-2));
  Sheet panel=new Sheet(this,"批量删除「"+cat+"」"+kind,"先确认范围，再执行删除",body);
  panel.action("取消",false,null);
  TextView danger=panel.button("删除",true);
  paint[0]=()->{
   for(int i=0;i<2;i++){
    if(cards[i]==null)continue;
    boolean on=(i==1)==useAll[0];
    cards[i].setSelected(on);
    cards[i].setBackground(on?strokeBox(MINT,GREEN,1.5f,16):pressCardBg(16));
    radios[i].setText(on?"●":"○");radios[i].setTextColor(on?GREEN:MUTED);
   }
   CategoryScope cur=useAll[0]?all:mon;
   String rangeLabel=useAll[0]?"全部时间":monthLabel;
   summary.setText(categoryDeleteDetail(cat,kind,rangeLabel,cur,income));
   danger.setText(useAll[0]?"继续确认全部 "+all.ids.size()+" 笔":"删除本月 "+mon.ids.size()+" 笔");
   danger.setTextColor(SPENT_TEXT);
   danger.setBackground(pressFillBg(SPENT_BG,0x20c34a3a,14));
  };
  paint[0].run();
  danger.setOnClickListener(v->{
   panel.dialog.dismiss();
   if(!useAll[0]){
    executeCategoryDelete(cat,true,income,monthPrefix,mon);
    return;
   }
   Sheet confirmAll=Sheet.message(this,"确认删除全部时间的「"+cat+"」"+kind+"？",
     categoryDeleteDetail(cat,kind,"全部时间（包含所有历史月份）",all,income));
   confirmAll.action("取消",false,null);
   confirmAll.action("删除全部 "+all.ids.size()+" 笔",true,()->executeCategoryDelete(cat,false,income,monthPrefix,all));
   confirmAll.dialog.show();
  });
  panel.dialog.show();
 }
 void doDeleteCategory(String cat,List<String> ids){
  if(filter.equals(cat))filter=subFilter=thirdFilter="";
  applySelection(ids,null,true,null);
 }
 TextView amountLabel(String text,int max,int color){
  TextView t=num(label(text,max,color,true));t.setSingleLine();t.setHorizontallyScrolling(false);
  t.setAutoSizeTextTypeUniformWithConfiguration(9,max,1,1);t.setGravity(Gravity.CENTER_VERTICAL);return t;
 }
 class Transactions extends BaseAdapter{
  Report report;Transactions(Report a){report=a;}
  public int getCount(){return report.list.size();}
  public Entry getItem(int n){return report.list.get(n);}
  public long getItemId(int n){return n;}
  public View getView(int pos,View old,ViewGroup parent){
   Holder v=old==null?new Holder():(Holder)old.getTag();Entry e=getItem(pos);
   boolean first=tab!=CALENDAR&&(pos==0||!getItem(pos-1).date.equals(e.date));
   v.dateRow.setVisibility(first?View.VISIBLE:View.GONE);
   if(first){
    String date=e.date.substring(5).replace("-"," 月 ")+" 日";
    try{Date d=new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(e.date);date=fmt("yyyy年M月d日 · E",d);if(e.date.equals(fmt("yyyy-MM-dd",new Date())))date="今天 · "+fmt("M月d日",d);}catch(Exception ignored){}
    v.day.setText(date);
    v.daily.setVisibility(tab==0?View.VISIBLE:View.GONE);
    if(tab==0){
     v.daily.setText((query.isEmpty()?"当日支出 ":"匹配支出 ")+money(report.dailySpend.getOrDefault(e.date,0L)));
     v.dateRow.setOnClickListener(x->{if(selecting)return;month=calendarFor(e.date);period=DAILY;statsIncome=false;home(1);});
    }else v.dateRow.setOnClickListener(null);
   }
   String cat=e.cat();
   v.badge.setCat(cat,catColor(cat));
   String title=e.title();
   v.title.setText(title);v.title.setTextColor(INK);
   int cCol=catColor(cat);
   v.note.setText(Topics.badge(e.category,title));v.claim.setVisibility(e.reimbursable?View.VISIBLE:View.GONE);
   int tagBg=AppTheme.tagBg(cCol);
   v.note.setTextColor(AppTheme.tagText(cCol,tagBg));
   v.note.setBackground(box(tagBg,8));
  boolean plus=e.income();
  // 右侧一列：第一行金额（支出 − 红字 / 收入 + 绿字），第二行时间，整体右对齐
  String amount=(plus?"+":"−")+money(e.cents);
  String when=clockLabel(e.time);
  SpannableString sideText=new SpannableString(amount+"\n"+when);
  sideText.setSpan(new ForegroundColorSpan(plus?GREEN:SPENT_TEXT),0,amount.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  sideText.setSpan(new AbsoluteSizeSpan(17,true),0,amount.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  sideText.setSpan(new StyleSpan(Typeface.BOLD),0,amount.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  sideText.setSpan(new ForegroundColorSpan(MUTED),amount.length(),sideText.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  sideText.setSpan(new AbsoluteSizeSpan(11,true),amount.length(),sideText.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  v.side.setText(sideText);
   v.check.setVisibility(selecting?View.VISIBLE:View.GONE);
   v.check.setOnCheckedChangeListener(null);
   v.check.setChecked(selected.contains(e.key()));
   v.check.setOnCheckedChangeListener((b,on)->{if(on)selected.add(e.key());else selected.remove(e.key());updateSelCount();});
   v.title.setOnClickListener(x->{if(selecting)v.check.toggle();else entrySheets.quickNote(e);});
   v.note.setOnClickListener(x->{if(selecting)v.check.toggle();else entrySheets.quickCategory(e);});
   v.row.setOnClickListener(x->{if(selecting)v.check.toggle();else editEntry(e);});
   v.row.setOnLongClickListener(x->{if(tab==1)return false;if(!selecting)enterSelection(e);else v.check.toggle();return true;});
   return v.wrap;
  }
 }
 class Holder{
  LinearLayout wrap=layout(false),row=layout(true);
  TextView day=num(label("",13,MUTED,true)),title=label("",16,INK,true),note=label("",12,GREEN,false),side=num(label("",17,INK,false));
  LinearLayout dateRow=layout(true);
  TextView daily=amountLabel("",13,INK);
  final TextView claim=label("报销",11,GREEN_DARK,true);
  CheckBox check;Icons.CatIcon badge;
  Holder(){
   wrap.setTag(this);dateRow.setPadding(dp(4),dp(8),dp(4),dp(4));fit(day);
   fill(dateRow,day);daily.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
   dateRow.addView(daily,new LinearLayout.LayoutParams(0,dp(28),1));wrap.addView(dateRow);
   row.setPadding(dp(13),dp(13),dp(14),dp(13));row.setBackground(pressCardBg(16));elevate(row,1f);pressable(row);
   row.setBaselineAligned(false);
   check=new CheckBox(Screen.this);check.setVisibility(View.GONE);check.setScaleX(0.92f);check.setScaleY(0.92f);check.setPadding(0,0,dp(2),0);
   row.addView(check,size(dp(30),-2));
   badge=new Icons.CatIcon(Screen.this,"待分类",catColor("待分类"));row.addView(badge,size(dp(42),dp(42)));
   LinearLayout text=layout(false);text.setPadding(dp(12),0,dp(10),0);
   fit(title);text.addView(title);space(text,5);
   LinearLayout line2=new LinearLayout(Screen.this){
    @Override protected void onMeasure(int w,int h){
     int width=MeasureSpec.getSize(w);
     if(claim.getVisibility()==VISIBLE){
      claim.measure(MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
      width-=claim.getMeasuredWidth()+dp(4);
     }
     int max=Math.max(0,width);
     if(note.getMaxWidth()!=max)note.setMaxWidth(max);
     super.onMeasure(w,h);
    }
   };
   note.setSingleLine();note.setEllipsize(TextUtils.TruncateAt.END);note.setPadding(dp(8),dp(3),dp(8),dp(3));line2.addView(note);
   claim.setSingleLine(true);claim.setPadding(dp(6),dp(3),dp(6),dp(3));claim.setBackground(box(MINT,8));
   claim.measure(0,0);
   LinearLayout.LayoutParams cp=size(-2,-2);cp.leftMargin=dp(4);line2.addView(claim,cp);
   text.addView(line2,new LinearLayout.LayoutParams(-1,-2));fill(row,text);
   // 右侧列用单个 TextView，显式 wrap 尺寸，避免嵌套布局测量异常导致金额被挤出屏幕
   side.setGravity(Gravity.END);side.setSingleLine(false);side.setLineSpacing(dp(3),1f);
   row.addView(side,new LinearLayout.LayoutParams(-2,-2));
   wrap.addView(row);space(wrap,7);
  }
 }
 static boolean isIncomeKind(String k){return "收入".equals(k)||"收回".equals(k)||"退款".equals(k);}
 ArrayList<String> frequentNotes(String cat,boolean incomeSide,int limit){
  final HashMap<String,Integer> catScore=new HashMap<>();
  final String targetCat=cat==null?"":cat.split("/",2)[0].trim();
  if(targetCat.isEmpty())return new ArrayList<>();
  Set<String> labels=Topics.noteLabels(db,cat),plans=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
  PlanNote.excludePlans(db,targetCat,plans);
  Set<String> hidden=db.prefs.getStringSet("hiddenNotes",Collections.emptySet());
  final int[] idx={0};
  java.util.function.BiConsumer<String,String> record=(rawKind,rawNote)->{
   if(isIncomeKind(rawKind)!=incomeSide)return;
   if(rawNote==null)return;
   String n=rawNote.trim();
   if(n.isEmpty()||n.length()>18||"未标明商户".equals(n)||"手动记账".equals(n))return;
   if(labels.contains(n)||hidden.contains(noteKey(targetCat,incomeSide,n)))return;
   if(!plans.isEmpty()){
    int split=n.indexOf(Topics.SEP);
    if(plans.contains(split<0?n:n.substring(0,split)))return;
   }
   int recency=Math.max(1,24-idx[0]/14);
   idx[0]++;
   catScore.put(n,catScore.getOrDefault(n,0)+50+recency);
  };
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT data FROM entries WHERE "+Store.LOCAL_ROWS+" ORDER BY day DESC,stamp DESC LIMIT 400",null)){
   while(c.moveToNext()){
    try{
     JSONObject o=new JSONObject(c.getString(0));
     String c0=o.optString("category","").split("/",2)[0].trim();
     if(targetCat.equals(c0))record.accept(o.optString("type","支出"),o.optString("note"));
    }catch(Exception ignored){}
   }
  }catch(Exception ignored){}
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT kind,memo FROM mirror WHERE memo IS NOT NULL AND memo<>'' AND (category=? OR category LIKE ?) ORDER BY day DESC,id DESC LIMIT 600",new String[]{targetCat,targetCat+"/%"})){
   while(c.moveToNext())record.accept(c.getString(0),c.getString(1));
  }catch(Exception ignored){}
  ArrayList<String> res=new ArrayList<>();
  ArrayList<Map.Entry<String,Integer>> catList=new ArrayList<>(catScore.entrySet());
  catList.sort((a,b)->Integer.compare(b.getValue(),a.getValue()));
  for(Map.Entry<String,Integer> e:catList){
   if(res.size()>=limit)break;
   res.add(e.getKey());
  }
  return res;
 }
 String noteKey(String cat,boolean income,String note){
  return cat.split("/",2)[0].trim()+"|"+(income?"收入":"支出")+"|"+note;
 }
 final EntrySheets entrySheets=new EntrySheets(this);
 void fillNoteSlot(FrameLayout slot,PlanNote target,String cat,boolean income,boolean white,int top){
  entrySheets.fillNoteSlot(slot,target,cat,income,white,top);
 }
 void editEntry(Entry e){entrySheets.editEntry(e);}
 public void onBackPressed(){if(staged!=null||heldButton!=null){stopPress(heldButton!=null);return;}if(closingEntry)return;if(shotsPage)closeShots();else if(addStep>0)cancelEntry();else if(selecting)exitSelection();else if(tab==1&&!filter.isEmpty()&&!subFilter.isEmpty()){if(thirdFilter.isEmpty())subFilter="";else thirdFilter="";limit=40;draw();}else if(tab==1&&!filter.isEmpty())home(1);else if(tab==3&&(editionPage||motionPage))home(3);else if(tab!=0||!query.isEmpty()||!filter.isEmpty()||!flow.equals("out"))home(0);else super.onBackPressed();}
}
