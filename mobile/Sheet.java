package cn.qingjian.book;

import android.app.Dialog;
import android.view.*;
import android.widget.*;
import static cn.qingjian.book.Screen.*;

// Keep the title and actions reachable when the keyboard reduces the available height.
final class Sheet {
 final Screen ui;
 final Dialog dialog;
 final LinearLayout actions,header;

 Sheet(Screen ui,String title,String subtitle,View content){
  this.ui=ui;
  LinearLayout root=ui.layout(false);
  dialog=ui.m().sheetDialog(root,true);
  header=ui.m().sheetHeader(null,title,subtitle,v->dialog.dismiss());root.addView(header);
  if(!(content instanceof ListView || content instanceof ScrollView)){
   ScrollView scroll=new ScrollView(ui);
   scroll.addView(content);
   content=scroll;
  }
  root.addView(content,new LinearLayout.LayoutParams(-1,-2,1));
  actions=ui.layout(true);
  actions.setPadding(ui.dp(16),ui.dp(12),ui.dp(16),ui.dp(16));
  root.addView(actions);
 }
 static TextView control(Screen ui,String title,boolean primary){
  boolean danger=title.startsWith("删除")||title.equals("取消配对")||title.equals("清空");
  TextView t=ui.amountLabel(title,15,danger?SPENT_TEXT:primary?WHITE:SUB);
  t.setGravity(Gravity.CENTER);
  t.setBackground(ui.pressFillBg(danger?SPENT_BG:primary?GREEN:SUBTLE,primary&&!danger?0x30ffffff:0x180d6b5d,14));
  ui.pressable(t);return t;
 }
 TextView button(String title,boolean primary){
  TextView t=control(ui,title,primary);
  if(actions.getChildCount()>0)ui.space(actions,10);
  actions.addView(t,new LinearLayout.LayoutParams(0,ui.dp(46),1));
  return t;
 }
 void action(String title,boolean primary,Runnable task){
  button(title,primary).setOnClickListener(v->{dialog.dismiss();if(task!=null)task.run();});
 }
 static Sheet message(Screen ui,String title,String text){
  TextView body=ui.num(ui.label(text,15,SUB,false));
  body.setPadding(ui.dp(18),ui.dp(8),ui.dp(18),ui.dp(12));
  body.setLineSpacing(ui.dp(3),1);
  return new Sheet(ui,title,null,body);
 }
 static void confirm(Screen ui,String title,String text,String ok,Runnable run){
  Sheet sheet=message(ui,title,text);
  sheet.action("取消",false,null);
  sheet.action(ok,true,run);
  sheet.dialog.show();
 }
}
