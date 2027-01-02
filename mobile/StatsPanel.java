package cn.qingjian.book;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import static cn.qingjian.book.Screen.*;

final class StatsPanel {
 final Screen ui;
 StatsPanel(Screen ui){this.ui=ui;}

 String axis(int i){return ui.period==DAILY?i+"时":(i+1)+(ui.period==YEARLY?"月":"日");}
 void switchPeriod(int value){
  if(value<DAILY||value>YEARLY)return;
  if(value==DAILY&&ui.period!=DAILY&&ui.ym().equals(ui.fmt("yyyy-MM",new Date())))ui.month=Calendar.getInstance();
  ui.period=value;ui.changeDateOnTab();
 }
 // Observe the whole list, including clickable charts and the ui.period tabs.
 class StatsList extends ListView{
  final int slop=ViewConfiguration.get(ui).getScaledTouchSlop();
  float startX,startY;
  boolean horizontal,locked;
  StatsList(){super(ui);}
  @Override public boolean dispatchTouchEvent(MotionEvent e){
   int action=e.getActionMasked();
   if(action==MotionEvent.ACTION_DOWN){
    startX=e.getX();startY=e.getY();horizontal=locked=false;
    // A scrollable subcategory strip owns horizontal drags that begin inside it.
    if(!ui.filter.isEmpty()){
     Rect bounds=new Rect();
     for(int i=0;i<ui.col.getChildCount();i++){
      View child=ui.col.getChildAt(i);
      if(child instanceof HorizontalScrollView&&(child.canScrollHorizontally(1)||child.canScrollHorizontally(-1))
        &&child.getGlobalVisibleRect(bounds)&&bounds.contains((int)e.getRawX(),(int)e.getRawY())){locked=true;break;}
     }
    }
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
   if(action==MotionEvent.ACTION_UP&&!locked&&Math.abs(dx)>=ui.dp(48)&&Math.abs(dx)>1.5f*Math.abs(dy)
      &&ui.currentList==this&&!ui.selecting&&ui.addStep==0){
    int next=ui.period+(dx<0?1:-1);
    if(next>=DAILY&&next<=YEARLY){
     switchPeriod(next);
     if(ui.animEnabled()){
      ui.currentList.setTranslationX(dx<0?ui.dp(36):-ui.dp(36));
      ui.currentList.animate().translationX(0).setDuration(180).setInterpolator(EASE_OUT).start();
     }
    }
   }
   return true;
  }
 }
 long previousTotal(Report current){
  if(current.previous!=null)return current.previous;
  Calendar previous=(Calendar)ui.month.clone();
  previous.add(ui.period==DAILY?Calendar.DATE:ui.period==MONTHLY?Calendar.MONTH:Calendar.YEAR,-1);
  Report report=new Report();report.include=current.include;report.totalsOnly=true;
  ui.loadRange(report,ui.periodRange(previous,ui.period));
  return ui.statsIncome?report.earn:report.gross;
 }
 int averageUnits(){
  if(ui.period==DAILY)return 1;
  Calendar now=Calendar.getInstance();
  boolean sameYear=ui.month.get(Calendar.YEAR)==now.get(Calendar.YEAR);
  if(ui.period==YEARLY)return sameYear?now.get(Calendar.MONTH)+1:12;
  return sameYear&&ui.month.get(Calendar.MONTH)==now.get(Calendar.MONTH)?
   now.get(Calendar.DATE):ui.month.getActualMaximum(Calendar.DATE);
 }
 void stats(Report a){
  LinearLayout switcher=ui.layout(true);switcher.setBackground(ui.cardBg(16));switcher.setPadding(ui.dp(4),ui.dp(4),ui.dp(4),ui.dp(4));
  String[] periods={"每日","每月","每年"};
  for(int i=0;i<3;i++){
   final int value=i;boolean on=i==ui.period;
   TextView t=ui.label(periods[i],14,on?WHITE:SUB,true);t.setGravity(Gravity.CENTER);t.setSelected(on);
   t.setBackground(on?ui.pressFillBg(GREEN,0x30ffffff,12):ui.pressFillBg(0,0x140d6b5d,12));
   t.setOnClickListener(v->switchPeriod(value));ui.pressable(t);switcher.addView(t,new LinearLayout.LayoutParams(0,ui.dp(40),1));
  }
  ui.col.addView(switcher);ui.space(ui.col,10);
  LinearLayout dates=ui.layout(true);
  TextView prev=ui.chip("‹",v->ui.stepPeriod(-1)),next=ui.chip("›",v->ui.stepPeriod(1));
  prev.setContentDescription("上一周期");next.setContentDescription("下一周期");
  dates.addView(prev);TextView center=ui.num(ui.label(ui.periodTitle()+" ▾",17,INK,true));
  center.setGravity(Gravity.CENTER);center.setMinHeight(ui.dp(44));center.setOnClickListener(v->ui.pickPeriod());
  ui.fill(dates,center);dates.addView(next);ui.col.addView(dates);ui.space(ui.col,10);
  String kind=ui.statsIncome?"收入":"支出";
  if(!ui.filter.isEmpty()){
   LinearLayout row=ui.layout(true);row.addView(ui.chip("‹ 统计",v->ui.home(1)));ui.space(row,10);
   TextView title=ui.label(ui.filter+" · "+kind+" "+a.hits+" 笔",15,INK,true);ui.fit(title);ui.fill(row,title);
   ui.col.addView(row);ui.space(ui.col,8);
   long selected=ui.thirdFilter.isEmpty()?(ui.subFilter.isEmpty()?a.groups.getOrDefault(ui.filter,0L):a.parts.getOrDefault(ui.subFilter,0L)):a.thirds.getOrDefault(ui.thirdFilter,0L);
   ui.col.addView(ui.num(ui.label(ui.money(selected),23,ui.statsIncome?GREEN:SPENT_TEXT,true)));
   if(!ui.subFilter.isEmpty()){
    String crumb=ui.filter+" › "+Topics.groupLabel(ui.subFilter)+(ui.thirdFilter.isEmpty()?"":" › "+Topics.groupLabel(ui.thirdFilter));
    ui.col.addView(ui.chip(crumb+" ×",v->{if(ui.thirdFilter.isEmpty())ui.subFilter="";else ui.thirdFilter="";ui.limit=40;ui.draw();}));
   }
   if(a.parts.size()>1||!a.parts.containsKey(Topics.NONE)&&!a.parts.isEmpty()){
    ui.space(ui.col,10);ui.col.addView(ui.label("细分构成",14,SUB,true));
    ui.topics.breakdown(ui.col,a.parts,ui.subFilter,k->{ui.subFilter=k.equals(ui.subFilter)?"":k;ui.thirdFilter="";ui.limit=40;ui.draw();});
   }
   if(!a.thirds.isEmpty()&&(a.thirds.size()>1||!a.thirds.containsKey(Topics.NONE))){
    ui.space(ui.col,8);ui.col.addView(ui.label(Topics.groupLabel(ui.subFilter)+" · 细分构成",14,SUB,true));
    ui.topics.breakdown(ui.col,a.thirds,ui.thirdFilter,k->{ui.thirdFilter=k.equals(ui.thirdFilter)?"":k;ui.limit=40;ui.draw();});
   }
   ui.space(ui.col,10);return;
  }
  LinearLayout bars=ui.layout(false);bars.setBackground(ui.cardBg(22));bars.setPadding(ui.dp(12),ui.dp(12),ui.dp(12),ui.dp(12));ui.elevate(bars,1.5f);
  long previous=previousTotal(a),totalNow=ui.statsIncome?a.earn:a.gross;
  LinearLayout totals=ui.layout(true);
  for(int i=0;i<2;i++){
   final boolean income=i==1;boolean on=ui.statsIncome==income;int color=income?GREEN:SPENT_TEXT;
   if(income)ui.space(totals,8);
   LinearLayout item=ui.layout(false);item.setPadding(ui.dp(12),ui.dp(10),ui.dp(12),ui.dp(8));
   item.setBackground(on?ui.strokeBox(income?MINT:SPENT_BG,color,1,15):ui.box(SUBTLE,15));
   item.setSelected(on);
   LinearLayout heading=ui.layout(true);
   TextView title=ui.amountLabel(income?"总收入":"总支出",13,on?color:SUB);
   heading.addView(title,new LinearLayout.LayoutParams(0,ui.dp(24),1));
   if(on&&previous>0){
    boolean up=totalNow>previous,flat=totalNow==previous,good=income==up;
    String delta=(flat?"":up?"↑":"↓")+String.format(Locale.US,"%.1f%%",Math.abs(totalNow/(double)previous-1)*100);
    TextView trend=ui.amountLabel(delta,11,flat?SUB:good?GREEN:SPENT_TEXT);
    trend.setContentDescription((ui.period==DAILY?"较昨日":ui.period==MONTHLY?"较上月":"较去年")+delta);
    trend.setGravity(Gravity.CENTER);trend.setBackground(ui.box(flat?SUBTLE:good?MINT:SPENT_BG,11));
    heading.addView(trend,new LinearLayout.LayoutParams(0,ui.dp(22),1.23f));
   }
   heading.setOnClickListener(v->item.performClick());item.addView(heading);
   item.addView(ui.amountLabel(ui.money(income?a.earn:a.gross),21,on?color:INK),ui.size(-1,ui.dp(34)));
   item.setOnClickListener(v->{ui.statsIncome=income;ui.home(1);});ui.pressable(item);ui.fill(totals,item);
  }
  bars.addView(totals);
  String line="结余 "+ui.money(a.earn-a.cost)+(a.refund>0?"    退款 "+ui.money(a.refund):"");
  LinearLayout balance=ui.layout(true);balance.addView(ui.amountLabel(line,14,INK),new LinearLayout.LayoutParams(0,ui.dp(30),1));
  TextView average=ui.amountLabel((ui.period==YEARLY?"月均 ":"日均 ")+ui.money(Math.round(totalNow/(double)averageUnits())),13,SUB);
  average.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
  balance.addView(average,new LinearLayout.LayoutParams(0,ui.dp(30),.86f));
  ui.spendingOptions(balance,a);bars.addView(balance);
  ui.space(bars,12);bars.addView(ui.label(kind+"趋势 · "+(ui.period==DAILY?"按小时":ui.period==YEARLY?"按月":"按日"),13,SUB,true));
  if(a.groups.isEmpty()){
   ui.space(bars,14);bars.addView(ui.label(!ui.statsIncome&&!a.include&&a.eligible>0?"本期支出均为可报销项目":"这段时间还没有"+kind+"记录",14,MUTED,false));
  }else{
   Plot plot=new Plot(a,false);
   bars.addView(plot.info,ui.size(-1,ui.dp(42)));
   bars.addView(plot,ui.size(-1,ui.dp(128)));
   if(a.unknownTime>0)bars.addView(ui.label("未标时间 "+ui.money(a.unknownTime)+"，已计入总额",12,MUTED,false));
  }
  ui.col.addView(bars);
  if(a.groups.isEmpty())return;
  ui.col.addView(ui.txtHeader(kind+"构成"));
  LinearLayout card=ui.layout(false);card.setPadding(ui.pad,ui.dp(18),ui.pad,ui.dp(10));card.setBackground(ui.cardBg(22));ui.elevate(card,1.5f);ui.col.addView(card);
  FrameLayout ring=new FrameLayout(ui);ring.addView(new Plot(a,true));TextView total=ui.num(ui.label(kind+"\n"+ui.money(ui.statsIncome?a.earn:a.gross),16,INK,true));total.setGravity(Gravity.CENTER);total.setLineSpacing(ui.dp(3),1f);
  total.setAutoSizeTextTypeUniformWithConfiguration(8,16,1,1);
  ring.addView(total,new FrameLayout.LayoutParams(ui.dp(108),ui.dp(66),Gravity.CENTER));card.addView(ring,ui.size(-1,ui.dp(170)));
  ui.space(card,12);long positive=0;for(long n:a.groups.values())positive+=Math.max(0,n);
  for(int i=0;i<a.keys.size();i++){
   if(i>0){View div=new View(ui);div.setBackgroundColor(SUBTLE);LinearLayout.LayoutParams dlp=ui.size(-1,Math.max(1,ui.dp(1)));dlp.leftMargin=ui.dp(38);card.addView(div,dlp);}
   String k=a.keys.get(i);long n=a.groups.get(k);LinearLayout row=ui.layout(true);
   row.setPadding(ui.dp(4),0,ui.dp(4),0);row.setBackground(ui.pressFillBg(0x00000000,0x140d6b5d,12));
   Icons.CatIcon ic=new Icons.CatIcon(ui,k,ui.catColor(k));row.addView(ic,ui.size(ui.dp(30),ui.dp(30)));
   TextView name=ui.label(k,15,INK,true);name.setPadding(ui.dp(10),0,ui.dp(6),0);ui.fit(name);ui.fill(row,name);
   TextView pct=ui.num(ui.label(n>0?String.format(Locale.US,"%.1f%%",100.0*n/positive):"退回",12,MUTED,false));pct.setPadding(0,0,ui.dp(10),0);row.addView(pct);
   row.addView(ui.num(ui.label(ui.money(n)+" ›",15,GREEN,true)));
   row.setOnClickListener(v->{ui.filter=k;ui.subFilter=ui.thirdFilter="";ui.limit=40;ui.draw();});
   if(ui.period==MONTHLY)row.setOnLongClickListener(v->{ui.deleteCategory(k);return true;});
   ui.pressable(row);card.addView(row,ui.size(-1,ui.dp(50)));
  }
  ui.txt("点分类查看明细。"+(ui.period==MONTHLY?"长按分类可批量删除。":"")+"退款只计入结余，不计入收入或总支出。",12);
 }
 class Plot extends View{
  Report a;boolean circle;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);float progress=1f;ValueAnimator anim;
  int selectedBar=-1;
  TextView info;
  android.view.accessibility.AccessibilityNodeProvider a11yProvider;
  int barCount(){return ui.period==DAILY?24:ui.period==YEARLY?12:ui.month.getActualMaximum(Calendar.DATE);}
  Calendar targetFor(int index){
   Calendar target=(Calendar)ui.month.clone();
   if(ui.period==YEARLY)target.set(ui.month.get(Calendar.YEAR),index,1);
   if(ui.period==MONTHLY)target.set(Calendar.DATE,index+1);
   return target;
  }
  String barDateLabel(int index){
   Calendar target=targetFor(index);
   return ui.period==YEARLY?ui.fmt("yyyy年M月",target.getTime()):ui.period==MONTHLY?ui.fmt("M月d日",target.getTime()):index+" 时";
  }
  String barAmountLabel(int index){
   long val=a.days[index];
   String kind=ui.statsIncome?"收入":"支出";
   if(val==0)return "无"+kind;
   if(val<0)return "退款 "+ui.money(-val);
   return kind+" "+ui.money(val);
  }
  String barDescription(int index){
   String base=barDateLabel(index)+"，"+barAmountLabel(index)+(index==selectedBar?"，已选中":"");
   if(index==selectedBar&&ui.period!=DAILY)base+="，可查看明细";
   return base;
  }
  int defaultBar(){
   int n=barCount(),peak=0;long hi=Long.MIN_VALUE;
   for(int i=0;i<n;i++)if(a.days[i]>hi){hi=a.days[i];peak=i;}
   return hi>0?peak:0;
  }
  void drillTo(int index){
   if(ui.period==DAILY||index<0||index>=barCount())return;
   ui.month=targetFor(index);ui.period=ui.period==YEARLY?MONTHLY:DAILY;ui.home(1);
  }
  void selectBar(int index){
   int n=barCount();
   if(n<=0)return;
   selectedBar=Math.max(0,Math.min(n-1,index));
   String name=barDateLabel(selectedBar);
   long val=a.days[selectedBar];
   String moneyText=val<0?"退款 "+ui.money(-val):ui.money(val);
   info.setText(name+" · "+moneyText+(ui.period==DAILY?"":"      查看明细 ›"));
   info.setVisibility(VISIBLE);
   if(ui.period!=DAILY){
    info.setFocusable(true);info.setClickable(true);
    info.setContentDescription("查看"+name+"明细，"+barAmountLabel(selectedBar));
    info.setOnClickListener(v->drillTo(selectedBar));
   }else{
    info.setOnClickListener(null);
    info.setFocusable(false);info.setClickable(false);
    info.setContentDescription(name+"，"+barAmountLabel(selectedBar));
   }
   String desc=barDescription(selectedBar);
   setContentDescription(desc);
   announceForAccessibility(desc);
   invalidate();
  }
  @Override protected void onFocusChanged(boolean gainFocus,int direction,Rect previouslyFocusedRect){
   super.onFocusChanged(gainFocus,direction,previouslyFocusedRect);
   if(gainFocus&&!circle&&selectedBar<0)selectBar(defaultBar());
   invalidate();
  }
  @Override public boolean onKeyDown(int keyCode,KeyEvent event){
   if(circle)return super.onKeyDown(keyCode,event);
   int n=barCount();if(n<=0)return super.onKeyDown(keyCode,event);
   if(keyCode==KeyEvent.KEYCODE_DPAD_LEFT){
    selectBar(selectedBar<0?n-1:Math.max(0,selectedBar-1));return true;
   }
   if(keyCode==KeyEvent.KEYCODE_DPAD_RIGHT){
    selectBar(selectedBar<0?0:Math.min(n-1,selectedBar+1));return true;
   }
   if(keyCode==KeyEvent.KEYCODE_MOVE_HOME){selectBar(0);return true;}
   if(keyCode==KeyEvent.KEYCODE_MOVE_END){selectBar(n-1);return true;}
   if(keyCode==KeyEvent.KEYCODE_ENTER||keyCode==KeyEvent.KEYCODE_DPAD_CENTER||keyCode==KeyEvent.KEYCODE_SPACE){
    if(selectedBar<0)selectBar(defaultBar());
    else if(ui.period!=DAILY)drillTo(selectedBar);
    return true;
   }
   return super.onKeyDown(keyCode,event);
  }
  @Override public android.view.accessibility.AccessibilityNodeProvider getAccessibilityNodeProvider(){
   if(circle)return super.getAccessibilityNodeProvider();
   if(a11yProvider==null)a11yProvider=new android.view.accessibility.AccessibilityNodeProvider(){
    @Override public android.view.accessibility.AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualViewId){
     int n=barCount();
     if(virtualViewId==HOST_VIEW_ID){
      android.view.accessibility.AccessibilityNodeInfo host=android.view.accessibility.AccessibilityNodeInfo.obtain(Plot.this);
      onInitializeAccessibilityNodeInfo(host);
      host.setClassName(Plot.class.getName());
      host.setFocusable(true);host.setClickable(true);
      host.setContentDescription(selectedBar>=0?barDescription(selectedBar):(ui.tab==1&&ui.statsIncome?"收入":"支出")+"趋势柱状图");
      host.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
      host.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
      for(int i=0;i<n;i++)host.addChild(Plot.this,i);
      return host;
     }
     if(virtualViewId<0||virtualViewId>=n)return null;
     android.view.accessibility.AccessibilityNodeInfo node=android.view.accessibility.AccessibilityNodeInfo.obtain(Plot.this,virtualViewId);
     node.setPackageName(ui.getPackageName());
     node.setParent(Plot.this);
     node.setClassName(Button.class.getName());
     node.setFocusable(true);node.setClickable(true);node.setEnabled(true);node.setVisibleToUser(true);
     node.setSelected(virtualViewId==selectedBar);
     node.setContentDescription(barDescription(virtualViewId));
     node.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
     node.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);
     int w=Math.max(n,getWidth()),h=Math.max(1,getHeight());
     float step=(float)w/n;
     int left=Math.round(virtualViewId*step),right=Math.max(left+1,Math.round((virtualViewId+1)*step));
     Rect bounds=new Rect(left,0,right,h);
     node.setBoundsInParent(bounds);
     int[] loc=new int[2];getLocationOnScreen(loc);
     bounds.offset(loc[0],loc[1]);
     node.setBoundsInScreen(bounds);
     return node;
    }
    @Override public boolean performAction(int virtualViewId,int action,android.os.Bundle arguments){
     int n=barCount();if(n<=0)return false;
     if(virtualViewId==HOST_VIEW_ID){
      if(action==android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD){
       selectBar(selectedBar<0?0:Math.min(n-1,selectedBar+1));return true;
      }
      if(action==android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){
       selectBar(selectedBar<0?n-1:Math.max(0,selectedBar-1));return true;
      }
      return performAccessibilityAction(action,arguments);
     }
     if(virtualViewId<0||virtualViewId>=n)return false;
     if(action==android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK
       ||action==android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS){
      selectBar(virtualViewId);
      return true;
     }
     return false;
    }
   };
   return a11yProvider;
  }
  void enableSelection(){
   setFocusable(true);setClickable(true);
   info=ui.amountLabel("",14,GREEN);info.setVisibility(GONE);info.setGravity(Gravity.CENTER);
   info.setBackground(ui.pressFillBg(MINT,0x180d6b5d,12));
   GestureDetector taps=new GestureDetector(ui,new GestureDetector.SimpleOnGestureListener(){
    @Override public boolean onDown(MotionEvent e){return true;}
    @Override public boolean onSingleTapUp(MotionEvent e){
     if(getWidth()==0||e.getX()<0||e.getX()>=getWidth())return false;
     selectBar(Math.min(barCount()-1,(int)(e.getX()*barCount()/getWidth())));
     performClick();return true;
    }
   });
   setOnTouchListener((v,e)->taps.onTouchEvent(e));
  }
  Plot(Report x,boolean ring){
   super(ui);a=x;circle=ring;if(!ring)enableSelection();setContentDescription((ui.tab==1&&ui.statsIncome?"收入":"支出")+(ring?"分类占比":"趋势柱状图"));
   if(ui.animEnabled()){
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
     p.setColor(ui.catColor(k));
     if(drawSpan>gap)c.drawArc(rect,start,drawSpan-gap,false,p);
     start+=span;budget-=span;
    }
   }else{
    int n=barCount();float step=(float)w/n;
    long hi=0,lo=0;int peak=0;
    for(int i=0;i<n;i++){if(a.days[i]>hi){hi=a.days[i];peak=i;}lo=Math.min(lo,a.days[i]);}
    float topPad=ui.dp(30),botPad=ui.dp(20);
    float unit=(h-topPad-botPad)/(float)Math.max(1,hi-lo);float zero=topPad+hi*unit;
    p.setStyle(Paint.Style.FILL);p.setColor(LINE);p.setStrokeWidth(Math.max(1f,ui.dp(1)));
    c.drawLine(0,zero,w,zero,p);
    if(hi>0){p.setColor(SUBTLE);c.drawLine(0,topPad+(zero-topPad)*0.5f,w,topPad+(zero-topPad)*0.5f,p);}
    p.setTextSize(ui.dp(11));p.setTextAlign(Paint.Align.CENTER);
    for(int i=0;i<n;i++){
     float x=(i+.5f)*step,y=zero-a.days[i]*unit*progress;
     boolean focus=i==(selectedBar<0?peak:selectedBar);
     if(i==selectedBar){
      p.setColor(ui.statsIncome?MINT:SPENT_BG);
      c.drawRoundRect(x-step*.49f,topPad,x+step*.49f,zero,ui.dp(3),ui.dp(3),p);
      p.setColor(ui.statsIncome?GREEN:SPENT);c.drawCircle(x,zero,ui.dp(2),p);
     }
     p.setColor(ui.statsIncome?(focus?GREEN:Icons.blend(GREEN,WHITE,0.56f)):(focus?SPENT:0xfff3bba3));
     if(a.days[i]!=0){
      float barTop=Math.min(y,zero),barBot=Math.max(y,zero);
      if(barBot-barTop<ui.dp(3)&&progress>0.2f)barTop=barBot-ui.dp(3);
      c.drawRoundRect(x-step*.34f,barTop,x+step*.34f,barBot,ui.dp(3),ui.dp(3),p);
     }
     if(i==0||i==n-1||(ui.period==DAILY?i%6==0:ui.period==YEARLY?(i+1)%3==0:(i+1)%7==0&&i<n-4)){p.setColor(MUTED);c.drawText(""+(ui.period==DAILY?i:i+1),Math.max(ui.dp(8),Math.min(w-ui.dp(8),x)),h-ui.dp(3),p);}
    }
    if(hi>0&&selectedBar<0){
     String s=axis(peak)+" "+ui.money(hi);
     p.setTextSize(ui.dp(11));p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
     float tw=p.measureText(s),pw=tw+ui.dp(16),ph=ui.dp(22);
     float cx=Math.max(pw/2f,Math.min(w-pw/2f,step*(peak+.5f)));
     p.setColor(ui.statsIncome?MINT:SPENT_BG);c.drawRoundRect(cx-pw/2f,ui.dp(2),cx+pw/2f,ui.dp(2)+ph,ph/2f,ph/2f,p);
     p.setColor(ui.statsIncome?GREEN:SPENT_TEXT);c.drawText(s,cx,ui.dp(2)+ph*0.72f,p);
     p.setTypeface(Typeface.DEFAULT);
    }
   }
  }
 }
}
