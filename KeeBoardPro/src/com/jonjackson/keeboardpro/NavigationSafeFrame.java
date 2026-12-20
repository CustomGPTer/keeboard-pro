// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import android.content.Context;
import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;

/** Keeps every keyboard panel outside the system's navigation controls. */
public final class NavigationSafeFrame extends LinearLayout {
 private WindowInsets deliveredInsets;
 private final int[] position=new int[2],windowPosition=new int[2];
 private final android.graphics.Paint navPaint=new android.graphics.Paint();private int navColour;
 public NavigationSafeFrame(Context context){super(context);setOrientation(VERTICAL);setWillNotDraw(false);}
 /** The keyboard background colour, painted behind the system navigation controls so they are never see-through. */
 public void setNavColour(int colour){if(navColour!=colour){navColour=colour;invalidate();}}
 @Override protected void dispatchDraw(android.graphics.Canvas c){
  if(navColour!=0){navPaint.setColor(navColour);int w=getWidth(),h=getHeight();
   if(getPaddingBottom()>0)c.drawRect(0,h-getPaddingBottom(),w,h,navPaint);
   if(getPaddingLeft()>0)c.drawRect(0,0,getPaddingLeft(),h,navPaint);
   if(getPaddingRight()>0)c.drawRect(w-getPaddingRight(),0,w,h,navPaint);}
  super.dispatchDraw(c);
 }
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();requestApplyInsets();}
 @Override public WindowInsets onApplyWindowInsets(WindowInsets insets){
  // Insets arrive outside a layout pass, so the padding can be applied (and measured) straight away.
  deliveredInsets=insets;applySafePadding(false);return insets;
 }
 @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
  super.onLayout(changed,left,top,right,bottom);
  // A padding change found during layout must not be set here: Android can drop the re-layout it asks for, leaving the
  // bottom key row (space bar) under the navigation bar until something else changes. Apply it just after this pass instead.
  applySafePadding(true);
 }
 private final Runnable deferred=()->applySafePadding(false);
 private void applySafePadding(boolean inLayout){
  int[] p=safePadding();if(p==null)return;
  if(getPaddingLeft()==p[0]&&getPaddingRight()==p[1]&&getPaddingBottom()==p[2])return;
  if(inLayout){removeCallbacks(deferred);post(deferred);return;}
  setPadding(p[0],0,p[1],p[2]);invalidate();
 }
 /** Left, right and bottom padding that keeps the keys clear of the navigation controls, or null if not known yet. */
 private int[] safePadding(){
  View window=getRootView();WindowInsets insets=window.getRootWindowInsets();
  if(insets==null)insets=deliveredInsets;
  if(insets==null)return null;
  int safeLeft,safeRight,safeBottom;
  if(Build.VERSION.SDK_INT>=30){
   // Do not include Type.ime(): that would reserve this keyboard's own height.
   Insets bars=insets.getInsets(WindowInsets.Type.navigationBars()
     |WindowInsets.Type.captionBar()|WindowInsets.Type.displayCutout());
   safeLeft=bars.left;safeRight=bars.right;safeBottom=bars.bottom;
  }else{
   safeLeft=insets.getSystemWindowInsetLeft();safeRight=insets.getSystemWindowInsetRight();
   safeBottom=insets.getSystemWindowInsetBottom();
   if(insets.getDisplayCutout()!=null){
    safeLeft=Math.max(safeLeft,insets.getDisplayCutout().getSafeInsetLeft());
    safeRight=Math.max(safeRight,insets.getDisplayCutout().getSafeInsetRight());
    safeBottom=Math.max(safeBottom,insets.getDisplayCutout().getSafeInsetBottom());
   }
  }
  // Before the first layout the frame's place is unknown: assume it sits on the bottom edge, as the keyboard does.
  int x=0,y=0,gapRight=0,gapBottom=0;
  if(getWidth()>0&&getHeight()>0&&window.getWidth()>0){
   getLocationInWindow(position);window.getLocationInWindow(windowPosition);
   x=position[0]-windowPosition[0];y=position[1]-windowPosition[1];
   gapRight=window.getWidth()-x-getWidth();gapBottom=window.getHeight()-y-getHeight();
  }
  // Reserve only the part intersecting this frame. Ancestors may already fit
  // the bars; adding their full height again would create a second empty gap.
  return new int[]{Math.max(0,safeLeft-x),Math.max(0,safeRight-gapRight),Math.max(0,safeBottom-gapBottom)};
 }
}
