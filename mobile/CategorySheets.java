package cn.qingjian.book;

import android.app.Dialog;
import android.view.inputmethod.InputMethodManager;
import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import static cn.qingjian.book.Screen.*;

final class CategorySheets {
 final Screen ui;
 CategorySheets(Screen ui){this.ui=ui;}

 void categoryVisibility(String name,boolean income,boolean remove,Runnable after){
  Runnable change=()->{
   Set<String> hidden=new LinkedHashSet<>(ui.db.hidden(income));
   if(remove)hidden.add(name);else hidden.remove(name);
   ui.db.prefs.edit().putStringSet(LocalStore.removedKey(income),hidden).remove(LocalStore.aliasKey(name,income)).apply();
   after.run();
  };
  if(!remove){change.run();return;}
  Sheet.confirm(ui,"删除「"+name+"」？","历史账单和统计保留。可在『添加分类 → 已删除』中恢复。","删除",change);
 }
 void categoryForm(String current,boolean incomeDefault,Runnable after){
  boolean editing=current!=null;
  CheckBox allowRoles=editing&&!Topics.isCos(current)?new CheckBox(ui):null;
  String base=editing?current:"tag";
  String[] key={editing?ui.db.prefs.getString("categoryIcon."+current,""):""};
  int color=editing?ui.catColor(current):GREEN;
  // 基础分类的归属固定；新建或编辑自定义分类时可选择归属 支出/收入
  boolean baseFixed=false;
  if(editing){
   for(String[] row:Journal.categories)if(row[0].equals(current))baseFixed=true;
   for(String[] row:Journal.incomeCats)if(row[0].equals(current))baseFixed=true;
  }
  final boolean sideLocked=baseFixed;
  boolean[] side={incomeDefault};
  LinearLayout body=ui.layout(false);body.setPadding(ui.dp(20),ui.dp(8),ui.dp(20),ui.dp(4));body.setFocusableInTouchMode(true);
  LinearLayout selector=ui.layout(false);selector.setGravity(Gravity.CENTER);selector.setPadding(0,ui.dp(16),0,ui.dp(12));
  selector.setBackground(ui.pressFillBg(BG,0x190d6b5d,18));selector.setContentDescription("选择图标");
  Icons.CatIcon icon=new Icons.CatIcon(ui,base,color);icon.setArt(base,key[0],color);
  icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  selector.addView(icon,ui.size(ui.dp(66),ui.dp(66)));ui.space(selector,8);
  selector.addView(ui.label("选择图标  ›",14,GREEN,true));body.addView(selector);
  EditText input=new EditText(ui);
  selector.setOnClickListener(v->{
   ((InputMethodManager)ui.getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
   input.clearFocus();body.requestFocus();
   new IconChooser(ui,key[0],editing?current:input.getText().toString().trim(),chosen->{
    key[0]=chosen;icon.setArt(base,chosen,color);
   }).show();
  });ui.pressable(selector);
  ui.space(body,14);body.addView(ui.label("分类名称",14,SUB,true));ui.space(body,6);
  if(editing){
   input.setText(current);input.setSingleLine();input.setTextSize(16);input.setTextColor(INK);
   input.setBackground(ui.box(SUBTLE,12));input.setPadding(ui.pad,ui.dp(12),ui.pad,ui.dp(12));body.addView(input);
   LinearLayout subs=ui.layout(false);ui.topics.subRow(subs,current,true,null);body.addView(subs);
   if(allowRoles!=null){
    allowRoles.setText("启用角色子标签");allowRoles.setTextSize(14);allowRoles.setTextColor(INK);
    allowRoles.setButtonTintList(android.content.res.ColorStateList.valueOf(GREEN));
    allowRoles.setMinHeight(ui.dp(46));allowRoles.setChecked(Topics.supportsRole(ui.db,current));
    body.addView(allowRoles);
   }
   if(!key[0].isEmpty()){
    TextView reset=ui.chip("恢复默认图标",v->{key[0]="";icon.setArt(base,"",color);});
    ui.space(body,4);body.addView(reset);
   }
  }else{
   input.setHint(incomeDefault?"例如 兼职、稿费、奖学金":"例如 奶茶、假发、棚租");input.setSingleLine();input.setTextSize(16);input.setTextColor(INK);
   input.setHintTextColor(MUTED);input.setBackground(ui.strokeBox(BG,LINE,1,13));input.setPadding(ui.pad,ui.dp(13),ui.pad,ui.dp(13));body.addView(input);
  }
  if(editing&&!sideLocked){
   ui.space(body,10);body.addView(ui.label("归属分类",14,SUB,true));ui.space(body,6);
   LinearLayout sideRow=ui.layout(true);sideRow.setBackground(ui.cardBg(16));sideRow.setPadding(ui.dp(4),ui.dp(4),ui.dp(4),ui.dp(4));
   String[] sideNames={"支出","收入"};
   TextView[] opts=new TextView[2];
   for(int i=0;i<2;i++){
    boolean on=(i==1)==side[0];
    TextView t=ui.label(sideNames[i],14,on?WHITE:SUB,true);t.setGravity(Gravity.CENTER);t.setPadding(0,ui.dp(9),0,ui.dp(9));
    t.setBackground(on?ui.pressFillBg(GREEN,0x30ffffff,12):ui.pressFillBg(0x00000000,0x160d6b5d,12));
    final int idx=i;
    t.setOnClickListener(v->{side[0]=idx==1;for(int k=0;k<2;k++){boolean onK=(k==1)==side[0];opts[k].setTextColor(onK?WHITE:SUB);opts[k].setBackground(onK?ui.pressFillBg(GREEN,0x30ffffff,12):ui.pressFillBg(0x00000000,0x160d6b5d,12));}});
    ui.pressable(t);
    opts[i]=t;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=ui.dp(4);sideRow.addView(t,lp);
   }
   body.addView(sideRow);
  }
  ScrollView scroll=new ScrollView(ui);scroll.addView(body);
  Sheet panel=new Sheet(ui,editing?"编辑分类":"添加"+(incomeDefault?"收入":"支出")+"分类",null,scroll);
  Dialog dialog=panel.dialog;
  if(!editing){
   int count=ui.categories(incomeDefault).list(incomeDefault,true).length;
   if(count>0){
    TextView hidden=ui.chip("已删除（"+count+"）",v->manageCategories(true,0,incomeDefault,()->{
     ui.draw();int n=ui.categories(incomeDefault).list(incomeDefault,true).length;
     ((TextView)v).setText("已删除（"+n+"）");v.setVisibility(n==0?View.GONE:View.VISIBLE);
    }));
    panel.header.addView(hidden,panel.header.getChildCount()-1);
   }
  }
  dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  if(editing){
   TextView del=panel.button("删除分类",false);
   del.setOnClickListener(v->categoryVisibility(current,incomeDefault,true,()->{dialog.dismiss();after.run();}));
  }
  TextView save=panel.button("保存",true);dialog.show();
  save.setOnClickListener(v->{
   String name=input.getText().toString().trim();
   SharedPreferences.Editor edit=ui.db.prefs.edit();
   if(!editing||!name.equals(current)){
    Categories cats=ui.categories(side[0]);String error=cats.error(name,side[0]);
    if(error!=null){
     // 错误提示只停留几秒，随后自动消失
     input.setError(error);input.requestFocus();
     input.postDelayed(()->{if(!ui.isDestroyed())input.setError(null);},2600);
     return;
    }
    // 只进入所选侧的自定义列表，不影响另一侧；被删除过的同名分类会自动恢复
    boolean restoring=cats.removed.contains(name);
    if(editing){
     Set<String> hidden=new LinkedHashSet<>(ui.db.hidden(incomeDefault));hidden.add(current);
     edit.putStringSet(LocalStore.removedKey(incomeDefault),hidden);
     if(side[0]==incomeDefault)cats.removed.add(current);
     Topics.copyTree(ui.db,current,name);
     if(!Arrays.asList(ui.visibleCats(!incomeDefault)).contains(current))edit.remove(Topics.roleKey(current));
     if(side[0]==incomeDefault){
      ArrayList<String> order=new ArrayList<>(Arrays.asList(ui.visibleCats(incomeDefault)));
      int index=order.indexOf(current);
      if(index>=0){order.set(index,name);ui.putOrder(edit,incomeDefault,order);}
     }
    }
    ui.placeCustom(name,side[0]);
    cats.removed.remove(name);edit.putStringSet(LocalStore.removedKey(side[0]),cats.removed);
    if(restoring)ui.say("已恢复分类 "+name);
   }else if(!sideLocked&&side[0]!=incomeDefault){
    Categories target=ui.categories(side[0]);
    String error=target.error(current,side[0]);
    if(error!=null){input.setError(error);return;}
    ui.moveCustomSide(current,side[0]);
    target.removed.remove(current);
    edit.putStringSet(LocalStore.removedKey(side[0]),target.removed);
   }
   if(editing&&!Topics.isCos(name)){
    if(Topics.isCos(current)||(allowRoles!=null&&allowRoles.isChecked()))edit.putBoolean(Topics.roleKey(name),true);
    else edit.remove(Topics.roleKey(name));
   }
   if(key[0].isEmpty())edit.remove("categoryIcon."+name);else edit.putString("categoryIcon."+name,key[0]);
   LocalStore.categoryAlias(edit,current,name,incomeDefault,side[0]);
   edit.apply();dialog.dismiss();after.run();
  });
 }
 void manageCategories(boolean archived){manageCategories(archived,0);}
 void manageCategories(boolean archived,int firstRow){manageCategories(archived,firstRow,ui.incomeSide(),null);}
 void manageCategories(boolean archived,int firstRow,boolean income,Runnable back){
  Categories cats=ui.categories(income);
  String[] values=archived?cats.list(income,true):ui.allCats();
  ListView list=new ListView(ui);list.setDivider(null);list.setPadding(ui.dp(14),ui.dp(6),ui.dp(14),ui.dp(4));
  Sheet panel=new Sheet(ui,archived?"已删除的"+(income?"收入":"支出")+"分类":ui.addType+"分类",null,list);
  Dialog dialog=panel.dialog;
  if(!archived)panel.action("添加分类",true,()->categoryForm(null,income,()->{ui.draw();manageCategories(false);}));
  else panel.action("返回",false,()->{if(back==null)manageCategories(false);});
  if(!archived){
   LinearLayout head=ui.layout(true);
   head.addView(ui.chip("调整顺序",v->{dialog.dismiss();reorderCategories();}));
   ui.space(head,6);
   if(cats.list(income,true).length>0)head.addView(ui.chip("已删除",v->{dialog.dismiss();manageCategories(true);}));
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
     row=ui.layout(true);row.setPadding(ui.dp(4),ui.dp(8),ui.dp(2),ui.dp(8));
     row.addView(new Icons.CatIcon(ui,name,ui.catColor(name)),ui.size(ui.dp(40),ui.dp(40)));
     TextView title=ui.label("",15,INK,true);title.setPadding(ui.dp(12),0,ui.dp(5),0);ui.fill(row,title);
     TextView action=ui.chip(archived?"恢复":"删除",null);
     if(!archived){action.setBackground(ui.pressFillBg(SPENT_BG,0x20c34a3a,18));action.setTextColor(SPENT_TEXT);}
     row.addView(action);
    }else row=(LinearLayout)recycled;
    ((Icons.CatIcon)row.getChildAt(0)).setCat(name,ui.catColor(name));
    ((TextView)row.getChildAt(1)).setText(name);
    Runnable refresh=()->{
     int first=list.getFirstVisiblePosition();dialog.dismiss();if(back!=null){back.run();return;}ui.draw();
     manageCategories(archived&&ui.categories(income).list(income,true).length>0,first);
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
  ArrayList<String> order=new ArrayList<>(Arrays.asList(ui.allCats()));
  if(order.isEmpty()){ui.say("请先添加或恢复一个分类");manageCategories(false);return;}
  ListView list=new ListView(ui);list.setDivider(null);list.setPadding(ui.dp(14),ui.dp(6),ui.dp(14),ui.dp(4));
  Sheet panel=new Sheet(ui,"调整分类顺序",null,list);
  panel.action("完成",true,null);Dialog d=panel.dialog;
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return order.size();}
   public String getItem(int pos){return order.get(pos);}
   public long getItemId(int pos){return pos;}
   void move(String name,int step){
    int from=order.indexOf(name),to=from+step;
    if(!CategoryOrder.move(order,from,to))return;
    ui.saveOrder(order);notifyDataSetChanged();
    if(to<=list.getFirstVisiblePosition()||to>=list.getLastVisiblePosition())list.smoothScrollToPosition(to);
   }
   public View getView(int pos,View convert,ViewGroup parent){
    SortRow row=convert instanceof SortRow?(SortRow)convert:new SortRow();
    String name=getItem(pos);
    row.icon.setCat(name,ui.catColor(name));row.title.setText(name);
    row.up.setEnabled(pos>0);row.down.setEnabled(pos+1<getCount());
    row.up.setAlpha(row.up.isEnabled()?1f:0.3f);row.down.setAlpha(row.down.isEnabled()?1f:0.3f);
    row.up.setContentDescription("上移"+name);row.down.setContentDescription("下移"+name);
    row.up.setOnClickListener(v->move(name,-1));
    row.down.setOnClickListener(v->move(name,1));
    return row;
   }
  });
  d.setOnDismissListener(x->{
   if(!ui.isFinishing()&&!ui.isDestroyed()){ui.draw();manageCategories(false);}
  });
  d.show();
 }
 // 保留按钮的直接引用。间隔、图标或标题的布局变化不应影响按钮绑定。
 final class SortRow extends LinearLayout{
  final Icons.CatIcon icon;
  final TextView title,up,down;
  SortRow(){
   super(ui);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
   setPadding(ui.dp(4),ui.dp(7),ui.dp(2),ui.dp(7));
   icon=new Icons.CatIcon(ui,"待分类",ui.catColor("待分类"));addView(icon,ui.size(ui.dp(38),ui.dp(38)));
   title=ui.label("",14,INK,true);title.setPadding(ui.dp(12),0,ui.dp(5),0);ui.fill(this,title);
   up=ui.chip("▲",null);up.setTextSize(16);addView(up,ui.size(ui.dp(48),ui.dp(48)));
   ui.space(this,4);
   down=ui.chip("▼",null);down.setTextSize(16);addView(down,ui.size(ui.dp(48),ui.dp(48)));
  }
 }
 void pickCategory(String current,boolean income,final PickType pick){
  LinearLayout body=ui.layout(false);body.setPadding(ui.dp(16),ui.dp(6),ui.dp(16),ui.dp(4));
  final Dialog[] dlg=new Dialog[1];
  // 顶部支出/收入切换：点另一边会换成对应那套分类
  LinearLayout toggle=ui.layout(true);toggle.setBackground(ui.cardBg(16));toggle.setPadding(ui.dp(4),ui.dp(4),ui.dp(4),ui.dp(4));ui.elevate(toggle,1f);
  String[] sides={"支出","收入"};
  for(int i=0;i<2;i++){
   boolean on=(i==1)==income;
   TextView t=ui.label(sides[i],14,on?WHITE:SUB,true);t.setGravity(Gravity.CENTER);t.setPadding(0,ui.dp(9),0,ui.dp(9));
   t.setBackground(on?ui.pressFillBg(GREEN,0x30ffffff,12):ui.pressFillBg(0x00000000,0x160d6b5d,12));
   final boolean toIncome=i==1;
   t.setOnClickListener(v->{if(toIncome!=income){dlg[0].dismiss();pickCategory(current,toIncome,pick);}});ui.pressable(t);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=ui.dp(4);
   toggle.addView(t,lp);
  }
  body.addView(toggle);ui.space(body,12);
  LinearLayout grid=ui.layout(false);LinearLayout row=null;int n=0;
  final boolean inc=income;
  for(final String name:ui.visibleCats(income)){
   if(n%4==0){row=ui.layout(true);grid.addView(row);}
   LinearLayout cell=ui.layout(false);cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setPadding(ui.dp(2),ui.dp(7),ui.dp(2),ui.dp(7));
   boolean on=name.equals(current);
   cell.setBackground(ui.pressFillBg(on?MINT:Color.TRANSPARENT,0x180d6b5d,12));ui.pressable(cell);
   cell.addView(new Icons.CatIcon(ui,name,ui.catColor(name)),ui.size(ui.dp(30),ui.dp(30)));ui.space(cell,3);
   TextView t=ui.label(name,11,on?GREEN:INK,on);t.setGravity(Gravity.CENTER);t.setSingleLine();cell.addView(t);
   cell.setOnClickListener(v->{dlg[0].dismiss();pick.run(name,inc);});
   row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));n++;
  }
  if(n==0)grid.addView(ui.label("请先在「记一笔」添加或恢复分类",14,SUB,false));
  while(n%4!=0){row.addView(new View(ui),new LinearLayout.LayoutParams(0,-2,1));n++;}
  body.addView(grid);
  ScrollView sv=new ScrollView(ui);sv.addView(body);
  dlg[0]=new Sheet(ui,"选择分类",null,sv).dialog;
  dlg[0].show();
 }
}
