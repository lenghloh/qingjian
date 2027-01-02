package cn.qingjian.book;

import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.util.*;
import java.util.function.Consumer;
import org.json.*;
import static cn.qingjian.book.Screen.*;

final class Topics {
 final Screen u;
 Topics(Screen screen){u=screen;}
 static String parent(String name){return name==null?"":name.split("/",2)[0];}
 static String sub(String name){return name!=null&&name.contains("/")?name.substring(name.indexOf('/')+1):"";}
 static ArrayList<String> names(JSONArray a){
  ArrayList<String> out=new ArrayList<>();
  if(a!=null)for(int i=0;i<a.length();i++)if(!a.optString(i).isEmpty())out.add(a.optString(i));
  return out;
 }
 static ArrayList<String> subs(Store d,String name){
  String key="subCats."+parent(name);
  String json=d.prefs.getString(key,null);
  if(json==null&&"Cosplay".equals(parent(name))){
   json=new JSONArray(Arrays.asList("C服","假发","妆面","鞋子","配件","漫展","摄影","后期")).toString();
   d.prefs.edit().putString(key,json).apply();
  }
  try{return names(new JSONArray(json==null?"[]":json));}catch(JSONException e){return new ArrayList<>();}
 }
 static void setSubs(Store d,String name,List<String> values){
  d.prefs.edit().putString("subCats."+parent(name),new JSONArray(values).toString()).apply();
 }
 static JSONObject metadata(Store d){
  try{return new JSONObject(d.prefs.getString("projectMeta","{}"));}catch(JSONException e){return new JSONObject();}
 }
 static String today(){return java.time.LocalDate.now().toString();}
 static String active(Store d){
  String name=d.prefs.getString("activeProject","");
  if(name.isEmpty())return "";
  JSONObject m=metadata(d).optJSONObject(name);
  if(today().equals(d.prefs.getString("activeProjectDay",""))&&m!=null&&"event".equals(m.optString("kind"))&&!m.optBoolean("archived"))return name;
  activate(d,"");return "";
 }
 static void activate(Store d,String name){
  d.prefs.edit().putString("activeProject",name).putString("activeProjectDay",name.isEmpty()?"":today()).apply();
 }
 static void put(Store d,String name,boolean event,Collection<String> roles,boolean archived)throws JSONException{
  JSONObject meta=metadata(d),item=new JSONObject().put("kind",event?"event":"role")
    .put("archived",archived).put("updatedAt",System.currentTimeMillis());
  if(event)item.put("roles",new JSONArray(new LinkedHashSet<>(roles)));
  meta.put(name,item);d.prefs.edit().putString("projectMeta",meta.toString()).apply();
  if(archived&&name.equals(d.prefs.getString("activeProject","")))activate(d,"");
 }
 TextView pill(String value,boolean on,View.OnClickListener click){
  TextView t=u.label(value,13,on?WHITE:SUB,on);t.setGravity(Gravity.CENTER);
  t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);t.setMaxWidth(u.dp(210));
  t.setPadding(u.dp(12),u.dp(8),u.dp(12),u.dp(8));
  t.setBackground(u.pressFillBg(on?GREEN:SUBTLE,MINT_DEEP,18));t.setSelected(on);
  t.setOnClickListener(click);u.pressable(t);return t;
 }
 LinearLayout strip(LinearLayout host){
  HorizontalScrollView sc=new HorizontalScrollView(u);sc.setHorizontalScrollBarEnabled(false);
  LinearLayout row=u.layout(true);row.setPadding(0,u.dp(5),0,u.dp(5));sc.addView(row);host.addView(sc,u.size(-1,-2));return row;
 }
 EditText field(String hint,String value){
  EditText t=new EditText(u);t.setSingleLine();t.setTextSize(16);t.setTextColor(INK);t.setHintTextColor(MUTED);
  t.setHint(hint);t.setText(value);t.setBackground(u.box(SUBTLE,14));t.setPadding(u.pad,u.dp(12),u.pad,u.dp(12));return t;
 }
 LinearLayout body(){
  LinearLayout b=u.layout(false);b.setPadding(u.pad,u.dp(8),u.pad,u.dp(10));return b;
 }
 void subForm(String parent,String old,Consumer<String> done){
  ArrayList<String> values=subs(u.db,parent);
  LinearLayout b=body();EditText input=field("子分类名称",old);b.addView(input);
  Sheet p=new Sheet(u,old.isEmpty()?"新增子分类":"编辑子分类",parent,b);
  if(!old.isEmpty())p.action("删除",false,()->{values.remove(old);setSubs(u.db,parent,values);done.accept("");});
  p.button("保存",true).setOnClickListener(v->{
   String n=input.getText().toString().trim();
   if(n.isEmpty()||n.length()>16||n.matches(".*[/／\\p{Cntrl}].*")||!old.equals(n)&&values.contains(n)){input.setError("请填写不重复的名称，最多 16 个字，不含斜杠");return;}
   if(values.contains(old))values.set(values.indexOf(old),n);else values.add(n);
   setSubs(u.db,parent,values);p.dialog.dismiss();done.accept(n);
  });p.dialog.show();
 }
 void subRow(LinearLayout host,String value,boolean manage,Consumer<String> pick){
  host.removeAllViews();String main=parent(value),selected=sub(value);
  ArrayList<String> values=subs(u.db,main);
  if(!selected.isEmpty()&&!values.contains(selected))values.add(selected);
  if(values.isEmpty()&&!manage)return;
  if(manage){u.space(host,10);host.addView(u.label("子分类",14,SUB,true));}
  LinearLayout row=strip(host);
  Consumer<String> choose=n->{
   String next=n.isEmpty()?main:main+"/"+n;
   if(!manage)pick.accept(next);
   subRow(host,manage?main:next,manage,pick);
  };
  for(String n:values){
   TextView t=pill(n,n.equals(selected),v->{
    if(manage)subForm(main,n,choose);else choose.accept(n.equals(selected)?"":n);
   });
   row.addView(t);u.space(row,6);
   if(n.equals(selected))row.post(()->((HorizontalScrollView)row.getParent()).scrollTo(Math.max(0,t.getLeft()-u.dp(12)),0));
  }
  TextView plus=pill("+",false,v->subForm(main,"",choose));plus.setContentDescription("新增子分类");row.addView(plus);
 }
 void chip(LinearLayout slot,String name,boolean batch,Consumer<String> change){
  slot.removeAllViews();boolean selected=name!=null&&!name.isEmpty();
  Consumer<String> update=n->{change.accept(n);chip(slot,n,batch,change);};
  TextView label=pill(selected?"# "+name:batch?(name==null?"归入专题 · 不改":"清除专题"):"# 专题",selected,v->pick(batch,update));
  label.setMaxWidth(u.dp(batch?190:selected?86:75));
  if(selected){
   LinearLayout box=u.layout(true);box.setBackground(u.box(GREEN,18));
   label.setPadding(u.dp(9),u.dp(7),0,u.dp(7));box.addView(label);
   TextView close=pill("×",true,v->update.accept(""));close.setContentDescription("清除本笔专题");box.addView(close);slot.addView(box);
  }else slot.addView(label);
 }
 static class Total{
  long cost;int count;String date="";
  final Map<String,Long> groups=new LinkedHashMap<>();
 }
 static class Book{
  final JSONObject meta;
  final Map<String,Total> totals=new LinkedHashMap<>();
  final ArrayList<Entry> rows=new ArrayList<>();
  final String focus;
  Book(Store d,String name){
   focus=name;meta=metadata(d);
   for(Iterator<String> it=meta.keys();it.hasNext();)totals.put(it.next(),new Total());
  }
  boolean event(String n){JSONObject m=meta.optJSONObject(n);return m==null||!"role".equals(m.optString("kind"));}
  boolean archived(String n){JSONObject m=meta.optJSONObject(n);return m!=null&&m.optBoolean("archived");}
  ArrayList<String> roles(String n){JSONObject m=meta.optJSONObject(n);return names(m==null?null:m.optJSONArray("roles"));}
  List<String> events(String role){
   List<String> result=new ArrayList<>();
   for(String n:totals.keySet())if(event(n)&&roles(n).contains(role))result.add(n);
   return result;
  }
  long perUse(String role){int n=events(role).size();return n==0?0:Math.round(totals.get(role).cost/(double)n);}
  void add(Entry e,boolean include){
   String n=e.project;if(n==null||n.isEmpty())return;
   Total t=totals.computeIfAbsent(n,k->new Total());
   if(n.equals(focus)){
    if(e.note==null)e.note="";
    if(e.category==null)e.category="待分类";
    rows.add(e);
   }
   if(e.reimbursable&&!include)return;
   t.count++;if(t.date.compareTo(e.date)<0)t.date=e.date;
   if(!"支出".equals(e.kind))return;
   t.cost+=e.cents;String group=event(n)||sub(e.category).isEmpty()?e.cat():e.category.replace("/"," · ");
   t.groups.put(group,t.groups.getOrDefault(group,0L)+e.cents);
  }
  long updated(String n){JSONObject m=meta.optJSONObject(n);return m==null?0:m.optLong("updatedAt");}
  List<String> sorted(){
   List<String> list=new ArrayList<>(totals.keySet());
   list.sort((x,y)->{int r=totals.get(y).date.compareTo(totals.get(x).date);return r!=0?r:Long.compare(updated(y),updated(x));});return list;
  }
 }
 Book load(String focus){
  Report report=new Report();report.include=u.db.includeReimbursable();report.book=new Book(u.db,focus);
  u.loadRange(report,new String[]{"0000-00-00","9999-99-99"});
  report.book.rows.sort((x,y)->(y.date+y.time).compareTo(x.date+x.time));return report.book;
 }
 void pick(boolean batch,Consumer<String> select){
  boolean overview=select==null;Book book=load("");
  LinearLayout b=body();Sheet p=new Sheet(u,overview?"专题账本":"归入专题",null,b);

  boolean[] archived={false};
  LinearLayout cards=u.layout(false);
  Runnable render=()->{
   cards.removeAllViews();
   for(boolean event:new boolean[]{false,true}){
    u.space(cards,10);cards.addView(u.label(event?"活动":"角色",15,INK,true));u.space(cards,6);
    int count=0;
    for(String n:book.sorted()){
     if(book.event(n)!=event||book.archived(n)!=archived[0])continue;
     count++;Total t=book.totals.get(n);LinearLayout line=u.layout(true);line.setPadding(u.pad,u.dp(12),u.pad,u.dp(12));line.setBackground(u.pressFillBg(SUBTLE,MINT,15));
     LinearLayout text=u.layout(false);text.addView(u.label(n,15,INK,true));
     if(overview)text.addView(u.label(t.count+" 笔"+(t.date.isEmpty()?"":" · "+t.date),12,MUTED,false));
     u.fill(line,text);
     if(overview)line.addView(u.num(u.label(u.money(t.cost)+" ›",15,SPENT_TEXT,true)));
     else if(event)line.addView(pill(n.equals(active(u.db))?"结束":"今日自动归入",n.equals(active(u.db)),v->{
      if(!book.meta.has(n))try{put(u.db,n,true,Collections.emptyList(),false);}catch(JSONException ignored){return;}
      boolean stop=n.equals(active(u.db));activate(u.db,stop?"":n);
      p.dialog.dismiss();
      if(!stop)select.accept(n);
      else if(u.addProject==null&&u.addStep==2)u.draw();
     }));
     line.setOnClickListener(v->{p.dialog.dismiss();if(overview)detail(n);else select.accept(n);});u.pressable(line);
     cards.addView(line);u.space(cards,6);
    }
    if(count==0)cards.addView(u.label("暂无"+(event?"活动":"角色"),13,MUTED,false));
   }
  };
  if(overview&&book.totals.keySet().stream().anyMatch(book::archived)){
   TextView toggle=pill("已归档",false,null);toggle.setOnClickListener(v->{archived[0]=!archived[0];toggle.setText(archived[0]?"返回专题":"已归档");render.run();});b.addView(toggle);
  }else if(batch)p.action("不改",false,()->select.accept(null));
  if(!overview)p.action("清除专题",false,()->select.accept(""));
  b.addView(cards);render.run();
  p.action("+ 新建",true,()->form(book,"",n->{if(overview)detail(n);else select.accept(n);}));
  p.dialog.show();
 }
 void form(Book book,String current,Consumer<String> done){
  boolean fresh=current.isEmpty();boolean[] event={!fresh&&book.event(current)};
  LinearLayout b=body();EditText name=field("专题名称",current);if(fresh)b.addView(name);
  Sheet p=new Sheet(u,fresh?"新建专题":current,null,b);
  LinkedHashSet<String> roles=new LinkedHashSet<>(book.roles(current));
  LinearLayout opts=u.layout(true),links=u.layout(false);u.space(b,10);b.addView(opts);b.addView(links);
  Runnable[] render={null};
  render[0]=()->{
   opts.removeAllViews();links.removeAllViews();
   for(boolean ev:new boolean[]{false,true}){
    if(ev)u.space(opts,6);
    TextView t=pill(ev?"单次活动":"角色",event[0]==ev,v->{if(fresh){event[0]=ev;render[0].run();}});
    u.fill(opts,t);
   }
   if(!event[0])return;
   u.space(links,14);links.addView(u.label("出镜角色 · 可选",14,SUB,true));
   for(String n:book.sorted())if(!book.event(n)){
    CheckBox cb=u.reimbursementBox(roles.contains(n),"支出");cb.setText(n);
    cb.setOnCheckedChangeListener((v,on)->{if(on)roles.add(n);else roles.remove(n);});links.addView(cb);
   }
  };
  render[0].run();
  if(!fresh)p.action(book.archived(current)?"取消归档":"归档",false,()->{
   try{put(u.db,current,event[0],roles,!book.archived(current));done.accept(current);}catch(JSONException e){u.say("未能保存专题");}
  });
  p.button("保存",true).setOnClickListener(v->{
   String n=name.getText().toString().trim();
   if(fresh&&(n.isEmpty()||n.length()>32||book.totals.containsKey(n))){name.setError("请填写不重复的名称，最多 32 个字");return;}
   try{put(u.db,n,event[0],roles,book.archived(n));p.dialog.dismiss();done.accept(n);}catch(JSONException e){u.say("未能保存专题");}
  });p.dialog.show();
 }
 void breakdown(LinearLayout b,Map<String,Long> groups,Consumer<String> select){
  if(groups.isEmpty())return;
  u.space(b,10);LinearLayout bar=u.layout(true);b.addView(bar,u.size(-1,u.dp(7)));
  LinearLayout row=strip(b);int i=0;
  for(String k:groups.keySet()){
   long cents=groups.get(k);int color=PALETTE[i++%PALETTE.length];
   View part=new View(u);part.setBackground(u.box(color,4));bar.addView(part,new LinearLayout.LayoutParams(0,-1,cents));
   boolean on=select!=null&&k.equals(u.subFilter);
   TextView t=pill(k+" "+u.money(cents),on,v->{if(select!=null)select.accept(k);});
   if(!on){t.setTextColor(INK);t.setBackground(u.box(Icons.blend(color,WHITE,.85f),15));}
   row.addView(t);u.space(row,5);
  }
 }
 void detail(String n){
  Book book=load(n);Total t=book.totals.get(n);if(t==null)return;
  boolean event=book.event(n);LinearLayout b=body();Sheet p=new Sheet(u,n,event?"单次活动":"角色装备",b);
  b.addView(u.num(u.label(u.money(t.cost),28,INK,true)));breakdown(b,t.groups,null);
  if(event&&!book.archived(n)){
   boolean active=n.equals(active(u.db));
   b.addView(pill(active?"结束今日自动归入":"今日自动归入",active,v->{
    if(!book.meta.has(n))try{put(u.db,n,true,Collections.emptyList(),false);}catch(JSONException ignored){return;}
    activate(u.db,active?"":n);p.dialog.dismiss();detail(n);
   }));
  }
  if(!event&&!book.events(n).isEmpty()){
   List<String> events=book.events(n);
   b.addView(u.label("已出 "+events.size()+" 次 · 装备单次摊薄 "+u.money(book.perUse(n))+"/次",14,GREEN,true));
   LinearLayout row=strip(b);for(String a:events){row.addView(pill(a,false,v->{p.dialog.dismiss();detail(a);}));u.space(row,6);}
  }
  u.space(b,12);b.addView(u.label("全部明细",15,INK,true));
  LinearLayout rows=u.layout(false);b.addView(rows);
  int[] at={0};Runnable[] more={null};
  more[0]=()->{
   int end=Math.min(book.rows.size(),at[0]+40);
   while(at[0]<end){
    Entry e=book.rows.get(at[0]++);LinearLayout line=u.layout(true);line.setPadding(0,u.dp(10),0,u.dp(10));
    LinearLayout title=u.layout(false);title.addView(u.label(e.note.isEmpty()?e.merchant:e.note,14,INK,true));
    title.addView(u.label(e.date+" · "+e.category.replace("/"," · ")+(e.reimbursable?" · 报销":""),12,MUTED,false));
    u.fill(line,title);line.addView(u.num(u.label(e.kind+" "+u.money(e.cents),14,e.income()?GREEN:SPENT_TEXT,true)));
    line.setOnClickListener(v->{p.dialog.dismiss();u.entrySheets.editEntry(e);});rows.addView(line);
   }
   if(at[0]<book.rows.size())rows.addView(u.chip("再看 40 笔",v->{rows.removeView(v);more[0].run();}));
  };more[0].run();
  if(event)for(String r:book.roles(n)){
   Total role=book.totals.get(r);if(role==null)continue;
   TextView link=u.label("出镜角色："+r+"（装备 "+u.money(role.cost)+"，已出 "+book.events(r).size()+" 次） ›",13,GREEN,true);
   link.setPadding(0,u.dp(10),0,u.dp(10));link.setOnClickListener(v->{p.dialog.dismiss();detail(r);});b.addView(link);
  }
  p.action("‹ 专题",false,()->pick(false,null));
  p.action(event?"编辑 / 关联角色":"编辑",true,()->form(book,n,this::detail));p.dialog.show();
 }
}
