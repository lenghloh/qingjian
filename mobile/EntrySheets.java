package cn.qingjian.book;

import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import org.json.JSONObject;
import static cn.qingjian.book.Screen.*;

final class EntrySheets {
 final Screen ui;
 EntrySheets(Screen ui){this.ui=ui;}

 void batchEdit(){
  if(ui.selected.isEmpty()){ui.say("先勾选要修改的账单");return;}
  boolean[] income={ui.flow.equals("in")};
  String[] date={null},cat={null},project={null},role={null};
  LinearLayout body=ui.layout(false);body.setPadding(ui.dp(20),ui.dp(12),ui.dp(20),ui.dp(4));
  body.addView(ui.label("将对选中的 "+ui.selected.size()+" 笔账单做同样修改；留空或不点的项保持不变。",12,SUB,false));ui.space(body,10);
  // 备注
  LinearLayout nr=ui.layout(true);nr.setGravity(Gravity.CENTER_VERTICAL);
  nr.addView(ui.label("备注",14,SUB,true),ui.size(ui.dp(40),-2));
  EditText noteInput=new EditText(ui);noteInput.setHint("留空则不修改备注");noteInput.setSingleLine(true);noteInput.setTextSize(15);noteInput.setTextColor(INK);noteInput.setHintTextColor(Screen.MUTED);noteInput.setBackground(ui.box(WHITE,12));noteInput.setPadding(ui.dp(10),ui.dp(11),ui.dp(10),ui.dp(11));
  LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(0,-2,1);nlp.leftMargin=ui.dp(8);nr.addView(noteInput,nlp);
  body.addView(nr);ui.space(body,8);
  // 分类
  LinearLayout cr=ui.layout(true);cr.setGravity(Gravity.CENTER_VERTICAL);
  cr.addView(ui.label("分类",14,SUB,true),ui.size(ui.dp(40),-2));
  TextView catBtn=ui.label("不改  ▾",14,INK,true);
  catBtn.setBackground(ui.pressFillBg(WHITE,0x180d6b5d,12));ui.pressable(catBtn);catBtn.setPadding(ui.dp(10),0,ui.dp(10),0);catBtn.setGravity(Gravity.CENTER_VERTICAL);catBtn.setMinHeight(ui.dp(42));
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,ui.dp(42),1);clp.leftMargin=ui.dp(8);cr.addView(catBtn,clp);
  Screen.SelectionInfo selection=ui.selectionInfo();
  LinearLayout tags=ui.layout(false),roles=ui.layout(false);
  Runnable refreshRoles=()->{
   if(selection.roles||Topics.supportsRole(ui.db,cat[0]))ui.topics.batchRoles(roles,role[0],n->role[0]=n);
   else{roles.removeAllViews();role[0]=null;}
  };
  catBtn.setOnClickListener(v->ui.pickCategory("",income[0],(name,inc)->{
   cat[0]=name;income[0]=inc;refreshRoles.run();ui.topics.subRow(tags,name,false,n->cat[0]=n);
   catBtn.setText("  "+name+"  ▾");catBtn.setTextColor(GREEN);
  }));
  body.addView(cr);body.addView(tags);ui.space(body,8);
  // 日期
  LinearLayout dr=ui.layout(true);dr.setGravity(Gravity.CENTER_VERTICAL);
  dr.addView(ui.label("日期",14,SUB,true),ui.size(ui.dp(40),-2));
  TextView dateBtn=ui.label("不改  ▾",14,INK,true);
  ui.num(dateBtn);dateBtn.setBackground(ui.pressFillBg(WHITE,0x180d6b5d,12));ui.pressable(dateBtn);dateBtn.setPadding(ui.dp(10),0,ui.dp(10),0);dateBtn.setGravity(Gravity.CENTER_VERTICAL);dateBtn.setMinHeight(ui.dp(42));
  LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,ui.dp(42),1);dlp.leftMargin=ui.dp(8);dr.addView(dateBtn,dlp);
  Calendar common=selection.date;
  Calendar picked=common==null?Calendar.getInstance():common;
  LinearLayout topic=ui.layout(true);
  Runnable refreshEvent=()->ui.topics.chip(topic,project[0],date[0]==null?common:picked,true,n->project[0]=n);
  dateBtn.setOnClickListener(v->ui.chooseDate(picked,()->{
   date[0]=ui.fmt("yyyy-MM-dd",picked.getTime());
   dateBtn.setText("  "+date[0]+"  ▾");dateBtn.setTextColor(GREEN);
   refreshEvent.run();
  }));
  body.addView(dr);ui.space(body,8);
  refreshRoles.run();body.addView(roles);
  refreshEvent.run();body.addView(topic);
  ScrollView wrap=new ScrollView(ui);wrap.addView(body);
  Sheet panel=new Sheet(ui,"批量修改 "+ui.selected.size()+" 笔",null,wrap);
  Dialog d=panel.dialog;
  panel.action("取消",false,null);
  panel.button("应用",true).setOnClickListener(v->{
   String nt=noteInput.getText().toString().trim();
   if(nt.length()>512){noteInput.setError("备注请缩短至 512 字以内");return;}
   if(nt.isEmpty()&&date[0]==null&&cat[0]==null&&project[0]==null&&role[0]==null){ui.say("没有要修改的内容");return;}
   ui.hideSoft();d.dismiss();
   ui.applyBatchEdit(nt,date[0],cat[0],income[0],project[0],role[0]);
  });d.show();
 }
 View noteSuggestions(final PlanNote target,String cat,boolean incomeSide,final boolean onWhite){
  final ArrayList<String> notes=ui.frequentNotes(cat,incomeSide,10);
  target.bind(cat,incomeSide);
  if(notes.isEmpty()&&target.product.isEmpty())return null;
  HorizontalScrollView hs=new HorizontalScrollView(ui);
  hs.setHorizontalScrollBarEnabled(false);
  hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
  LinearLayout content=ui.layout(true);
  if(!target.product.isEmpty()){
   LinearLayout plans=ui.layout(true);content.addView(plans);target.render(plans);
   if(!notes.isEmpty())ui.space(content,8);
  }
  hs.addView(content,ui.size(-2,-2));
  if(notes.isEmpty())return hs;
  LinearLayout row=ui.layout(true);content.addView(row);
  row.setPadding(ui.dp(1),ui.dp(1),ui.dp(1),ui.dp(1));
  final ArrayList<TextView> pills=new ArrayList<>();
  final Runnable syncActive=()->{
   String cur=target.getText()==null?"":target.getText().toString().trim();
   for(int i=0;i<pills.size();i++){
    boolean on=notes.get(i).equals(cur);
    TextView tv=pills.get(i);
    tv.setTextColor(on?GREEN:SUB);
    tv.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL),on?Typeface.BOLD:Typeface.NORMAL);
    tv.setBackground(on?ui.pressFillBg(MINT,0x220d6b5d,99):(onWhite?ui.pressFillBg(SUBTLE,0x180d6b5d,99):ui.pressCardBg(99)));
   }
  };
  for(int i=0;i<notes.size();i++){
   if(i>0)ui.space(row,7);
   final String txt=notes.get(i);
   TextView pill=ui.label(txt,12,SUB,false);
   pill.setSingleLine(true);
   pill.setPadding(ui.dp(11),ui.dp(6),ui.dp(11),ui.dp(6));
   pill.setOnClickListener(v->{
    target.setText(txt);
    target.setSelection(txt.length());
    syncActive.run();
   });
   pill.setOnLongClickListener(v->{
    Sheet.confirm(ui,"不再推荐这条备注？",txt+" · 仅影响当前分类的推荐","不再推荐",()->{
     Set<String> hidden=new HashSet<>(ui.db.prefs.getStringSet("hiddenNotes",Collections.emptySet()));
     hidden.add(ui.noteKey(cat,incomeSide,txt));ui.db.prefs.edit().putStringSet("hiddenNotes",hidden).apply();
     int index=pills.indexOf(pill);if(index<0||pill.getParent()!=row)return;
     if(index>0)row.removeViewAt(row.indexOfChild(pill)-1);
     else if(pills.size()>1)row.removeViewAt(1);
     row.removeView(pill);pills.remove(index);notes.remove(index);
     if(pills.isEmpty()&&target.product.isEmpty())hs.setVisibility(View.GONE);
    });
    return true;
   });
   ui.pressable(pill);
   pills.add(pill);
   row.addView(pill);
  }
  TextWatcher watcher=new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){syncActive.run();}
   public void afterTextChanged(Editable s){}
  };
  hs.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
   public void onViewAttachedToWindow(View v){target.addTextChangedListener(watcher);syncActive.run();}
   public void onViewDetachedFromWindow(View v){target.removeTextChangedListener(watcher);}
  });
  syncActive.run();
  return hs;
 }
 void fillNoteSlot(FrameLayout slot,PlanNote target,String cat,boolean incomeSide,boolean onWhite,int topPadDp){
  slot.removeAllViews();
  View bar=noteSuggestions(target,cat,incomeSide,onWhite);
  if(bar==null){slot.setVisibility(View.GONE);return;}
  slot.setVisibility(View.VISIBLE);
  slot.setPadding(0,ui.dp(topPadDp),0,0);
  slot.addView(bar,new FrameLayout.LayoutParams(-1,-2));
 }
 void quickNote(Entry e){
  PlanNote input=new PlanNote(ui,e.category,e.note);
  input.setSingleLine(true);input.setTextSize(16);input.setTextColor(INK);input.setHintTextColor(Screen.MUTED);input.setBackground(ui.box(WHITE,12));input.setPadding(ui.pad,ui.dp(12),ui.pad,ui.dp(12));
  LinearLayout wrap=ui.layout(false);wrap.setPadding(ui.dp(20),ui.dp(8),ui.dp(20),ui.dp(2));wrap.addView(input,ui.size(-1,-2));
  View quickNotes=noteSuggestions(input,e.category,isIncomeKind(e.kind),true);
  if(quickNotes!=null){ui.space(wrap,8);wrap.addView(quickNotes,ui.size(-1,-2));}
  Sheet panel=new Sheet(ui,"修改备注",Topics.display(e.category)+" · "+ui.money(e.cents),wrap);
  panel.action("清空",false,()->ui.m().saveNote(e,""));
  panel.button("保存",true).setOnClickListener(v->{
   String next=input.value();
   if(next.length()>512){input.setError("备注请缩短至 512 字以内");return;}
   panel.dialog.dismiss();ui.m().saveNote(e,next);
  });
  panel.dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  input.requestFocus();input.setSelection(input.length());panel.dialog.show();
 }
 void quickCategory(Entry e){
  ui.pickCategory(e.cat(),e.income(),(name,income)->{
   try{ui.m().saveEdit(e,new JSONObject().put("category",name.equals(e.cat())?e.category:name).put("type",typeFor(name,income,e.kind)));}
   catch(Exception ex){ui.say("修改失败");}
  });
 }
 void editEntry(Entry e){
  LinearLayout body=ui.layout(false);body.setPadding(ui.dp(20),ui.dp(12),ui.dp(20),ui.dp(4));
  final String[] sel={e.category==null||e.category.isEmpty()?e.cat():e.category};
  JSONObject types=Topics.typesFor(ui.db,e.project);
  final String[] event={Topics.decodeEvent(types,e.project)},role={Topics.decodeRole(types,e.project)};
  final String[] selType={e.kind};
  Calendar day=ui.calendarFor(e.date);
  // 备注
  LinearLayout nr=ui.layout(true);nr.setGravity(Gravity.CENTER_VERTICAL);
  nr.addView(ui.label("备注",14,SUB,true),ui.size(ui.dp(40),-2));
  PlanNote note=new PlanNote(ui,e.category,e.note);note.setSingleLine(true);note.setTextSize(15);note.setTextColor(INK);note.setHintTextColor(Screen.MUTED);note.setBackground(ui.box(WHITE,12));note.setPadding(ui.dp(10),ui.dp(11),ui.dp(10),ui.dp(11));
  LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(0,-2,1);nlp.leftMargin=ui.dp(8);nr.addView(note,nlp);
  body.addView(nr);
  final FrameLayout noteSlot=new FrameLayout(ui);
  fillNoteSlot(noteSlot,note,sel[0],isIncomeKind(selType[0]),true,6);
  body.addView(noteSlot,ui.size(-1,-2));
  ui.space(body,8);
  // 金额
  LinearLayout ar=ui.layout(true);ar.setGravity(Gravity.CENTER_VERTICAL);
  ar.addView(ui.label("金额",14,SUB,true),ui.size(ui.dp(40),-2));
  EditText amt=new EditText(ui);amt.setText(String.format(Locale.US,"%.2f",e.cents/100.0));amt.setInputType(8194);ui.num(amt);amt.setTextSize(18);amt.setSingleLine();amt.setTextColor(INK);amt.setBackground(ui.box(WHITE,12));amt.setPadding(ui.dp(10),ui.dp(8),ui.dp(10),ui.dp(8));
  LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(0,-2,1);alp.leftMargin=ui.dp(8);ar.addView(amt,alp);
  body.addView(ar);ui.space(body,8);
  // 分类（点开选择，可自定义）
  LinearLayout cr=ui.layout(true);cr.setGravity(Gravity.CENTER_VERTICAL);
  cr.addView(ui.label("分类",14,SUB,true),ui.size(ui.dp(40),-2));
  final Icons.CatIcon catIc=new Icons.CatIcon(ui,sel[0],ui.catColor(sel[0]));
  TextView catName=ui.label("  "+e.cat()+"  ▾",14,INK,true);
  LinearLayout catBtn=ui.layout(true);catBtn.setGravity(Gravity.CENTER_VERTICAL);catBtn.setPadding(ui.dp(10),0,ui.dp(10),0);catBtn.setBackground(ui.pressFillBg(WHITE,0x180d6b5d,12));ui.pressable(catBtn);
  catBtn.addView(catIc,ui.size(ui.dp(24),ui.dp(24)));catBtn.addView(catName);
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,ui.dp(42),1);clp.leftMargin=ui.dp(8);cr.addView(catBtn,clp);
  CheckBox claim=ui.reimbursementBox(e.reimbursable,e.kind);
  LinearLayout subs=ui.layout(false),roles=ui.layout(false),topicRow=ui.layout(true),topicSlot=ui.layout(true);
  Runnable refreshSubs=()->ui.topics.subRow(subs,sel[0],false,n->{sel[0]=n;fillNoteSlot(noteSlot,note,n,isIncomeKind(selType[0]),true,6);});
  boolean historicalRole=!role[0].isEmpty();
  Runnable refreshRoles=()->{
   if(!historicalRole&&!Topics.supportsRole(ui.db,sel[0]))role[0]="";
   ui.topics.roleRow(roles,sel[0],role[0],r->role[0]=r);
  };
  refreshSubs.run();refreshRoles.run();ui.topics.chip(topicSlot,event[0],day,false,n->event[0]=n);
  catBtn.setOnClickListener(v->ui.pickCategory(Topics.parent(sel[0]),isIncomeKind(selType[0]),(name,income)->{
   if(!Topics.parent(sel[0]).equals(name))sel[0]=name;refreshSubs.run();refreshRoles.run();selType[0]=typeFor(name,income,selType[0]);
   claim.setVisibility("支出".equals(selType[0])?View.VISIBLE:View.GONE);
   catIc.setCat(name,ui.catColor(name));catName.setText("  "+name+"  ▾");
   fillNoteSlot(noteSlot,note,sel[0],isIncomeKind(selType[0]),true,6);
  }));
  ui.fill(topicRow,topicSlot);ui.space(topicRow,8);topicRow.addView(claim);
  body.addView(cr);body.addView(subs);body.addView(roles);body.addView(topicRow);ui.space(body,8);
  String[] clock={e.time};
  TextView dateBtn=ui.dateChip(day);
  for(TextView field:new TextView[]{dateBtn,ui.timeChip(clock)}){
   LinearLayout dr=ui.layout(true);dr.addView(ui.label(field==dateBtn?"日期":"时间",14,SUB,true),ui.size(ui.dp(48),-2));
   ui.fill(dr,field);body.addView(dr);ui.space(body,8);
  }
  ScrollView wrap=new ScrollView(ui);wrap.addView(body);
  Sheet panel=new Sheet(ui,"修改这笔账单",null,wrap);
  Dialog d=panel.dialog;
  panel.action("删除",false,()->confirmDelete(e));
  panel.button("保存",true).setOnClickListener(v->{
   String a=amt.getText().toString().trim(),nt=note.value();
   if(!a.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Double.parseDouble(a)<=0){ui.say("请检查金额");return;}
   try{
    JSONObject f=new JSONObject().put("note",nt).put("project",Topics.encode(event[0],role[0])).put("category",sel[0]).put("type",selType[0]).put("amount",a).put("date",ui.fmt("yyyy-MM-dd",day.getTime())).put("time",clock[0]);
    f.put("reimbursable","支出".equals(selType[0])&&claim.isChecked());
    String issue=SyncFields.error(f,true);
    if(!issue.isEmpty()){ui.say(issue);return;}
    ui.hideSoft();d.dismiss();ui.m().saveEdit(e,f);
   }catch(Exception ex){ui.say("文字太长或格式有误");}
  });d.show();
 }
 void confirmDelete(Entry e){
  Sheet.confirm(ui,"删除这笔记录？",e.kind+"  "+ui.money(e.cents)+"  "+e.title()+"\n"+(e.local()?"删除后不可恢复。":ui.m().deletionWarning(true)),"删除",()->ui.m().deleteEntry(e));
 }
}
