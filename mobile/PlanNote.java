package cn.qingjian.book;

import android.widget.*;
import java.util.*;
import org.json.JSONArray;
import static cn.qingjian.book.Screen.*;

// Keep the tier outside the editable text. Only the ordinary, readable note is
// saved or synced, so old clients still see "ChatGPT Pro · 月付".
final class PlanNote extends EditText {
 final Screen ui;
 String product="",tier="",hint="添加备注";
 Runnable onChange=()->{};
 PlanNote(Screen ui,String path,String raw){
  super(ui);this.ui=ui;
  product=product(path);
  String note=Topics.memo(path,raw);
  if(!product.isEmpty())for(String name:choices(ui.db,product)){
   String prefix=product+" "+name;
   if(note.equals(prefix)||note.startsWith(prefix+Topics.SEP)){
    tier=name;note=note.length()==prefix.length()?"":note.substring(prefix.length()+Topics.SEP.length());break;
   }
  }
  setText(note);
 }
 static String product(String path){
  if(!"AI".equalsIgnoreCase(Topics.level(path,1))||Topics.level(path,2).isEmpty())return "";
  String name=Topics.leaf(path);
  return "算力".equals(name)?"":name;
 }
 static String key(String name){return "planNames."+name.toLowerCase(Locale.ROOT);}
 static List<String> presets(String name){
  switch(name.toLowerCase(Locale.ROOT)){
   case "chatgpt":return Arrays.asList("Plus","Pro");
   case "gemini":return Arrays.asList("Pro","Ultra");
   case "claude":return Arrays.asList("Pro","Max");
   default:return Collections.emptyList();
  }
 }
 static List<String> choices(Store db,String product){
  String raw=db.prefs.getString(key(product),null);
  if(raw!=null)try{return Topics.names(new JSONArray(raw));}catch(org.json.JSONException ignored){}
  return new ArrayList<>(presets(product));
 }
 static void excludePlans(Store db,String root,Set<String> labels){
  if(!Topics.subs(db,root).contains("AI"))return;
  for(String product:Topics.subs(db,root+"/AI")){
   Set<String> names=new HashSet<>(presets(product));names.addAll(choices(db,product));
   for(String name:names)labels.add(product+" "+name);
  }
 }
 String value(){
  String extra=getText().toString().trim();
  if(tier.isEmpty())return extra;
  return product+" "+tier+(extra.isEmpty()?"":Topics.SEP+extra);
 }
 void bind(String path,boolean income){
  String next=income?"":product(path);
  if(!next.equals(product)){
   // Snapshot the full label before clearing the tier. Watchers must see it only once.
   String keep=income&&!tier.isEmpty()?value():null;
   tier="";product=next;
   if(keep!=null)setText(keep);
  }
  hint=path!=null&&path.contains("/")?"留空显示 "+Topics.leaf(path):"添加备注";
  setHint(hint);
  onChange.run();
 }
 void render(LinearLayout row){
  row.removeAllViews();
  if(product.isEmpty())return;
  setHint(tier.isEmpty()?hint:"留空显示 "+product+" "+tier);
  TextView label=ui.label("档位",12,MUTED,true);row.addView(label);ui.space(row,7);
  List<String> names=choices(ui.db,product);
  if(!tier.isEmpty()&&!names.contains(tier))names.add(tier);
  for(String name:names){
   TextView chip=ui.topics.pill(name,name.equals(tier),v->{
    tier=tier.equals(name)?"":name;onChange.run();render(row);
   });
   chip.setContentDescription(product+" "+name);
   chip.setOnLongClickListener(v->{
    Sheet.confirm(ui,"移除「"+name+"」？","仅从 "+product+" 的快捷档位中移除，已保存的账单不变。","移除",()->{
     names.remove(name);save(names);
     if(name.equals(tier))tier="";
     onChange.run();render(row);
    });
    return true;
   });
   row.addView(chip);ui.space(row,6);
  }
  row.addView(ui.topics.pill("+ 档位",false,v->{
   LinearLayout body=ui.topics.body();EditText input=ui.topics.field("档位名称","");body.addView(input);
   Sheet sheet=new Sheet(ui,"添加档位",product,body);
   sheet.button("保存",true).setOnClickListener(ok->{
    String name=input.getText().toString().trim();
    if(name.isEmpty()||name.length()>16||name.matches(".*[/／·\\p{Cntrl}].*")){
     input.setError("请填写 1 至 16 个字，不含斜杠或间隔号");return;
    }
    for(String old:names)if(old.equalsIgnoreCase(name)){input.setError("已有该档位");return;}
    names.add(name);save(names);tier=name;sheet.dialog.dismiss();onChange.run();render(row);
   });
   sheet.dialog.show();
  }));
 }
 void save(List<String> names){
  ui.db.prefs.edit().putString(key(product),new JSONArray(names).toString()).apply();
 }
}
