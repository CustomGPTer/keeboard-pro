// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.Context;
import android.graphics.*;
import android.view.*;
/** Original vector toolbar icons drawn from geometric primitives. */
public final class ToolIcon extends View {
 private final int kind,colour,accent;private final Paint p=new Paint(3);
 /** Kind 6 (panic burn) fires only after a 2-second hold; a ring fills while held. */
 public static final long HOLD=2000;private long holdStart;private Runnable fire;
 private final Runnable tick=new Runnable(){public void run(){if(holdStart==0)return;if(android.os.SystemClock.uptimeMillis()-holdStart>=HOLD){holdStart=0;setPressed(false);invalidate();performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);if(fire!=null)fire.run();return;}invalidate();postOnAnimation(this);}};
 public ToolIcon(Context c,int kind,int colour,int accent,String label,Runnable click){super(c);this.kind=kind;this.colour=colour;this.accent=accent;setContentDescription(label);setClickable(true);setFocusable(true);if(kind==6){fire=click;setOnClickListener(v->{});}else setOnClickListener(v->click.run());setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
 @Override public boolean onTouchEvent(MotionEvent e){
  if(kind!=6)return super.onTouchEvent(e);
  switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:holdStart=android.os.SystemClock.uptimeMillis();setPressed(true);postOnAnimation(tick);return true;
   case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:holdStart=0;setPressed(false);removeCallbacks(tick);invalidate();return true;}
  return true;
 }
 @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
 @Override protected void onDraw(Canvas c){float s=Math.min(getWidth(),getHeight())/48f;c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(s,s);p.setColor(colour);p.setStrokeWidth(2.2f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
  if(kind==5){p.setStyle(Paint.Style.FILL);p.setColor((accent&0xffffff)|0x18000000);c.drawCircle(0,0,22,p);p.setColor(colour);p.setStyle(Paint.Style.STROKE);}
  if(isPressed()){p.setStyle(Paint.Style.FILL);p.setColor((accent&0xffffff)|0x30000000);c.drawCircle(0,0,21,p);p.setColor(colour);p.setStyle(Paint.Style.STROKE);}
  if(kind==0){p.setStyle(Paint.Style.FILL);for(int x=-1;x<=0;x++)for(int y=-1;y<=0;y++)c.drawRoundRect(x*12+1,y*12+1,x*12+10,y*12+10,2,2,p);}
  else if(kind==1){Path path=new Path();path.moveTo(-11,-11);path.lineTo(11,-11);path.lineTo(11,4);path.lineTo(4,11);path.lineTo(-11,11);path.close();c.drawPath(path,p);c.drawLine(4,11,4,4,p);c.drawLine(4,4,11,4,p);p.setStyle(Paint.Style.FILL);c.drawCircle(-4,-3,1.4f,p);c.drawCircle(4,-3,1.4f,p);p.setStyle(Paint.Style.STROKE);c.drawArc(-5,-2,5,5,5,165,false,p);}
  else if(kind==2){p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(19);c.drawText("GIF",0,7,p);}
  else if(kind==3){for(int i=0;i<8;i++){c.save();c.rotate(i*45);c.drawLine(0,-10,0,-14,p);c.restore();}c.drawCircle(0,0,10,p);c.drawCircle(0,0,4,p);}
  else if(kind==4){c.drawRoundRect(-10,-10,10,12,2,2,p);p.setStyle(Paint.Style.FILL);c.drawRoundRect(-5,-13,5,-7,2,2,p);p.setStyle(Paint.Style.STROKE);for(int i=-3;i<=6;i+=4)c.drawLine(-5,i,5,i,p);}
  else if(kind==6){Path f=new Path();f.moveTo(0,-14);f.cubicTo(3,-8,10,-4,10,4);f.cubicTo(10,10,5,14,0,14);f.cubicTo(-5,14,-10,10,-10,4);f.cubicTo(-10,-1,-6,-4,-5,-8);f.cubicTo(-3,-4,-2,-3,-1,-2);f.cubicTo(-1,-6,-2,-10,0,-14);f.close();c.drawPath(f,p);Path in=new Path();in.moveTo(0,2);in.cubicTo(3,5,4,7,4,9);in.cubicTo(4,12,2,13,0,13);in.cubicTo(-2,13,-4,12,-4,9);in.cubicTo(-4,7,-2,5,0,2);c.drawPath(in,p);
   if(holdStart>0){float done=Math.min(1f,(android.os.SystemClock.uptimeMillis()-holdStart)/(float)HOLD);p.setColor(0xffff8a3d);p.setStrokeWidth(3f);c.drawArc(-19,-19,19,19,-90,360*done,false,p);p.setColor(colour);p.setStrokeWidth(2.2f);}}
  else{c.drawRoundRect(-4,-13,4,3,4,4,p);c.drawArc(-9,-7,9,9,0,180,false,p);c.drawLine(-9,0,-9,-3,p);c.drawLine(9,0,9,-3,p);c.drawLine(0,9,0,14,p);c.drawLine(-5,14,5,14,p);}
  c.restore();
 }
}
