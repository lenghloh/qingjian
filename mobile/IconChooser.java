package cn.qingjian.book;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.Arrays;
import static cn.qingjian.book.Screen.*;

// 只实例化当前页可见的矢量图标。分组和页码均不作为交易数据保存。
final class IconChooser extends Dialog{
 final Screen s;
 final String selected;
 final Screen.Pick pick;
 final String[][] groups=IconCatalog.KEYS;
 final ImageView[] shortcuts=new ImageView[groups.length];
 final HorizontalScrollView strip;
 final LinearLayout tabs;
 final GridView grid;
 final TextView pageNumber;
 int page;
 IconChooser(Screen owner,String current,String category,Screen.Pick onPick){
  super(owner);
  s=owner;selected=current;pick=onPick;
  requestWindowFeature(Window.FEATURE_NO_TITLE);
  Window w=getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  LinearLayout body=s.layout(false);body.setBackground(s.box(WHITE,24));
  int p=s.dp(14);body.setPadding(p,p,p,s.dp(8));
  LinearLayout head=s.layout(true);head.setPadding(s.dp(5),0,0,0);
  s.fill(head,s.label("选择图标",20,INK,true));
  head.addView(s.pillBtn("取消",v->dismiss()));body.addView(head);s.space(body,12);
  strip=new HorizontalScrollView(s);strip.setHorizontalScrollBarEnabled(false);
  tabs=s.layout(true);strip.addView(tabs);body.addView(strip,s.size(-1,-2));
  int start=0;
  for(int i=0;i<groups.length;i++){
   final int group=i;
   if(selected.isEmpty()?category.equals(IconCatalog.GROUPS[i]):Arrays.asList(groups[i]).contains(selected))start=i;
   ImageView item=new ImageView(s);shortcuts[i]=item;
   item.setContentDescription(IconCatalog.GROUPS[i]+"图标组");
   item.setImageDrawable(Icons.vector(s,groups[i][0],SUB));
   item.setPadding(s.dp(11),s.dp(11),s.dp(11),s.dp(11));
   item.setOnClickListener(v->showGroup(group));tabs.addView(item,s.size(s.dp(46),s.dp(46)));s.space(tabs,5);
  }
  s.space(body,12);View line=new View(s);line.setBackgroundColor(LINE);body.addView(line,s.size(-1,Math.max(1,s.dp(1))));s.space(body,10);
  grid=new GridView(s);
  grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(s.dp(50));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
  grid.setHorizontalSpacing(s.dp(5));grid.setVerticalSpacing(s.dp(6));
  grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
  grid.setOnItemClickListener((parent,v,pos,id)->{String key=groups[page][pos];dismiss();pick.run(key);});
  grid.setAdapter(new BaseAdapter(){
   public int getCount(){return groups[page].length;}
   public String getItem(int pos){return groups[page][pos];}
   public long getItemId(int pos){return pos;}
   public View getView(int pos,View convert,ViewGroup parent){
    ImageView cell=(ImageView)convert;
    if(cell==null){
     cell=new ImageView(s);cell.setLayoutParams(new AbsListView.LayoutParams(-1,s.dp(54)));
     int b=s.dp(13);cell.setPadding(b,b,b,b);
    }
    String key=getItem(pos);boolean on=key.equals(selected);
    cell.setContentDescription(IconCatalog.GROUPS[page]+"图标 "+(pos+1)+(on?"，已选择":""));
    cell.setBackground(on?s.strokeBox(MINT,GREEN,1.5f,15):s.pressFillBg(BG,0x240d6b5d,15));
    cell.setImageDrawable(Icons.vector(s,key,on?GREEN:INK));
    return cell;
   }
  });
  body.addView(grid,new LinearLayout.LayoutParams(-1,0,1));s.space(body,8);
  LinearLayout foot=s.layout(true);
  TextView prev=s.chip("‹",v->showGroup(page-1)),next=s.chip("›",v->showGroup(page+1));
  prev.setContentDescription("上一组");next.setContentDescription("下一组");
  prev.setTextSize(22);next.setTextSize(22);
  pageNumber=s.label("",14,SUB,true);pageNumber.setGravity(Gravity.CENTER);
  foot.addView(prev,s.size(s.dp(60),s.dp(46)));s.fill(foot,pageNumber);foot.addView(next,s.size(s.dp(60),s.dp(46)));
  body.addView(foot);
  setContentView(body);setCanceledOnTouchOutside(true);
  int height=s.getWindow().getDecorView().getHeight();
  if(height<=0)height=s.getResources().getDisplayMetrics().heightPixels;
  w.setLayout(Math.min(s.dp(490),s.getResources().getDisplayMetrics().widthPixels-s.dp(20)),Math.min(s.dp(665),(int)(height*0.84f)));
  showGroup(start);
  final float[] down=new float[2];
  grid.setOnTouchListener((v,e)->{
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN){down[0]=e.getX();down[1]=e.getY();}
   if(e.getActionMasked()==MotionEvent.ACTION_UP){
    float dx=e.getX()-down[0],dy=e.getY()-down[1];
    if(Math.abs(dx)>s.dp(62)&&Math.abs(dx)>2*Math.abs(dy)){
     MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);grid.onTouchEvent(cancel);cancel.recycle();
     showGroup(page+(dx<0?1:-1));return true;
    }
   }
   return false;
  });
 }
 void showGroup(int index){
  page=Math.floorMod(index,groups.length);
  for(int i=0;i<shortcuts.length;i++){
   boolean on=i==page;
   ImageView tab=shortcuts[i];tab.setSelected(on);tab.setColorFilter(on?WHITE:SUB);
   tab.setBackground(s.pressFillBg(on?GREEN:SUBTLE,0x200d6b5d,15));
  }
  pageNumber.setText((page+1)+"  /  "+groups.length);
  ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();
  int selectedIndex=Arrays.asList(groups[page]).indexOf(selected);
  grid.setSelection(Math.max(0,selectedIndex));
  strip.post(()->{
   View tab=shortcuts[page];strip.smoothScrollTo(tab.getLeft()-(strip.getWidth()-tab.getWidth())/2,0);
  });
 }
}
