package android.graphics;
import java.awt.Font; import java.io.File;
public class Typeface { public static final int NORMAL=0; public Font f;
 public static Typeface file(String p){ try{Typeface t=new Typeface(); t.f=Font.createFont(Font.TRUETYPE_FONT,new File(p)); return t;}catch(Exception e){throw new RuntimeException(e);} }
 public static Typeface create(String n,int s){ return file("/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/Roboto-"+(n.endsWith("medium")?"Medium":"Regular")+".ttf"); } }
