import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import com.google.zxing.*;
import com.google.zxing.qrcode.*;
import com.google.zxing.common.*;
import java.nio.file.*;
import java.util.*;
public class PairCode {
 public static void main(String[] args)throws Exception {
  String data=new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine();
  BitMatrix code=new QRCodeWriter().encode(data,BarcodeFormat.QR_CODE,520,520);
  BufferedImage img=new BufferedImage(520,520,BufferedImage.TYPE_INT_RGB);
  for(int y=0;y<520;y++)for(int x=0;x<520;x++)img.setRGB(x,y,code.get(x,y)?0:0xffffff);
  if(args.length>0&&args[0].equals("--test")){
   int[] pixels=img.getRGB(0,0,520,520,null,0,520);
   String s=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(520,520,pixels)))).getText();
   if(!s.equals(data))throw new Exception();System.out.println("QR OK");return;
  }
  long end=args.length>0?Long.parseLong(args[0]):System.currentTimeMillis()+300000;
  JFrame f=new JFrame("青简记账  ·  扫码配对");f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
  JPanel box=new JPanel(new BorderLayout());box.setBackground(Color.WHITE);box.setBorder(BorderFactory.createEmptyBorder(24,18,22,18));
  JLabel title=new JLabel("青简  /  手机扫码配对",SwingConstants.CENTER);title.setFont(new Font("Microsoft YaHei",Font.BOLD,21));title.setForeground(new Color(0x105C51));
  JLabel note=new JLabel("",SwingConstants.CENTER);note.setFont(new Font("Microsoft YaHei",Font.PLAIN,14));
  box.add(title,BorderLayout.NORTH);box.add(new JLabel(new ImageIcon(img)),BorderLayout.CENTER);box.add(note,BorderLayout.SOUTH);
  javax.swing.Timer timer=new javax.swing.Timer(500,e->{
   long t=(end-System.currentTimeMillis())/1000;
   if(t<=0){System.exit(0);return;}
   note.setText("扫码后 24 小时内首次同步  ·  窗口关闭倒计时  "+String.format("%d:%02d",t/60,t%60));
  });timer.setInitialDelay(0);timer.start();f.setContentPane(box);f.pack();f.setLocationRelativeTo(null);f.setVisible(true);
 }
}
