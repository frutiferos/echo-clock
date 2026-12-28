package io.github.frutiferos.clock;
import android.graphics.*; import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
/** Draws the app icon, the notification icon and the widget previews. */
public class Art { static class U extends Ui { U(){super(null,Typeface.create("",0),Typeface.create("",0));} Data d=new Data(); Data data(){return d;} long paint(){return 0;} }
 static void save(BufferedImage b,String f)throws Exception{ImageIO.write(b,"png",new File(f));}
 public static void main(String[] a)throws Exception{ U u=new U(); BufferedImage b=new BufferedImage(192,192,2); u.c=new Canvas(b);
  u.p.setColor(Ui.BLACK); u.c.drawRoundRect(new RectF(4,4,188,188),42,42,u.p); u.icon(0,96,96,150,Ui.WHITE); save(b,"res/mipmap-xxhdpi/icon.png");
  b=new BufferedImage(48,48,2); u.c=new Canvas(b); u.icon(1,24,24,46,Ui.WHITE); save(b,"res/drawable-xhdpi/bell.png");
  for(int i=0;i<3;i++){ b=new BufferedImage(272,160,2); u.c=new Canvas(b); if(i<2)u.c.drawColor(Ui.BLACK); u.text("14:37",136,i==1?80:62,i==1?100:92,Ui.WHITE,u.sysBold,1); if(i!=1)u.text("Mon, Dec 28",136,126,26,Ui.WHITE,u.sys,1); save(b,"res/drawable-nodpi/preview_"+new String[]{"date","time","clear"}[i]+".png"); } } }
