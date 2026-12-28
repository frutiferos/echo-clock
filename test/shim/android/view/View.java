package android.view;
import android.content.Context; import android.graphics.Canvas;
public class View { public int w=960,h=480; public long wait; public View(Context c){} public int getWidth(){return w;} public int getHeight(){return h;}
 public void invalidate(){} public boolean removeCallbacks(Runnable r){return true;} public boolean postDelayed(Runnable r,long d){wait=d;return true;}
 protected void onDraw(Canvas c){} public boolean onTouchEvent(MotionEvent e){return false;} public void draw(Canvas c){onDraw(c);} }
