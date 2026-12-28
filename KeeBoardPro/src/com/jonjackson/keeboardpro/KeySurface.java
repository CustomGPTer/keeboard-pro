// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import java.io.*;
import java.util.*;

/** Original proportionate keyboard canvas, hit testing, accessible virtual keys and gestures. */
public final class KeySurface extends View {
 public interface Listener{void key(String value);void glide(java.util.List<float[]> points);void cursor(int delta);void deleteGesture();void longSpace();}
 static final class Key{final String value,label;final RectF bounds;Key(String v,String l,RectF r){value=v;label=l;bounds=r;}}
 private final java.util.List<Key> keys=new ArrayList<>();private final java.util.List<float[]> trace=new ArrayList<>();
 private final Paint paint=new Paint(3),pathPaint=new Paint(3);private final Handler handler=new Handler(Looper.getMainLooper());private final Path trail=new Path();
 private Prefs prefs;private Listener listener;private Key down,active;private float downX,downY,lastX;private boolean longMode,moved,gliding,gestureConsumed,repeat;private int variantIndex,mode;private String[] variants=new String[0];private String action="↵";private boolean shift,caps,privateField;private Bitmap background;private long backgroundStamp;
 /** ink: the accent for text and thin lines, dark enough to read on the light palette. */
 private int bg,keyColour,textColour,accent,ink,special;private float density;private int hover=-1,focused=-1;
 public KeySurface(Context c,Listener l){super(c);listener=l;prefs=new Prefs(c);density=getResources().getDisplayMetrics().density;setFocusable(true);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);reload();}
 /** True when the keyboard is showing its light palette. */
 public static boolean light(Context c,Prefs prefs){String app=prefs.s("appearance");return app.equals("light")||(app.equals("system")&&(c.getResources().getConfiguration().uiMode&0x30)!=0x20);}
 public void reload(){
  bg=parse(prefs.s("background"),0xff202124);keyColour=parse(prefs.s("key_colour"),0xff37383a);textColour=parse(prefs.s("text_colour"),0xffe5e5e5);accent=parse(prefs.s("accent"),0xffa8c7fa);
  boolean light=light(getContext(),prefs);
  if(light){bg=0xffe7e8ec;keyColour=0xffffffff;textColour=0xff26282d;}ink=light?0xff1557b0:accent;special=light?0xffd3d7df:blend(keyColour,textColour,.12f);
  File f=new File(getContext().getFilesDir(),"background.img");long stamp=f.isFile()?f.lastModified()^f.length():0;if(stamp!=backgroundStamp||(stamp!=0&&background==null)){backgroundStamp=stamp;if(background!=null){background.recycle();background=null;}if(stamp!=0)try{BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=2;background=BitmapFactory.decodeFile(f.getAbsolutePath(),o);}catch(Exception ignored){}}
  invalidate();
 }
 public int keyColourValue(){return keyColour;}public int backgroundColour(){return bg;}public int foregroundColour(){return textColour;}public int accentColour(){return ink;}
 public void state(int page,boolean upper,boolean locked,String actionLabel,boolean secret){mode=page;shift=upper;caps=locked;action=actionLabel;privateField=secret;build();invalidate();}
 public void dispose(){handler.removeCallbacksAndMessages(null);if(background!=null)background.recycle();background=null;backgroundStamp=0;}
 private static int parse(String s,int fallback){try{return Color.parseColor(s);}catch(Exception e){return fallback;}}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){build();}
 private void add(String value,String label,float left,float top,float right,float bottom){keys.add(new Key(value,label,new RectF(left,top,right,bottom)));}
 private void row(String[] values,String[] labels,float y,float height,float start,float unit){for(int i=0;i<values.length;i++)add(values[i],labels==null?values[i]:labels[i],start+i*unit,y,start+(i+1)*unit,y+height);}
 private void build(){
  keys.clear();if(getWidth()==0)return;float w=getWidth(),h=getHeight(),unit=w/10f;boolean nums=prefs.b("number_row")&&mode==0;int rows=mode==0?(nums?5:4):4;float rh=h/rows,y=0;
  if(mode==4){String[][] r={{"1","2","3","BACK"},{"4","5","6","+"},{"7","8","9","ENTER"},{"MODE","*","0","#"}};String[][] lab={{"1","2","3","⌫"},{"4","5","6","+"},{"7","8","9",action},{"ABC","*","0","#"}};for(int i=0;i<4;i++)row(r[i],lab[i],i*rh,rh,0,w/4);return;}
   if(mode==3){String[][] r={{"1","2","3","BACK"},{"4","5","6","SPACE"},{"7","8","9","ENTER"},{"MODE","0",".","-"}};String[][] lab={{"1","2","3","⌫"},{"4","5","6"," "},{"7","8","9",action},{"ABC","0",".","−"}};for(int i=0;i<4;i++)row(r[i],lab[i],i*rh,rh,0,w/4);return;}
  if(mode==0){
   if(nums){row("1 2 3 4 5 6 7 8 9 0".split(" "),null,y,rh,0,unit);y+=rh;}
   row("q w e r t y u i o p".split(" "),shift?"Q W E R T Y U I O P".split(" "):null,y,rh,0,unit);y+=rh;
   row("a s d f g h j k l".split(" "),shift?"A S D F G H J K L".split(" "):null,y,rh,unit*.5f,unit);y+=rh;
   add("SHIFT",caps?"⇪":"⇧",0,y,unit*1.5f,y+rh);row("z x c v b n m".split(" "),shift?"Z X C V B N M".split(" "):null,y,rh,unit*1.5f,unit);add("BACK","⌫",unit*8.5f,y,w,y+rh);y+=rh;
  }else if(mode==1){row("1 2 3 4 5 6 7 8 9 0".split(" "),null,y,rh,0,unit);y+=rh;row("@ # £ _ & - + ( ) /".split(" "),null,y,rh,0,unit);y+=rh;add("MORE","=\\<",0,y,unit*1.5f,y+rh);row(new String[]{"*","\"","'",":",";","!","?"},null,y,rh,unit*1.5f,unit);add("BACK","⌫",unit*8.5f,y,w,y+rh);y+=rh;
  }else{row("~ ` | • √ π ÷ × ¶ ∆".split(" "),null,y,rh,0,unit);y+=rh;row("€ ¥ $ ¢ ^ ° = { } \\".split(" "),null,y,rh,0,unit);y+=rh;add("MORE","?123",0,y,unit*1.5f,y+rh);row("% © ® ™ ✓ [ ]".split(" "),null,y,rh,unit*1.5f,unit);add("BACK","⌫",unit*8.5f,y,w,y+rh);y+=rh;}
  add("MODE",mode==0?"?123":"ABC",0,y,unit*1.5f,y+rh);float x=unit*1.5f;
  if(prefs.b("comma_key")){add(",",",",x,y,x+unit,y+rh);x+=unit;}
  if(mode==0&&prefs.b("emoji_key")){add("EMOJI","☺",x,y,x+unit,y+rh);x+=unit;}else if(mode!=0){add("NUM","1 2\n3 4",x,y,x+unit,y+rh);x+=unit;}
  float end=w-unit*1.5f;if(prefs.b("period_key"))end-=unit;add("SPACE","",x,y,end,y+rh);
  if(prefs.b("period_key"))add(".",".",end,y,end+unit,y+rh);add("ENTER",action,w-unit*1.5f,y,w,y+rh);
  if(prefs.s("layout").equals("split")){float gap=unit*.65f;for(Key k:keys){if(k.value.equals("SPACE"))continue;float cx=k.bounds.centerX();if(cx<w/2){k.bounds.left*=.92f;k.bounds.right*=.92f;}else{k.bounds.left=w-(w-k.bounds.left)*.92f;k.bounds.right=w-(w-k.bounds.right)*.92f;}}}
 }
 @Override protected void onDraw(Canvas c){
  c.drawColor(bg);if(background!=null){paint.setAlpha(90);float fit=Math.max(getWidth()/(float)background.getWidth(),getHeight()/(float)background.getHeight()),pw=background.getWidth()*fit,ph=background.getHeight()*fit;c.save();c.clipRect(0,0,getWidth(),getHeight());c.drawBitmap(background,null,new RectF((getWidth()-pw)/2,(getHeight()-ph)/2,(getWidth()+pw)/2,(getHeight()+ph)/2),paint);c.restore();paint.setAlpha(255);}
  float gap=Math.max(density*2,prefs.n("key_spacing")*density),font=prefs.n("font_size")*density;
  int fontMode=prefs.n("font");Typeface type=fontMode==1?Typeface.create("sans-serif-medium",0):fontMode==2?Typeface.create("sans-serif-rounded",0):fontMode==3?Typeface.MONOSPACE:Typeface.create("sans-serif",0);
  paint.setTypeface(type);paint.setTextAlign(Paint.Align.CENTER);
  for(Key k:keys){RectF r=new RectF(k.bounds);r.inset(gap,gap);boolean modifier=k.value.equals("SHIFT")||k.value.equals("BACK")||k.value.equals("MODE")||k.value.equals("MORE")||k.value.equals("NUM")||k.value.equals(",")||k.value.equals(".");
   paint.setColor(k.value.equals("ENTER")?accent:k==active?blend(keyColour,accent,.28f):modifier?special:keyColour);
   c.drawRoundRect(r,k.value.equals("MODE")||k.value.equals("ENTER")?r.height()/2:Math.min(15*density,r.height()/5),k.value.equals("MODE")||k.value.equals("ENTER")?r.height()/2:Math.min(15*density,r.height()/5),paint);
   paint.setColor(k.value.equals("ENTER")?0xff072755:textColour);paint.setTextSize(k.label.length()>2?font*.55f:font);if(k.value.equals("SHIFT")&&shift)paint.setColor(ink);
   String label=k.label;float baseline=r.centerY()-(paint.ascent()+paint.descent())/2;
   if(drawIcon(c,k,r)){}else if(label.contains("\n")){String[] ls=label.split("\n");c.drawText(ls[0],r.centerX(),baseline-font*.25f,paint);c.drawText(ls[1],r.centerX(),baseline+font*.4f,paint);}else c.drawText(label,r.centerX(),baseline,paint);
   if(k.value.equals("SPACE")){paint.setTextSize(10*density);paint.setAlpha(140);c.drawText(privateField?"Private":prefs.s("language").equals("en_US")?"English (US)":"English (UK)",r.centerX(),r.bottom-6*density,paint);paint.setAlpha(255);}
   if(prefs.b("symbols_long")&&mode==0&&k.value.length()==1&&Character.isLetter(k.value.charAt(0))){String[] alts=alternatives(k.value);if(alts.length>0){paint.setTextSize(9*density);paint.setAlpha(140);c.drawText(alts[0],r.right-9*density,r.top+12*density,paint);paint.setAlpha(255);}}
  }
  if(gliding){pathPaint.setColor(ink);pathPaint.setStrokeWidth(4*density);pathPaint.setStyle(Paint.Style.STROKE);pathPaint.setStrokeCap(Paint.Cap.ROUND);c.drawPath(trail,pathPaint);}
  if(active!=null&&prefs.b("popup")&&!privateField&&!longMode&&active.value.length()==1){RectF r=new RectF(active.bounds);r.offset(0,-Math.min(r.height()*.7f,r.top));paint.setColor(special);c.drawRoundRect(r,12*density,12*density,paint);paint.setColor(textColour);paint.setTextSize(font*1.1f);c.drawText(active.label,r.centerX(),r.centerY()-(paint.ascent()+paint.descent())/2,paint);}
  if(longMode&&variants.length>0){float vw=Math.min(44*density,getWidth()/(float)variants.length),top=Math.max(0,down.bounds.top-down.bounds.height());float start=Math.max(0,Math.min(down.bounds.centerX()-vw*variants.length/2,getWidth()-vw*variants.length));for(int i=0;i<variants.length;i++){RectF r=new RectF(start+i*vw,top,start+(i+1)*vw,top+down.bounds.height());paint.setColor(i==variantIndex?accent:special);c.drawRoundRect(r,10*density,10*density,paint);paint.setColor(i==variantIndex?0xff092950:textColour);paint.setTextSize(font*.85f);c.drawText(variants[i],r.centerX(),r.centerY()-(paint.ascent()+paint.descent())/2,paint);}}
 }
 private boolean drawIcon(Canvas c,Key key,RectF r){
  String value=key.value;if(!value.equals("EMOJI")&&!value.equals("SHIFT")&&!value.equals("BACK")&&!(value.equals("ENTER")&&key.label.equals("⌕")))return false;
  c.save();c.translate(r.centerX(),r.centerY());c.scale(density,density);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.2f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
  if(value.equals("EMOJI")){c.drawCircle(0,0,10.5f,paint);paint.setStyle(Paint.Style.FILL);c.drawCircle(-3.5f,-3,1.2f,paint);c.drawCircle(3.5f,-3,1.2f,paint);paint.setStyle(Paint.Style.STROKE);c.drawArc(-5,-3,5,6,0,180,false,paint);}
  else if(value.equals("SHIFT")){Path path=new Path();path.moveTo(-11,-2);path.lineTo(0,-13);path.lineTo(11,-2);path.lineTo(5,-2);path.lineTo(5,10);path.lineTo(-5,10);path.lineTo(-5,-2);path.close();c.drawPath(path,paint);if(caps)c.drawLine(-5,14,5,14,paint);}
  else if(value.equals("BACK")){Path path=new Path();path.moveTo(-3,-10);path.lineTo(12,-10);path.lineTo(12,10);path.lineTo(-3,10);path.lineTo(-13,0);path.close();c.drawPath(path,paint);c.drawLine(-2,-4,6,4,paint);c.drawLine(-2,4,6,-4,paint);}
  else{c.drawCircle(-2,-2,8,paint);c.drawLine(4,4,12,12,paint);}
  paint.setStyle(Paint.Style.FILL);c.restore();return true;
 }
 private static int blend(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 private Key at(float x,float y){for(Key k:keys)if(k.bounds.contains(x,y))return k;
  // The strips beside A and L belong to those keys.
  if(mode==0&&y>=0&&y<getHeight())for(Key k:keys)if(k.value.equals(x<getWidth()/2f?"a":"l")&&y>=k.bounds.top&&y<k.bounds.bottom)return k;return null;}
 /** Learned aim, or null when it is off. It only moves the edges between letters. */
 private AimLearner aim;private AimLearner.Tap tap;
 public void aim(AimLearner a){aim=a;}
 /** Where the letter just sent was tapped, once; null when it didn't come from a plain tap. */
 public AimLearner.Tap takeTap(){AimLearner.Tap t=tap;tap=null;return t;}
 /** The key a finger means: the one under it or, between letters, the one the learned aim points to. */
 private Key meant(float x,float y){
  Key k=at(x,y);if(aim==null||mode!=0||!isLetter(k))return k;float[] u=units(k,x,y);char c=aim.pick(u[0],u[1],k.value.charAt(0));if(c==k.value.charAt(0))return k;
  for(Key o:keys)if(o.value.length()==1&&o.value.charAt(0)==c)return o;return k;
 }
 /** A place on the letter layout in keys, measured from the key under it, so every keyboard size reads the same. */
 private static float[] units(Key k,float x,float y){float[] m=LanguageEngine.coord(k.value.charAt(0));return new float[]{m[0]+(x-k.bounds.centerX())/k.bounds.width(),m[1]+(y-k.bounds.centerY())/k.bounds.height()};}
 private final Runnable repeatDelete=new Runnable(){public void run(){if(down!=null&&down.value.equals("BACK")&&!gestureConsumed){repeat=true;listener.key("BACK");handler.postDelayed(this,55);}}};
 private void haptic(){if(prefs.b("haptic")){android.os.Vibrator v=(android.os.Vibrator)getContext().getSystemService(Context.VIBRATOR_SERVICE);if(v!=null&&v.hasVibrator())v.vibrate(VibrationEffect.createOneShot(prefs.n("haptic_strength"),VibrationEffect.DEFAULT_AMPLITUDE));}if(prefs.b("sound"))playSoundEffect(SoundEffectConstants.CLICK);}
 /** The finger whose key is being pressed, or -1. */
 private int pointer=-1;
 @Override public boolean onTouchEvent(android.view.MotionEvent e){
  int i=e.getActionIndex(),p;switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:press(e.getPointerId(0),e.getX(),e.getY());return true;
   // Fast typing with two thumbs: the second key goes down before the first comes up. Type the first one now, then start on the second.
   case MotionEvent.ACTION_POINTER_DOWN:p=e.findPointerIndex(pointer);if(p>=0)release(e.getX(p),e.getY(p));press(e.getPointerId(i),e.getX(i),e.getY(i));return true;
   case MotionEvent.ACTION_MOVE:p=e.findPointerIndex(pointer);if(p>=0)drag(e.getX(p),e.getY(p));return true;
   case MotionEvent.ACTION_POINTER_UP:if(e.getPointerId(i)==pointer)release(e.getX(i),e.getY(i));return true;
   case MotionEvent.ACTION_UP:if(e.getPointerId(i)==pointer)release(e.getX(i),e.getY(i));performClick();return true;
   case MotionEvent.ACTION_CANCEL:handler.removeCallbacksAndMessages(null);pointer=-1;down=active=null;longMode=gliding=false;invalidate();return true;
  }return true;
 }
 private void press(int id,float x,float y){
  pointer=id;down=active=meant(x,y);if(down==null)return;downX=lastX=x;downY=y;longMode=moved=gliding=gestureConsumed=repeat=false;variantIndex=0;variants=new String[0];trace.clear();trail.reset();trail.moveTo(x,y);haptic();
  if(isLetter(down))trace.add(normalized(x,y));
  if(down.value.equals("BACK"))handler.postDelayed(repeatDelete,400);
  else handler.postDelayed(()->{if(down==null||moved)return;if(down.value.equals("SPACE")){gestureConsumed=true;listener.longSpace();return;}if(down.value.equals("SHIFT")){gestureConsumed=true;listener.key("CAPS");return;}variants=alternatives(down.value);if(variants.length>0){longMode=true;invalidate();}},prefs.n("longpress"));invalidate();
 }
 private void drag(float x,float y){
  if(down==null)return;float dx=x-downX,dy=y-downY;if(Math.hypot(dx,dy)>12*density)moved=true;
  if(longMode){float vw=Math.min(44*density,getWidth()/(float)variants.length),start=Math.max(0,Math.min(down.bounds.centerX()-vw*variants.length/2,getWidth()-vw*variants.length));variantIndex=Math.max(0,Math.min(variants.length-1,(int)((x-start)/vw)));}
  else if(down.value.equals("SPACE")&&prefs.b("space_cursor")&&moved){int steps=(int)((x-lastX)/(10*density));if(steps!=0){listener.cursor(steps);lastX+=steps*10*density;gestureConsumed=true;handler.removeCallbacksAndMessages(null);}}
  else if(down.value.equals("BACK")&&prefs.b("delete_swipe")&&dx<-40*density&&!gestureConsumed){gestureConsumed=true;handler.removeCallbacksAndMessages(null);listener.deleteGesture();}
  else if(mode==0&&prefs.b("glide")&&isLetter(down)&&!privateField){trace.add(normalized(x,y));trail.lineTo(x,y);if(Math.hypot(dx,dy)>(24+(100-prefs.n("glide_sensitivity"))*.3f)*density){gliding=true;handler.removeCallbacksAndMessages(null);active=at(x,y);}}
  else if(moved)active=at(x,y);invalidate();
 }
 private void release(float x,float y){
  handler.removeCallbacksAndMessages(null);pointer=-1;if(down!=null&&!gestureConsumed){if(longMode&&variants.length>0)listener.key(variants[variantIndex]);else if(gliding&&trace.size()>3)listener.glide(new ArrayList<>(trace));else if(!repeat){Key release=meant(x,y);if(release!=null){String value=release.value;if(prefs.b("flick")&&isLetter(down)&&y-downY>20*density){String[] alt=alternatives(down.value);if(alt.length>0)value=alt[0];}Key under=at(x,y);tap=mode==0&&!moved&&isLetter(release)&&value.equals(release.value)&&isLetter(under)?new AimLearner.Tap(units(under,x,y)[0],units(under,x,y)[1],value.charAt(0)):null;listener.key(value);tap=null;}}}
  down=active=null;longMode=gliding=false;trace.clear();invalidate();
 }
 private boolean isLetter(Key k){return k!=null&&k.value.length()==1&&Character.isLetter(k.value.charAt(0));}
 private float[] normalized(float x,float y){int rows=prefs.b("number_row")?5:4;float rh=getHeight()/(float)rows;return new float[]{x/getWidth()*10,(y/rh)-(prefs.b("number_row")?1:0)-.5f};}
 private String[] alternatives(String k){
  switch(k.toLowerCase(Locale.ROOT)){case "a":return "@ á à â ä ã å æ".split(" ");case "e":return "3 é è ê ë ē".split(" ");case "i":return "8 í ì î ï ī".split(" ");case "o":return "9 ó ò ô ö õ ø œ".split(" ");case "u":return "7 ú ù û ü ū".split(" ");case "c":return "( ç ć č".split(" ");case "n":return ") ñ ń".split(" ");case "s":return "# ß ś š".split(" ");case "l":return "= ł".split(" ");case "y":return "6 ý ÿ".split(" ");case ".":return ". ? ! … , : ;".split(" ");case ",":return ", ' \" ; :".split(" ");case "£":return "£ € $ ¥ ¢ ₩ ₹".split(" ");case "-":return "- – — _".split(" ");case "1":return "¹ ½ ⅓ ¼ ⅛".split(" ");case "2":return "² ⅔".split(" ");case "3":return "³ ¾".split(" ");default:if(k.length()==1){String base="qwertyuiopasdfghjklzxcvbnm",symbols="1234567890@#$%&-+()/*\"':;!?";int i=base.indexOf(k);if(i>=0&&i<symbols.length())return new String[]{String.valueOf(symbols.charAt(i))};}return new String[0];}
 }
 @Override public boolean performClick(){return super.performClick();}
 /** Screen readers explore the keys by touch: tell them which key the finger is on, so it can be read out and typed. */
 @Override public boolean dispatchHoverEvent(MotionEvent e){AccessibilityManager m=(AccessibilityManager)getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);if(m!=null&&m.isTouchExplorationEnabled()){int id=e.getActionMasked()==MotionEvent.ACTION_HOVER_EXIT?-1:keys.indexOf(at(e.getX(),e.getY()));if(id!=hover){int was=hover;hover=id;tell(id,AccessibilityEvent.TYPE_VIEW_HOVER_ENTER);tell(was,AccessibilityEvent.TYPE_VIEW_HOVER_EXIT);}return true;}return super.dispatchHoverEvent(e);}
 /** Sends an accessibility event that comes from one key. */
 private void tell(int id,int type){AccessibilityManager m=(AccessibilityManager)getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);if(id<0||id>=keys.size()||m==null||!m.isEnabled()||getParent()==null)return;AccessibilityEvent e=AccessibilityEvent.obtain(type);e.setPackageName(getContext().getPackageName());e.setClassName("android.widget.Button");e.setContentDescription(accessLabel(keys.get(id)));e.setEnabled(true);e.setSource(this,id);getParent().requestSendAccessibilityEvent(this,e);}
 private String accessLabel(Key k){switch(k.value){case "SPACE":return "Space, hold for keyboard actions";case "BACK":return "Delete";case "ENTER":return "Enter or action";case "SHIFT":return caps?"Caps Lock on":shift?"Shift on":"Shift";case "EMOJI":return "Open emojis";case "MODE":return mode==0?"Numbers and symbols":"Letters";default:return k.label;}}
 @Override public AccessibilityNodeProvider getAccessibilityNodeProvider(){return new AccessibilityNodeProvider(){
  @Override public AccessibilityNodeInfo createAccessibilityNodeInfo(int id){if(id==View.NO_ID){AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain(KeySurface.this);onInitializeAccessibilityNodeInfo(n);for(int i=0;i<keys.size();i++)n.addChild(KeySurface.this,i);return n;}if(id<0||id>=keys.size())return null;Key k=keys.get(id);AccessibilityNodeInfo n=AccessibilityNodeInfo.obtain();n.setSource(KeySurface.this,id);n.setParent(KeySurface.this);n.setPackageName(getContext().getPackageName());n.setClassName("android.widget.Button");n.setContentDescription(accessLabel(k));n.setClickable(true);n.setEnabled(true);n.setFocusable(true);n.setTextEntryKey(true);n.setAccessibilityFocused(id==focused);n.setVisibleToUser(true);Rect r=new Rect();k.bounds.roundOut(r);n.setBoundsInParent(r);int[] loc=new int[2];getLocationOnScreen(loc);r.offset(loc[0],loc[1]);n.setBoundsInScreen(r);n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);n.addAction(id==focused?AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS:AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);return n;}
  @Override public boolean performAction(int id,int action,Bundle args){if(id<0||id>=keys.size())return false;if(action==AccessibilityNodeInfo.ACTION_CLICK){listener.key(keys.get(id).value);return true;}if(action==AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS){if(focused==id)return false;int was=focused;focused=id;tell(was,AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);tell(id,AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);return true;}if(action==AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS&&focused==id){focused=-1;tell(id,AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);return true;}return false;}
 };}
}
