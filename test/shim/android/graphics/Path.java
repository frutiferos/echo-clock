package android.graphics;
public class Path { public java.awt.geom.Path2D.Float g=new java.awt.geom.Path2D.Float();
 public void moveTo(float x,float y){g.moveTo(x,y);} public void lineTo(float x,float y){g.lineTo(x,y);} public void close(){g.closePath();}
 public void cubicTo(float a,float b,float c,float d,float e,float f){g.curveTo(a,b,c,d,e,f);} }
