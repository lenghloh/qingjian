package cn.qingjian.book;

import android.animation.*;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.qingjian.book.CategoryOrder.COLS;

// All cells share a parent so they can cross rows without clipping or rebuilding the screen.
final class CategoryGrid extends ViewGroup{
 private final Screen s;
 private final ScrollView scroll;
 private final ArrayList<String> names;
 private final ArrayList<View> cells=new ArrayList<>();
 private final Drawable gap;
 private final int[] location=new int[2];
 private final int slop;
 private int width,height,from=-1,to=-1;
 private float downX,downY,rawX,rawY,grabX,grabY;
 private boolean touching,moved,longPressCancelled;
 private View held;
 private int edgeStep;
 private final Map<View,ValueAnimator> shifts=new IdentityHashMap<>();

 CategoryGrid(Screen screen,ScrollView viewport,String[] order){
  super(screen);s=screen;scroll=viewport;
  slop=ViewConfiguration.get(s).getScaledTouchSlop();
  names=new ArrayList<>(Arrays.asList(order));
  gap=s.strokeBox(Screen.MINT,Screen.MINT_DEEP,1.5f,16);
  setClipChildren(false);setClipToPadding(false);
  for(String name:order){
   LinearLayout cell=s.layout(false);cell.setGravity(Gravity.CENTER_HORIZONTAL);
   cell.setPadding(s.dp(2),s.dp(9),s.dp(2),s.dp(9));
   cell.setBackground(s.pressFillBg(0x00000000,0x140d6b5d,14));
   cell.addView(new Icons.CatIcon(s,name,s.catColor(name)),s.size(s.dp(46),s.dp(46)));
   s.space(cell,6);
   TextView title=s.label(name,12,Screen.INK,false);title.setGravity(Gravity.CENTER);s.fit(title);
   cell.addView(title,s.size(-1,-2));
   cell.setContentDescription(name);
   cell.setOnClickListener(v->{s.addCat=name;s.addStep=2;s.draw();});
   cell.setOnLongClickListener(v->{
    if(!touching){edit(name);return true;}
    if(longPressCancelled)return true;
    begin(v);return true;
   });
   s.pressable(cell);cells.add(cell);addView(cell);
  }
 }
 private void edit(String name){s.categoryForm(name,s.incomeSide(),s::draw);}
 private int left(int index){return index%COLS*width;}
 private int top(int index){return index/COLS*height;}
 @Override protected void onMeasure(int ws,int hs){
  int available=MeasureSpec.getSize(ws);width=Math.max(1,available/COLS);
  int childWidth=MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY);
  height=s.dp(84);
  for(int i=0;i<getChildCount();i++){
   View child=getChildAt(i);
   child.measure(childWidth,MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
   height=Math.max(height,child.getMeasuredHeight());
  }
  setMeasuredDimension(available,resolveSize(height*((getChildCount()+COLS-1)/COLS),hs));
 }
 private void place(View view,int i){
  int l=left(i),t=top(i);
  view.layout(l,t,l+width,t+height);
 }
 @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
  for(int i=0;i<cells.size();i++)place(cells.get(i),i);
  // “添加分类” 始终在最后，不参与拖动。
  if(getChildCount()>cells.size())place(getChildAt(cells.size()),cells.size());
 }
 @Override protected void dispatchDraw(Canvas c){
  if(held!=null){
   int l=left(to),t=top(to),p=s.dp(3);
   gap.setBounds(l+p,t+p,l+width-p,t+height-p);gap.draw(c);
  }
  super.dispatchDraw(c);
 }
 private void begin(View cell){
  if(held!=null||!isAttachedToWindow()||width==0||height==0)return;
  from=cells.indexOf(cell);if(from<0)return;
  cancelShift(cell);
  to=from;held=cell;moved=false;
  requestDisallowInterceptTouchEvent(true);
  getLocationOnScreen(location);
  grabX=rawX-location[0]-cell.getX();grabY=rawY-location[1]-cell.getY();
  downX=rawX;downY=rawY;
  cell.animate().cancel();cell.setPressed(false);
  cell.setBackground(s.strokeBox(Screen.WHITE,Screen.MINT_DEEP,1,16));
  cell.setTranslationZ(s.dp(8));
  if(s.animEnabled())cell.animate().scaleX(1.06f).scaleY(1.06f).setDuration(150).setInterpolator(Screen.EASE_OUT).start();
  invalidate();
 }
 @Override public boolean dispatchTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){
   if(held!=null)finish(false);
   touching=true;longPressCancelled=false;downX=e.getRawX();downY=e.getRawY();
  }
  rawX=e.getRawX();rawY=e.getRawY();
  if(held==null){
   if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)touching=false;
   if(touching&&!longPressCancelled&&(action==MotionEvent.ACTION_POINTER_DOWN||
     (action==MotionEvent.ACTION_MOVE&&Math.hypot(rawX-downX,rawY-downY)>slop))){
    longPressCancelled=true;
    for(View cell:cells)cell.cancelLongPress();
   }
   return super.dispatchTouchEvent(e);
  }
  if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
   if(!moved&&Math.hypot(rawX-downX,rawY-downY)>slop)moved=true;
   if(moved)track();
   if(action==MotionEvent.ACTION_MOVE)return true;
  }
  if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
   // Release Android's original touch target without generating a click.
   MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
   try{super.dispatchTouchEvent(cancel);}finally{cancel.recycle();}
   finish(action==MotionEvent.ACTION_UP);
  }
  return true;
 }
 private static float clamp(float v,float max){
  return Math.max(0,Math.min(max,v));
 }
 private void track(){
  getLocationOnScreen(location);
  float x=clamp(rawX-location[0]-grabX,getWidth()-width);
  float y=clamp(rawY-location[1]-grabY,getHeight()-height);
  held.setX(x);held.setY(y);
  int target=CategoryOrder.target(x+width/2f,y+height/2f,width,height,cells.size(),to);
  if(target!=to){
   int old=to;to=target;
   for(int i=Math.min(old,to);i<=Math.max(old,to);i++){
    if(i==from)continue;
    int next=CategoryOrder.slot(i,from,to);
    slide(cells.get(i),left(next)-left(i),top(next)-top(i),190);
   }
   invalidate();
  }
  scroll.getLocationOnScreen(location);
  float inside=rawY-location[1],edge=Math.min(s.dp(58),scroll.getHeight()/4f);
  float push=inside<edge?inside-edge:Math.max(0,inside-scroll.getHeight()+edge);
  if((push>0&&y>=getHeight()-height)||(push<0&&y<=0))push=0;
  int pixels=Math.round(Math.max(-1,Math.min(1,push/Math.max(1,edge)))*s.dp(11));
  if(edgeStep==0&&pixels!=0)postOnAnimation(autoScroll);
  edgeStep=pixels;
 }
 private final Runnable autoScroll=new Runnable(){
  public void run(){
   if(held==null||!moved||edgeStep==0)return;
   int before=scroll.getScrollY();
   scroll.scrollBy(0,edgeStep);
   edgeStep=0;
   if(scroll.getScrollY()!=before)track();
  }
 };
 // Keep translation separate from press feedback. A second touch must not freeze a sliding cell.
 private void cancelShift(View cell){
  ValueAnimator old=shifts.remove(cell);
  if(old!=null)old.cancel();
 }
 private void slide(View cell,float dx,float dy,int duration){
  cancelShift(cell);
  float startX=cell.getTranslationX(),startY=cell.getTranslationY();
  if(!s.animEnabled()||(startX==dx&&startY==dy)){
   cell.setTranslationX(dx);cell.setTranslationY(dy);return;
  }
  ValueAnimator motion=ValueAnimator.ofFloat(0,1);
  motion.setInterpolator(Screen.EASE_OUT);motion.setDuration(duration);
  motion.addUpdateListener(a->{
   float f=a.getAnimatedFraction();
   cell.setTranslationX(startX+(dx-startX)*f);
   cell.setTranslationY(startY+(dy-startY)*f);
  });
  motion.addListener(new AnimatorListenerAdapter(){
   @Override public void onAnimationEnd(Animator a){
    if(shifts.get(cell)==a)shifts.remove(cell);
   }
  });
  shifts.put(cell,motion);motion.start();
 }
 private void finish(boolean commit){
  if(held==null)return;
  removeCallbacks(autoScroll);edgeStep=0;
  View lifted=held;held=null;touching=false;
  requestDisallowInterceptTouchEvent(false);
  String name=names.get(from);
  int first=Math.min(from,to),last=Math.max(from,to);
  if(commit&&moved&&CategoryOrder.move(names,from,to)){
   CategoryOrder.move(cells,from,to);
   s.saveOrder(names);
  }
  lifted.setBackground(s.pressFillBg(0x00000000,0x140d6b5d,14));
  lifted.animate().cancel();lifted.setTranslationZ(0);
  if(s.animEnabled())lifted.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(Screen.EASE_OUT).start();
  else{lifted.setScaleX(1);lifted.setScaleY(1);}
  // Preserve the current visual position across the change in layout slots, even on reversal.
  for(int i=first;i<=last;i++){
   View cell=cells.get(i);
   float x=cell.getX(),y=cell.getY();
   place(cell,i);cell.setX(x);cell.setY(y);
   slide(cell,0,0,cell==lifted?260:190);
  }
  from=to=-1;invalidate();
  if(commit&&!moved&&isAttachedToWindow())edit(name);
 }
 @Override public void onWindowFocusChanged(boolean focused){
  super.onWindowFocusChanged(focused);
  if(!focused)finish(false);
 }
 @Override protected void onDetachedFromWindow(){
  finish(false);removeCallbacks(autoScroll);
  for(View cell:cells){
   cancelShift(cell);cell.animate().cancel();
   cell.setTranslationX(0);cell.setTranslationY(0);cell.setTranslationZ(0);
   cell.setScaleX(1);cell.setScaleY(1);
  }
  super.onDetachedFromWindow();
 }
}
