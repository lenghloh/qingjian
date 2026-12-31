package cn.qingjian.book;
import ai.onnxruntime.*;
import java.util.*;
import java.nio.*;

final class Vision implements AutoCloseable {
 final OrtEnvironment env=OrtEnvironment.getEnvironment();
 final OrtSession det,rec;
 final String[] keys;
 Vision(String detect,String recognize)throws Exception{
  try(OrtSession.SessionOptions opt=new OrtSession.SessionOptions()){
   opt.setIntraOpNumThreads(2);opt.setInterOpNumThreads(1);
   opt.setCPUArenaAllocator(false);opt.setMemoryPatternOptimization(false);
   det=env.createSession(detect,opt);
   try{rec=env.createSession(recognize,opt);}catch(Exception ex){det.close();throw ex;}
   try{
    String labels=rec.getMetadata().getCustomMetadata().get("character");
    if(labels==null)throw new IllegalArgumentException("Missing alphabet");
    keys=labels.replace("\r","").split("\n");
   }catch(Exception ex){close();throw ex;}
  }
 }
 public void close()throws OrtException{try{rec.close();}finally{det.close();}}
 static class Box{
  int l,t,r,b;
  Box(int x,int y){l=r=x;t=b=y;}
  int y(){return (t+b)/2;}
  int h(){return b-t+1;}
 }
 static ArrayList<Box> boxes(FloatBuffer score,int w,int h){
  int len=w*h;
  byte[] mask=new byte[len];
  for(int i=0;i<len;i++)if(score.get(i)>.29f)mask[i]=1;
  ArrayList<Box> result=new ArrayList<>();
  int[] q=new int[Math.min(80000,len)];
  for(int k=0;k<len&&result.size()<220;k++){
   if(mask[k]==0)continue;
   int size=1;q[0]=k;mask[k]=0;Box box=new Box(k%w,k/w);float sum=0;
   for(int i=0;i<size;i++){
    int a=q[i],x=a%w,y=a/w;sum+=score.get(a);
    box.l=Math.min(box.l,x);box.r=Math.max(box.r,x);box.t=Math.min(box.t,y);box.b=Math.max(box.b,y);
    for(int yy=Math.max(0,y-1);yy<=Math.min(h-1,y+1);yy++)
     for(int j=yy*w+Math.max(0,x-2);j<=yy*w+Math.min(w-1,x+2);j++)if(mask[j]!=0&&size<q.length){q[size++]=j;mask[j]=0;}
   }
   if(size<14||sum/size<.46||box.h()<4||box.r-box.l<4||box.h()>150)continue;
   result.add(box);
  }
  result.sort(Comparator.comparingInt(Box::y));
  return result;
 }
 static void put(FloatBuffer b,int i,int n,int pixel){
  for(int c=0;c<3;c++)b.put(i+c*n,((pixel>>(16-8*c))&255)/127.5f-1f);
 }
 FloatBuffer run(OrtSession model,FloatBuffer input,int h,int w)throws OrtException{
  try(OnnxTensor t=OnnxTensor.createTensor(env,input,new long[]{1,3,h,w});
      OrtSession.Result res=model.run(Collections.singletonMap(model.getInputNames().iterator().next(),t))){
   return ((OnnxTensor)res.get(0)).getFloatBuffer();
  }
 }
 String read(int[] p,int w,int h,Box box)throws Exception{
  int dy=(int)(box.h()*.82),dx=(int)(box.h()*.83);
  int l=Math.max(0,box.l-dx),r=Math.min(w,box.r+dx+1),t=Math.max(0,box.t-dy),b=Math.min(h,box.b+dy+1);
  int nw=Math.max(8,Math.min(896,(r-l)*48/(b-t))),tw=Math.max(96,(nw+31)/32*32),n=tw*48;
  FloatBuffer buf=FloatBuffer.allocate(n*3);
  for(int y=0;y<48;y++)for(int x=0;x<nw;x++)put(buf,y*tw+x,n,p[(t+y*(b-t)/48)*w+l+x*(r-l)/nw]);
  FloatBuffer out=run(rec,buf,48,tw);
  int steps=tw/8,count=out.limit()/steps;
  if(count*steps!=out.limit()||count<100)throw new IllegalStateException("Unexpected output "+out.limit()+" w "+tw);
  StringBuilder s=new StringBuilder();int prev=0;float conf=0;int chars=0;
  for(int i=0;i<out.limit();i+=count){
   int at=0;float best=out.get(i);
   for(int j=1;j<count;j++)if(out.get(i+j)>best){best=out.get(i+j);at=j;}
   if(at!=prev&&at>0){s.append(at<=keys.length?keys[at-1]:" ");conf+=best;chars++;}
   prev=at;
  }
  return chars==0||conf/chars<.56?"":s.toString().trim();
 }
 String tile(int[] p,int w,int h,int first,int end)throws Exception{
  int n=w*h;FloatBuffer input=FloatBuffer.allocate(3*n);
  for(int i=0;i<n;i++)put(input,i,n,p[i]);
  ArrayList<Box> boxes=boxes(run(det,input,h,w),w,h);
  StringBuilder s=new StringBuilder();
  for(int i=0;i<boxes.size();){
   Box a=boxes.get(i);int j=i+1;
   while(j<boxes.size()&&boxes.get(j).y()-a.y()<=Math.max(5,Math.max(a.h(),boxes.get(j).h())*.77))j++;
   List<Box> row=boxes.subList(i,j);i=j;
   if(a.y()<first||a.y()>=end)continue;
   row.sort(Comparator.comparingInt(v->v.l));
   StringBuilder line=new StringBuilder();
   for(Box box:row){
    String part=read(p,w,h,box);if(part.isEmpty())continue;
    if(line.length()>0)line.append(' ');line.append(part);
   }
   if(line.length()>0)s.append(line).append('\n');
  }
  return s.toString();
 }
}
