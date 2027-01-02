package cn.qingjian.book;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.Calendar;
import java.util.Locale;
import static cn.qingjian.book.Screen.*;

// A draft lives only in this sheet. Calendar and imported time are written on confirmation.
final class EntryTimeSheet {
 interface Result {void set(int hour,int minute);}
 final Screen a;
 final Dialog dialog;
 final Result result;
 final TextView wheelTab,inputTab,error,confirm;
 final LinearLayout manual;
 final FrameLayout rollers;
 final Wheel hours,minutes;
 final EditText hh,mm;
 final int row,side;
 boolean typing,setting;

 EntryTimeSheet(Screen screen,String time,Result onSave){
  a=screen;result=onSave;
  row=a.dp(48);
  side=a.getResources().getDisplayMetrics().heightPixels<a.dp(610)?1:2;
  Calendar now=Calendar.getInstance();
  int hour=now.get(Calendar.HOUR_OF_DAY),minute=now.get(Calendar.MINUTE);
  if(time!=null&&time.matches("([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?")){
   hour=Integer.parseInt(time.substring(0,2));minute=Integer.parseInt(time.substring(3,5));
  }
  hours=new Wheel(24,hour,"小时");minutes=new Wheel(60,minute,"分钟");
  dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  dialog.setCanceledOnTouchOutside(true);
  LinearLayout panel=a.layout(false);panel.setBackground(a.box(WHITE,26));
  panel.setPadding(a.dp(20),a.dp(12),a.dp(20),a.dp(18));
  LinearLayout head=a.layout(true);a.fill(head,a.label("交易时间",20,INK,true));
  TextView current=button("现在",GREEN,v->{
   Calendar n=Calendar.getInstance();
   int h=n.get(Calendar.HOUR_OF_DAY),m=n.get(Calendar.MINUTE);
   hours.select(h);minutes.select(m);
   if(typing)writeFields(h,m);
  });
  current.setBackground(a.pressFillBg(WHITE,0x200d6b5d,12));
  head.addView(current,a.size(a.dp(56),row));panel.addView(head);a.space(panel,8);
  LinearLayout tabs=a.layout(true);tabs.setPadding(a.dp(4),a.dp(4),a.dp(4),a.dp(4));
  tabs.setBackground(a.box(SUBTLE,17));
  wheelTab=button("滚动选择",GREEN,v->mode(false));
  inputTab=button("手动输入",SUB,v->mode(true));
  a.fill(tabs,wheelTab);a.fill(tabs,inputTab);panel.addView(tabs);
  a.space(panel,14);
  LinearLayout labels=a.layout(true);
  a.fill(labels,center("小时",13,SUB));a.space(labels,24);a.fill(labels,center("分钟",13,SUB));
  panel.addView(labels);a.space(panel,4);
  rollers=new FrameLayout(a);
  View strip=new View(a);strip.setBackground(a.box(MINT,15));
  rollers.addView(strip,new FrameLayout.LayoutParams(-1,row,Gravity.CENTER));
  LinearLayout pair=a.layout(true);
  int height=(2*side+1)*row;
  pair.addView(hours,new LinearLayout.LayoutParams(0,height,1));
  pair.addView(center(":",26,GREEN),a.size(a.dp(24),row));
  pair.addView(minutes,new LinearLayout.LayoutParams(0,height,1));
  rollers.addView(pair);panel.addView(rollers,a.size(-1,height));
  manual=a.layout(false);a.space(manual,6);
  LinearLayout digits=a.layout(true);hh=field("小时",23);mm=field("分钟",59);
  a.fill(digits,hh);digits.addView(center(":",30,INK),a.size(a.dp(24),a.dp(76)));a.fill(digits,mm);
  manual.addView(digits);a.space(manual,8);
  error=center("",13,SPENT);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
  manual.addView(error);panel.addView(manual);
  a.space(panel,14);
  LinearLayout actions=a.layout(true);
  TextView cancel=button("取消",SUB,v->dialog.dismiss());
  cancel.setBackground(a.pressFillBg(SUBTLE,0x200d6b5d,16));
  actions.addView(cancel,new LinearLayout.LayoutParams(0,a.dp(52),1));a.space(actions,10);
  confirm=button("确定",WHITE,v->save());
  confirm.setBackground(a.pressFillBg(GREEN,0x22ffffff,16));
  actions.addView(confirm,new LinearLayout.LayoutParams(0,a.dp(52),2));panel.addView(actions);
  hh.setOnEditorActionListener((v,id,e)->{focus(mm);return true;});
  mm.setOnEditorActionListener((v,id,e)->{save();return true;});
  mode(false);
  ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);
  scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);scroll.addView(panel);
  dialog.setContentView(scroll);
  Window w=dialog.getWindow();
  w.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
  w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(.34f);
  w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  WindowManager.LayoutParams lp=w.getAttributes();lp.y=a.dp(10);w.setAttributes(lp);
  w.setLayout(Math.min(a.dp(440),a.getResources().getDisplayMetrics().widthPixels-a.dp(20)),-2);
 }
 void show(){dialog.show();}
 TextView center(String title,int sp,int color){
  TextView t=a.num(a.label(title,sp,color,sp>=15));t.setGravity(Gravity.CENTER);return t;
 }
 TextView button(String title,int color,View.OnClickListener action){
  TextView t=center(title,15,color);t.setMinHeight(row);t.setOnClickListener(action);a.pressable(t);return t;
 }
 String two(int n){return String.format(Locale.US,"%02d",n);}
 void writeFields(int h,int m){
  setting=true;hh.setText(two(h));mm.setText(two(m));setting=false;validate();
 }
 void focus(EditText t){
  t.requestFocus();t.selectAll();
  t.post(()->{if(typing&&t.isFocused()&&dialog.isShowing())
   a.getSystemService(InputMethodManager.class).showSoftInput(t,InputMethodManager.SHOW_IMPLICIT);});
 }
 EditText field(String title,int max){
  EditText t=new EditText(a);
  t.setHighlightColor(AppTheme.adaptRipple(0x330d6b5d));t.setHintTextColor(Screen.MUTED);t.setContentDescription(title);t.setHint("00");t.setTextSize(36);t.setTextColor(INK);
  t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  t.setFontFeatureSettings("tnum");t.setGravity(Gravity.CENTER);t.setMinHeight(a.dp(76));
  t.setInputType(InputType.TYPE_CLASS_NUMBER);t.setSingleLine(true);t.setSelectAllOnFocus(true);
  t.setImeOptions(max==23?EditorInfo.IME_ACTION_NEXT:EditorInfo.IME_ACTION_DONE);
  t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});
  t.setOnFocusChangeListener((v,b)->{if(typing&&!setting)validate();});
  t.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){}
   public void afterTextChanged(Editable s){
    if(setting||!typing)return;
    validate();
    if(t==hh&&t.isFocused()&&s.length()==2&&number(t)>=0&&number(t)<=23)focus(mm);
   }
  });
  return t;
 }
 int number(EditText field){
  try{return Integer.parseInt(field.getText().toString());}catch(NumberFormatException e){return -1;}
 }
 void decorate(EditText t,boolean invalid){
  boolean focused=t.hasFocus();
  t.setBackground(a.strokeBox(focused?MINT:SUBTLE,invalid?SPENT:focused?GREEN:SUBTLE,1.5f,16));
  t.setTextColor(focused?GREEN_DARK:INK);
 }
 boolean validate(){
  int h=number(hh),m=number(mm);
  boolean badH=h<0||h>23,badM=m<0||m>59;
  decorate(hh,badH);decorate(mm,badM);
  boolean valid=!badH&&!badM;
  error.setText(valid?"24 小时制":badH?"小时请输入 00 至 23":"分钟请输入 00 至 59");
  error.setTextColor(valid?SUB:SPENT);
  confirm.setEnabled(valid);confirm.setAlpha(valid?1f:.48f);
  return valid;
 }
 void mode(boolean input){
  if(typing&&!input){
   if(!validate())return;
   hours.select(number(hh));minutes.select(number(mm));
   a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(hh.getWindowToken(),0);
  }
  typing=input;
  for(TextView t:new TextView[]{wheelTab,inputTab}){
   boolean selected=(t==inputTab)==input;
   t.setSelected(selected);t.setTextColor(selected?GREEN_DARK:SUB);
   t.setBackground(a.pressFillBg(selected?WHITE:Color.TRANSPARENT,0x160d6b5d,13));
   t.setEnabled(!selected);a.elevate(t,selected?1:0);
  }
  manual.setVisibility(input?View.VISIBLE:View.GONE);rollers.setVisibility(input?View.GONE:View.VISIBLE);
  if(input){writeFields(hours.value,minutes.value);focus(hh);}
  else{confirm.setEnabled(true);confirm.setAlpha(1f);}
 }
 void save(){
  if(typing&&!validate())return;
  result.set(typing?number(hh):hours.value,typing?number(mm):minutes.value);
  dialog.dismiss();
 }
 final class Wheel extends ListView {
  final int count;
  int value;
  Wheel(int count,int initial,String title){
   super(a);this.count=count;value=initial;
   setVerticalScrollBarEnabled(false);setDivider(null);setSelector(android.R.color.transparent);
   setContentDescription(title);setOverScrollMode(OVER_SCROLL_NEVER);
   setAdapter(new BaseAdapter(){
    public int getCount(){return count*101;}
    public Integer getItem(int p){return p%count;}
    public long getItemId(int p){return p;}
    public View getView(int p,View old,ViewGroup parent){
     TextView t=old==null?center("",24,INK):(TextView)old;
     t.setLayoutParams(new AbsListView.LayoutParams(-1,row));
     t.setText(two(p%count));t.setContentDescription((p%count)+(count==24?" 时":" 分"));return t;
    }
   });
   setOnItemClickListener((l,v,p,id)->select(p%count));
   setOnScrollListener(new OnScrollListener(){
    public void onScroll(AbsListView l,int first,int visible,int total){highlight();}
    public void onScrollStateChanged(AbsListView l,int state){
     if(state==SCROLL_STATE_IDLE&&getChildCount()>0){
      int top=getChildAt(0).getTop();
      int delta=top+Math.round(-top/(float)row)*row;
      if(delta!=0&&a.animEnabled())smoothScrollBy(delta,120);
      else if(delta!=0)select(value);
     }
    }
   });
   select(initial);
  }
  void select(int n){value=n;setSelectionFromTop(count*50+n-side,0);}
  @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
   super.onLayout(changed,left,top,right,bottom);
   highlight();
  }
  void highlight(){
   if(getChildCount()==0)return;
   int offset=Math.round(-getChildAt(0).getTop()/(float)row);
   value=(getFirstVisiblePosition()+side+offset)%count;
   for(int i=0;i<getChildCount();i++){
    TextView t=(TextView)getChildAt(i);
    float d=Math.abs(t.getTop()/(float)row-side);
    t.setTextColor(d<.5f?GREEN_DARK:SUB);
    t.setSelected(d<.5f);
    t.setAlpha(d<1.5f?1f:.55f);
    float scale=1.24f-.24f*Math.min(2,d);t.setScaleX(scale);t.setScaleY(scale);
   }
  }
  @Override public boolean dispatchTouchEvent(MotionEvent e){
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN)getParent().requestDisallowInterceptTouchEvent(true);
   return super.dispatchTouchEvent(e);
  }
 }
}
