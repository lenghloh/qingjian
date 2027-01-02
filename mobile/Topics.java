package cn.qingjian.book;

import android.content.Context;
import android.database.Cursor;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;
import org.json.*;
import static cn.qingjian.book.Screen.*;

final class Topics {
 static final String SEP=" · ";
 static final String EACH_DAY="\u0002"; // Only in a batch draft, never stored in a bill.
 final Screen u;
 Topics(Screen screen){u=screen;}
 static String parent(String name){return name==null?"":name.split("/",2)[0];}
 static List<String> segments(String path){
  return path==null||path.isEmpty()?Collections.emptyList():Arrays.asList(path.split("/",-1));
 }
 static String display(String path){return path==null?"":path.replace("/",SEP);}
 static String leaf(String path){
  String value=path==null?"":path.substring(path.lastIndexOf('/')+1).trim();
  return value.isEmpty()?"待分类":value;
 }
 static boolean placeholder(String value,String path){
  if(value==null||value.trim().isEmpty())return true;
  String t=value.trim();
  return "未标明商户".equals(t)||"手动记账".equals(t)||t.equals(parent(path))
    ||t.equals(path)||(path!=null&&t.equals(display(path)));
 }
 // Older manual entries used the whole category path as the merchant or memo.
 static String memo(String path,String raw){
  String t=raw==null?"":raw.trim();
  return path!=null&&path.contains("/")&&(t.equals(path)||t.equals(display(path)))?"":t;
 }
 static String title(String path,String merchant,String raw){
  String note=memo(path,raw);
  if(!note.isEmpty())return note;
  return placeholder(merchant,path)?leaf(path):merchant.trim();
 }
 // A manual entry has no separate payee field. Refresh only its generated
 // merchant when a note is cleared or a category changes. Never rename a real payee.
 static JSONObject editLabels(JSONObject old,JSONObject patch)throws JSONException{
  if(old==null||patch.has("merchant")||(!patch.has("category")&&!patch.has("note")))return patch;
  String path=old.optString("category"),merchant=old.optString("merchant"),before=old.optString("note");
  boolean manual="手动记账".equals(old.optString("channel"));
  boolean pathAsName=path.contains("/")&&(merchant.equals(path)||merchant.equals(display(path)));
  if(!pathAsName&&!(manual&&(placeholder(merchant,path)||merchant.equals(leaf(path))||merchant.equals(before))))return patch;
  String next=patch.optString("category",path);
  String note=patch.optString("note",memo(path,before));
  String label=manual&&!note.isEmpty()?note:leaf(next);
  boolean clear=!patch.has("note")&&note.isEmpty()&&!before.isEmpty();
  if(merchant.equals(label)&&!clear)return patch;
  // A batch can share its patch between rows.
  JSONObject out=new JSONObject(patch.toString()).put("merchant",label);
  if(clear)out.put("note","");
  return out;
 }
 static String badge(String path,String title){
  if(path==null||path.isEmpty())return "待分类";
  int end=path.lastIndexOf('/');
  if(end>0&&(title.equals(leaf(path))||title.startsWith(leaf(path)+" ")))return display(path.substring(0,end));
  return display(path);
 }
 static String level(String path,int index){
  List<String> parts=segments(path);
  return parts.size()>index?parts.get(index):"";
 }
 // A missing level is distinct from a legacy or imported tag named 未细分.
 static final String NONE="\u0001";
 static String group(String path,int depth){
  String value=level(path,depth);
  return value.isEmpty()?NONE:value;
 }
 static String groupLabel(String key){return NONE.equals(key)?"未细分":"未细分".equals(key)?"未细分（标签）":key;}
 static String sub(String name){return name!=null&&name.contains("/")?name.substring(name.indexOf('/')+1):"";}
 static boolean isCos(String name){String p=parent(name);return "Cosplay".equalsIgnoreCase(p)||"cos".equalsIgnoreCase(p);}
 static String dateCode(Calendar day){
  return new SimpleDateFormat("yyyyMMdd",Locale.US).format((day==null?Calendar.getInstance():day).getTime());
 }
 static String todayCode(){return dateCode(Calendar.getInstance());}
 static String encode(String event,String role){
  String e=event==null?"":event.trim(),r=role==null?"":role.trim();
  if(!e.isEmpty()&&!r.isEmpty())return e+SEP+r;
  return !e.isEmpty()?e:r;
 }
 static String decodeEvent(JSONObject meta,String raw){
  if(raw==null||raw.isEmpty())return "";
  int idx=raw.indexOf(SEP);
  if(idx>=0)return raw.substring(0,idx).trim();
  JSONObject m=meta==null?null:meta.optJSONObject(raw);
  return m!=null&&"role".equals(m.optString("kind"))?"":raw;
 }
 static String decodeRole(JSONObject meta,String raw){
  if(raw==null||raw.isEmpty())return "";
  int idx=raw.indexOf(SEP);
  if(idx>=0)return raw.substring(idx+SEP.length()).trim();
  JSONObject m=meta==null?null:meta.optJSONObject(raw);
  return m!=null&&"role".equals(m.optString("kind"))?raw:"";
 }
 static String decodeEvent(Store d,String raw){return decodeEvent(metadata(d),raw);}
 static String decodeRole(Store d,String raw){return decodeRole(metadata(d),raw);}
 static ArrayList<String> names(JSONArray a){
  ArrayList<String> out=new ArrayList<>();
  if(a!=null)for(int i=0;i<a.length();i++)if(!a.optString(i).isEmpty())out.add(a.optString(i));
  return out;
 }
 static List<String> defaults(String path){
  if(isCos(path)&&!path.contains("/"))return Arrays.asList("C服","假发","妆面","鞋子","配件","漫展","摄影","后期");
  switch(path){
   case "餐饮":return Arrays.asList("早饭","午饭","晚饭","夜宵","聚餐","零食");
   case "饮料":case "饮品":return Arrays.asList("奶茶","咖啡","果茶","饮品");
   case "交通":return Arrays.asList("地铁","打车","公交","高铁","停车");
   case "学习科研":return Arrays.asList("AI","资料","打印","考试","课程");
   case "软件":return Arrays.asList("AI","订阅","云盘","服务器");
   case "学习科研/AI":case "软件/AI":return Arrays.asList("Gemini","ChatGPT","Claude","算力");
   default:return Collections.emptyList();
  }
 }
 static ArrayList<String> subs(Store d,String path){
  if(path==null||path.isEmpty()||segments(path).size()>2)return new ArrayList<>();
  String json=d.prefs.getString("subCats."+path,null);
  if(json==null){
   List<String> initial=defaults(path);
   if(!initial.isEmpty())setSubs(d,path,initial);
   return new ArrayList<>(initial);
  }
  try{return names(new JSONArray(json));}catch(JSONException e){return new ArrayList<>();}
 }
 static void setSubs(Store d,String path,List<String> values){
  if(path==null||path.isEmpty()||segments(path).size()>2)return;
  d.prefs.edit().putString("subCats."+path,new JSONArray(values).toString()).apply();
 }
 static void copyTree(Store d,String from,String to){
  boolean existing=d.prefs.contains("subCats."+to);
  List<String> source=subs(d,from),presets=defaults(to);
  LinkedHashSet<String> list=new LinkedHashSet<>();
  if(existing)list.addAll(subs(d,to));
  // Keep a customised target intact. On first use only seed presets that
  // weren't already offered and removed under the old name (e.g. cos → Cosplay).
  for(String child:source){
   String dest=to+"/"+child;
   if(existing&&!list.contains(child)&&(presets.contains(child)||d.prefs.contains("subCats."+dest)))continue;
   list.add(child);
   String origin=from+"/"+child;
   List<String> children=subs(d,origin);
   if(!d.prefs.contains("subCats."+dest)){
    if(d.prefs.contains("subCats."+origin))setSubs(d,dest,children);
   }else{
    // Renaming back must carry newly added leaves without reviving removed presets.
    List<String> target=subs(d,dest);
    if(target.isEmpty())continue;
    for(String n:children)if(!target.contains(n)&&!defaults(origin).contains(n)&&!defaults(dest).contains(n))target.add(n);
    setSubs(d,dest,target);
   }
  }
  if(!existing){
   List<String> prior=defaults(from);
   for(String n:presets)if(!prior.contains(n))list.add(n);
  }
  setSubs(d,to,new ArrayList<>(list));
 }
 static Set<String> noteLabels(Store d,String path){
  Set<String> labels=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
  labels.addAll(segments(path));labels.add(path);labels.add(display(path));
  String root=parent(path);
  for(String child:subs(d,root)){labels.add(child);labels.addAll(subs(d,root+"/"+child));}
  return labels;
 }
 static JSONObject metadata(Store d){
  try{return new JSONObject(d.prefs.getString("projectMeta","{}"));}catch(JSONException e){return new JSONObject();}
 }
 // A restored ledger can have combined projects but no local role catalogue.
 // Use only explicit pairs as evidence. Never reinterpret an existing event
 // or archive flag, and remember the role before the last pair is split.
 static JSONObject projectTypes(Store d){
  Set<String> events=new HashSet<>(),roles=new LinkedHashSet<>();
  try(Cursor c=d.getReadableDatabase().rawQuery("SELECT DISTINCT project FROM mirror WHERE instr(project,?)>0",new String[]{SEP})){
   while(c.moveToNext())collectPair(c.getString(0),events,roles);
  }
  try(Cursor c=d.getReadableDatabase().rawQuery("SELECT data FROM entries WHERE "+Store.LOCAL_ROWS+" AND instr(data,?)>0",new String[]{SEP})){
   while(c.moveToNext())try{collectPair(new JSONObject(c.getString(0)).optString("project"),events,roles);}catch(JSONException ignored){}
  }
  return rememberTypes(d,events,roles);
 }
 static synchronized JSONObject rememberTypes(Store d,Set<String> events,Set<String> roles){
  JSONObject latest=metadata(d);
  boolean changed=false;
  for(String r:roles)if(!latest.has(r)&&!events.contains(r))try{
   latest.put(r,new JSONObject().put("kind","role"));changed=true;
  }catch(JSONException ignored){}
  if(changed)d.prefs.edit().putString("projectMeta",latest.toString()).apply();
  return latest;
 }
 static void collectPair(String raw,Set<String> events,Set<String> roles){
  int at=raw.indexOf(SEP);
  if(at<=0||at!=raw.lastIndexOf(SEP))return;
  String e=raw.substring(0,at).trim(),r=raw.substring(at+SEP.length()).trim();
  if(!e.isEmpty()&&!r.isEmpty()){events.add(e);roles.add(r);}
 }
 static JSONObject typesFor(Store d,String raw){
  JSONObject meta=metadata(d);
  if(raw==null||raw.isEmpty()||meta.has(raw))return meta;
  int i=raw.indexOf(SEP);
  if(i>=0&&meta.has(raw.substring(i+SEP.length()).trim()))return meta;
  return projectTypes(d);
 }
 static ArrayList<String> activeRoles(Store d){
  JSONObject meta=metadata(d);
  ArrayList<String> out=new ArrayList<>();
  for(Iterator<String> it=meta.keys();it.hasNext();){
   String n=it.next();JSONObject m=meta.optJSONObject(n);
   if(m!=null&&"role".equals(m.optString("kind"))&&!m.optBoolean("archived"))out.add(n);
  }
  out.sort((a,b)->Long.compare(meta.optJSONObject(b).optLong("updatedAt"),meta.optJSONObject(a).optLong("updatedAt")));
  return out;
 }
 static String roleKey(String cat){return "roleCats."+parent(cat);}
 static boolean supportsRole(Store d,String cat){
  return isCos(cat)||(!parent(cat).isEmpty()&&d.prefs.getBoolean(roleKey(cat),false));
 }
 static boolean showRoleRow(Store d,String cat,String selectedRole){
  return supportsRole(d,cat)||(selectedRole!=null&&!selectedRole.isEmpty());
 }
 static String today(){return java.time.LocalDate.now().toString();}
 static String activeFor(Store d,String date){return today().equals(date)?active(d):"";}
 static String active(Store d){
  String name=d.prefs.getString("activeProject","");
  if(name.isEmpty())return "";
  JSONObject m=metadata(d).optJSONObject(name);
  if(today().equals(d.prefs.getString("activeProjectDay",""))&&(m==null||("event".equals(m.optString("kind"))&&!m.optBoolean("archived"))))return name;
  activate(d,"");return "";
 }
 static boolean ensureEvent(Store d,String name){
  if(name==null||name.isEmpty())return false;
  JSONObject item=metadata(d).optJSONObject(name);
  if(item!=null&&"role".equals(item.optString("kind")))return false;
  if(item==null||item.optBoolean("archived"))try{
   put(d,name,true,item==null?Collections.emptyList():names(item.optJSONArray("roles")),false);
  }catch(JSONException ignored){return false;}
  return true;
 }
 static void activate(Store d,String name){
  if(name!=null&&!name.isEmpty()&&!ensureEvent(d,name))return;
  d.prefs.edit().putString("activeProject",name==null?"":name).putString("activeProjectDay",name==null||name.isEmpty()?"":today()).apply();
 }
 boolean useDate(String code){
  if(ensureEvent(u.db,code))return true;
  u.say("该日期名称已用于角色，请选择自定义活动");return false;
 }
 static synchronized void put(Store d,String name,boolean event,Collection<String> roles,boolean archived)throws JSONException{
  JSONObject meta=metadata(d),item=new JSONObject().put("kind",event?"event":"role")
    .put("archived",archived).put("updatedAt",System.currentTimeMillis());
  if(event)item.put("roles",new JSONArray(new LinkedHashSet<>(roles)));
  meta.put(name,item);d.prefs.edit().putString("projectMeta",meta.toString()).apply();
  if(archived&&name.equals(d.prefs.getString("activeProject","")))activate(d,"");
 }
 static synchronized void removeMeta(Store d,String name){
  JSONObject meta=metadata(d);
  // Preserve the meaning of role-only historical records.
  JSONObject old=meta.optJSONObject(name);
  if(old!=null)try{old.put("archived",true);}catch(JSONException ignored){return;}
  d.prefs.edit().putString("projectMeta",meta.toString()).apply();
  if(name.equals(d.prefs.getString("activeProject","")))activate(d,"");
 }

 // 多列自动换行流式布局，避免角色列表一个占一行
 static final class FlowWrap extends ViewGroup {
  final int hGap,vGap;
  FlowWrap(Context c,int hGapPx,int vGapPx){super(c);this.hGap=hGapPx;this.vGap=vGapPx;}
  @Override protected void onMeasure(int wSpec,int hSpec){
   int maxW=MeasureSpec.getMode(wSpec)==MeasureSpec.UNSPECIFIED?Integer.MAX_VALUE:MeasureSpec.getSize(wSpec)-getPaddingLeft()-getPaddingRight();
   int x=0,y=0,rowH=0,usedW=0;
   int cellMax=Math.max(0,(maxW-hGap)/2);
   for(int i=0;i<getChildCount();i++){
    View ch=getChildAt(i);if(ch.getVisibility()==GONE)continue;
    ch.measure(MeasureSpec.makeMeasureSpec(cellMax,MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
    int cw=ch.getMeasuredWidth(),chH=ch.getMeasuredHeight();
    if(x>0&&x+hGap+cw>maxW){y+=rowH+vGap;x=0;rowH=0;}
    if(x>0)x+=hGap;
    x+=cw;if(chH>rowH)rowH=chH;if(x>usedW)usedW=x;
   }
   int totalH=y+rowH+getPaddingTop()+getPaddingBottom();
   int totalW=MeasureSpec.getMode(wSpec)==MeasureSpec.EXACTLY?MeasureSpec.getSize(wSpec):usedW+getPaddingLeft()+getPaddingRight();
   setMeasuredDimension(resolveSize(totalW,wSpec),resolveSize(totalH,hSpec));
  }
  @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
   int maxW=r-l-getPaddingLeft()-getPaddingRight();
   int x=0,y=getPaddingTop(),rowH=0;
   for(int i=0;i<getChildCount();i++){
    View ch=getChildAt(i);if(ch.getVisibility()==GONE)continue;
    int cw=ch.getMeasuredWidth(),chH=ch.getMeasuredHeight();
    if(x>0&&x+hGap+cw>maxW){y+=rowH+vGap;x=0;rowH=0;}
    if(x>0)x+=hGap;
    int left=getPaddingLeft()+x;
    ch.layout(left,y,left+cw,y+chH);
    x+=cw;if(chH>rowH)rowH=chH;
   }
  }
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
  LinearLayout row=u.layout(true);row.setPadding(0,u.dp(4),0,u.dp(4));sc.addView(row);host.addView(sc,u.size(-1,-2));return row;
 }
 EditText field(String hint,String value){
  EditText t=new EditText(u);t.setSingleLine();t.setTextSize(16);t.setTextColor(INK);t.setHintTextColor(MUTED);
  t.setHint(hint);t.setText(value);t.setBackground(u.box(SUBTLE,14));t.setPadding(u.pad,u.dp(12),u.pad,u.dp(12));return t;
 }
 LinearLayout body(){
  LinearLayout b=u.layout(false);b.setPadding(u.pad,u.dp(8),u.pad,u.dp(10));return b;
 }
 void deleteTag(String path,String name,Runnable done){
  Sheet.confirm(u,"删除「"+name+"」？","下级选项也会移除，历史账单不变。","删除",()->{
   List<String> list=subs(u.db,path);list.remove(name);setSubs(u.db,path,list);
   if(!path.contains("/"))setSubs(u.db,path+"/"+name,Collections.emptyList());
   done.run();
  });
 }
 void subForm(String parent,String old,Consumer<String> done){
  if(segments(parent).size()>2)return;
  ArrayList<String> values=subs(u.db,parent);
  LinearLayout b=body();EditText input=field("子分类名称",old);b.addView(input);
  Sheet p=new Sheet(u,old.isEmpty()?"新增子分类":"编辑子分类",parent,b);
  if(!old.isEmpty())p.action("删除",false,()->deleteTag(parent,old,()->done.accept("")));
  p.button("保存",true).setOnClickListener(v->{
   String n=input.getText().toString().trim();
   if(n.isEmpty()||n.equals("未细分")||n.length()>16||n.matches(".*[/／·\\p{Cntrl}].*")||!old.equals(n)&&values.contains(n)){input.setError("请填写不重复的名称，最多 16 个字，不含斜杠");return;}
   if(!old.isEmpty()&&!old.equals(n)&&!parent.contains("/")){
    setSubs(u.db,parent+"/"+n,subs(u.db,parent+"/"+old));
    setSubs(u.db,parent+"/"+old,Collections.emptyList());
   }
   if(!old.isEmpty()&&!old.equals(n)&&"AI".equalsIgnoreCase(level(parent,1)))
    PlanNote.copyChoices(u.db,old,n);
   if(values.contains(old))values.set(values.indexOf(old),n);else if(!values.contains(n))values.add(n);
   setSubs(u.db,parent,values);p.dialog.dismiss();done.accept(n);
  });p.dialog.show();
 }
 void roleForm(String old,Consumer<String> done){
  LinearLayout b=body();EditText input=field("角色名称（如 昔涟、遐蝶）",old);b.addView(input);
  boolean fresh=old==null||old.isEmpty();
  Sheet p=new Sheet(u,fresh?"新增角色":"编辑角色",fresh?"角色显示在子标签中，可与活动同时选择":"改名或移除会归档原角色，历史账单保留原名。",b);
  if(!fresh)p.action("移除角色",false,()->{removeMeta(u.db,old);done.accept("");});
  p.button("保存",true).setOnClickListener(v->{
   String n=input.getText().toString().trim();
   if(n.isEmpty()||n.length()>20||n.matches(".*[/／·\\p{Cntrl}].*")){input.setError("请填写角色名称，最多 20 个字");return;}
   if(!n.equals(old)){
    Book book=load("");
    if(n.matches("[0-9]{8}")||book.totals.containsKey(n)&&book.event(n)){input.setError("该名称已用作活动名");return;}
    if(book.totals.containsKey(n)&&(!fresh||!book.archived(n))){input.setError("已有同名角色，请换一个名称");return;}
   }
   try{
    if(!fresh&&!old.equals(n))removeMeta(u.db,old);
    put(u.db,n,false,Collections.emptyList(),false);
    p.dialog.dismiss();done.accept(n);
   }catch(JSONException e){u.say("未能保存角色");}
  });p.dialog.show();
 }
 void subRow(LinearLayout host,String value,boolean manage,Consumer<String> pick){
  host.removeAllViews();String main=parent(value),second=level(value,1);
  if(main.isEmpty())return;
  if(manage){u.space(host,10);host.addView(u.label("子标签",14,SUB,true));}
  Consumer<String> choose=next->{
   if(!manage)pick.accept(next);
   subRow(host,next,manage,pick);
  };
  tagStrip(host,main,value,choose);
  if(!second.isEmpty()){
   String path=main+"/"+second;
   if(!subs(u.db,path).isEmpty()||!level(value,2).isEmpty())tagStrip(host,path,value,choose);
  }
 }
 void tagStrip(LinearLayout host,String path,String value,Consumer<String> choose){
  boolean third=path.contains("/");
  String selected=level(value,third?2:1);
  ArrayList<String> values=subs(u.db,path);
  if(!selected.isEmpty()&&!values.contains(selected))values.add(selected);
  LinearLayout row=strip(host);
  if(third){row.addView(u.label(level(path,1)+" ›",12,MUTED,true));u.space(row,6);}
  for(String n:values){
   boolean on=n.equals(selected);String full=path+"/"+n;
   TextView t=pill(n,on,v->choose.accept(on?path:full));
   t.setOnLongClickListener(v->{
    LinearLayout menu=body();Sheet panel=new Sheet(u,n,display(path),menu);
    if(!third)u.m().settingsRow(menu,"添加下一级",x->{
     panel.dialog.dismiss();subForm(full,"",child->choose.accept(full+"/"+child));
    });
    u.m().settingsRow(menu,"重命名",x->{
     panel.dialog.dismiss();subForm(path,n,renamed->{
      String tail=on&&!third&&!level(value,2).isEmpty()?"/"+level(value,2):"";
      choose.accept(!on?value:renamed.isEmpty()?path:path+"/"+renamed+tail);
     });
    });
    u.m().settingsRow(menu,"删除",x->{
     panel.dialog.dismiss();
     deleteTag(path,n,()->choose.accept(on?path:value));
    });
    panel.dialog.show();return true;
   });
   row.addView(t);u.space(row,6);
   if(on)row.post(()->((HorizontalScrollView)row.getParent()).scrollTo(Math.max(0,t.getLeft()-u.dp(12)),0));
  }
  TextView plus=pill(values.isEmpty()?"+ 子标签":"+",false,v->subForm(path,"",n->choose.accept(path+"/"+n)));
  plus.setContentDescription("新增子标签");
  row.addView(plus);
 }
 // 角色子标签行：紧贴子分类下方，横向紧凑排布，支持直接添加/长按编辑，并与活动解耦
 void roleRow(LinearLayout host,String cat,String selectedRole,Consumer<String> pick){
  host.removeAllViews();
  String cur=selectedRole==null?"":selectedRole.trim();
  if(!showRoleRow(u.db,cat,cur))return;
  ArrayList<String> roles=activeRoles(u.db);
  if(!cur.isEmpty()&&!roles.contains(cur))roles.add(0,cur);
  LinearLayout row=strip(host);
  TextView tag=u.label("角色",11,MUTED,true);tag.setPadding(u.dp(2),0,u.dp(6),0);row.addView(tag);
  Consumer<String> choose=n->{
   String next=n==null?"":n.trim();
   pick.accept(next);
   roleRow(host,cat,next,pick);
  };
  for(String n:roles){
   boolean on=n.equals(cur);
   TextView t=pill(n,on,v->choose.accept(on?"":n));
   if(!on){t.setBackground(u.pressFillBg(MINT,MINT_DEEP,18));t.setTextColor(GREEN_DARK);}
   t.setOnLongClickListener(v->{roleForm(n,next->choose.accept(on?next:cur));return true;});
   row.addView(t);u.space(row,6);
   if(on)row.post(()->((HorizontalScrollView)row.getParent()).scrollTo(Math.max(0,t.getLeft()-u.dp(12)),0));
  }
  TextView plus=pill("+ 角色",false,v->roleForm("",next->{if(!next.isEmpty())choose.accept(next);}));
  plus.setContentDescription("新增角色");row.addView(plus);
 }
 void batchRoles(LinearLayout host,String role,Consumer<String> pick){
  host.removeAllViews();LinearLayout row=strip(host);
  Consumer<String> update=r->{pick.accept(r);batchRoles(host,r,pick);};
  row.addView(u.label("角色",12,SUB,true));u.space(row,6);
  row.addView(pill("不改",role==null,v->update.accept(null)));u.space(row,6);
  row.addView(pill("清除角色","".equals(role),v->update.accept("")));u.space(row,6);
  for(String n:activeRoles(u.db)){
   TextView item=pill(n,n.equals(role),v->update.accept(n.equals(role)?null:n));
   item.setOnLongClickListener(v->{roleForm(n,r->update.accept(n.equals(role)?r:role));return true;});
   row.addView(item);u.space(row,6);
  }
  row.addView(pill("+ 角色",false,v->roleForm("",update)));
 }
 void chip(LinearLayout slot,String name,boolean batch,Consumer<String> change){
  chip(slot,name,Calendar.getInstance(),batch,change);
 }
 void chip(LinearLayout slot,String name,Calendar day,boolean batch,Consumer<String> change){
  slot.removeAllViews();boolean selected=name!=null&&!name.isEmpty();
  Consumer<String> update=n->{change.accept(n);chip(slot,n,day,batch,change);};
  String caption=batch&&EACH_DAY.equals(name)?day==null?"按各笔日期":dateCode(day):name;
  TextView label=pill(selected?"# "+caption:batch?(name==null?"归入活动 · 不改":"清除活动"):"# 活动",selected,v->pickEvent(day,batch,update));
  label.setMaxWidth(u.dp(batch?190:selected?106:78));
  if(selected){
   LinearLayout box=u.layout(true);box.setBackground(u.box(GREEN,18));
   label.setPadding(u.dp(9),u.dp(7),0,u.dp(7));box.addView(label);
   TextView close=pill("×",true,v->update.accept(""));close.setContentDescription("清除本笔活动");box.addView(close);slot.addView(box);
  }else slot.addView(label);
 }
 static class Total{
  long cost;int count;String date="";
  final Map<String,Long> groups=new LinkedHashMap<>();
 }
 static class Book{
  JSONObject meta;
  final Map<String,Total> totals=new LinkedHashMap<>();
  final Map<String,LinkedHashSet<String>> roleEvents=new LinkedHashMap<>();
  final Map<String,LinkedHashSet<String>> eventRoles=new LinkedHashMap<>();
  final ArrayList<Entry> rows=new ArrayList<>();
  final String focus;
  Book(Store d,String name){
   focus=name;meta=metadata(d);
   for(Iterator<String> it=meta.keys();it.hasNext();)totals.put(it.next(),new Total());
  }
  boolean hasRoles(){
   for(String n:totals.keySet())if(!event(n)&&!archived(n))return true;
   return false;
  }
  boolean event(String n){JSONObject m=meta.optJSONObject(n);return m==null?eventRoles.containsKey(n)||!roleEvents.containsKey(n):!"role".equals(m.optString("kind"));}
  boolean archived(String n){JSONObject m=meta.optJSONObject(n);return m!=null&&m.optBoolean("archived");}
  LinkedHashSet<String> manualRoles(String n){
   JSONObject m=meta.optJSONObject(n);
   return new LinkedHashSet<>(names(m==null?null:m.optJSONArray("roles")));
  }
  ArrayList<String> roles(String n){
   LinkedHashSet<String> set=manualRoles(n);
   if(eventRoles.containsKey(n))set.addAll(eventRoles.get(n));
   return new ArrayList<>(set);
  }
  List<String> events(String role){
   LinkedHashSet<String> result=new LinkedHashSet<>();
   for(String n:totals.keySet())if(event(n)&&roles(n).contains(role))result.add(n);
   if(roleEvents.containsKey(role))result.addAll(roleEvents.get(role));
   return new ArrayList<>(result);
  }
  long perUse(String role){
   int n=events(role).size();
   Total t=totals.get(role);
   return n==0||t==null?0:Math.round(t.cost/(double)n);
  }
  void record(String key,Entry e,boolean include){
   Total t=totals.computeIfAbsent(key,k->new Total());
   if(key.equals(focus)){
    if(e.note==null)e.note="";
    if(e.category==null)e.category="待分类";
    rows.add(e);
   }
   t.count++;if(t.date.compareTo(e.date)<0)t.date=e.date;
   if(!"支出".equals(e.kind)||e.reimbursable&&!include)return;
   t.cost+=e.cents;
   String path=TextUtils.isEmpty(e.category)?e.cat():e.category;
   t.groups.put(path,t.groups.getOrDefault(path,0L)+e.cents);
  }
  // An imported role-only row may precede the pair that identifies it.
  // Resolve grouping once, after the same pass over local and mirrored rows.
  void finish(Store d){
   if(!roleEvents.isEmpty())meta=rememberTypes(d,eventRoles.keySet(),roleEvents.keySet());
   for(Map.Entry<String,Total> item:totals.entrySet()){
    boolean byParent=event(item.getKey());
    Map<String,Long> groups=item.getValue().groups;
    if(groups.isEmpty())continue;
    Map<String,Long> paths=new LinkedHashMap<>(groups);groups.clear();
    for(Map.Entry<String,Long> path:paths.entrySet()){
     String key=byParent?parent(path.getKey()):display(path.getKey());
     groups.put(key,groups.getOrDefault(key,0L)+path.getValue());
    }
   }
  }
  void add(Entry e,boolean include){
   String raw=e.project;if(raw==null||raw.isEmpty())return;
   String ev=decodeEvent(meta,raw),ro=decodeRole(meta,raw);
   if(!ev.isEmpty()&&!ro.isEmpty()){
    roleEvents.computeIfAbsent(ro,k->new LinkedHashSet<>()).add(ev);
    eventRoles.computeIfAbsent(ev,k->new LinkedHashSet<>()).add(ro);
   }
   if(!ev.isEmpty())record(ev,e,include);
   if(!ro.isEmpty()&&!ro.equals(ev))record(ro,e,include);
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
  report.book.finish(u.db);
  report.book.rows.sort((x,y)->(y.date+y.time).compareTo(x.date+x.time));return report.book;
 }
 // 单笔/批量选择活动：默认顶部一键使用当天日期活动（如 20270202），无需每次手动创建
 void pickEvent(Calendar day,boolean batch,Consumer<String> select){
  Book book=load("");
  boolean mixed=batch&&day==null;
  String defCode=mixed?"":dateCode(day),today=todayCode();
  LinearLayout b=body();Sheet p=new Sheet(u,"归入活动",mixed?"选中的账单跨越了多个日期":"未填写名称时默认以日期 "+defCode+" 作为活动",b);
  LinearLayout cards=u.layout(false);
  // 顶部快捷：默认日期活动（1 键选中 / 1 键开启今日自动归入）
  LinearLayout quick=u.layout(true);quick.setPadding(u.pad,u.dp(12),u.pad,u.dp(12));
  quick.setBackground(u.pressFillBg(MINT,MINT_DEEP,16));
  LinearLayout qText=u.layout(false);
  TextView code=u.label(mixed?"按各笔日期归入":defCode,15,GREEN_DARK,true);qText.addView(code);code.setOnClickListener(v->quick.performClick());
  qText.addView(u.label(mixed?"每笔使用自己的日期活动":defCode.equals(today)?"今天默认活动 · 点选直接归入":"所选日期活动 · 点选直接归入",12,SUB,false));
  u.fill(quick,qText);
  if(!batch&&defCode.equals(today)){
   boolean isActive=defCode.equals(active(u.db));
   quick.addView(pill(isActive?"结束自动":"今日自动归入",isActive,v->{
    if(!isActive&&!useDate(defCode))return;
    activate(u.db,isActive?"":defCode);
    p.dialog.dismiss();
    if(!isActive)select.accept(defCode);
    else if(u.addProject==null&&u.addStep==2)u.draw();
   }));
  }
  quick.setOnClickListener(v->{
   if(!batch&&!useDate(defCode))return;
   p.dialog.dismiss();select.accept(batch?EACH_DAY:defCode);
  });
  u.pressable(quick);cards.addView(quick);u.space(cards,10);

  int count=0;
  for(String n:book.sorted()){
   if(!book.event(n)||book.archived(n)||n.equals(defCode))continue;
   if(count==0){cards.addView(u.label("已有活动",13,MUTED,true));u.space(cards,6);}
   count++;Total t=book.totals.get(n);
   LinearLayout line=u.layout(true);line.setPadding(u.pad,u.dp(11),u.pad,u.dp(11));
   line.setBackground(u.pressFillBg(SUBTLE,MINT,15));
   LinearLayout text=u.layout(false);text.addView(u.label(n,15,INK,true));
   if(t.count>0)text.addView(u.label(t.count+" 笔"+(t.date.isEmpty()?"":" · "+t.date),12,MUTED,false));
   u.fill(line,text);
   boolean isActive=n.equals(active(u.db));
   if(!batch)line.addView(pill(isActive?"结束":"今日自动归入",isActive,v->{
    if(!book.meta.has(n))ensureEvent(u.db,n);
    activate(u.db,isActive?"":n);
    p.dialog.dismiss();
    if(!isActive)select.accept(n);
    else if(u.addProject==null&&u.addStep==2)u.draw();
   }));
   line.setOnClickListener(v->{p.dialog.dismiss();select.accept(n);});u.pressable(line);
   cards.addView(line);u.space(cards,6);
  }
  b.addView(cards);
  if(batch)p.action("不改",false,()->select.accept(null));
  p.action("清除活动",false,()->select.accept(""));
  p.action("+ 自定义活动",true,()->form(book,"",true,defCode,n->select.accept(n)));
  p.dialog.show();
 }
 // 统计 → 专题总览（角色改用多列流式胶囊，绝不一个占一行；活动支持一键开启今日日期活动）
 void pick(boolean batch,Consumer<String> select){
  if(select!=null){pickEvent(Calendar.getInstance(),batch,select);return;}
  Book book=load("");
  String today=todayCode();
  LinearLayout b=body();Sheet p=new Sheet(u,"专题账本",null,b);
  boolean[] archived={false};
  LinearLayout cards=u.layout(false);
  Runnable[] render={null};
  render[0]=()->{
   cards.removeAllViews();
   // 角色区：横向多列流式胶囊
   FlowWrap roleWrap=new FlowWrap(u,u.dp(8),u.dp(8));
   int rCount=0;
   for(String n:book.sorted()){
    if(book.event(n)||book.archived(n)!=archived[0])continue;
    rCount++;Total t=book.totals.get(n);
    String txt=t.cost>0?n+" · "+u.money(t.cost).replaceFirst("[.]00$",""):n;
    TextView chip=pill(txt,false,v->{p.dialog.dismiss();detail(n);});
    chip.setBackground(u.pressFillBg(MINT,MINT_DEEP,16));chip.setTextColor(GREEN_DARK);
    roleWrap.addView(chip);
   }
   if(rCount>0&&!archived[0]){
    TextView addRole=pill("+ 角色",false,v->roleForm("",n->{if(!n.isEmpty()){p.dialog.dismiss();pick(false,null);}}));
    roleWrap.addView(addRole);
   }
   if(rCount>0){
    cards.addView(u.label(archived[0]?"已归档 Cos 角色":"Cos 角色",15,INK,true));u.space(cards,8);
    cards.addView(roleWrap,u.size(-1,-2));u.space(cards,16);
   }
   // 活动区
   LinearLayout eHead=u.layout(true);
   u.fill(eHead,u.label(archived[0]?"已归档活动":"活动",15,INK,true));
   if(!archived[0]){
    boolean todayOn=today.equals(active(u.db));
    eHead.addView(pill(todayOn?"结束今日 "+today:"今日 "+today+" 自动归入",todayOn,v->{
     if(!todayOn&&!useDate(today))return;
     activate(u.db,todayOn?"":today);p.dialog.dismiss();u.draw();
    }));
   }
   cards.addView(eHead);u.space(cards,8);
   int eCount=0;
   for(String n:book.sorted()){
    if(!book.event(n)||book.archived(n)!=archived[0])continue;
    eCount++;Total t=book.totals.get(n);
    LinearLayout line=u.layout(true);line.setPadding(u.pad,u.dp(12),u.pad,u.dp(12));
    line.setBackground(u.pressFillBg(SUBTLE,MINT,15));
    LinearLayout text=u.layout(false);text.addView(u.label(n,15,INK,true));
    text.addView(u.label(t.count+" 笔"+(t.date.isEmpty()?"":" · "+t.date),12,MUTED,false));
    u.fill(line,text);
    line.addView(u.num(u.label(u.money(t.cost)+" ›",15,SPENT_TEXT,true)));
    line.setOnClickListener(v->{p.dialog.dismiss();detail(n);});u.pressable(line);
    cards.addView(line);u.space(cards,6);
   }
   if(eCount==0)cards.addView(u.label("暂无活动，记账时可一键选用当天日期活动（如 "+today+"）",13,MUTED,false));
  };
  if(book.totals.keySet().stream().anyMatch(book::archived)){
   TextView toggle=pill("已归档",false,null);
   toggle.setOnClickListener(v->{archived[0]=!archived[0];toggle.setText(archived[0]?"返回专题":"已归档");render[0].run();});
   b.addView(toggle);u.space(b,8);
  }
  b.addView(cards);render[0].run();
  p.action("+ 活动",true,()->form(book,"",true,today,n->detail(n)));
  p.dialog.show();
 }
 void form(Book book,String current,Consumer<String> done){
  form(book,current,!current.isEmpty()&&book.event(current),todayCode(),done);
 }
 void form(Book book,String current,boolean defaultEvent,String defaultDateCode,Consumer<String> done){
  boolean fresh=current.isEmpty();boolean[] event={fresh?defaultEvent:book.event(current)};
  LinearLayout b=body();
  EditText name=field(event[0]?(defaultDateCode.isEmpty()?"活动名称":"留空默认使用日期（如 "+defaultDateCode+"）"):"角色名称",current);
  if(fresh)b.addView(name);
  Sheet p=new Sheet(u,fresh?(event[0]?"新建活动":"新建角色"):current,null,b);
  LinkedHashSet<String> roles=book.manualRoles(current);
  Set<String> pinned=new HashSet<>(roles);
  LinearLayout opts=u.layout(true),links=u.layout(false);u.space(b,10);b.addView(opts);b.addView(links);
  Runnable[] render={null};
  render[0]=()->{
   opts.removeAllViews();links.removeAllViews();
   if(fresh&&!defaultEvent){
    name.setHint(event[0]?(defaultDateCode.isEmpty()?"活动名称":"留空默认使用日期（如 "+defaultDateCode+"）"):"角色名称");
    for(boolean ev:new boolean[]{false,true}){
     if(ev)u.space(opts,6);
     TextView t=pill(ev?"单次活动":"Cos 角色",event[0]==ev,v->{event[0]=ev;render[0].run();});
     u.fill(opts,t);
    }
   }
   if(!event[0]||(!book.hasRoles()&&pinned.isEmpty()))return;
   if(book.eventRoles.containsKey(current)){
    u.space(links,8);links.addView(u.label("随账单关联的角色会自动更新，点选后固定关联。",12,MUTED,false));
   }
   u.space(links,12);links.addView(u.label("Cos 角色 · 可选（多选）",13,SUB,true));u.space(links,8);
   FlowWrap wrap=new FlowWrap(u,u.dp(8),u.dp(8));
   for(String n:book.sorted())if(!book.event(n)&&(!book.archived(n)||pinned.contains(n))){
    boolean on=roles.contains(n);
    boolean linked=book.eventRoles.containsKey(current)&&book.eventRoles.get(current).contains(n);
    String caption=book.archived(n)?n+" · 已归档":linked&&!on?n+" · 随账单":n;
    TextView cb=pill(caption,on,v->{if(roles.contains(n))roles.remove(n);else roles.add(n);render[0].run();});
    wrap.addView(cb);
   }
   wrap.addView(pill("+ 角色",false,v->roleForm("",nr->{if(!nr.isEmpty()){roles.add(nr);book.totals.putIfAbsent(nr,new Total());try{book.meta.put(nr,new JSONObject().put("kind","role"));}catch(JSONException ignored){}render[0].run();}})));
   links.addView(wrap,u.size(-1,-2));
  };
  render[0].run();
  if(!fresh)p.action(book.archived(current)?"取消归档":"归档",false,()->{
   try{put(u.db,current,event[0],roles,!book.archived(current));done.accept(current);}catch(JSONException e){u.say("未能保存专题");}
  });
  p.button("保存",true).setOnClickListener(v->{
   String n=name.getText().toString().trim();
   if(fresh&&event[0]&&n.isEmpty())n=defaultDateCode;
   if(fresh&&!event[0]&&n.matches("[0-9]{8}")){name.setError("日期名称保留给活动");return;}
   if(fresh&&event[0]&&n.equals(defaultDateCode)&&book.totals.containsKey(n)){
    if(!book.event(n)){name.setError("该名称已用作角色名");return;}
    roles.addAll(book.manualRoles(n));
   }
   if(fresh&&(n.isEmpty()||n.length()>32||n.matches(".*[/／·\\p{Cntrl}].*")||(book.totals.containsKey(n)&&(!event[0]||!n.equals(defaultDateCode))))){
    name.setError("请填写不重复的名称，最多 32 个字");return;
   }
   try{put(u.db,n,event[0],roles,!fresh&&book.archived(n));p.dialog.dismiss();done.accept(n);}catch(JSONException e){u.say("未能保存专题");}
  });p.dialog.show();
 }
 void breakdown(LinearLayout b,Map<String,Long> groups,Consumer<String> select){breakdown(b,groups,u.subFilter,select);}
 void breakdown(LinearLayout b,Map<String,Long> groups,String selected,Consumer<String> select){
  if(groups.isEmpty())return;
  u.space(b,10);LinearLayout bar=u.layout(true);b.addView(bar,u.size(-1,u.dp(7)));
  LinearLayout row=strip(b);int i=0;
  for(String k:groups.keySet()){
   long cents=groups.get(k);int color=PALETTE[i++%PALETTE.length];
   View part=new View(u);part.setBackground(u.box(color,4));bar.addView(part,new LinearLayout.LayoutParams(0,-1,cents));
   boolean on=select!=null&&k.equals(selected);
   TextView t=pill((select==null?k:groupLabel(k))+" "+u.money(cents),on,v->{if(select!=null)select.accept(k);});
   if(!on){t.setTextColor(INK);t.setBackground(u.box(Icons.blend(color,WHITE,.85f),15));}
   row.addView(t);u.space(row,5);
   if(on)row.post(()->((HorizontalScrollView)row.getParent()).scrollTo(Math.max(0,t.getLeft()-u.dp(12)),0));
  }
 }
 void detail(String n){
  Book book=load(n);Total t=book.totals.get(n);if(t==null)return;
  boolean event=book.event(n);LinearLayout b=body();Sheet p=new Sheet(u,n,event?"单次活动":"角色装备",b);
  b.addView(u.num(u.label(u.money(t.cost),28,INK,true)));breakdown(b,t.groups,null);
  if(event&&!book.archived(n)){
   boolean active=n.equals(active(u.db));
   b.addView(pill(active?"结束今日自动归入":"今日自动归入",active,v->{
    if(!book.meta.has(n))ensureEvent(u.db,n);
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
    LinearLayout title=u.layout(false);title.addView(u.label(e.title(),14,INK,true));
    title.addView(u.label(e.date+" · "+badge(e.category,e.title())+(e.reimbursable?" · 报销":""),12,MUTED,false));
    u.fill(line,title);line.addView(u.num(u.label(e.kind+" "+u.money(e.cents),14,e.income()?GREEN:SPENT_TEXT,true)));
    line.setOnClickListener(v->{p.dialog.dismiss();u.entrySheets.editEntry(e);});rows.addView(line);
   }
   if(at[0]<book.rows.size())rows.addView(u.chip("再看 40 笔",v->{rows.removeView(v);more[0].run();}));
  };more[0].run();
  if(event&&!book.roles(n).isEmpty()){
   u.space(b,10);b.addView(u.label("Cos 角色",13,MUTED,true));u.space(b,6);
   FlowWrap roleWrap=new FlowWrap(u,u.dp(8),u.dp(8));
   for(String r:book.roles(n)){
    Total role=book.totals.get(r);
    String txt=role!=null?r+SEP+u.money(role.cost).replaceFirst("[.]00$",""):r;
    TextView link=pill(txt,false,v->{p.dialog.dismiss();detail(r);});
    link.setBackground(u.pressFillBg(MINT,MINT_DEEP,16));link.setTextColor(GREEN_DARK);
    roleWrap.addView(link);
   }
   b.addView(roleWrap,u.size(-1,-2));
  }
  p.action("‹ 专题",false,()->pick(false,null));
  p.action(event&&book.hasRoles()?"编辑 / 关联角色":"编辑",true,()->form(book,n,event,todayCode(),this::detail));p.dialog.show();
 }
}
