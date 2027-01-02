package cn.qingjian.book;

import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import org.json.*;
import static cn.qingjian.book.Screen.*;

final class SearchPanel {
 static final String HISTORY="recentSearches";
 static boolean matches(Entry e,String term){
  if(term.isEmpty())return true;
  String text=e.merchant+" "+e.category+" "+e.channel+" "+e.note+" "+e.project+" "+e.kind+" "+e.date;
  String key=term.toLowerCase(Locale.ROOT);
  if(text.toLowerCase(Locale.ROOT).contains(key))return true;
  if(key.contains("·")&&Topics.display(e.category).toLowerCase(Locale.ROOT).contains(key))return true;
  String number=key.replace("¥","").replace("￥","").replace(",","");
  if(!number.isEmpty()&&!Character.isDigit(number.charAt(0))&&number.charAt(0)!='.')return false;
  long fraction=e.cents%100;
  if(!number.isEmpty()&&(e.cents/100+"."+(fraction<10?"0":"")+fraction).contains(number))return true;
  String date=key.replace('年','-').replace('月','-').replace("日","").replace('/','-');
  if(date.isEmpty()||date.charAt(0)<'0'||date.charAt(0)>'9')return false;
  return e.date.replace("-","").contains(date.replace("-",""))||
    e.date.replace("-0","-").contains(date.replace("-0","-"));
 }
 static void open(Screen s){
  LinearLayout body=s.layout(false);body.setPadding(s.pad,0,s.pad,s.dp(4));
  Sheet panel=new Sheet(s,"搜索明细",null,body);
  boolean[] all={s.query.isEmpty()||s.allTime};
  LinearLayout tabs=s.layout(true);tabs.setBackground(s.box(WHITE,24));tabs.setPadding(s.dp(3),s.dp(3),s.dp(3),s.dp(3));
  TextView[] choices={s.chip("全部时间",null),s.chip("仅当月",null)};
  Runnable paint=()->{
   for(int i=0;i<2;i++){
    boolean active=(i==0)==all[0];
    TextView t=choices[i];t.setSelected(active);t.setTextColor(active?WHITE:SUB);
    t.setBackground(s.pressFillBg(active?GREEN:WHITE,0x200d6b5d,24));
   }
  };
  for(TextView t:choices){
   s.fill(tabs,t);s.pressable(t);
   t.setOnClickListener(v->{all[0]=t==choices[0];paint.run();});
  }
  paint.run();body.addView(tabs);s.space(body,12);
  EditText input=new EditText(s);
  input.setHint("商户、备注、分类、金额或日期");input.setText(s.query);input.setSingleLine();
  input.setTextSize(15);input.setTextColor(INK);input.setHintTextColor(MUTED);
  input.setBackground(s.strokeBox(WHITE,LINE,1,14));input.setPadding(s.pad,s.dp(14),s.pad,s.dp(14));
  body.addView(input);
  List<String> recent=new ArrayList<>();
  try{
   JSONArray values=new JSONArray(s.db.prefs.getString(HISTORY,"[]"));
   for(int i=0;i<values.length();i++)recent.add(values.getString(i));
  }catch(JSONException ignored){}
  Runnable search=()->{
   String term=input.getText().toString().trim();
   if(term.isEmpty()){input.setError("请输入关键词");return;}
   recent.remove(term);recent.add(0,term);
   s.db.prefs.edit().putString(HISTORY,new JSONArray(recent.subList(0,Math.min(8,recent.size()))).toString()).apply();
   panel.dialog.dismiss();s.query=term;s.allTime=all[0];s.flow="all";s.filter="";s.limit=40;
   s.selecting=false;s.selected.clear();s.draw();
  };
  if(!recent.isEmpty()){
   LinearLayout history=s.layout(false),header=s.layout(true);s.space(history,14);
   s.fill(header,s.label("最近搜索",13,MUTED,true));
   header.addView(s.chip("清空记录",v->{
    recent.clear();s.db.prefs.edit().remove(HISTORY).apply();history.setVisibility(View.GONE);
   }));
   history.addView(header);s.space(history,8);
   HorizontalScrollView sc=new HorizontalScrollView(s);sc.setHorizontalScrollBarEnabled(false);
   LinearLayout row=s.layout(true);
   for(String term:recent){
    TextView chip=s.pillBtn(term,v->{input.setText(term);search.run();});
    s.fit(chip);chip.setMaxWidth(s.dp(160));row.addView(chip);s.space(row,7);
   }
   sc.addView(row);history.addView(sc);body.addView(history);
  }
  panel.action("取消",false,null);
  panel.button("搜索",true).setOnClickListener(v->search.run());
  input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
  input.setOnEditorActionListener((v,id,e)->{if(id!=EditorInfo.IME_ACTION_SEARCH)return false;search.run();return true;});
  panel.dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  input.setSelection(input.length());input.requestFocus();panel.dialog.show();
 }
 static void summary(Screen s,Report a){
  LinearLayout box=s.layout(false),line=s.layout(true);
  box.setBackground(s.cardBg(18));box.setPadding(s.dp(12),s.dp(6),s.dp(8),s.dp(14));
  TextView term=s.label(s.query,16,INK,true);s.fit(term);s.fill(line,term);
  term.setMinHeight(s.dp(44));term.setGravity(Gravity.CENTER_VERTICAL);
  term.setBackground(s.pressFillBg(0,0x180d6b5d,12));
  term.setContentDescription("修改关键词，"+s.query);term.setOnClickListener(v->open(s));s.pressable(term);
  line.addView(s.chip("清除 ×",v->s.home(0)));s.spendingOptions(line,a);box.addView(line);
  box.addView(s.num(s.label((s.allTime?"全部时间":"仅当月")+" · 命中 "+a.hits+" 笔",13,MUTED,false)));
  s.space(box,5);
  LinearLayout totals=s.layout(true);
  for(int i=0;i<2;i++){
   boolean income=i==1;
   if(income)s.space(totals,8);
   int color=income?GREEN:SPENT_TEXT;
   LinearLayout tile=s.layout(false);tile.setPadding(s.dp(12),s.dp(10),s.dp(12),s.dp(8));
   tile.setBackground(s.box(income?MINT:SPENT_BG,14));
   tile.addView(s.label(income?"收入":"支出",12,color,true));
   tile.addView(s.amountLabel(s.money(income?a.earn:a.gross),20,color),s.size(-1,s.dp(31)));
   s.fill(totals,tile);
  }
  box.addView(totals);
  s.col.addView(box);s.space(s.col,12);
  if(a.hits==0)s.txt("没有匹配的记录，换个关键词试试",14);
 }
}
