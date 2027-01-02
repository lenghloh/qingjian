package cn.qingjian.book;

import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.qingjian.book.Screen.*;

final class Budget {
 static final String KEY="monthlyBudgetCents";
 static void set(Screen s,long cents){
  if(cents<=0)s.db.prefs.edit().remove(KEY).apply();
  else s.db.prefs.edit().putLong(KEY,cents).apply();
  s.draw();
 }
 static void edit(Screen s){
  long cents=s.db.prefs.getLong(KEY,0);
  EditText input=new EditText(s);input.setInputType(8194);input.setHint("每月预算金额（元）");
  input.setSingleLine();s.num(input);input.setTextSize(20);input.setTextColor(INK);input.setHintTextColor(MUTED);
  input.setBackground(s.box(WHITE,14));input.setPadding(s.pad,s.pad,s.pad,s.pad);
  if(cents>0)input.setText(String.format(Locale.US,"%.2f",cents/100.0));
  LinearLayout body=s.layout(false);body.setPadding(s.pad,s.dp(4),s.pad,s.dp(6));body.addView(input);
  Sheet panel=new Sheet(s,"月度预算","每月按净支出计算，退款会补回额度",body);
  if(cents>0)panel.action("关闭预算",false,()->set(s,0));
  else panel.action("取消",false,null);
  panel.button("保存",true).setOnClickListener(v->{
   String value=input.getText().toString().trim();
   if(!value.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Store.cents(value)<=0){
    input.setError("请输入大于零的金额，最多两位小数");return;
   }
   panel.dialog.dismiss();set(s,Store.cents(value));
  });
  input.selectAll();input.requestFocus();
  panel.dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  panel.dialog.show();
 }
 static void attach(Screen s,LinearLayout hero,long cost){
  long budget=s.db.prefs.getLong(KEY,0);if(budget<=0)return;
  long left=budget-cost;
  double ratio=Math.max(0,cost/(double)budget);
  int tint=ratio<=.8?LIME:ratio<=1?TODAY_SPEND:0xffffb1a7;
  Calendar today=Calendar.getInstance();
  int days=today.getActualMaximum(Calendar.DATE)-today.get(Calendar.DATE)+1;
  String pct=String.format(Locale.US,"%.0f%%",ratio*100);
  String detail=left>=0&&s.ym().equals(s.fmt("yyyy-MM",today.getTime()))?
   "日均可用 "+s.money(left/days)+" · "+pct:"已用 "+pct;
  LinearLayout bar=s.layout(false),row=s.layout(true);
  String balance=left<0?"已超预算 ":"预算剩 ";
  TextView remaining=s.amountLabel(balance+s.money(Math.abs(left)),13,tint);
  TextView usage=s.amountLabel(detail,12,WHITE);usage.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
  row.addView(remaining,new LinearLayout.LayoutParams(0,s.dp(26),1));
  s.space(row,5);row.addView(usage,new LinearLayout.LayoutParams(0,s.dp(26),1.15f));
  bar.addView(row);s.space(bar,4);
  LinearLayout track=s.layout(true);track.setBackground(s.box(0x35ffffff,4));track.setWeightSum(1f);
  if(ratio>0){
   View progress=new View(s);progress.setBackground(s.box(tint,4));
   track.addView(progress,new LinearLayout.LayoutParams(0,-1,(float)Math.min(1,ratio)));
  }
  bar.addView(track,s.size(-1,s.dp(5)));
  bar.setPadding(0,s.dp(10),0,s.dp(4));bar.setBackground(s.pressFillBg(0,0x22ffffff,10));
  bar.setOnClickListener(v->edit(s));s.pressable(bar);hero.addView(bar);
 }
}
