package cn.qingjian.book;
import java.util.*;
import static cn.qingjian.book.Screen.*;

// Capture filters once on the UI thread. A worker never reads a changing View.
final class LedgerQuery {
 final Store db;
 final int tab,period;
 final boolean statsIncome,include;
 final String query,flow;
 final Calendar month;
 final String[] range,previous;
 final String today;
 String filter,subFilter,thirdFilter,fallbackMessage="";
 int limit;
 LedgerQuery(Screen s){
  db=s.db;tab=s.tab;period=s.period;statsIncome=s.statsIncome;
  include=db.includeReimbursable();query=s.query;flow=s.flow;
  month=(Calendar)s.month.clone();filter=s.filter;subFilter=s.subFilter;thirdFilter=s.thirdFilter;limit=s.limit;
  range=s.globalSearch()?new String[]{"0000-00-00","9999-99-99"}:s.periodRange(month,tab==1?period:MONTHLY);
  today=s.fmt("yyyy-MM-dd",new Date());
  if(tab==1){
   Calendar prior=(Calendar)month.clone();
   prior.add(period==DAILY?Calendar.DATE:period==MONTHLY?Calendar.MONTH:Calendar.YEAR,-1);
   previous=s.periodRange(prior,period);
  }else previous=null;
 }
 boolean large(){
  return LedgerRows.large(db,range)||(previous!=null&&LedgerRows.large(db,previous))||
    (tab==0&&query.isEmpty()&&!coversToday()&&LedgerRows.large(db,new String[]{today,today}));
 }
 boolean coversToday(){return range[0].compareTo(today)<=0&&range[1].compareTo(today)>=0;}
 void applyTo(Screen s){s.filter=filter;s.subFilter=subFilter;s.thirdFilter=thirdFilter;s.limit=limit;}
 Report read(boolean render){
  Report report=load(true);
  if(render&&previous!=null){
   Report prior=new Report();prior.include=include;prior.totalsOnly=true;
   loadRange(prior,previous);report.previous=statsIncome?prior.earn:prior.gross;
  }
  if(render&&tab==0&&query.isEmpty()&&!coversToday()){
   Report day=new Report();day.include=include;day.totalsOnly=true;
   loadRange(day,new String[]{today,today});report.dailySpend.put(today,day.gross);
  }
  return report;
 }
 private Report load(boolean recover){
  Report a=new Report();a.include=include;
  if(tab==CALENDAR)a.calendar=new DayBook(month);
  loadRange(a,range);
  if(recover&&tab==1&&!filter.isEmpty()&&a.hits==0){
   String missing,landed;
   if(!a.groups.containsKey(filter)){missing=filter;filter=subFilter=thirdFilter="";landed="总览";}
   else if(!subFilter.isEmpty()&&!a.parts.containsKey(subFilter)){missing=Topics.groupLabel(subFilter);subFilter=thirdFilter="";landed=filter;}
   else{missing=Topics.groupLabel(thirdFilter);thirdFilter="";landed=filter+" › "+Topics.groupLabel(subFilter);}
   fallbackMessage="本期没有「"+missing+"」记录，已返回"+landed;
   limit=40;
   return load(false);
  }
  a.keys=new ArrayList<>(a.groups.keySet());a.keys.sort((x,y)->Long.compare(a.groups.get(y),a.groups.get(x)));
  return a;
 }
 void loadRange(Report a,String[] dates){LedgerRows.visit(db,dates,row->accept(a,row));}
 static final Comparator<Entry> NEWEST=(x,y)->{
  int day=y.date.compareTo(x.date);
  if(day!=0)return day;
  int time=Objects.toString(y.time,"").compareTo(Objects.toString(x.time,""));
  return time!=0?time:y.id.compareTo(x.id);
 };
 void accept(Report a,Entry e){
  if(a.book!=null){a.book.add(e,a.include);return;}
  if(tab==0&&!SearchPanel.matches(e,query))return;
  boolean excluded=e.reimbursable&&!a.include;
  // Keep the transaction and its date visible even when excluded from spending.
  if(a.calendar!=null&&!a.calendar.add(e.date,excluded?"":e.kind,e.cents))return;
  if(e.reimbursable)a.eligible+=e.cents;
  a.count++;if(!excluded)a.cost+=e.net();if(e.kind.equals("收入"))a.earn+=e.cents;
  if("收入".equals(e.kind))a.inCount++;else if("支出".equals(e.kind))a.outCount++;
  if(!excluded&&"支出".equals(e.kind)){
   a.gross+=e.cents;
   if(tab==0)a.dailySpend.put(e.date,a.dailySpend.getOrDefault(e.date,0L)+e.cents);
  }else if("退款".equals(e.kind))a.refund+=e.cents;
  if(a.totalsOnly)return;
  if(tab==1){
   if(excluded||!(statsIncome?"收入":"支出").equals(e.kind))return;
   a.groups.merge(e.cat(),e.cents,Long::sum);
   int index=-1;
   if(period==DAILY){
    if(e.time!=null&&e.time.indexOf(':')>0){
     try{index=Integer.parseInt(e.time.substring(0,e.time.indexOf(':')));}catch(NumberFormatException ignored){}
    }
    if(index<0||index>=24){a.unknownTime+=e.cents;index=-1;}
   }else index=Integer.parseInt(period==YEARLY?e.date.substring(5,7):e.date.substring(8))-1;
   if(index>=0&&index<a.days.length)a.days[index]+=e.cents;
   if(filter.isEmpty()||!filter.equals(e.cat()))return;
   String part=Topics.group(e.category,1);
   a.parts.put(part,a.parts.getOrDefault(part,0L)+e.cents);
   if(!subFilter.isEmpty()){
    if(!part.equals(subFilter))return;
    String leaf=Topics.group(e.category,2);
    a.thirds.put(leaf,a.thirds.getOrDefault(leaf,0L)+e.cents);
    if(!thirdFilter.isEmpty()&&!thirdFilter.equals(leaf))return;
   }
  }else{
   if(!excluded&&"支出".equals(e.kind))a.groups.merge(e.cat(),e.cents,Long::sum);
   if(tab==0&&!flow.equals("all")&&!(flow.equals("in")?"收入":"支出").equals(e.kind))return;
   if(!filter.isEmpty()&&(!e.expense()||!filter.equals(e.cat())))return;
  }
  a.hits++;int pos=Collections.binarySearch(a.list,e,NEWEST);
  pos=pos<0?-pos-1:pos;
  if(pos<limit){a.list.add(pos,e);if(a.list.size()>limit)a.list.remove(limit);}
 }
}
