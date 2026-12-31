package cn.qingjian.book;
import java.util.*;

// 删除只影响新账单可选择的分类，保留旧分类名称、排序和图标。
final class Categories{
 final LinkedHashSet<String> names=new LinkedHashSet<>();
 final LinkedHashSet<String> expenseNames=new LinkedHashSet<>();
 final LinkedHashSet<String> incomeNames=new LinkedHashSet<>();
 final Set<String> removed;
 Categories(Collection<String> customOut,Collection<String> customIn,Collection<String> hidden){
  for(String[] row:Journal.categories){names.add(row[0]);expenseNames.add(row[0]);}
  for(String[] row:Journal.incomeCats){names.add(row[0]);incomeNames.add(row[0]);}
  names.addAll(customOut);names.addAll(customIn);
  // 自定义分类只进入创建时所属的一侧
  expenseNames.addAll(customOut);
  incomeNames.addAll(customIn);
  removed=new LinkedHashSet<>(hidden);
 }
 String[] list(boolean archived){
  ArrayList<String> result=new ArrayList<>();
  for(String n:names)if(removed.contains(n)==archived)result.add(n);
  return result.toArray(new String[0]);
 }
 // 按记一笔的支出/收入切换过滤默认分类
 String[] list(boolean income,boolean archived){
  LinkedHashSet<String> source=income?incomeNames:expenseNames;
  ArrayList<String> result=new ArrayList<>();
  for(String n:source)if(removed.contains(n)==archived)result.add(n);
  return result.toArray(new String[0]);
 }
 String error(String name,boolean income){
  if(name.isEmpty())return "请填写分类名称";
  if(name.codePointCount(0,name.length())>12)return "分类名称最多 12 个字";
  if(name.indexOf('/')>=0||name.indexOf('／')>=0||name.equals("待分类")||name.matches(".*\\p{Cntrl}.*"))return "请换一个分类名称，不要使用斜杠或保留名称";
  // 基础分类两边都不能占用
  for(String[] row:Journal.categories)if(row[0].equalsIgnoreCase(name))return "已有同名分类";
  for(String[] row:Journal.incomeCats)if(row[0].equalsIgnoreCase(name))return "已有同名分类";
  // 自定义重名只查同一侧；已被删除（隐藏）的同名分类允许重新添加并自动恢复
  for(String n:income?incomeNames:expenseNames)if(n.equalsIgnoreCase(name)&&!removed.contains(n))return "已有同名分类";
  return null;
 }
 static String recognized(String name,Set<String> removed){
  if(name==null||name.isEmpty())return "待分类";
  int slash=name.indexOf('/');
  return removed.contains(slash<0?name:name.substring(0,slash))?"待分类":name;
 }
}
