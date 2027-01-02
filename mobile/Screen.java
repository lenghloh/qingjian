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
 static final int TODAY_SPEND=0xffffc18a;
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
  if(period==DAILY){
   new DatePickerDialog(this,(v,y,m,d)->{month.set(y,m,d);home(1);},
     month.get(Calendar.YEAR),month.get(Calendar.MONTH),month.get(Calendar.DATE)).show();return;
  }
  NumberPicker years=new NumberPicker(this);
  years.setMinValue(1900);years.setMaxValue(2199);years.setValue(month.get(Calendar.YEAR));
  new AlertDialog.Builder(this).setTitle("选择年份").setView(years).setNegativeButton("取消",null)
   .setPositiveButton("确定",(d,i)->{years.clearFocus();month.set(years.getValue(),0,1);home(1);}).show();
 }
 void stepPeriod(int delta){
  if(period==YEARLY)month.set(Calendar.DAY_OF_YEAR,1);
  if(period==MONTHLY)month.set(Calendar.DAY_OF_MONTH,1);
  month.add(period==DAILY?Calendar.DATE:period==MONTHLY?Calendar.MONTH:Calendar.YEAR,delta);
  home(1);
 }
 // 记一笔
 boolean addReimbursable;
 int addStep=0;String addCat="",addType="支出",addAmount="0",addNoteText="";Calendar addDate=Calendar.getInstance();EditText addNote;TextView addAmountView;
 static final int INK=0xff122b27,SUB=0xff4b635e,MUTED=0xff566e69,GREEN=0xff0d6b5d,GREEN_DARK=0xff0a594d,MINT=0xffe4f4ee,MINT_DEEP=0xffd0ebe1,LIME=0xffd4fba8,BG=0xfff4f7f5,SUBTLE=0xffedf3f0,LINE=0xffe1ebe6,SPENT=0xffc85d2c,SPENT_TEXT=0xff9a4018,SPENT_BG=0xfffdf1ea,WHITE=Color.WHITE;
 static final int[] PALETTE={0xff0f8a76,0xff4c6ec9,0xffdf7a3b,0xffc95b84,0xff8162c4,0xff2f8db3,0xff799e44,0xffc9952b};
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
  if(Build.VERSION.SDK_INT>=28){v.setOutlineAmbientShadowColor(0x16122b27);v.setOutlineSpotShadowColor(0x22122b27);}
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
   base=new LinearGradient(b.left,b.top,b.right,b.bottom,new int[]{0xff0a463e,0xff0d5b4f,0xff126c5d},new float[]{0f,0.52f,1f},Shader.TileMode.CLAMP);
   shade=new RadialGradient(b.left+b.width()*.88f,b.top+b.height()*.06f,Math.max(b.width()*.58f,1f),0x30012f29,0x00012f29,Shader.TileMode.CLAMP);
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
 void openEdition(){motionPage=false;tab=3;editionPage=true;shotsPage=false;addStep=0;draw();}
 void openShots(boolean fromAdd){shotsPage=true;shotsFromAdd=fromAdd;editionPage=false;draw();}
 void closeShots(){shotsPage=false;if(shotsFromAdd){addStep=1;}else{tab=3;addStep=0;}draw();}
 void home(int index){motionPage=false;editionPage=false;shotsPage=false;tab=index;filter="";query="";flow=index==0?"out":"all";limit=40;addStep=0;selecting=false;selected.clear();draw();}
 void hideSoft(){try{InputMethodManager im=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(im!=null&&getCurrentFocus()!=null)im.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(),0);}catch(Exception ignored){}}
 // Keep the previous page only while the circular transition is visible.
 static final class EntryPage extends LinearLayout{
  final Path mask=new Path();
  float xRatio,yRatio,progress=1;
  EntryPage(Context context){super(context);setOrientation(VERTICAL);setClickable(true);}
  // progress is elapsed time, so even an interrupted reveal retraces the same curve.
  static final float SMALL=.065f;
  float first=.1f,last=.2f;
  boolean staging;
  @Override public boolean dispatchTouchEvent(MotionEvent e){
   return staging||super.dispatchTouchEvent(e);
  }
  // Match the slopes at both boundaries, even when a phase is very short.
  static float radiusFraction(float t,float first,float last){
   if(t<=0)return 0;
   if(t>=1)return 1;
   float middle=1-first-last;
   float slope=Math.min((.5f-SMALL)/middle,Math.min(SMALL/first,.5f/last));
   if(t<first){
    float u=t/first;
    return slope*t+(SMALL-slope*first)*u*(2-u);
   }
   if(t<=1-last){
    float u=(t-first)/middle;
    return SMALL+slope*(t-first)+(.5f-SMALL-slope*middle)*u*u*(3-2*u);
   }
   float u=(t-(1-last))/last;
   float start=slope*last;
   return .5f+u*(start+u*((1.15f-2*start)+(start-.65f)*u));
  }
  static float radius(float x,float y,int w,int h){
   return (float)Math.hypot(Math.max(x,w-x),Math.max(y,h-y));
  }
  @Override public void draw(Canvas canvas){
   if(progress>=1){super.draw(canvas);return;}
   if(progress<=0)return;
   int w=getWidth(),h=getHeight();
   float x=xRatio*w,y=yRatio*h;
   float r=radiusFraction(progress,first,last)*radius(x,y,w,h);
   mask.rewind();mask.addCircle(x,y,r,Path.Direction.CW);
   int save=canvas.save();canvas.clipPath(mask);
   super.draw(canvas);
   canvas.restoreToCount(save);
  }
 }
 EntryPage page;
 ValueAnimator reveal;
 boolean closingEntry,fromNav;
 float originX,originY;
 int returnPosition,returnOffset,returnScroll;
 ScrollView settingsScroll;
 static final int MIN_MS=200,STEP_MS=50,MAX_MS=1500;
 // Keep the existing opening duration when upgrading from separate controls.
 static final String ENTRY_MS="entry.openMs";
 int entryMs(){
  return Math.max(MIN_MS,Math.min(MAX_MS,db.prefs.getInt(ENTRY_MS,600)));
 }
 static final String FIRST="entry.firstPct",LAST="entry.lastPct";
 int[] phaseSplit(){
  int a=db.prefs.getInt(FIRST,10),c=db.prefs.getInt(LAST,20);
  if(a<5||c<5||a>90||c>90||a+c>95)return new int[]{10,70,20};
  return new int[]{a,100-a-c,c};
 }
 // Adjust the middle phase first when moving either end, so both ends can be set precisely.
 static void redistribute(int[] parts,int i,int pct){
  int balance=i==1?2:1,keep=3-i-balance;
  parts[i]=pct;parts[keep]=Math.min(parts[keep],95-pct);parts[balance]=100-pct-parts[keep];
 }
 class MotionControls implements SeekBar.OnSeekBarChangeListener{
  final String[] titles={"总时长","快速起步","缓慢展开","加速铺满"};
  final SeekBar[] bars=new SeekBar[4];
  final TextView[] values=new TextView[4];
  final int[] parts=phaseSplit();
  int ms=entryMs();
  boolean changing,tracking;
  int[] baseline;
  MotionControls(LinearLayout card){
   ColorStateList tint=ColorStateList.valueOf(GREEN);
   for(int i=0;i<4;i++){
    LinearLayout row=layout(true);fill(row,label(titles[i],i==0?16:14,INK,true));
    values[i]=num(label("",14,GREEN,true));row.addView(values[i]);card.addView(row);
    SeekBar b=bars[i]=new SeekBar(Screen.this);
    b.setMax(i==0?(MAX_MS-MIN_MS)/STEP_MS:85);
    b.setThumbTintList(tint);b.setProgressTintList(tint);
    b.setOnSeekBarChangeListener(this);card.addView(b,size(-1,dp(48)));
    if(i==0){
     card.addView(label("分段占比合计 100%，拖动时自动调整其余阶段。",13,SUB,false));
     space(card,16);
    }
   }
   render();
  }
  void render(){
   changing=true;
   int used=0,pct=0;
   for(int i=0;i<4;i++){
    int n=i==0?ms:parts[i-1];
    if(i>0)pct+=n;
    int time=i==0?ms:Math.round(ms*pct/100f)-used;
    if(i>0)used+=time;
    String text=(i==0?"":n+"%  ·  ")+time+" 毫秒";
    values[i].setText(text);bars[i].setContentDescription(titles[i]+"，"+text);
    bars[i].setProgress(i==0?(ms-MIN_MS)/STEP_MS:n-5);
   }
   changing=false;
  }
  void save(){
   db.prefs.edit().putInt(ENTRY_MS,ms).putInt(FIRST,parts[0]).putInt(LAST,parts[2]).apply();
  }
  public void onStartTrackingTouch(SeekBar b){tracking=true;baseline=parts.clone();}
  public void onStopTrackingTouch(SeekBar b){tracking=false;baseline=null;save();}
  public void onProgressChanged(SeekBar b,int progress,boolean user){
   if(changing)return;
   if(b==bars[0])ms=MIN_MS+progress*STEP_MS;
   else{
    if(baseline!=null)System.arraycopy(baseline,0,parts,0,3);
    redistribute(parts,b==bars[1]?0:b==bars[2]?1:2,progress+5);
   }
   render();if(!tracking)save();
  }
 }
 void motionSettings(LinearLayout root){
  LinearLayout card=layout(false);card.setBackground(cardBg(22));card.setPadding(pad,pad,pad,dp(8));
  LinearLayout row=layout(true);fill(row,label("动画时长",18,INK,true));
  row.addView(chip("恢复默认",v->{
   db.prefs.edit().remove(ENTRY_MS).remove(FIRST).remove(LAST).remove("entry.closeMs").apply();draw();
  }));
  card.addView(row);space(card,16);new MotionControls(card);
  col.addView(card);space(col,16);
  txt("记一笔预览",17);
  txt(animEnabled()?"按住「记一笔」透过小圆查看记账页，松手继续展开，滑出按钮则取消。预览不会记账。":"系统动画已关闭，切换页面时会跳过动画。",14);
  motionAction(root,false);
 }
 void motionAction(LinearLayout root,boolean cancel){
  LinearLayout bar=layout(true);bar.setGravity(Gravity.CENTER);bar.setPadding(pad,dp(10),pad,dp(10));bar.setBackgroundColor(WHITE);
  TextView action=label(cancel?"取消":"记一笔",16,cancel?GREEN:WHITE,true);
  action.setGravity(Gravity.CENTER);action.setBackground(pressFillBg(cancel?MINT:GREEN,0x22ffffff,18));
  if(cancel){action.setOnClickListener(v->cancelEntry());pressable(action);}
  else bindEntry(action);
  bar.addView(action,size(dp(152),dp(52)));root.addView(bar,size(-1,-2));
 }
 void applyInsets(LinearLayout root){
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  root.requestApplyInsets();
 }
 void entryContent(LinearLayout root,boolean switched){
   LinearLayout head=layout(true);head.setPadding(dp(19),dp(14),pad,dp(10));root.addView(head);
   if(addStep==2&&compactEntry()){
    head.setPadding(pad,dp(3),pad,dp(3));
    head.addView(new Icons.CatIcon(this,addCat,catColor(addCat)),size(dp(36),dp(36)));space(head,9);
    TextView category=label(addCat,16,INK,true);fit(category);fill(head,category);space(head,4);
    head.addView(label(addType,13,"收入".equals(addType)?GREEN:SPENT,true));
   }else fill(head,label("记一笔",22,INK,true));
   if(addStep==2){
    TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);
    cancel.setBackground(pressFillBg(Color.TRANSPARENT,0x180d6b5d,14));
    cancel.setOnClickListener(v->cancelEntry());pressable(cancel);head.addView(cancel,size(dp(56),dp(48)));
   }
   if(addStep==1&&tab==CALENDAR)head.addView(chip(fmt("M月d日 E",addDate.getTime()),null));
   boolean preview=motionPage&&tab==3;
   if(preview)head.addView(chip("仅预览",null));
   else if(addStep==1){space(head,6);head.addView(chip("管理",v->manageCategories(false)));}
   ScrollView sc=preview?new ScrollView(this){
    @Override public boolean dispatchTouchEvent(MotionEvent event){return true;}
   }:new ScrollView(this);
   sc.setVerticalScrollBarEnabled(false);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
   col=layout(false);col.setPadding(pad,dp(4),pad,pad);sc.addView(col);
   if(preview){
    // Keep the real category layout, with no input path to an actual transaction.
    sc.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    sc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    categoryPicker(sc);
    motionAction(root,true);return;
   }
   if(addStep==1)categoryPicker(sc);else{sc.setFillViewport(true);amountEntry();}
   if(switched)enterAnim(col);
   addActions(root);
 }
 // Stage the real page above the touch target. Commit it only on release.
 ValueAnimator pressAnimator;
 View heldButton;
 EntryPage staged;
 LinearLayout stagedCol;
 final PointF touchOrigin=new PointF(-1,-1);
 void stageEntry(){
  EntryPage next=new EntryPage(this);
  int[] pos=new int[2];page.getLocationOnScreen(pos);
  next.xRatio=(touchOrigin.x-pos[0])/page.getWidth();
  next.yRatio=(touchOrigin.y-pos[1])/page.getHeight();
  int[] split=phaseSplit();next.first=split[0]/100f;next.last=split[2]/100f;
  next.progress=0;next.staging=true;next.setBackgroundColor(BG);
  next.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  next.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
  LinearLayout oldCol=col;String oldType=addType;Calendar oldDate=addDate;
  try{
   addStep=1;addType="支出";addDate=entryDate();
   entryContent(next,false);stagedCol=col;
  }finally{addStep=0;addType=oldType;addDate=oldDate;col=oldCol;}
  staged=next;
  ((ViewGroup)page.getParent()).addView(next,new ViewGroup.LayoutParams(-1,-1));
  applyInsets(next);
  animatePress(next,next.first,Math.round(entryMs()*next.first));
 }
 void discardStage(){
  if(staged!=null&&staged.getParent() instanceof ViewGroup)((ViewGroup)staged.getParent()).removeView(staged);
  staged=null;stagedCol=null;
 }
 void stopPress(boolean retract){
  heldButton=null;touchOrigin.set(-1,-1);
  if(pressAnimator!=null){ValueAnimator a=pressAnimator;pressAnimator=null;a.cancel();}
  if(staged==null)return;
  if(!retract||!animEnabled()||staged.progress<=0){discardStage();return;}
  animatePress(staged,0,Math.min(140,Math.round(entryMs()*staged.progress)));
 }
 void animatePress(EntryPage surface,float target,int ms){
  ValueAnimator a=ValueAnimator.ofFloat(surface.progress,target);
  pressAnimator=a;a.setDuration(Math.max(1,ms));a.setInterpolator(new LinearInterpolator());
  a.addUpdateListener(v->{surface.progress=(Float)v.getAnimatedValue();surface.invalidate();});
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
  stopPress(false);super.onPause();
 }
 void bindEntry(View button){
  button.setOnClickListener(v->openEntry(v,touchOrigin));
  button.setOnTouchListener((v,e)->{
   int action=e.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    stopPress(false);
    if(addStep!=0||closingEntry)return true;
    heldButton=v;touchOrigin.set(e.getRawX(),e.getRawY());
    if(animEnabled()&&page.isAttachedToWindow()&&page.getWidth()>0&&page.getHeight()>0)stageEntry();
   }else if(heldButton==v){
    if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||
       e.getX()<0||e.getX()>=v.getWidth()||e.getY()<0||e.getY()>=v.getHeight()){
     stopPress(true);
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
  returnPosition=returnOffset=returnScroll=0;
  if(currentList!=null&&currentList.getChildCount()>0){
   returnPosition=currentList.getFirstVisiblePosition();
   returnOffset=currentList.getChildAt(0).getTop();
  }
  if(settingsScroll!=null)returnScroll=settingsScroll.getScrollY();
  fromNav=true;addReimbursable=false;addStep=1;addType="支出";addAmount="0";addNoteText="";addCat="";
  addDate=entryDate();
  drawPage(1);
 }
 void cancelEntry(){
  if(addStep==0)return;
  hideSoft();addStep=0;drawPage(fromNav?-1:0);
 }
 @Override public boolean dispatchTouchEvent(MotionEvent event){
  if(heldButton!=null&&event.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN)stopPress(true);
  return closingEntry||super.dispatchTouchEvent(event);
 }
 void draw(){drawPage(0);}
 void drawPage(int direction){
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
  if(ready==null)page.setBackgroundColor(BG);
  if(!animate){page.progress=1;setContentView(page);}
  else{
   ViewGroup host=(ViewGroup)previous.getParent();
   if(ready==null)host.addView(page,direction>0?host.getChildCount():host.indexOfChild(previous),
     new ViewGroup.LayoutParams(-1,-1));
   EntryPage surface=direction>0?page:previous;
   int[] split=phaseSplit();
   surface.first=split[0]/100f;surface.last=split[2]/100f;
   surface.xRatio=originX;surface.yRatio=originY;surface.progress=initial;
   closingEntry=direction<0;
   ValueAnimator anim=ValueAnimator.ofFloat(initial,direction>0?1f:0f);
   reveal=anim;
   anim.setDuration(Math.max(1,Math.round(entryMs()*(direction>0?1-initial:initial))));
   anim.setInterpolator(new LinearInterpolator());
   anim.addUpdateListener(v->{surface.progress=(Float)v.getAnimatedValue();surface.invalidate();});
   anim.addListener(new AnimatorListenerAdapter(){
    @Override public void onAnimationEnd(Animator a){
     if(reveal!=a)return;
     reveal=null;closingEntry=false;
     if(previous.getParent()==host)host.removeView(previous);
     surface.progress=1;surface.invalidate();
    }
   });
  }
  settingsScroll=null;
  if(ready==null)populatePage(page,direction!=0);
  else{currentList=null;lastScreenKey=screenKey();}
  if(direction<0){
   if(currentList!=null)currentList.setSelectionFromTop(returnPosition,returnOffset-currentList.getListPaddingTop());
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
  currentList=null;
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
  TextView title=label(detailPage?(motionPage?"设置":editionTitle()):tab==0?"青简":names[tab],23,INK,true);fill(head,title);
  if(tab==3&&!detailPage)head.addView(chip("设置",v->{motionPage=true;draw();}));
  if(tab==1){
   head.addView(pillBtn(period==DAILY?"今天":period==YEARLY?"今年":"本月",v->{month=Calendar.getInstance();home(1);}));
  }else if(tab<=CALENDAR){
   TextView monthBtn=num(chip(fmt("yyyy年M月",month.getTime())+" ▾",v->pickMonth()));head.addView(monthBtn);
   space(head,7);
   TextView search=pillBtn(tab==0?"搜索":tab==CALENDAR?"今天":"本月",v->{if(tab==0)search();else{month=Calendar.getInstance();home(tab);}});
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
   if(detailPage){m().editionSettings();if(switched)enterAnim(col);return;}
   settingsScroll=sc;m().settings();if(switched)enterAnim(col);
  }
  View navLine=new View(this);navLine.setBackgroundColor(LINE);root.addView(navLine,size(-1,Math.max(1,dp(1))));
  LinearLayout nav=layout(true);nav.setBackgroundColor(WHITE);nav.setPadding(dp(6),dp(6),dp(6),dp(7));elevate(nav,4f);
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
   slot.setContentDescription(names[k]);slot.setSelected(active);slot.setOnClickListener(v->{if(tab!=k||editionPage)home(k);});
   pressable(slot);fill(nav,slot);
  }
  root.addView(nav,size(-1,-2));
 }
 // ================= 记一笔：分类宫格 → 金额/备注 =================
 // 固定在滚动内容下方，根布局负责避让系统手势区。
 void addActions(LinearLayout root){
  View div=new View(this);div.setBackgroundColor(LINE);root.addView(div,size(-1,Math.max(1,dp(1))));
  LinearLayout bar=layout(true);bar.setPadding(dp(12),dp(10),dp(12),dp(10));bar.setBackgroundColor(WHITE);elevate(bar,4f);
  if(addStep==1){
   LinearLayout image=importButton("识别",m().ocrBusy?"处理中…":"选择截图",v->m().selectImage());
   image.setEnabled(!m().ocrBusy);fill(bar,image);space(bar,8);
   TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(dp(50));
   cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,15));
   cancel.setOnClickListener(v->cancelEntry());pressable(cancel);bar.addView(cancel,size(dp(64),-2));
   space(bar,8);
   fill(bar,importButton("粘贴","粘贴文字",v->m().pasteText()));
  }else{
   TextView change=chip("重选分类",v->{hideSoft();addStep=1;draw();});
   change.setBackground(pressFillBg(MINT,0x220d6b5d,15));change.setMinHeight(dp(52));bar.addView(change);space(bar,10);
   TextView save=label("记下这笔",16,WHITE,true);save.setGravity(Gravity.CENTER);save.setBackground(pressFillBg(GREEN,0x33ffffff,15));elevate(save,2f);save.setMinHeight(dp(52));
   save.setOnClickListener(v->{hideSoft();addNoteText=addNote.getText().toString();
    m().saveQuick(addType,addCat,addAmount,addNoteText.trim(),addDate);});
   pressable(save);fill(bar,save);
  }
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
  row.setMinimumHeight(dp(50));row.addView(new Icons.Glyph(this,icon,GREEN),size(dp(19),dp(19)));space(row,6);
  TextView caption=label(text,14,GREEN,true);caption.setSingleLine();caption.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,2);
  row.addView(caption);row.setOnClickListener(action);pressable(row);row.setContentDescription(text);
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
 TextView dateChip(Calendar day){
  TextView btn=num(chip(fmt("yyyy年M月d日",day.getTime()),null));
  btn.setOnClickListener(v->new DatePickerDialog(this,(picker,y,mo,d)->{
   day.set(y,mo,d);btn.setText(fmt("yyyy年M月d日",day.getTime()));
  },day.get(Calendar.YEAR),day.get(Calendar.MONTH),day.get(Calendar.DAY_OF_MONTH)).show());
  pressable(btn);
  return btn;
 }
 TextView timeChip(String[] value){return timeChip(value,null);}
 TextView timeChip(String[] value,Calendar day){
  TextView btn=num(chip(clockLabel(value[0]),null));
  btn.setOnClickListener(v->{
   hideSoft();
   new EntryTimeSheet(this,value[0],(hour,min)->{
    if(day!=null){day.set(Calendar.HOUR_OF_DAY,hour);day.set(Calendar.MINUTE,min);day.set(Calendar.SECOND,0);}
    value[0]=String.format(Locale.US,"%02d:%02d:00",hour,min);btn.setText(clockLabel(value[0]));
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
 void amountEntry(){
  boolean income="收入".equals(addType),small=compactEntry();
  if(small)col.setPadding(pad,0,pad,dp(6));
  LinearLayout panel=layout(false);panel.setBackground(box(WHITE,23));
  panel.setPadding(dp(18),dp(small?4:17),dp(18),dp(small?0:6));
  if(!small){
   LinearLayout top=layout(true);
   top.addView(new Icons.CatIcon(this,addCat,catColor(addCat)),size(dp(42),dp(42)));space(top,11);
   TextView name=label(addCat,18,INK,true);fit(name);fill(top,name);space(top,8);
   TextView kind=label(addType,13,income?GREEN:SPENT,true);
   kind.setBackground(box(income?MINT:SPENT_BG,10));kind.setPadding(dp(12),dp(6),dp(12),dp(6));top.addView(kind);
   panel.addView(top);space(panel,12);
  }
  LinearLayout moneyRow=layout(true);moneyRow.setGravity(Gravity.CENTER_VERTICAL);
  TextView yuan=label("¥",26,GREEN,true);moneyRow.addView(yuan);space(moneyRow,10);
  addAmountView=num(label(addAmount,44,INK,true));addAmountView.setSingleLine(true);addAmountView.setHorizontallyScrolling(false);
  addAmountView.setAutoSizeTextTypeUniformWithConfiguration(19,44,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  addAmountView.setGravity(Gravity.CENTER_VERTICAL);addAmountView.setContentDescription("金额 "+addAmount+" 元");
  moneyRow.addView(addAmountView,new LinearLayout.LayoutParams(0,dp(small?52:66),1));
  panel.addView(moneyRow);space(panel,small?0:9);entryLine(panel);
  LinearLayout note=layout(true);note.addView(new Icons.Glyph(this,"pencil",GREEN),size(dp(19),dp(19)));space(note,9);
  addNote=new EditText(this);addNote.setHint("添加备注");addNote.setContentDescription("备注");addNote.setText(addNoteText);
  addNote.setSingleLine(true);addNote.setTextSize(16);addNote.setTextColor(INK);addNote.setHintTextColor(MUTED);
  addNote.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
  addNote.setBackground(null);addNote.setPadding(0,0,0,0);addNote.setMinHeight(dp(small?48:54));fill(note,addNote);
  addNote.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){addNoteText=s.toString();}
   public void afterTextChanged(Editable s){}
  });
  CheckBox claim=reimbursementBox(addReimbursable,addType);
  claim.setOnCheckedChangeListener((v,checked)->addReimbursable=checked);
  note.addView(claim);panel.addView(note);
  View quickNotes=noteSuggestions(addNote,addCat,income,true);
  if(quickNotes!=null){panel.addView(quickNotes,size(-1,-2));space(panel,10);}
  entryLine(panel);
  LinearLayout meta=layout(true);
  String[] time={fmt("HH:mm:ss",addDate.getTime())};
  entryMeta(meta,dateChip(addDate),"日历",true);space(meta,6);entryMeta(meta,timeChip(time,addDate),"clock",false);
  panel.addView(meta);col.addView(panel);space(col,small?8:20);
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
  col.addView(keys);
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
  int[] year={month.get(Calendar.YEAR)};LinearLayout body=layout(false);body.setPadding(pad,pad,pad,pad);
  LinearLayout row=layout(true);TextView y=num(label(year[0]+" 年",18,INK,true));y.setGravity(Gravity.CENTER);
  row.addView(chip("‹",v->y.setText(--year[0]+" 年")));fill(row,y);row.addView(chip("›",v->y.setText(++year[0]+" 年")));body.addView(row);
  AlertDialog d=new AlertDialog.Builder(this).setView(body).setNeutralButton("回到本月",(x,j)->{month=Calendar.getInstance();home(tab);}).create();
  for(int i=0;i<12;i++){
   int n=i;if(i%3==0){space(body,8);row=layout(true);body.addView(row);}
   boolean cur=i==month.get(Calendar.MONTH);
   TextView t=num(label((n+1)+" 月",14,cur?WHITE:INK,cur));t.setGravity(Gravity.CENTER);
   t.setBackground(cur?pressFillBg(GREEN,0x30ffffff,12):pressCardBg(12));
   t.setOnClickListener(v->{month.set(year[0],n,1);d.dismiss();home(tab);});pressable(t);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);if(i%3!=0)lp.leftMargin=dp(8);
   row.addView(t,lp);
  }d.show();
 }
 void search(){
  EditText input=new EditText(this);input.setHint("商户、分类、金额、备注");input.setText(query);input.setSingleLine();
  input.setTextSize(15);input.setTextColor(INK);input.setHintTextColor(0xff7f968e);input.setBackground(strokeBox(SUBTLE,LINE,1f,12));input.setPadding(pad,dp(12),pad,dp(12));
  FrameLayout wrap=new FrameLayout(this);wrap.setPadding(dp(20),dp(10),dp(20),dp(4));wrap.addView(input);
  new AlertDialog.Builder(this).setTitle("搜索当月明细").setView(wrap).setNegativeButton("清空",(d,i)->home(0)).setPositiveButton("搜索",(d,i)->{query=input.getText().toString().trim();limit=40;draw();}).show();
 }
 // ================= 总账单 =================
 static class Entry{
  String date,time,merchant,category,kind,channel,note,project,id,localId;
  long pc,cents;boolean reimbursable;
  String cat(){return category==null||category.isEmpty()?"待分类":category.split("/",2)[0];}
  boolean expense(){return kind.equals("支出")||kind.equals("退款");}
  boolean income(){return kind.equals("收入")||kind.equals("退款")||kind.equals("收回");}
  long net(){return kind.equals("支出")?cents:kind.equals("退款")?-cents:0;}
  boolean local(){return pc<=0;}
  String key(){return local()?"L:"+localId:"#"+pc;}
 }
 static class Report{
  DayBook calendar;
  long gross,refund,unknownTime,eligible;boolean include;
  final Map<String,Long> dailySpend=new HashMap<>();
  long cost,earn;int count,hits,inCount,outCount;
  TreeMap<String,Long> groups=new TreeMap<>();
  long[] days=new long[31];
  ArrayList<Entry> list=new ArrayList<>();
  ArrayList<String> keys;
 }
 void accept(Report a,Entry e){
  boolean excluded=e.reimbursable&&!a.include;
  // Keep the transaction and its date visible even when excluded from spending.
  if(a.calendar!=null&&!a.calendar.add(e.date,excluded?"":e.kind,e.cents))return;
  if(e.reimbursable)a.eligible+=e.cents;
  a.count++;if(!excluded)a.cost+=e.net();if(e.kind.equals("收入"))a.earn+=e.cents;
  if("收入".equals(e.kind))a.inCount++;else if("支出".equals(e.kind))a.outCount++;
  if(!excluded&&"支出".equals(e.kind)){
   a.gross+=e.cents;
   if(tab==0)a.dailySpend.put(e.date,a.dailySpend.getOrDefault(e.date,0L)+e.cents);
  }else if("退款".equals(e.kind))a.refund+=e.cents;
  if(tab==1){
   if(excluded||!(statsIncome?"收入":"支出").equals(e.kind))return;
   a.groups.put(e.cat(),a.groups.getOrDefault(e.cat(),0L)+e.cents);
   int index=-1;
   if(period==DAILY){
    if(e.time!=null&&e.time.indexOf(':')>0){
     try{index=Integer.parseInt(e.time.substring(0,e.time.indexOf(':')));}catch(NumberFormatException ignored){}
    }
    if(index<0||index>=24){a.unknownTime+=e.cents;index=-1;}
   }else index=Integer.parseInt(period==YEARLY?e.date.substring(5,7):e.date.substring(8))-1;
   if(index>=0&&index<a.days.length)a.days[index]+=e.cents;
   if(filter.isEmpty()||!filter.equals(e.cat()))return;
  }else{
   if(!excluded&&"支出".equals(e.kind))a.groups.put(e.cat(),a.groups.getOrDefault(e.cat(),0L)+e.cents);
   if(tab==0&&!flow.equals("all")&&!(flow.equals("in")?"收入":"支出").equals(e.kind))return;
   if(!filter.isEmpty()&&(!e.expense()||!filter.equals(e.cat())))return;
   if(!query.isEmpty()&&!(e.merchant+" "+e.category+" "+e.channel+" "+e.note+" "+e.project+" "+money(e.cents)+" "+e.date).contains(query))return;
  }
  a.hits++;int pos=Collections.binarySearch(a.list,e,(x,y)->(y.date+y.time).compareTo(x.date+x.time));
  pos=pos<0?-pos-1:pos;
  if(pos<limit){a.list.add(pos,e);if(a.list.size()>limit)a.list.remove(limit);}
 }
 Report load(){
  Report a=new Report();a.include=db.includeReimbursable();
  String key=tab!=1||period==MONTHLY?ym():fmt(period==YEARLY?"yyyy":"yyyy-MM-dd",month.getTime());
  String[] range=key.length()==4?new String[]{key+"-01-01",key+"-12-31"}:
    key.length()==7?new String[]{key+"-01",key+"-31"}:new String[]{key,key};
  if(tab==CALENDAR)a.calendar=new DayBook(month);
  loadRange(a,range);
  a.keys=new ArrayList<>(a.groups.keySet());a.keys.sort((x,y)->Long.compare(a.groups.get(y),a.groups.get(x)));
  return a;
 }
 void loadRange(Report a,String[] range){
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT * FROM mirror WHERE day>=? AND day<=? ORDER BY day DESC,clock DESC,id DESC",range)){
   while(c.moveToNext()){
    Entry e=new Entry();e.pc=c.getLong(0);e.id="#"+e.pc;e.date=c.getString(1);e.time=c.getString(2);e.merchant=c.getString(3);e.category=c.getString(4);e.kind=c.getString(5);e.cents=c.getLong(6);e.channel=c.getString(7);e.project=c.getString(8);e.note=c.getString(9);e.reimbursable="支出".equals(e.kind)&&c.getInt(10)!=0;
    accept(a,e);
   }
  }
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,data FROM entries WHERE "+Store.LOCAL_ROWS+" AND day>=? AND day<=?",range)){
   while(c.moveToNext())try{
    JSONObject v=new JSONObject(c.getString(1));String date=v.optString("date","");if(date.compareTo(range[0])<0||date.compareTo(range[1])>0)continue;
    long cents=v.has("cents")?v.optLong("cents"):Store.cents(v.optString("amount"));
    if(cents<=0)continue;
    Entry e=new Entry();e.pc=0;e.localId=c.getString(0);e.id="L:"+e.localId;e.date=date;e.time=v.optString("time","");e.cents=cents;e.kind=v.optString("type","支出");e.category=v.optString("category","待分类");e.merchant=v.optString("merchant","");if(e.merchant.isEmpty())e.merchant=e.cat();e.channel=v.optString("channel","");e.note=v.optString("note","");e.project=v.optString("project","");e.reimbursable=Store.reimbursable(v);
    accept(a,e);
   }catch(Exception ignored){}
  }
 }
 // Keep today's actual gross spending independent of the selected month and its filters.
 long todayGross(Report selected,String today){
  if(today.startsWith(ym()+"-"))return selected.dailySpend.getOrDefault(today,0L);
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
   String periodName=tab==CALENDAR?fmt("M月d日",month.getTime()):tab==1?periodTitle():fmt("yyyy年M月",month.getTime());
   TextView hint=label(periodName+"可报销 "+money(a.eligible)+"，关闭后仍保留全部明细。",13,SUB,false);
   hint.setPadding(dp(18),0,dp(18),dp(18));body.addView(hint);
   d.show();
  });
  pressable(more);row.addView(more,size(dp(44),dp(46)));
 }
 void ledger(LinearLayout root,boolean switched){
  Report a=load();ListView list=tab==0?new MonthList():tab==1?new StatsList():new ListView(this);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setPadding(pad,dp(2),pad,dp(18));list.setClipToPadding(false);
  list.setSelector(android.R.color.transparent);
  root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  col=layout(false);
  if(tab==0){
   LinearLayout hero=layout(false);hero.setPadding(dp(20),dp(19),dp(20),dp(18));
   hero.setBackground(new HeroDrawable(24));elevate(hero,4f);
   LinearLayout hTop=layout(true);
   String currentDay=fmt("yyyy-MM-dd",new Date());
   String monthName=currentDay.startsWith(ym()+"-")?"本月":fmt("M月",month.getTime());
   fill(hTop,label(monthName+"总支出",13,0xffe0f3ec,true));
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
   if(a.refund>0)hero.addView(num(label("退款 "+money(a.refund)+"    净支出 "+money(a.cost),12,0xffe0f3ec,false)));
   space(hero,10);LinearLayout strip=layout(true);
   for(int i=0;i<2;i++){
    if(i==1)space(strip,10);
    LinearLayout part=layout(false);part.setPadding(dp(13),dp(10),dp(12),dp(10));
    part.setBackground(strokeBox(0x17ffffff,0x1effffff,1f,14));
    part.addView(label(monthName+(i==0?"收入":"结余"),11,0xffe0f3ec,false));space(part,4);
    TextView val=num(label(money(i==0?a.earn:a.earn-a.cost),16,i==0?WHITE:LIME,true));fit(val);part.addView(val);fill(strip,part);
   }
   hero.addView(strip);col.addView(hero);
   if(!a.keys.isEmpty()&&a.groups.get(a.keys.get(0))>0){
    space(col,14);LinearLayout quick=layout(true);quick.setPadding(dp(14),dp(12),dp(14),dp(12));quick.setBackground(pressCardBg(20));elevate(quick,1.5f);
    quick.addView(new Plot(a,true),size(dp(52),dp(52)));
    LinearLayout note=layout(false);note.setPadding(dp(13),0,dp(8),0);
    String k=a.keys.get(0);TextView l=num(label(k+"  "+money(a.groups.get(k)),15,INK,true));fit(l);note.addView(l);space(note,4);note.addView(label(monthName+"支出最多的分类",12,MUTED,false));fill(quick,note);
    TextView more=label("统计 ›",13,GREEN,true);quick.addView(more);
    quick.setOnClickListener(v->{period=MONTHLY;statsIncome=false;home(1);});pressable(quick);col.addView(quick);
   }
   space(col,14);flowTabs(a);
   LinearLayout bar=layout(true);String scope=flow.equals("all")?"":(flow.equals("in")?" · 收入":" · 支出");TextView desc=txtHeader(filter.isEmpty()&&query.isEmpty()?"交易明细"+scope:filter+" "+query);fit(desc);fill(bar,desc);
   if(!filter.isEmpty()||!query.isEmpty())bar.addView(chip("清除 ×",v->home(0)));else bar.addView(num(label(a.hits+" 笔",13,MUTED,false)));
   spendingOptions(bar,a);col.addView(bar);
   if(a.hits==0){
    LinearLayout emp=layout(false);emp.setBackground(cardBg(18));emp.setPadding(dp(20),dp(28),dp(20),dp(28));emp.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView et=label(a.count==0?monthName+"还没有账单":"没有匹配的记录",15,INK,true);et.setGravity(Gravity.CENTER);emp.addView(et);space(emp,6);
    TextView es=label(a.count==0?"点底部「记一笔」即可手动记录或导入截图":flow.equals("in")?monthName+"还没有收入记录":flow.equals("out")?monthName+"还没有支出记录":"换个关键词或清除筛选再看看",13,MUTED,false);es.setGravity(Gravity.CENTER);emp.addView(es);
    col.addView(emp);
   }
  }else if(tab==CALENDAR){calendarView(a);}else stats(a);
  if(selecting&&(tab==0||tab==CALENDAR)){col.addView(selectionBar(a));space(col,8);}
  list.addHeaderView(col,null,false);
  if(a.hits>a.list.size()){
   TextView more=chip("再看 40 笔",v->{int n=limit;limit+=40;draw();currentList.setSelection(n+1);});list.addFooterView(more,null,false);
  }
  list.setAdapter(new Transactions(a));currentList=list;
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
  filter="";query="";flow="out";limit=40;selecting=false;selected.clear();
  draw();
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
  boolean available(){return currentList==this&&tab==0&&!selecting&&addStep==0&&!busy;}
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
 ListView currentList;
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
  // 首次修改支出顺序前，保留旧版本合并列表中的收入顺序。
  if(!incomeSide()&&!db.prefs.contains("categoryOrder.in"))
   edit.putString("categoryOrder.in",db.prefs.getString("categoryOrder","[]"));
  edit.putString(incomeSide()?"categoryOrder.in":"categoryOrder",new JSONArray(order).toString()).apply();
 }
 int catColor(String cat){
  int i=Journal.index(cat);
  if(i>=0)return PALETTE[i%PALETTE.length];
  return "待分类".equals(cat)?MUTED:PALETTE[Math.floorMod(cat.hashCode(),PALETTE.length)];
 }
 void categoryVisibility(String name,boolean income,boolean remove,Runnable after){
  Runnable change=()->{
   Set<String> hidden=new LinkedHashSet<>(db.hidden(income));
   if(remove)hidden.add(name);else hidden.remove(name);
   db.prefs.edit().putStringSet(LocalStore.removedKey(income),hidden).apply();
   after.run();
  };
  if(!remove){change.run();return;}
  new AlertDialog.Builder(this).setTitle("删除「"+name+"」？")
   .setMessage("历史账单和统计保留。可在「记一笔 → 管理 → 已删除」中恢复。")
   .setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->change.run()).show();
 }
 void categoryForm(String current,boolean incomeDefault,Runnable after){
  boolean editing=current!=null;
  String base=editing?current:"tag";
  String[] key={editing?db.prefs.getString("categoryIcon."+current,""):""};
  int color=editing?catColor(current):GREEN;
  // 基础分类的归属固定；新建或编辑自定义分类时可选择归属 支出/收入
  boolean baseFixed=false;
  if(editing){
   for(String[] row:Journal.categories)if(row[0].equals(current))baseFixed=true;
   for(String[] row:Journal.incomeCats)if(row[0].equals(current))baseFixed=true;
  }
  final boolean sideLocked=baseFixed;
  boolean[] side={incomeDefault};
  LinearLayout body=layout(false);body.setPadding(dp(20),dp(8),dp(20),dp(4));body.setFocusableInTouchMode(true);
  LinearLayout selector=layout(false);selector.setGravity(Gravity.CENTER);selector.setPadding(0,dp(16),0,dp(12));
  selector.setBackground(pressFillBg(BG,0x190d6b5d,18));selector.setContentDescription("选择图标");
  Icons.CatIcon icon=new Icons.CatIcon(this,base,color);icon.setArt(base,key[0],color);
  icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  selector.addView(icon,size(dp(66),dp(66)));space(selector,8);
  selector.addView(label("选择图标  ›",14,GREEN,true));body.addView(selector);
  EditText input=new EditText(this);
  selector.setOnClickListener(v->{
   ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
   input.clearFocus();body.requestFocus();
   new IconChooser(this,key[0],editing?current:input.getText().toString().trim(),chosen->{
    key[0]=chosen;icon.setArt(base,chosen,color);
   }).show();
  });pressable(selector);
  space(body,14);body.addView(label("分类名称",14,SUB,true));space(body,6);
  if(editing){
   TextView fixed=label(current,17,INK,true);fixed.setPadding(dp(4),dp(8),0,dp(8));body.addView(fixed);
   if(!key[0].isEmpty()){
    TextView reset=chip("恢复默认图标",v->{key[0]="";icon.setArt(base,"",color);});
    space(body,4);body.addView(reset);
   }
  }else{
   input.setHint(incomeDefault?"例如 兼职、稿费、奖学金":"例如 奶茶、假发、棚租");input.setSingleLine();input.setTextSize(16);input.setTextColor(INK);
   input.setHintTextColor(MUTED);input.setBackground(strokeBox(BG,LINE,1,13));input.setPadding(pad,dp(13),pad,dp(13));body.addView(input);
  }
  if(editing&&!sideLocked){
   space(body,10);body.addView(label("归属分类",14,SUB,true));space(body,6);
   LinearLayout sideRow=layout(true);sideRow.setBackground(cardBg(16));sideRow.setPadding(dp(4),dp(4),dp(4),dp(4));
   String[] sideNames={"支出","收入"};
   TextView[] opts=new TextView[2];
   for(int i=0;i<2;i++){
    boolean on=(i==1)==side[0];
    TextView t=label(sideNames[i],14,on?WHITE:SUB,true);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(9),0,dp(9));
    t.setBackground(on?pressFillBg(GREEN,0x30ffffff,12):pressFillBg(0x00000000,0x160d6b5d,12));
    final int idx=i;
    t.setOnClickListener(v->{side[0]=idx==1;for(int k=0;k<2;k++){boolean onK=(k==1)==side[0];opts[k].setTextColor(onK?WHITE:SUB);opts[k].setBackground(onK?pressFillBg(GREEN,0x30ffffff,12):pressFillBg(0x00000000,0x160d6b5d,12));}});
    pressable(t);
    opts[i]=t;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=dp(4);sideRow.addView(t,lp);
   }
   body.addView(sideRow);
  }
  ScrollView scroll=new ScrollView(this);scroll.addView(body);
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(editing?"编辑分类":"添加"+(incomeDefault?"收入":"支出")+"分类")
   .setView(scroll).setNegativeButton("取消",null).setPositiveButton("保存",null);
  if(editing)builder.setNeutralButton("删除分类",null);
  AlertDialog dialog=builder.create();
  dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  dialog.show();
  if(editing){
   Button del=dialog.getButton(AlertDialog.BUTTON_NEUTRAL);del.setTextColor(0xffb74338);
   del.setOnClickListener(v->categoryVisibility(current,incomeDefault,true,()->{dialog.dismiss();after.run();}));
  }
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String name=editing?current:input.getText().toString().trim();
   SharedPreferences.Editor edit=db.prefs.edit();
   if(!editing){
    Categories cats=categories(side[0]);String error=cats.error(name,side[0]);
    if(error!=null){
     // 错误提示只停留几秒，随后自动消失
     input.setError(error);input.requestFocus();
     input.postDelayed(()->{if(!isDestroyed())input.setError(null);},2600);
     return;
    }
    // 只进入所选侧的自定义列表，不影响另一侧；被删除过的同名分类会自动恢复
    boolean restoring=cats.removed.contains(name);
    placeCustom(name,side[0]);
    cats.removed.remove(name);edit.putStringSet(LocalStore.removedKey(side[0]),cats.removed);
    if(restoring)say("已恢复分类 "+name);
   }else if(!sideLocked){
    // 编辑自定义分类时换了归属侧：从旧侧移除并加入新侧
    if(customCats(!side[0]).contains(current)&&!customCats(side[0]).contains(current))moveCustomSide(current,side[0]);
   }
   if(key[0].isEmpty())edit.remove("categoryIcon."+name);else edit.putString("categoryIcon."+name,key[0]);
   edit.apply();dialog.dismiss();after.run();
  });
 }
 void manageCategories(boolean archived){manageCategories(archived,0);}
 void manageCategories(boolean archived,int firstRow){
  boolean income=incomeSide();
  Categories cats=categories(income);
  String[] values=archived?cats.list(income,true):allCats();
  ListView list=new ListView(this);list.setDivider(null);list.setPadding(dp(14),dp(6),dp(14),dp(4));
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(archived?"已删除的"+addType+"分类":addType+"分类")
   .setView(list).setNegativeButton("完成",null);
  if(!archived)builder.setPositiveButton("添加分类",(x,y)->categoryForm(null,income,()->{draw();manageCategories(false);}));
  else builder.setNeutralButton("返回",(x,y)->manageCategories(false));
  AlertDialog dialog=builder.create();
  if(!archived){
   LinearLayout head=layout(true);
   head.addView(chip("调整顺序",v->{dialog.dismiss();reorderCategories();}));
   space(head,6);
   if(cats.list(income,true).length>0)head.addView(chip("已删除",v->{dialog.dismiss();manageCategories(true);}));
   list.addHeaderView(head,null,false);
  }
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return values.length;}
   public String getItem(int pos){return values[pos];}
   public long getItemId(int pos){return pos;}
   public View getView(int pos,View recycled,ViewGroup parent){
    String name=values[pos];
    LinearLayout row;
    if(recycled==null){
     row=layout(true);row.setPadding(dp(4),dp(8),dp(2),dp(8));
     row.addView(new Icons.CatIcon(Screen.this,name,catColor(name)),size(dp(40),dp(40)));
     TextView title=label("",15,INK,true);title.setPadding(dp(12),0,dp(5),0);fill(row,title);
     TextView action=chip(archived?"恢复":"删除",null);
     if(!archived){action.setBackground(pressFillBg(0xfffdf1ee,0x20c34a3a,18));action.setTextColor(0xffad392f);}
     row.addView(action);
    }else row=(LinearLayout)recycled;
    ((Icons.CatIcon)row.getChildAt(0)).setCat(name,catColor(name));
    ((TextView)row.getChildAt(1)).setText(name);
    Runnable refresh=()->{
     int first=list.getFirstVisiblePosition();dialog.dismiss();draw();
     manageCategories(archived&&categories(income).list(income,true).length>0,first);
    };
    row.getChildAt(2).setContentDescription((archived?"恢复":"删除")+name);
    row.getChildAt(2).setOnClickListener(v->categoryVisibility(name,income,!archived,refresh));
    row.setOnClickListener(v->{if(archived)categoryVisibility(name,income,false,refresh);else categoryForm(name,income,refresh);});
    return row;
   }
  });
  dialog.show();
  if(firstRow>0)list.setSelection(Math.min(values.length-1,firstRow));
 }
 // 记一笔宫格、选择弹窗里的顺序与此处一致；统计页始终按金额排序
 void reorderCategories(){
  ArrayList<String> order=new ArrayList<>(Arrays.asList(allCats()));
  if(order.isEmpty()){say("请先添加或恢复一个分类");manageCategories(false);return;}
  ListView list=new ListView(this);list.setDivider(null);list.setPadding(dp(14),dp(6),dp(14),dp(4));
  AlertDialog d=new AlertDialog.Builder(this).setTitle("调整分类顺序").setView(list).setNegativeButton("完成",null).create();
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return order.size();}
   public String getItem(int pos){return order.get(pos);}
   public long getItemId(int pos){return pos;}
   void move(String name,int step){
    int from=order.indexOf(name),to=from+step;
    if(!CategoryOrder.move(order,from,to))return;
    saveOrder(order);notifyDataSetChanged();
    if(to<=list.getFirstVisiblePosition()||to>=list.getLastVisiblePosition())list.smoothScrollToPosition(to);
   }
   public View getView(int pos,View convert,ViewGroup parent){
    SortRow row=convert instanceof SortRow?(SortRow)convert:new SortRow();
    String name=getItem(pos);
    row.icon.setCat(name,catColor(name));row.title.setText(name);
    row.up.setEnabled(pos>0);row.down.setEnabled(pos+1<getCount());
    row.up.setAlpha(row.up.isEnabled()?1f:0.3f);row.down.setAlpha(row.down.isEnabled()?1f:0.3f);
    row.up.setContentDescription("上移"+name);row.down.setContentDescription("下移"+name);
    row.up.setOnClickListener(v->move(name,-1));
    row.down.setOnClickListener(v->move(name,1));
    return row;
   }
  });
  d.setOnDismissListener(x->{
   if(!isFinishing()&&!isDestroyed()){draw();manageCategories(false);}
  });
  d.show();
 }
 // 保留按钮的直接引用。间隔、图标或标题的布局变化不应影响按钮绑定。
 final class SortRow extends LinearLayout{
  final Icons.CatIcon icon;
  final TextView title,up,down;
  SortRow(){
   super(Screen.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
   setPadding(dp(4),dp(7),dp(2),dp(7));
   icon=new Icons.CatIcon(Screen.this,"待分类",catColor("待分类"));addView(icon,size(dp(38),dp(38)));
   title=label("",14,INK,true);title.setPadding(dp(12),0,dp(5),0);fill(this,title);
   up=chip("▲",null);up.setTextSize(16);addView(up,size(dp(48),dp(48)));
   space(this,4);
   down=chip("▼",null);down.setTextSize(16);addView(down,size(dp(48),dp(48)));
  }
 }
 interface PickType{void run(String name,boolean income);}
 // 支出/收入各自的分类集合：改账单、识别结果都用同一套逻辑
 static String typeFor(String name,boolean income,String original){
  if(income)return "退款".equals(name)?"退款":"收入";
  return "转账".equals(original)||"还款".equals(original)?original:"支出";
 }
 void pickCategory(String current,boolean income,final PickType pick){
  LinearLayout body=layout(false);body.setPadding(dp(16),dp(6),dp(16),dp(4));
  final AlertDialog[] dlg=new AlertDialog[1];
  // 顶部支出/收入切换：点另一边会换成对应那套分类
  LinearLayout toggle=layout(true);toggle.setBackground(cardBg(16));toggle.setPadding(dp(4),dp(4),dp(4),dp(4));elevate(toggle,1f);
  String[] sides={"支出","收入"};
  for(int i=0;i<2;i++){
   boolean on=(i==1)==income;
   TextView t=label(sides[i],14,on?WHITE:SUB,true);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(9),0,dp(9));
   t.setBackground(on?pressFillBg(GREEN,0x30ffffff,12):pressFillBg(0x00000000,0x160d6b5d,12));
   final boolean toIncome=i==1;
   t.setOnClickListener(v->{if(toIncome!=income){dlg[0].dismiss();pickCategory(current,toIncome,pick);}});pressable(t);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=dp(4);
   toggle.addView(t,lp);
  }
  body.addView(toggle);space(body,12);
  LinearLayout grid=layout(false);LinearLayout row=null;int n=0;
  final boolean inc=income;
  for(final String name:visibleCats(income)){
   if(n%4==0){row=layout(true);grid.addView(row);}
   LinearLayout cell=layout(false);cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setPadding(dp(2),dp(7),dp(2),dp(7));
   boolean on=name.equals(current);
   cell.setBackground(box(on?0xffd9f2e2:0x00000000,12));
   cell.addView(new Icons.CatIcon(this,name,catColor(name)),size(dp(30),dp(30)));space(cell,3);
   TextView t=label(name,11,on?GREEN:INK,on);t.setGravity(Gravity.CENTER);t.setSingleLine();cell.addView(t);
   cell.setOnClickListener(v->{dlg[0].dismiss();pick.run(name,inc);});
   row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));n++;
  }
  if(n==0)grid.addView(label("请先在「记一笔」添加或恢复分类",14,SUB,false));
  while(n%4!=0){row.addView(new View(this),new LinearLayout.LayoutParams(0,-2,1));n++;}
  body.addView(grid);
  ScrollView sv=new ScrollView(this);sv.addView(body);
  dlg[0]=new AlertDialog.Builder(this).setTitle("选择分类").setView(sv).setNegativeButton("取消",null).create();
  dlg[0].show();
 }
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
   TextView amtV=amountLabel(amounts[i],11,on?0xcce9f2ee:MUTED);amtV.setGravity(Gravity.CENTER);t.addView(amtV,size(-1,dp(17)));
   final String key=keys[i];
   t.setOnClickListener(v->{if(!flow.equals(key)){flow=key;limit=40;draw();}});pressable(t);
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
  LinearLayout sel=layout(true);sel.setPadding(dp(12),dp(9),dp(12),dp(9));sel.setBackground(cardBg(16));elevate(sel,1f);
  selCount=num(label("已选 "+selected.size()+" 笔",14,GREEN,true));fill(sel,selCount);
  sel.addView(chip("全选",v->{selected.clear();selectAllMatching();draw();}));
  space(sel,6);
  sel.addView(chip("修改",v->batchEdit()));
  space(sel,6);
  TextView del=chip("删除",v->confirmBatchDelete());del.setTextColor(0xffad392f);del.setBackground(pressFillBg(0xfffdf1ee,0x20c34a3a,99));sel.addView(del);
  space(sel,6);
  sel.addView(chip("取消",v->{selecting=false;selected.clear();selCount=null;draw();}));
  return sel;
 }
 boolean matchSel(Entry e){
  if(tab==0&&!flow.equals("all")&&!(flow.equals("in")?"收入":"支出").equals(e.kind))return false;
  if(!filter.isEmpty()&&(!e.expense()||!filter.equals(e.cat())))return false;
  if(!query.isEmpty()&&!(e.merchant+" "+e.category+" "+e.channel+" "+e.note+" "+e.project+" "+money(e.cents)+" "+e.date).contains(query))return false;
  return true;
 }
 void selectAllMatching(){
  String key=ym(),day=fmt("yyyy-MM-dd",month.getTime());
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT * FROM mirror WHERE day>=? AND day<=?",new String[]{key+"-01",key+"-31"})){
   while(c.moveToNext()){
    Entry e=new Entry();e.pc=c.getLong(0);e.id="#"+e.pc;e.date=c.getString(1);e.time=c.getString(2);e.merchant=c.getString(3);e.category=c.getString(4);e.kind=c.getString(5);e.cents=c.getLong(6);e.channel=c.getString(7);e.project=c.getString(8);e.note=c.getString(9);e.reimbursable="支出".equals(e.kind)&&c.getInt(10)!=0;
    if(tab==CALENDAR&&!e.date.equals(day))continue;
    if(matchSel(e))selected.add(e.key());
   }
  }
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,data FROM entries WHERE "+Store.LOCAL_ROWS+" AND day>=? AND day<=?",new String[]{key+"-01",key+"-31"})){
   while(c.moveToNext())try{
    JSONObject v=new JSONObject(c.getString(1));String date=v.optString("date","");if(!date.startsWith(key))continue;
    long cents=v.has("cents")?v.optLong("cents"):Store.cents(v.optString("amount"));if(cents<=0)continue;
    Entry e=new Entry();e.pc=0;e.localId=c.getString(0);e.id="L:"+e.localId;e.date=date;e.time=v.optString("time","");e.cents=cents;e.kind=v.optString("type","支出");e.category=v.optString("category","待分类");e.merchant=v.optString("merchant","");e.channel=v.optString("channel","");e.note=v.optString("note","");e.project=v.optString("project","");e.reimbursable=Store.reimbursable(v);
    if(tab==CALENDAR&&!e.date.equals(day))continue;
    if(matchSel(e))selected.add(e.key());
   }catch(Exception ignored){}
  }
 }
 void confirmBatchDelete(){
  if(selected.isEmpty()){say("先勾选要删除的账单");return;}
  new AlertDialog.Builder(this).setTitle("删除选中的 "+selected.size()+" 笔账单？")
   .setMessage(m().deletionWarning(false))
   .setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->performBatchDelete()).show();
 }
 void performBatchDelete(){
  int n=0;
  for(String key:selected){
   try{
    if(key.startsWith("L:"))db.deleteLocal(key.substring(2));
    else db.editMirror(Long.parseLong(key.substring(1)),null,true);
    n++;
   }catch(Exception ignored){}
  }
  selecting=false;selected.clear();selCount=null;draw();
  say("已删除 "+n+" 笔");
  if(n>0)m().autoSend();
 }
 // ================= 批量修改日期/分类/备注 =================
 void batchEdit(){
  if(selected.isEmpty()){say("先勾选要修改的账单");return;}
  boolean[] income={flow.equals("in")};
  String[] date={null},cat={null};
  LinearLayout body=layout(false);body.setPadding(dp(20),dp(12),dp(20),dp(4));
  body.addView(label("将对选中的 "+selected.size()+" 笔账单做同样修改；留空或不点的项保持不变。",12,SUB,false));space(body,10);
  // 备注
  LinearLayout nr=layout(true);nr.setGravity(Gravity.CENTER_VERTICAL);
  nr.addView(label("备注",14,SUB,true),size(dp(40),-2));
  EditText noteInput=new EditText(this);noteInput.setHint("留空则不修改备注");noteInput.setSingleLine(true);noteInput.setTextSize(15);noteInput.setTextColor(INK);noteInput.setHintTextColor(0xff93a3a1);noteInput.setBackground(box(BG,12));noteInput.setPadding(dp(10),dp(11),dp(10),dp(11));
  LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(0,-2,1);nlp.leftMargin=dp(8);nr.addView(noteInput,nlp);
  body.addView(nr);space(body,8);
  // 分类
  LinearLayout cr=layout(true);cr.setGravity(Gravity.CENTER_VERTICAL);
  cr.addView(label("分类",14,SUB,true),size(dp(40),-2));
  TextView catBtn=label("不改  ▾",14,INK,true);
  catBtn.setBackground(box(BG,12));catBtn.setPadding(dp(10),0,dp(10),0);catBtn.setGravity(Gravity.CENTER_VERTICAL);catBtn.setMinHeight(dp(42));
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,dp(42),1);clp.leftMargin=dp(8);cr.addView(catBtn,clp);
  catBtn.setOnClickListener(v->pickCategory("",income[0],(name,inc)->{
   cat[0]=name;income[0]=inc;
   catBtn.setText("  "+name+"  ▾");catBtn.setTextColor(GREEN);
  }));
  body.addView(cr);space(body,8);
  // 日期
  LinearLayout dr=layout(true);dr.setGravity(Gravity.CENTER_VERTICAL);
  dr.addView(label("日期",14,SUB,true),size(dp(40),-2));
  TextView dateBtn=label("不改  ▾",14,INK,true);
  dateBtn.setBackground(box(BG,12));dateBtn.setPadding(dp(10),0,dp(10),0);dateBtn.setGravity(Gravity.CENTER_VERTICAL);dateBtn.setMinHeight(dp(42));
  LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,dp(42),1);dlp.leftMargin=dp(8);dr.addView(dateBtn,dlp);
  Calendar picked=Calendar.getInstance();
  dateBtn.setOnClickListener(v->new DatePickerDialog(this,(picker,y,mo,d)->{
   picked.set(y,mo,d);date[0]=fmt("yyyy-MM-dd",picked.getTime());
   dateBtn.setText("  "+date[0]+"  ▾");dateBtn.setTextColor(GREEN);
  },picked.get(Calendar.YEAR),picked.get(Calendar.MONTH),picked.get(Calendar.DAY_OF_MONTH)).show());
  body.addView(dr);
  ScrollView wrap=new ScrollView(this);wrap.addView(body);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("批量修改 "+selected.size()+" 笔").setView(wrap).setNegativeButton("取消",null).setPositiveButton("应用",null).create();
  d.show();
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String nt=noteInput.getText().toString().trim();
   if(nt.isEmpty()&&date[0]==null&&cat[0]==null){say("没有要修改的内容");return;}
   hideSoft();d.dismiss();
   applyBatchEdit(nt,date[0],cat[0],income[0]);
  });
 }
 void applyBatchEdit(String note,String date,String cat,boolean income){
  int n=0;
  try{
   for(String key:selected){
    JSONObject f=new JSONObject();
    if(date!=null)f.put("date",date);
    if(cat!=null)f.put("category",cat).put("type",typeFor(cat,income,"支出"));
    if(note!=null)f.put("note",note);
    if(f.length()==0)continue;
    if(key.startsWith("L:")){
     String id=key.substring(2);
     JSONObject o=db.local(id);if(o==null)continue;
     for(java.util.Iterator<String> it=f.keys();it.hasNext();){String k=it.next();o.put(k,f.get(k));}
     db.updateLocal(id,o);
    }else{
     db.editMirror(Long.parseLong(key.substring(1)),f,false);
    }
    n++;
   }
  }catch(Exception e){say("部分修改未完成");}
  selecting=false;selected.clear();selCount=null;
  if(date!=null)month=calendarFor(date);
  draw();say("已修改 "+n+" 笔");
  if(n>0)m().autoSend();
 }
 boolean categoryMatch(String category,String kind,String target){
  String name=category==null||category.isEmpty()?"待分类":category.split("/",2)[0];
  return target.equals(name)&&(statsIncome?"收入":"支出").equals(kind);
 }
 ArrayList<String> categoryIds(String cat,boolean onlyMonth){
  String prefix=ym()+"-";boolean include=db.includeReimbursable();
  ArrayList<String> ids=new ArrayList<>();
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,category,kind,day,reimbursable FROM mirror WHERE kind=?",new String[]{statsIncome?"收入":"支出"})){
   while(c.moveToNext()){
    if(!include&&c.getInt(4)!=0)continue;
    if(onlyMonth&&(c.isNull(3)||!c.getString(3).startsWith(prefix)))continue;
    if(categoryMatch(c.getString(1),c.getString(2),cat))ids.add("#"+c.getLong(0));
   }
  }
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,data FROM entries WHERE "+Store.LOCAL_ROWS,null)){
   while(c.moveToNext())try{
    JSONObject o=new JSONObject(c.getString(1));
    if(!include&&Store.reimbursable(o))continue;
    if(onlyMonth&&!o.optString("date").startsWith(prefix))continue;
    if(categoryMatch(o.optString("category",""),o.optString("type","支出"),cat))ids.add("L:"+c.getString(0));
   }catch(Exception ignored){}
  }
  return ids;
 }
 void deleteCategory(String cat){
  ArrayList<String> all=categoryIds(cat,false),mon=categoryIds(cat,true);
  if(all.isEmpty()){say("「"+cat+"」名下没有账单");return;}
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("批量删除「"+cat+"」的"+(statsIncome?"收入":"支出")+"？")
   .setMessage(ym()+" 共 "+mon.size()+" 笔，全部时间共 "+all.size()+" 笔。"+m().deletionWarning(false))
   .setNegativeButton("取消",null)
   .setPositiveButton("删除本月 "+mon.size()+" 笔",(d,i)->doDeleteCategory(cat,mon));
  if(all.size()>mon.size())b.setNeutralButton("删除全部 "+all.size()+" 笔",(d,i)->doDeleteCategory(cat,all));
  b.show();
 }
 void doDeleteCategory(String cat,List<String> ids){
  int n=ids.size();
  for(String key:ids){
   if(key.startsWith("#"))db.editMirror(Long.parseLong(key.substring(1)),null,true);
   else db.deleteLocal(key.substring(2));
  }
  if(filter.equals(cat))filter="";
  draw();say("已删除 "+n+" 笔");
  if(n>0)m().autoSend();
 }
 void changeMonth(int step){
  month.set(Calendar.DAY_OF_MONTH,1);month.add(Calendar.MONTH,step);
  if(ym().equals(fmt("yyyy-MM",new Date())))month=Calendar.getInstance();
  home(CALENDAR);
 }
 void calendarView(Report report){
  DayBook book=report.calendar;
  String today=fmt("yyyy-MM-dd",new Date()),prefix=ym()+"-";
  LinearLayout card=layout(false);card.setBackground(cardBg(22));card.setPadding(dp(8),dp(6),dp(8),dp(12));elevate(card,1.5f);
  LinearLayout tools=layout(true);
  for(int step:new int[]{-1,1}){
   TextView arrow=label(step<0?"‹":"›",24,GREEN,true);arrow.setGravity(Gravity.CENTER);
   arrow.setBackground(pressFillBg(0x00000000,0x180d6b5d,12));
   arrow.setContentDescription(step<0?"上个月":"下个月");arrow.setOnClickListener(v->changeMonth(step));pressable(arrow);
   tools.addView(arrow,size(dp(46),dp(44)));
   if(step<0){
    LinearLayout key=layout(true);key.setGravity(Gravity.CENTER);
    key.addView(marker(SPENT),size(dp(7),dp(7)));space(key,5);key.addView(label("支出",12,SUB,false));space(key,18);
    key.addView(marker(GREEN),size(dp(7),dp(7)));space(key,5);key.addView(label("收入",12,SUB,false));fill(tools,key);
   }
  }
  card.addView(tools);
  LinearLayout week=layout(true);card.addView(week);
  for(String w:new String[]{"一","二","三","四","五","六","日"}){
   TextView t=label(w,12,MUTED,true);t.setGravity(Gravity.CENTER);fill(week,t);
  }
  space(card,6);
  int slots=((book.offset+book.length+6)/7)*7;
  for(int i=0;i<slots;i++){
   if(i%7==0){week=layout(true);card.addView(week);}
   final int d=i-book.offset+1;
   if(d<1||d>book.length){fill(week,new View(this));continue;}
   String date=prefix+(d<10?"0":"")+d;
   boolean selected=d==book.selected,now=today.equals(date);
   LinearLayout cell=layout(false);cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setMinimumHeight(dp(50));
   cell.setBackground(pressFillBg(0x00000000,0x140d6b5d,13));
   // 日期方框：固定大小、正好包住数字并整体居中，圆点标记在方框下方
   FrameLayout badge=new FrameLayout(this);badge.setEnabled(false);
   if(selected)badge.setBackground(pressFillBg(GREEN,0x30ffffff,12));
   else if(now)badge.setBackground(ripple(strokeBox(MINT,GREEN,1.2f,12),0x200d6b5d,12));
   TextView dayNum=num(label(""+d,15,selected?WHITE:now?GREEN:INK,selected||now));dayNum.setGravity(Gravity.CENTER);
   badge.addView(dayNum,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
   cell.addView(badge,size(dp(44),dp(30)));
   space(cell,4);
   LinearLayout marks=layout(true);marks.setGravity(Gravity.CENTER);
   if(book.spent[d])marks.addView(marker(selected?0xffffbd87:SPENT),size(dp(5),dp(5)));
   if(book.income[d]>0){
    if(book.spent[d])space(marks,3);
    marks.addView(marker(selected?LIME:GREEN),size(dp(5),dp(5)));
   }
   if(book.count[d]>0&&marks.getChildCount()==0)marks.addView(marker(selected?WHITE:MUTED),size(dp(5),dp(5)));
   cell.addView(marks,size(-1,dp(5)));
   cell.setSelected(selected);cell.setContentDescription(date+(now?" 今天":"")+"，"+book.count[d]+" 笔，净支出 "+money(book.net[d])+"，收入 "+money(book.income[d]));
   cell.setOnClickListener(v->{if(!selected){month.set(Calendar.DAY_OF_MONTH,d);limit=40;draw();}});pressable(cell);
   fill(week,cell);
  }
  col.addView(card);space(col,16);
  int d=book.selected;
  LinearLayout title=layout(true);fill(title,label(fmt("M月d日 · E",month.getTime()),17,INK,true));
  title.addView(num(label(book.count[d]+" 笔",13,MUTED,false)));spendingOptions(title,report);col.addView(title);space(col,10);
  LinearLayout totals=layout(true);
  for(int i=0;i<2;i++){
   LinearLayout tile=layout(false);tile.setPadding(dp(14),dp(12),dp(12),dp(12));
   tile.setBackground(strokeBox(i==0?SPENT_BG:MINT,i==0?0xfff3d8c6:0xffcce5db,1f,16));
   tile.addView(label(i==0?"净支出":"收入",12,i==0?SPENT_TEXT:GREEN,true));space(tile,4);
   TextView amount=num(label(money(i==0?book.net[d]:book.income[d]),18,i==0?INK:GREEN,true));
   amount.setSingleLine();amount.setAutoSizeTextTypeUniformWithConfiguration(10,18,1,2);tile.addView(amount,size(-1,dp(25)));
   if(i==1)space(totals,10);fill(totals,tile);
  }
  col.addView(totals);space(col,12);
  if(book.count[d]==0){
   LinearLayout emp=layout(false);emp.setBackground(cardBg(16));emp.setPadding(dp(18),dp(22),dp(18),dp(22));emp.setGravity(Gravity.CENTER_HORIZONTAL);
   emp.addView(label("当天还没有账单，点底部「记一笔」即可补记",13,MUTED,false));
   col.addView(emp);
  }
 }
 TextView amountLabel(String text,int max,int color){
  TextView t=num(label(text,max,color,true));t.setSingleLine();t.setHorizontallyScrolling(false);
  t.setAutoSizeTextTypeUniformWithConfiguration(9,max,1,1);t.setGravity(Gravity.CENTER_VERTICAL);return t;
 }
 String axis(int i){return period==DAILY?i+"时":(i+1)+(period==YEARLY?"月":"日");}
 void switchPeriod(int value){
  if(value<DAILY||value>YEARLY)return;
  if(value==DAILY&&period!=DAILY&&ym().equals(fmt("yyyy-MM",new Date())))month=Calendar.getInstance();
  period=value;home(1);
 }
 // Observe the whole list, including clickable charts and the period tabs.
 class StatsList extends ListView{
  final int slop=ViewConfiguration.get(Screen.this).getScaledTouchSlop();
  float startX,startY;
  boolean horizontal,locked;
  StatsList(){super(Screen.this);}
  @Override public boolean dispatchTouchEvent(MotionEvent e){
   int action=e.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    startX=e.getX();startY=e.getY();horizontal=locked=false;
   }
   if(action==MotionEvent.ACTION_POINTER_DOWN)locked=true;
   float dx=e.getX()-startX,dy=e.getY()-startY;
   if(!locked&&!horizontal&&action==MotionEvent.ACTION_MOVE&&Math.max(Math.abs(dx),Math.abs(dy))>slop){
    if(Math.abs(dx)>1.5f*Math.abs(dy)){
     horizontal=true;
     MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
     super.dispatchTouchEvent(cancel);cancel.recycle();
    }else locked=true;
   }
   if(!horizontal)return super.dispatchTouchEvent(e);
   if(action==MotionEvent.ACTION_UP&&!locked&&Math.abs(dx)>=dp(48)&&Math.abs(dx)>1.5f*Math.abs(dy)
      &&currentList==this&&!selecting&&addStep==0){
    int next=period+(dx<0?1:-1);
    if(next>=DAILY&&next<=YEARLY){
     switchPeriod(next);
     if(animEnabled()){
      currentList.setTranslationX(dx<0?dp(36):-dp(36));
      currentList.animate().translationX(0).setDuration(180).setInterpolator(EASE_OUT).start();
     }
    }
   }
   return true;
  }
 }
 void stats(Report a){
  LinearLayout switcher=layout(true);switcher.setBackground(cardBg(16));switcher.setPadding(dp(4),dp(4),dp(4),dp(4));
  String[] periods={"每日","每月","每年"};
  for(int i=0;i<3;i++){
   final int value=i;boolean on=i==period;
   TextView t=label(periods[i],14,on?WHITE:SUB,true);t.setGravity(Gravity.CENTER);t.setSelected(on);
   t.setBackground(on?pressFillBg(GREEN,0x30ffffff,12):pressFillBg(0,0x140d6b5d,12));
   t.setOnClickListener(v->switchPeriod(value));pressable(t);switcher.addView(t,new LinearLayout.LayoutParams(0,dp(40),1));
  }
  col.addView(switcher);space(col,10);
  LinearLayout dates=layout(true);
  TextView prev=chip("‹",v->stepPeriod(-1)),next=chip("›",v->stepPeriod(1));
  prev.setContentDescription("上一周期");next.setContentDescription("下一周期");
  dates.addView(prev);TextView center=num(label(periodTitle()+" ▾",17,INK,true));
  center.setGravity(Gravity.CENTER);center.setMinHeight(dp(44));center.setOnClickListener(v->pickPeriod());
  fill(dates,center);dates.addView(next);col.addView(dates);space(col,10);
  String kind=statsIncome?"收入":"支出";
  if(!filter.isEmpty()){
   LinearLayout row=layout(true);row.addView(chip("‹ 统计",v->home(1)));space(row,10);
   TextView title=label(filter+" · "+kind+" "+a.hits+" 笔",15,INK,true);fit(title);fill(row,title);
   col.addView(row);space(col,8);
   col.addView(num(label(money(a.groups.getOrDefault(filter,0L)),23,statsIncome?GREEN:SPENT_TEXT,true)));
   space(col,10);return;
  }
  LinearLayout bars=layout(false);bars.setBackground(cardBg(22));bars.setPadding(dp(12),dp(12),dp(12),dp(12));elevate(bars,1.5f);
  LinearLayout totals=layout(true);
  for(int i=0;i<2;i++){
   final boolean income=i==1;boolean on=statsIncome==income;int color=income?GREEN:SPENT_TEXT;
   if(income)space(totals,8);
   LinearLayout item=layout(false);item.setPadding(dp(12),dp(10),dp(12),dp(8));
   item.setBackground(on?strokeBox(income?MINT:SPENT_BG,color,1,15):box(SUBTLE,15));
   item.setSelected(on);item.addView(label(income?"总收入":"总支出",13,on?color:SUB,true));
   item.addView(amountLabel(money(income?a.earn:a.gross),21,on?color:INK),size(-1,dp(34)));
   item.setOnClickListener(v->{statsIncome=income;home(1);});pressable(item);fill(totals,item);
  }
  bars.addView(totals);
  String line="结余 "+money(a.earn-a.cost)+(a.refund>0?"    退款 "+money(a.refund):"");
  LinearLayout balance=layout(true);balance.addView(amountLabel(line,14,INK),new LinearLayout.LayoutParams(0,dp(30),1));
  spendingOptions(balance,a);bars.addView(balance);
  space(bars,12);bars.addView(label(kind+"趋势 · "+(period==DAILY?"按小时":period==YEARLY?"按月":"按日"),13,SUB,true));
  if(a.groups.isEmpty()){
   space(bars,14);bars.addView(label(!statsIncome&&!a.include&&a.eligible>0?"本期支出均为可报销项目":"这段时间还没有"+kind+"记录",14,MUTED,false));
  }else{
   bars.addView(new Plot(a,false),size(-1,dp(128)));
   if(a.unknownTime>0)bars.addView(label("未标时间 "+money(a.unknownTime)+"，已计入总额",12,MUTED,false));
  }
  col.addView(bars);
  if(a.groups.isEmpty())return;
  col.addView(txtHeader(kind+"构成"));
  LinearLayout card=layout(false);card.setPadding(pad,dp(18),pad,dp(10));card.setBackground(cardBg(22));elevate(card,1.5f);col.addView(card);
  FrameLayout ring=new FrameLayout(this);ring.addView(new Plot(a,true));TextView total=num(label(kind+"\n"+money(statsIncome?a.earn:a.gross),16,INK,true));total.setGravity(Gravity.CENTER);total.setLineSpacing(dp(3),1f);
  total.setAutoSizeTextTypeUniformWithConfiguration(8,16,1,1);
  ring.addView(total,new FrameLayout.LayoutParams(dp(108),dp(66),Gravity.CENTER));card.addView(ring,size(-1,dp(170)));
  space(card,12);long positive=0;for(long n:a.groups.values())positive+=Math.max(0,n);
  for(int i=0;i<a.keys.size();i++){
   if(i>0){View div=new View(this);div.setBackgroundColor(SUBTLE);LinearLayout.LayoutParams dlp=size(-1,Math.max(1,dp(1)));dlp.leftMargin=dp(38);card.addView(div,dlp);}
   String k=a.keys.get(i);long n=a.groups.get(k);LinearLayout row=layout(true);
   row.setPadding(dp(4),0,dp(4),0);row.setBackground(pressFillBg(0x00000000,0x140d6b5d,12));
   Icons.CatIcon ic=new Icons.CatIcon(this,k,catColor(k));row.addView(ic,size(dp(30),dp(30)));
   TextView name=label(k,15,INK,true);name.setPadding(dp(10),0,dp(6),0);fit(name);fill(row,name);
   TextView pct=num(label(n>0?String.format(Locale.US,"%.1f%%",100.0*n/positive):"退回",12,MUTED,false));pct.setPadding(0,0,dp(10),0);row.addView(pct);
   row.addView(num(label(money(n)+" ›",15,GREEN,true)));
   row.setOnClickListener(v->{filter=k;limit=40;draw();});
   if(period==MONTHLY)row.setOnLongClickListener(v->{deleteCategory(k);return true;});
   pressable(row);card.addView(row,size(-1,dp(50)));
  }
  txt("点分类查看明细。"+(period==MONTHLY?"长按分类可批量删除。":"")+"退款只计入结余，不计入收入或总支出。",12);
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
     v.daily.setText("当日支出 "+money(report.dailySpend.getOrDefault(e.date,0L)));
     v.dateRow.setOnClickListener(x->{if(selecting)return;month=calendarFor(e.date);period=DAILY;statsIncome=false;home(1);});
    }else v.dateRow.setOnClickListener(null);
   }
   String cat=e.cat();
   v.badge.setCat(cat,catColor(cat));
   String noteText=e.note==null?"":e.note.trim();
   String merch=e.merchant==null?"":e.merchant.trim();
   boolean fromMerchant=noteText.isEmpty()&&!merch.isEmpty()&&!merch.equals(cat);
   // 备注大字在上，分类小字在下
   v.title.setText(noteText.isEmpty()?(fromMerchant?merch:"加备注"):noteText);
   v.title.setTextColor(noteText.isEmpty()&&!fromMerchant?MUTED:INK);
   int cCol=catColor(cat);
   v.note.setMaxWidth(dp(e.reimbursable?78:156));v.note.setText(cat);v.claim.setVisibility(e.reimbursable?View.VISIBLE:View.GONE);
   v.note.setTextColor(Icons.blend(cCol,0xff122b27,0.16f));
   v.note.setBackground(box(Icons.blend(cCol,0xffffffff,0.84f),8));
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
   v.title.setOnClickListener(x->{if(selecting)v.check.toggle();else quickNote(e);});
   v.note.setOnClickListener(x->{if(selecting)v.check.toggle();else quickCategory(e);});
   v.row.setOnClickListener(x->{if(selecting)v.check.toggle();else editEntry(e);});
   v.row.setOnLongClickListener(x->{if(tab==1)return false;if(!selecting){selecting=true;selected.clear();selected.add(e.key());draw();}else v.check.toggle();return true;});
   return v.wrap;
  }
 }
 class Holder{
  LinearLayout wrap=layout(false),row=layout(true);
  TextView day=num(label("",13,MUTED,true)),title=label("",16,INK,true),note=label("",12,GREEN,false),side=num(label("",17,INK,false));
  LinearLayout dateRow=layout(true);
  TextView daily=amountLabel("",13,INK);
  final TextView claim=label("可报销",11,GREEN_DARK,true);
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
   LinearLayout line2=layout(true);
   note.setSingleLine();note.setEllipsize(TextUtils.TruncateAt.END);note.setMaxWidth(dp(156));note.setPadding(dp(8),dp(3),dp(8),dp(3));line2.addView(note);
   claim.setPadding(dp(6),dp(3),dp(6),dp(3));claim.setBackground(box(MINT,8));
   LinearLayout.LayoutParams cp=size(-2,-2);cp.leftMargin=dp(4);line2.addView(claim,cp);
   text.addView(line2,new LinearLayout.LayoutParams(-1,-2));fill(row,text);
   // 右侧列用单个 TextView，显式 wrap 尺寸，避免嵌套布局测量异常导致金额被挤出屏幕
   side.setGravity(Gravity.END);side.setSingleLine(false);side.setLineSpacing(dp(3),1f);
   row.addView(side,new LinearLayout.LayoutParams(-2,-2));
   wrap.addView(row);space(wrap,7);
  }
 }
 static boolean isIncomeKind(String k){return "收入".equals(k)||"收回".equals(k);}
 ArrayList<String> frequentNotes(String cat,boolean incomeSide,int limit){
  final HashMap<String,Integer> catScore=new HashMap<>();
  final String targetCat=cat==null?"":cat.split("/",2)[0].trim();
  if(targetCat.isEmpty())return new ArrayList<>();
  final int[] idx={0};
  java.util.function.BiConsumer<String,String> record=(rawKind,rawNote)->{
   if(isIncomeKind(rawKind)!=incomeSide)return;
   if(rawNote==null)return;
   String n=rawNote.trim();
   if(n.isEmpty()||n.length()>18||"未标明商户".equals(n)||"手动记账".equals(n))return;
   if(n.equals(targetCat))return;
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
 View noteSuggestions(final EditText target,String cat,boolean incomeSide,final boolean onWhite){
  final ArrayList<String> notes=frequentNotes(cat,incomeSide,10);
  if(notes.isEmpty())return null;
  HorizontalScrollView hs=new HorizontalScrollView(this);
  hs.setHorizontalScrollBarEnabled(false);
  hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
  LinearLayout row=layout(true);
  row.setPadding(dp(1),dp(1),dp(1),dp(1));
  final ArrayList<TextView> pills=new ArrayList<>();
  final Runnable syncActive=()->{
   String cur=target.getText()==null?"":target.getText().toString().trim();
   for(int i=0;i<pills.size();i++){
    boolean on=notes.get(i).equals(cur);
    TextView tv=pills.get(i);
    tv.setTextColor(on?GREEN:SUB);
    tv.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL),on?Typeface.BOLD:Typeface.NORMAL);
    tv.setBackground(on?pressFillBg(MINT,0x220d6b5d,99):(onWhite?pressFillBg(SUBTLE,0x180d6b5d,99):pressCardBg(99)));
   }
  };
  for(int i=0;i<notes.size();i++){
   if(i>0)space(row,7);
   final String txt=notes.get(i);
   TextView pill=label(txt,12,SUB,false);
   pill.setSingleLine(true);
   pill.setPadding(dp(11),dp(6),dp(11),dp(6));
   pill.setOnClickListener(v->{
    target.setText(txt);
    target.setSelection(txt.length());
    syncActive.run();
   });
   pressable(pill);
   pills.add(pill);
   row.addView(pill);
  }
  target.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){syncActive.run();}
   public void afterTextChanged(Editable s){}
  });
  syncActive.run();
  hs.addView(row,size(-2,-2));
  return hs;
 }
 void fillNoteSlot(FrameLayout slot,EditText target,String cat,boolean incomeSide,boolean onWhite,int topPadDp){
  slot.removeAllViews();
  View bar=noteSuggestions(target,cat,incomeSide,onWhite);
  if(bar==null){slot.setVisibility(View.GONE);return;}
  slot.setVisibility(View.VISIBLE);
  slot.setPadding(0,dp(topPadDp),0,0);
  slot.addView(bar,new FrameLayout.LayoutParams(-1,-2));
 }
 void quickNote(Entry e){
  EditText input=new EditText(this);
  String init=e.note==null?"":e.note.trim();
  if(init.isEmpty()&&e.merchant!=null){String mg=e.merchant.trim();if(!mg.isEmpty()&&!mg.equals(e.cat()))init=mg;}
  input.setText(init);input.setHint("备注");input.setSingleLine(true);input.setTextSize(16);input.setTextColor(INK);input.setHintTextColor(0xff93a3a1);input.setBackground(box(BG,12));input.setPadding(pad,dp(12),pad,dp(12));
  LinearLayout wrap=layout(false);wrap.setPadding(dp(20),dp(8),dp(20),dp(2));wrap.addView(input,size(-1,-2));
  View quickNotes=noteSuggestions(input,e.cat(),isIncomeKind(e.kind),true);
  if(quickNotes!=null){space(wrap,8);wrap.addView(quickNotes,size(-1,-2));}
  AlertDialog d=new AlertDialog.Builder(this).setTitle("修改备注 · "+e.cat()).setView(wrap).setNegativeButton("取消",null).setNeutralButton("清空",null).setPositiveButton("保存",null).create();
  d.show();
  d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  input.requestFocus();
  d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{hideSoft();d.dismiss();m().saveNote(e,"");});
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{hideSoft();d.dismiss();m().saveNote(e,input.getText().toString().trim());});
 }
 void quickCategory(Entry e){
  pickCategory(e.cat(),e.income(),(name,income)->{
   try{m().saveEdit(e,new JSONObject().put("category",name).put("type",typeFor(name,income,e.kind)));}
   catch(Exception ex){say("修改失败");}
  });
 }
 void editEntry(Entry e){
  LinearLayout body=layout(false);body.setPadding(dp(20),dp(12),dp(20),dp(4));
  final String[] sel={e.cat()};final String[] selType={e.kind};
  // 备注
  LinearLayout nr=layout(true);nr.setGravity(Gravity.CENTER_VERTICAL);
  nr.addView(label("备注",14,SUB,true),size(dp(40),-2));
  EditText note=new EditText(this);note.setHint("备注");note.setText(e.note==null?"":e.note);note.setSingleLine(true);note.setTextSize(15);note.setTextColor(INK);note.setHintTextColor(0xff93a3a1);note.setBackground(box(BG,12));note.setPadding(dp(10),dp(11),dp(10),dp(11));
  LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(0,-2,1);nlp.leftMargin=dp(8);nr.addView(note,nlp);
  body.addView(nr);
  final FrameLayout noteSlot=new FrameLayout(this);
  fillNoteSlot(noteSlot,note,sel[0],isIncomeKind(selType[0]),true,6);
  body.addView(noteSlot,size(-1,-2));
  space(body,8);
  // 金额
  LinearLayout ar=layout(true);ar.setGravity(Gravity.CENTER_VERTICAL);
  ar.addView(label("金额",14,SUB,true),size(dp(40),-2));
  EditText amt=new EditText(this);amt.setText(String.format(Locale.US,"%.2f",e.cents/100.0));amt.setInputType(8194);amt.setTextSize(18);amt.setSingleLine();amt.setTextColor(INK);amt.setBackground(box(BG,12));amt.setPadding(dp(10),dp(8),dp(10),dp(8));
  LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(0,-2,1);alp.leftMargin=dp(8);ar.addView(amt,alp);
  body.addView(ar);space(body,8);
  // 分类（点开选择，可自定义）
  LinearLayout cr=layout(true);cr.setGravity(Gravity.CENTER_VERTICAL);
  cr.addView(label("分类",14,SUB,true),size(dp(40),-2));
  final Icons.CatIcon catIc=new Icons.CatIcon(this,sel[0],catColor(sel[0]));
  TextView catName=label("  "+sel[0]+"  ▾",14,INK,true);
  LinearLayout catBtn=layout(true);catBtn.setGravity(Gravity.CENTER_VERTICAL);catBtn.setPadding(dp(10),0,dp(10),0);catBtn.setBackground(box(BG,12));
  catBtn.addView(catIc,size(dp(24),dp(24)));catBtn.addView(catName);
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,dp(42),1);clp.leftMargin=dp(8);cr.addView(catBtn,clp);
  CheckBox claim=reimbursementBox(e.reimbursable,e.kind);
  catBtn.setOnClickListener(v->pickCategory(sel[0],e.income(),(name,income)->{
   sel[0]=name;selType[0]=typeFor(name,income,selType[0]);
   claim.setVisibility("支出".equals(selType[0])?View.VISIBLE:View.GONE);
   catIc.setCat(name,catColor(name));catName.setText("  "+name+"  ▾");
   fillNoteSlot(noteSlot,note,sel[0],isIncomeKind(selType[0]),true,6);
  }));
  body.addView(cr);body.addView(claim);space(body,8);
  Calendar day=calendarFor(e.date);String[] clock={e.time};
  TextView dateBtn=dateChip(day);
  for(TextView field:new TextView[]{dateBtn,timeChip(clock)}){
   LinearLayout dr=layout(true);dr.addView(label(field==dateBtn?"日期":"时间",14,SUB,true),size(dp(48),-2));
   fill(dr,field);body.addView(dr);space(body,8);
  }
  ScrollView wrap=new ScrollView(this);wrap.addView(body);
  AlertDialog d=new AlertDialog.Builder(this).setTitle("修改这笔账单").setView(wrap).setNegativeButton("取消",null).setNeutralButton("删除",null).setPositiveButton("保存",null).create();
  d.show();
  d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{d.dismiss();confirmDelete(e);});
  d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String a=amt.getText().toString().trim(),nt=note.getText().toString().trim();
   if(!a.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Double.parseDouble(a)<=0){say("请检查金额");return;}
   try{
    JSONObject f=new JSONObject().put("note",nt).put("category",sel[0]).put("type",selType[0]).put("amount",a).put("date",fmt("yyyy-MM-dd",day.getTime())).put("time",clock[0]);
    f.put("reimbursable","支出".equals(selType[0])&&claim.isChecked());
    hideSoft();d.dismiss();m().saveEdit(e,f);
   }catch(Exception ex){say("文字太长或格式有误");}
  });
 }
 void confirmDelete(Entry e){
  new AlertDialog.Builder(this).setTitle("删除这笔记录？").setMessage(e.kind+"  "+money(e.cents)+"  "+e.merchant+"\n"+(e.local()?"删除后不可恢复。":m().deletionWarning(true))).setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->m().deleteEntry(e)).show();
 }
 class Plot extends View{
  Report a;boolean circle;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);float progress=1f;ValueAnimator anim;
  Plot(Report x,boolean ring){
   super(Screen.this);a=x;circle=ring;setContentDescription((tab==1&&statsIncome?"收入":"支出")+(ring?"分类占比":"趋势柱状图"));
   if(animEnabled()){
    progress=0f;
    anim=ValueAnimator.ofFloat(0f,1f);
    anim.setDuration(ring?360:340);anim.setInterpolator(EASE_OUT);
    anim.addUpdateListener(va->{progress=(Float)va.getAnimatedValue();invalidate();});
   }
  }
  protected void onAttachedToWindow(){super.onAttachedToWindow();if(anim!=null&&!anim.isStarted())anim.start();}
  protected void onDetachedFromWindow(){if(anim!=null)anim.cancel();super.onDetachedFromWindow();}
  protected void onDraw(Canvas c){
   int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
   if(circle){
    float r=Math.min(w,h)*.41f;RectF rect=new RectF(w/2f-r,h/2f-r,w/2f+r,h/2f+r);
    p.setStrokeWidth(r*.30f);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.BUTT);p.setColor(SUBTLE);c.drawOval(rect,p);
    long sum=0;for(long val:a.groups.values())sum+=Math.max(0,val);
    if(sum<=0)return;
    float start=-90f,budget=360f*progress;
    for(int i=0;i<a.keys.size()&&budget>0f;i++){
     String k=a.keys.get(i);long val=a.groups.get(k);if(val<=0)continue;
     float span=360f*val/sum;float drawSpan=Math.min(span,budget);
     float gap=span>=359.5f?0f:Math.min(2.6f,span*0.28f);
     p.setColor(catColor(k));
     if(drawSpan>gap)c.drawArc(rect,start,drawSpan-gap,false,p);
     start+=span;budget-=span;
    }
   }else{
    int n=period==DAILY?24:period==YEARLY?12:month.getActualMaximum(Calendar.DAY_OF_MONTH);float step=(float)w/n;
    long hi=0,lo=0;int peak=0;
    for(int i=0;i<n;i++){if(a.days[i]>hi){hi=a.days[i];peak=i;}lo=Math.min(lo,a.days[i]);}
    float topPad=dp(30),botPad=dp(20);
    float unit=(h-topPad-botPad)/(float)Math.max(1,hi-lo);float zero=topPad+hi*unit;
    p.setStyle(Paint.Style.FILL);p.setColor(LINE);p.setStrokeWidth(Math.max(1f,dp(1)));
    c.drawLine(0,zero,w,zero,p);
    if(hi>0){p.setColor(SUBTLE);c.drawLine(0,topPad+(zero-topPad)*0.5f,w,topPad+(zero-topPad)*0.5f,p);}
    p.setTextSize(dp(11));p.setTextAlign(Paint.Align.CENTER);
    for(int i=0;i<n;i++){
     float x=(i+.5f)*step,y=zero-a.days[i]*unit*progress;
     p.setColor(statsIncome?(i==peak?GREEN:0xff8fcbb7):(i==peak?SPENT:0xfff3bba3));
     if(a.days[i]!=0){
      float barTop=Math.min(y,zero),barBot=Math.max(y,zero);
      if(barBot-barTop<dp(3)&&progress>0.2f)barTop=barBot-dp(3);
      c.drawRoundRect(x-step*.34f,barTop,x+step*.34f,barBot,dp(3),dp(3),p);
     }
     if(i==0||i==n-1||(period==DAILY?i%6==0:period==YEARLY?(i+1)%3==0:(i+1)%7==0&&i<n-4)){p.setColor(MUTED);c.drawText(""+(period==DAILY?i:i+1),Math.max(dp(8),Math.min(w-dp(8),x)),h-dp(3),p);}
    }
    if(hi>0){
     String s=axis(peak)+" "+money(hi);
     p.setTextSize(dp(11));p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
     float tw=p.measureText(s),pw=tw+dp(16),ph=dp(22);
     float cx=Math.max(pw/2f,Math.min(w-pw/2f,step*(peak+.5f)));
     p.setColor(statsIncome?MINT:SPENT_BG);c.drawRoundRect(cx-pw/2f,dp(2),cx+pw/2f,dp(2)+ph,ph/2f,ph/2f,p);
     p.setColor(statsIncome?GREEN:SPENT_TEXT);c.drawText(s,cx,dp(2)+ph*0.72f,p);
     p.setTypeface(Typeface.DEFAULT);
    }
   }
  }
 }
 public void onBackPressed(){if(heldButton!=null){stopPress(true);return;}if(closingEntry)return;if(shotsPage)closeShots();else if(addStep>0)cancelEntry();else if(selecting){selecting=false;selected.clear();selCount=null;draw();}else if(tab==1&&!filter.isEmpty())home(1);else if(tab==3&&(editionPage||motionPage))home(3);else if(tab!=0||!query.isEmpty()||!filter.isEmpty()||!flow.equals("out"))home(0);else super.onBackPressed();}
}
