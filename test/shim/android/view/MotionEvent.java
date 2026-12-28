package android.view;
public class MotionEvent { public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3; int a;float x,y;long t;
 public MotionEvent(int a,float x,float y,long t){this.a=a;this.x=x;this.y=y;this.t=t;} public float getX(){return x;} public float getY(){return y;} public int getActionMasked(){return a;} public long getEventTime(){return t;} }
