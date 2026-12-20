// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.Context;
import android.graphics.*;
import android.widget.CompoundButton;
import android.view.accessibility.AccessibilityNodeInfo;
/** Original check/cross switch matching KeeBoard's rounded settings cards. */
public final class KeeToggle extends CompoundButton {
 private final Paint p=new Paint(3);public KeeToggle(Context c){super(c);setButtonDrawable((android.graphics.drawable.Drawable)null);setMinWidth(0);setMinHeight(0);setClickable(true);setFocusable(true);}
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @Override protected void onMeasure(int w,int h){setMeasuredDimension(dp(58),dp(36));}
 @Override protected void onDraw(Canvas c){float s=getWidth()/58f;c.save();c.scale(s,s);p.setStyle(Paint.Style.FILL);p.setColor(isChecked()?0xff147df5:0xffe0e2e5);c.drawRoundRect(1,3,57,33,16,16,p);if(!isChecked()){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setColor(0xff8d8f94);c.drawRoundRect(1,3,57,33,16,16,p);p.setStyle(Paint.Style.FILL);}float x=isChecked()?41:17;p.setColor(isChecked()?0xffffffff:0xff919397);c.drawCircle(x,18,12,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(isChecked()?0xff147df5:0xfff2f2f2);if(isChecked()){c.drawLine(x-5,18,x-1,22,p);c.drawLine(x-1,22,x+6,14,p);}else{c.drawLine(x-4,14,x+4,22,p);c.drawLine(x+4,14,x-4,22,p);}c.restore();}
 @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
 @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n){super.onInitializeAccessibilityNodeInfo(n);n.setClassName("android.widget.Switch");n.setCheckable(true);n.setChecked(isChecked());}
}
