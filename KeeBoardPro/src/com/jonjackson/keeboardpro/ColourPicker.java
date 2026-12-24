// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;

/** Picks a theme colour by eye: a square for how strong and how bright, a bar for the colour itself, and ready-made colours.
 *  A small keyboard shows the result before it is saved. A colour code can still be typed by anyone who has one. */
public final class ColourPicker {
 public interface Done{void picked(String hex);}
 private static final int INK=0xff202124,SOFT=0xff5f6368,WARN=0xffb3261e;
 private static final String[] LIGHTS={"#FFFFFF","#F28B82","#FCAD70","#FFF475","#A8E6A3","#7FE0D4","#8AB4F8","#C9A7FF","#F9A8D4"},DARKS={"#000000","#202124","#3B1719","#3A2814","#17301F","#0E2F3A","#1A2547","#2E1C42","#4A4D52"};
 private final Activity a;private final String key;private final Prefs prefs;private final float d;
 private final float[] hsv=new float[3];private boolean typing;
 private Square square;private Hue hue;private Preview preview;private TextView warning,name;private EditText code;

 private ColourPicker(Activity a,String key,Prefs prefs){this.a=a;this.key=key;this.prefs=prefs;d=a.getResources().getDisplayMetrics().density;}
 private int dp(float n){return Math.round(n*d);}
 public static int parse(String s,int fallback){try{return Color.parseColor(s)|0xff000000;}catch(RuntimeException e){return fallback;}}
 public static String hex(int c){return String.format(Locale.ROOT,"#%06X",c&0xffffff);}

 public static void show(Activity a,String label,String key,Prefs prefs,Done done){new ColourPicker(a,key,prefs).open(label,done);}
 private AlertDialog open(String label,Done done){
  boolean wide=a.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
  LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(12),dp(20),dp(4));box.setFocusableInTouchMode(true);
  preview=new Preview(a);box.addView(preview,new LinearLayout.LayoutParams(-1,dp(104)));
  warning=line("",13,WARN);warning.setMinLines(wide?1:2);warning.setPadding(0,dp(6),0,dp(4));box.addView(warning);
  square=new Square(a);box.addView(square,new LinearLayout.LayoutParams(-1,dp(wide?120:168)));
  hue=new Hue(a);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(34));lp.topMargin=dp(12);box.addView(hue,lp);
  box.addView(swatches(),new LinearLayout.LayoutParams(-1,-2));
  LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);name=line("",14,SOFT);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  code=new EditText(a);code.setSingleLine(true);code.setTextSize(15);code.setTextColor(INK);code.setTypeface(Typeface.MONOSPACE);code.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});code.setContentDescription("Colour code");code.setMinEms(7);row.addView(code);box.addView(row);
  code.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int i,int c,int n){}public void onTextChanged(CharSequence s,int i,int b,int c){}public void afterTextChanged(Editable e){
   if(typing)return;String t=e.toString().trim();if(!t.startsWith("#"))t="#"+t;if(t.matches("#[0-9A-Fa-f]{6}")){typing=true;set(parse(t,0));typing=false;}}});
  ScrollView scroll=new ScrollView(a);scroll.addView(box);
  set(parse(prefs.s(key),parse(Prefs.defaultString(key),0xff202124)));
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle(label).setView(scroll).setPositiveButton("Save",(x,w)->done.picked(hex(colour()))).setNegativeButton("Cancel",null).setNeutralButton("Reset",null).create();
  dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->set(parse(Prefs.defaultString(key),0xff202124))));
  if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  dialog.show();return dialog;
 }
 private TextView line(String s,int size,int colour){TextView t=new TextView(a);t.setText(s);t.setTextSize(size);t.setTextColor(colour);return t;}
 public int colour(){return Color.HSVToColor(hsv);}
 private void set(int c){float[] n=new float[3];Color.colorToHSV(c,n);if(n[1]<.001f||n[2]<.001f)n[0]=hsv[0];if(n[2]<.001f)n[1]=hsv[1];System.arraycopy(n,0,hsv,0,3);update();}
 private void update(){
  int c=colour();square.invalidate();hue.invalidate();preview.invalidate();name.setText(describe(c));warning.setText(problem(c));
  if(!typing){typing=true;code.setText(hex(c));code.setSelection(code.length());typing=false;}
 }
 /** The four theme colours with the one being picked in place: background, keys, key text, accent. */
 private int[] theme(int picked){String[] k={"background","key_colour","text_colour","accent"};int[] out=new int[4];for(int i=0;i<4;i++)out[i]=k[i].equals(key)?picked:parse(prefs.s(k[i]),parse(Prefs.defaultString(k[i]),0));return out;}
 /** What would be hard to read with this colour, or nothing. It is a warning only: any colour can be saved. */
 public String problem(int picked){return problem(key,theme(picked));}
 public static String problem(String key,int[] t){
  boolean letters=key.equals("key_colour")||key.equals("text_colour"),bar=key.equals("background")||key.equals("text_colour"),accent=key.equals("background")||key.equals("accent");
  if(letters&&contrast(t[2],t[1])<4.5)return "The letters would be hard to read on the keys.";
  if(bar&&contrast(t[2],t[0])<4.5)return "Words and symbols above the keys would be hard to read.";
  if(accent&&contrast(t[3],t[0])<3)return "Highlighted suggestions would be hard to see.";
  if(key.equals("accent")&&contrast(0xff072755,t[3])<3)return "The symbol on the action key would be hard to see.";
  return "";
 }
 /** Contrast between two colours, from 1 (the same) to 21 (black on white). */
 public static double contrast(int a,int b){double x=Color.luminance(a),y=Color.luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
 /** A colour in words: Dark blue, Light orange, Black. */
 public static String describe(int c){
  float[] f=new float[3];Color.colorToHSV(c,f);float h=f[0],s=f[1],v=f[2];
  if(v<.06f)return "Black";if(s*v<.045f)return v>.97f?"White":v>.7f?"Light grey":v>.35f?"Grey":v>.18f?"Dark grey":"Very dark grey";
  String n=h<15||h>=345?"red":h<42?"orange":h<68?"yellow":h<160?"green":h<195?"turquoise":h<244?"blue":h<290?"purple":"pink";
  if(n.equals("orange")&&v<.6f)n="brown";if(n.equals("red")&&s<.6f&&v>.85f)n="pink";
  String tone=v<.2f?"very dark ":v<.45f&&!n.equals("brown")?"dark ":s<.15f&&v>.75f?"very light ":s<.5f&&v>.75f?"light ":"";n=tone+n;return Character.toUpperCase(n.charAt(0))+n.substring(1);
 }
 private View swatches(){
  boolean dark=key.equals("background")||key.equals("key_colour");int column=key.equals("background")?2:key.equals("key_colour")?3:key.equals("text_colour")?4:5;
  LinkedHashSet<String> all=new LinkedHashSet<>();for(String[] t:Prefs.PRESETS)all.add(t[column].toUpperCase(Locale.ROOT));for(String s:dark?DARKS:LIGHTS)all.add(s);
  LinearLayout rows=new LinearLayout(a);rows.setOrientation(LinearLayout.VERTICAL);rows.setPadding(0,dp(8),0,dp(4));LinearLayout row=null;int n=0;Map<String,Integer> names=new HashMap<>();
  for(String s:all){if(n==14)break;if(n++%7==0){row=new LinearLayout(a);rows.addView(row);}final int c=parse(s,0);View b=new View(a);GradientDrawable g=new GradientDrawable();g.setShape(GradientDrawable.OVAL);g.setColor(c);g.setStroke(dp(1),0xff9aa0a6);b.setBackground(new android.graphics.drawable.InsetDrawable(g,dp(4)));String called=describe(c);int copy=names.getOrDefault(called,0)+1;names.put(called,copy);b.setContentDescription(copy>1?called+" "+copy:called);b.setFocusable(true);b.setClickable(true);b.setAccessibilityDelegate(BUTTON);b.setOnClickListener(v->set(c));
   LinearLayout cell=new LinearLayout(a);cell.setGravity(Gravity.CENTER);cell.addView(b,new LinearLayout.LayoutParams(dp(42),dp(42)));row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}
  while(row!=null&&n++%7!=0)row.addView(new View(a),new LinearLayout.LayoutParams(0,1,1));return rows;
 }
 private static final View.AccessibilityDelegate BUTTON=new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View v,AccessibilityNodeInfo i){super.onInitializeAccessibilityNodeInfo(v,i);i.setClassName("android.widget.Button");}};

 /** A small keyboard in the four colours. */
 private final class Preview extends View{
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Preview(Context c){super(c);setContentDescription("Preview of the keyboard in these colours");}
  @Override protected void onDraw(Canvas c){
   int[] t=theme(colour());float w=getWidth(),h=getHeight(),gap=dp(5);p.setColor(t[0]);c.drawRoundRect(0,0,w,h,dp(14),dp(14),p);
   p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(14));float bar=h*.32f,mid=bar/2-(p.ascent()+p.descent())/2+dp(2);
   String[] words={"held","hello","help"};for(int i=0;i<3;i++){p.setColor(i==1?t[3]:t[2]);p.setTypeface(i==1?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);c.drawText(words[i],w*(i*2+1)/6,mid,p);}
   p.setTypeface(Typeface.DEFAULT);p.setTextSize(dp(19));String keys="QWERTY";float kw=(w-gap)/7f,top=bar+gap,bottom=h-dp(10);
   for(int i=0;i<7;i++){float l=gap+i*kw;boolean action=i==6;p.setColor(action?t[3]:t[1]);float r=action?(bottom-top)/2:dp(8);c.drawRoundRect(l,top,l+kw-gap,bottom,r,r,p);p.setColor(action?0xff072755:t[2]);c.drawText(action?"✓":keys.substring(i,i+1),l+(kw-gap)/2,(top+bottom)/2-(p.ascent()+p.descent())/2,p);}
  }
 }
 /** Shared by the square and the bar: drag, arrow keys, and up and down for screen readers. */
 private abstract class Dial extends View{
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG),ring=new Paint(Paint.ANTI_ALIAS_FLAG);
  Dial(Context c){super(c);setFocusable(true);setClickable(true);ring.setStyle(Paint.Style.STROKE);}
  abstract void at(float x,float y);abstract void nudge(float dx,float dy);abstract String reads();
  @Override public boolean onTouchEvent(MotionEvent e){int m=e.getActionMasked();if(m==MotionEvent.ACTION_DOWN||m==MotionEvent.ACTION_MOVE){getParent().requestDisallowInterceptTouchEvent(true);at(Math.max(0,Math.min(1,e.getX()/getWidth())),Math.max(0,Math.min(1,e.getY()/getHeight())));update();}else if(m==MotionEvent.ACTION_UP)performClick();return true;}
  @Override public boolean performClick(){return super.performClick();}
  private void step(float dx,float dy){nudge(dx,dy);update();if(Build.VERSION.SDK_INT<30)announceForAccessibility(reads());else setStateDescription(reads());}
  @Override public boolean onKeyDown(int k,KeyEvent e){switch(k){case KeyEvent.KEYCODE_DPAD_LEFT:step(-1,0);return true;case KeyEvent.KEYCODE_DPAD_RIGHT:step(1,0);return true;case KeyEvent.KEYCODE_DPAD_UP:if(this==hue)break;step(0,1);return true;case KeyEvent.KEYCODE_DPAD_DOWN:if(this==hue)break;step(0,-1);return true;}return super.onKeyDown(k,e);}
  @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i){super.onInitializeAccessibilityNodeInfo(i);i.setClassName("android.widget.SeekBar");i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);}
  @Override public boolean performAccessibilityAction(int action,Bundle b){float s=action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD?1:action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD?-1:0;if(s!=0){step(this==hue?s*3:0,this==hue?0:s*3);return true;}return super.performAccessibilityAction(action,b);}
  void handle(Canvas c,float x,float y,float r,int fill){p.setShader(null);p.setColor(fill);c.drawCircle(x,y,r,p);ring.setColor(0xffffffff);ring.setStrokeWidth(dp(3));c.drawCircle(x,y,r,ring);ring.setColor(0x99000000);ring.setStrokeWidth(dp(1));c.drawCircle(x,y,r+dp(2),ring);}
 }
 private final class Square extends Dial{
  Square(Context c){super(c);setContentDescription("Strength and brightness");}
  @Override void at(float x,float y){hsv[1]=x;hsv[2]=1-y;}
  @Override void nudge(float dx,float dy){hsv[1]=Math.max(0,Math.min(1,hsv[1]+dx*.03f));hsv[2]=Math.max(0,Math.min(1,hsv[2]+dy*.03f));}
  @Override String reads(){return describe(colour())+", brightness "+Math.round(hsv[2]*100)+"%";}
  @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),r=dp(12);int pure=Color.HSVToColor(new float[]{hsv[0],1,1});
   p.setColor(0xffffffff);p.setShader(new LinearGradient(0,0,w,0,0xffffffff,pure,Shader.TileMode.CLAMP));c.drawRoundRect(0,0,w,h,r,r,p);p.setShader(new LinearGradient(0,0,0,h,0x00000000,0xff000000,Shader.TileMode.CLAMP));c.drawRoundRect(0,0,w,h,r,r,p);
   float k=dp(10);handle(c,Math.max(k,Math.min(w-k,hsv[1]*w)),Math.max(k,Math.min(h-k,(1-hsv[2])*h)),k,colour());}
 }
 private final class Hue extends Dial{
  Hue(Context c){super(c);setContentDescription("Colour");}
  @Override void at(float x,float y){hsv[0]=Math.min(359.9f,x*360);if(hsv[1]<.05f)hsv[1]=.5f;if(hsv[2]<.05f)hsv[2]=.5f;}
  @Override void nudge(float dx,float dy){hsv[0]=(hsv[0]+dx*4+360)%360;if(hsv[1]<.05f)hsv[1]=.5f;if(hsv[2]<.05f)hsv[2]=.5f;}
  @Override String reads(){return describe(colour());}
  @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),t=dp(5);int[] rainbow=new int[13];for(int i=0;i<13;i++)rainbow[i]=Color.HSVToColor(new float[]{i*30%360,1,1});
   p.setColor(0xffffffff);p.setShader(new LinearGradient(0,0,w,0,rainbow,null,Shader.TileMode.CLAMP));c.drawRoundRect(0,t,w,h-t,h,h,p);float k=h/2-dp(3);handle(c,Math.max(k,Math.min(w-k,hsv[0]/360*w)),h/2,k,Color.HSVToColor(new float[]{hsv[0],1,1}));}
 }
}
