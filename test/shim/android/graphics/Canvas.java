package android.graphics;
import java.awt.*; import java.awt.geom.*; import java.awt.image.BufferedImage; import java.util.*;
public class Canvas { public Graphics2D g; int w,h; Deque<Object[]> st=new ArrayDeque<>();
 public Canvas(BufferedImage b){g=b.createGraphics();w=b.getWidth();h=b.getHeight();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);}
 public int save(){st.push(new Object[]{g.getTransform(),g.getClip()});return 0;} public void restore(){Object[] o=st.pop();g.setTransform((AffineTransform)o[0]);g.setClip((Shape)o[1]);}
 public void scale(float a,float b){g.scale(a,b);} public void translate(float a,float b){g.translate(a,b);}
 public boolean clipRect(float l,float t,float r,float b){g.clip(new Rectangle2D.Float(l,t,r-l,b-t));return true;}
 public void drawColor(int c){g.setColor(new Color(c,true));g.fillRect(0,0,w,h);}
 void d(Shape s,Paint p){g.setColor(new Color(p.color,true)); if(p.style==Paint.Style.FILL)g.fill(s); else{g.setStroke(new BasicStroke(p.w,p.cap==Paint.Cap.ROUND?1:0,p.join==Paint.Join.ROUND?1:0));g.draw(s);}}
 public void drawRect(float l,float t,float r,float b,Paint p){d(new Rectangle2D.Float(l,t,r-l,b-t),p);}
 public void drawRoundRect(RectF r,float a,float b,Paint p){d(new RoundRectangle2D.Float(r.left,r.top,r.width(),r.height(),Math.min(2*a,r.width()),Math.min(2*b,r.height())),p);}
 public void drawCircle(float x,float y,float r,Paint p){d(new Ellipse2D.Float(x-r,y-r,2*r,2*r),p);}
 public void drawLine(float a,float b,float c,float e,Paint p){d2(new Line2D.Float(a,b,c,e),p);} void d2(Shape s,Paint p){g.setColor(new Color(p.color,true));g.setStroke(new BasicStroke(p.w));g.draw(s);}
 public void drawPath(Path q,Paint p){d(q.g,p);}
 public void drawText(String s,float x,float y,Paint p){g.setColor(new Color(p.color,true));g.setFont(p.t.f.deriveFont(p.size));g.drawString(s,x,y);} }
