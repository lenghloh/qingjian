package cn.qingjian.book;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import static cn.qingjian.book.Screen.*;

final class CalendarPanel {
 final Screen ui;
 CalendarPanel(Screen ui){this.ui=ui;}

 void changeMonth(int step){
  ui.month.set(Calendar.DAY_OF_MONTH,1);ui.month.add(Calendar.MONTH,step);
  if(ui.ym().equals(ui.fmt("yyyy-MM",new Date())))ui.month=Calendar.getInstance();
  ui.changeDateOnTab();
 }
 void calendarView(Report report){
  DayBook book=report.calendar;
  String today=ui.fmt("yyyy-MM-dd",new Date()),prefix=ui.ym()+"-";
  LinearLayout card=ui.layout(false);card.setBackground(ui.cardBg(22));card.setPadding(ui.dp(8),ui.dp(6),ui.dp(8),ui.dp(12));ui.elevate(card,1.5f);
  LinearLayout tools=ui.layout(true);
  for(int step:new int[]{-1,1}){
   TextView arrow=ui.label(step<0?"‹":"›",24,GREEN,true);arrow.setGravity(Gravity.CENTER);
   arrow.setBackground(ui.pressFillBg(0x00000000,0x180d6b5d,12));
   arrow.setContentDescription(step<0?"上个月":"下个月");arrow.setOnClickListener(v->changeMonth(step));ui.pressable(arrow);
   tools.addView(arrow,ui.size(ui.dp(46),ui.dp(44)));
   if(step<0){
    LinearLayout key=ui.layout(true);key.setGravity(Gravity.CENTER);
    key.addView(ui.marker(SPENT),ui.size(ui.dp(7),ui.dp(7)));ui.space(key,5);key.addView(ui.label("支出",12,SUB,false));ui.space(key,18);
    key.addView(ui.marker(GREEN),ui.size(ui.dp(7),ui.dp(7)));ui.space(key,5);key.addView(ui.label("收入",12,SUB,false));ui.fill(tools,key);
   }
  }
  card.addView(tools);
  LinearLayout week=ui.layout(true);card.addView(week);
  for(String w:new String[]{"一","二","三","四","五","六","日"}){
   TextView t=ui.label(w,12,MUTED,true);t.setGravity(Gravity.CENTER);ui.fill(week,t);
  }
  ui.space(card,6);
  int slots=((book.offset+book.length+6)/7)*7;
  for(int i=0;i<slots;i++){
   if(i%7==0){week=ui.layout(true);card.addView(week);}
   final int d=i-book.offset+1;
   if(d<1||d>book.length){ui.fill(week,new View(ui));continue;}
   String date=prefix+(d<10?"0":"")+d;
   boolean selected=d==book.selected,now=today.equals(date);
   LinearLayout cell=ui.layout(false);cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setMinimumHeight(ui.dp(50));
   cell.setBackground(ui.pressFillBg(0x00000000,0x140d6b5d,13));
   // 日期方框：固定大小、正好包住数字并整体居中，圆点标记在方框下方
   FrameLayout badge=new FrameLayout(ui);badge.setEnabled(false);
   if(selected)badge.setBackground(ui.pressFillBg(GREEN,0x30ffffff,12));
   else if(now)badge.setBackground(ui.ripple(ui.strokeBox(MINT,GREEN,1.2f,12),0x200d6b5d,12));
   TextView dayNum=ui.num(ui.label(""+d,15,selected?WHITE:now?GREEN:INK,selected||now));dayNum.setGravity(Gravity.CENTER);
   badge.addView(dayNum,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
   cell.addView(badge,ui.size(ui.dp(44),ui.dp(30)));
   ui.space(cell,4);
   LinearLayout marks=ui.layout(true);marks.setGravity(Gravity.CENTER);
   if(book.spent[d])marks.addView(ui.marker(selected?0xffffbd87:SPENT),ui.size(ui.dp(5),ui.dp(5)));
   if(book.income[d]>0){
    if(book.spent[d])ui.space(marks,3);
    marks.addView(ui.marker(selected?LIME:GREEN),ui.size(ui.dp(5),ui.dp(5)));
   }
   if(book.count[d]>0&&marks.getChildCount()==0)marks.addView(ui.marker(selected?WHITE:MUTED),ui.size(ui.dp(5),ui.dp(5)));
   cell.addView(marks,ui.size(-1,ui.dp(5)));
   cell.setSelected(selected);cell.setContentDescription(date+(now?" 今天":"")+"，"+book.count[d]+" 笔，净支出 "+ui.money(book.net[d])+"，收入 "+ui.money(book.income[d]));
   cell.setOnClickListener(v->{if(!selected){ui.clearSelection();ui.month.set(Calendar.DAY_OF_MONTH,d);ui.limit=40;ui.draw();}});ui.pressable(cell);
   ui.fill(week,cell);
  }
  ui.col.addView(card);ui.space(ui.col,16);
  int d=book.selected;
  LinearLayout title=ui.layout(true);ui.fill(title,ui.label(ui.fmt("M月d日 · E",ui.month.getTime()),17,INK,true));
  title.addView(ui.num(ui.label(book.count[d]+" 笔",13,MUTED,false)));ui.spendingOptions(title,report);ui.col.addView(title);ui.space(ui.col,10);
  LinearLayout totals=ui.layout(true);
  for(int i=0;i<2;i++){
   LinearLayout tile=ui.layout(false);tile.setPadding(ui.dp(14),ui.dp(12),ui.dp(12),ui.dp(12));
   tile.setBackground(ui.strokeBox(i==0?SPENT_BG:MINT,i==0?Icons.blend(SPENT_TEXT,SPENT_BG,.84f):MINT_DEEP,1f,16));
   tile.addView(ui.label(i==0?"净支出":"收入",12,i==0?SPENT_TEXT:GREEN,true));ui.space(tile,4);
   TextView amount=ui.num(ui.label(ui.money(i==0?book.net[d]:book.income[d]),18,i==0?INK:GREEN,true));
   amount.setSingleLine();amount.setAutoSizeTextTypeUniformWithConfiguration(10,18,1,2);tile.addView(amount,ui.size(-1,ui.dp(25)));
   if(i==1)ui.space(totals,10);ui.fill(totals,tile);
  }
  ui.col.addView(totals);ui.space(ui.col,12);
  if(book.count[d]==0){
   LinearLayout emp=ui.layout(false);emp.setBackground(ui.cardBg(16));emp.setPadding(ui.dp(18),ui.dp(22),ui.dp(18),ui.dp(22));emp.setGravity(Gravity.CENTER_HORIZONTAL);
   emp.addView(ui.label("当天还没有账单，点底部「记一笔」即可补记",13,MUTED,false));
   ui.col.addView(emp);
  }
 }
}
