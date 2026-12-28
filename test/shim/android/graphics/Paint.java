package android.graphics;
import java.awt.font.FontRenderContext;
public class Paint { public static final int ANTI_ALIAS_FLAG=1; public enum Style{FILL,STROKE} public enum Cap{BUTT,ROUND} public enum Join{MITER,ROUND}
 public Style style=Style.FILL; public int color; public float w=1,size=12; public Cap cap=Cap.BUTT; public Join join=Join.MITER; public Typeface t;
 public Paint(int f){} public void setStyle(Style s){style=s;} public void setColor(int c){color=c;} public void setStrokeWidth(float x){w=x;}
 public void setStrokeCap(Cap c){cap=c;} public void setStrokeJoin(Join j){join=j;} public void setTypeface(Typeface x){t=x;} public void setTextSize(float s){size=s;}
 public float measureText(String s){ return (float)t.f.deriveFont(size).getStringBounds(s,new FontRenderContext(null,true,true)).getWidth(); } }
