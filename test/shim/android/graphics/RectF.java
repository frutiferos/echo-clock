package android.graphics;
public class RectF { public float left,top,right,bottom;
 public RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
 public float width(){return right-left;} public float height(){return bottom-top;}
 public boolean contains(float x,float y){return left<right&&top<bottom&&x>=left&&x<right&&y>=top&&y<bottom;}
 public boolean intersect(RectF o){ if(left<o.right&&o.left<right&&top<o.bottom&&o.top<bottom){left=Math.max(left,o.left);top=Math.max(top,o.top);right=Math.min(right,o.right);bottom=Math.min(bottom,o.bottom);return true;} return false;}
 public boolean equals(Object q){RectF o=(RectF)q;return left==o.left&&top==o.top&&right==o.right&&bottom==o.bottom;} }
