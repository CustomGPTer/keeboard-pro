// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import android.Manifest;
import android.content.*;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.text.style.SuggestionSpan;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public final class KeeBoardService extends InputMethodService implements KeySurface.Listener {
 private static java.lang.ref.WeakReference<KeeBoardService> current=new java.lang.ref.WeakReference<>(null);
 public static KeeBoardService currentInstance(){return current.get();}
 private Prefs prefs;private SecureStore store;private ClipboardVault clipboard;private ClipboardManager manager;private VoiceController voice;
 private LinearLayout root,body,toolbar,suggestions,frame;private KeySurface surface;private TextView voiceStatus;private EditText localField;
 private final Handler ui=new Handler(Looper.getMainLooper());private final ExecutorService worker=Executors.newSingleThreadExecutor();private volatile LanguageEngine language;private int generation;private int mode;private boolean upper,locked,secret,incognito,closing;private long lastShift;private String panel="keyboard",lastInserted="",lastDeleted="";private boolean undoDeleted,autoSpace;private String correctionContext,correctionOriginal,rejectedContext;
 /** The box being typed in, to tell an app refreshing its text from a move to another box. */
 /** A word just finished that may be learned. It counts once the next word is finished or the box is left, unless it was changed first. */
 private String pendingWord;private boolean pendingStart;private int pendingBurns;private EmojiWords emojiWords;
 private String field="";private boolean sameField,spaceTyped;private long takenStamp=-1;
 private final java.util.List<View> inlineViews=new java.util.ArrayList<>();private boolean toolbarChips;private int inlineSerial;private java.util.List<String> glideCandidates=Collections.emptyList();
 private JSONArray emojiCatalog,mediaCatalog;private Typeface emojiTypeface;private String emojiGroup="Recent";private boolean clipboardListening,destroyed;private int inputSerial;private long failedStamp=-1;
 private final ClipboardManager.OnPrimaryClipChangedListener clipListener=()->{if(prefs.b("private_clipboard")){privateCopy();return;}if(isInputViewShown()&&!privateMode()&&prefs.b("clipboard_history")){final int serial=inputSerial;final ClipData snapshot=manager.getPrimaryClip();worker.execute(()->{if(serial==inputSerial&&!privateMode()&&!closing)clipboard.capture(snapshot);});}};
 @Override public void onCreate(){super.onCreate();current=new java.lang.ref.WeakReference<>(this);prefs=new Prefs(this);store=SecureStore.get(this);clipboard=new ClipboardVault(this);manager=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);voice=new VoiceController(this);loadLanguage();BurnManager.state(this).edit().putBoolean("ime_selected",true).apply();BurnManager.check(this);registerClipboard();catchUp();}
 private void loadLanguage(){int ticket=++generation;String lang=prefs.s("language");worker.execute(()->{try{LanguageEngine l=Lexicons.get(this,lang);EmojiWords w=Lexicons.emojiWords(this);ui.post(()->{if(ticket==generation){language=l;emojiWords=w;refreshSuggestions();}});}catch(IOException e){ui.post(()->toast("The bundled dictionary could not be loaded"));}});}
 @Override public View onCreateInputView(){
  // An opaque theme window can leave a black band beyond the actual content.
  getWindow().getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  frame=new NavigationSafeFrame(this);frame.setGravity(Gravity.BOTTOM|Gravity.END);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);frame.addView(root,new LinearLayout.LayoutParams(-1,-2));
  surface=new KeySurface(this,this);saveAim();loadAim();root.setBackgroundColor(surface.backgroundColour());buildKeyboard();return frame;
 }
 @Override public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype){super.onCurrentInputMethodSubtypeChanged(subtype);if(subtype!=null&&prefs!=null){String tag=subtype.getLanguageTag();prefs.put("language",tag.contains("US")||subtype.getLocale().contains("US")?"en_US":"en_GB");loadLanguage();if(root!=null)buildKeyboard();}}
 /** What identifies a text box: another box, or the same one asking for something different, starts the keyboard afresh. */
 private static String fieldKey(EditorInfo e){return e.packageName+"|"+e.fieldId+"|"+e.inputType+"|"+e.imeOptions+"|"+e.fieldName+"|"+e.hintText+"|"+e.label;}
 @Override public void onStartInput(EditorInfo info,boolean restarting){super.onStartInput(info,restarting);
  // Apps restart the box whenever they set its text themselves: stay on the symbols page or panel that is open.
  String now=fieldKey(info);sameField=restarting&&root!=null&&!closing&&isInputViewShown()&&now.equals(field);field=now;inlineSerial++;inlineViews.clear();if(sameField)return;countWord();
  inputSerial++;voice.stop(true);mode=0;panel="keyboard";localField=null;lastInserted=lastDeleted="";glideCandidates=Collections.emptyList();autoSpace=false;correctionContext=rejectedContext=tidied=null;spaceTyped=false;saveAim();loadAim();
  int type=info.inputType;int cls=type&InputType.TYPE_MASK_CLASS;int variation=type&InputType.TYPE_MASK_VARIATION;
  secret=(cls==InputType.TYPE_CLASS_TEXT&&(variation==InputType.TYPE_TEXT_VARIATION_PASSWORD||variation==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD||variation==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))||(cls==InputType.TYPE_CLASS_NUMBER&&variation==InputType.TYPE_NUMBER_VARIATION_PASSWORD);
  if(cls==InputType.TYPE_CLASS_PHONE)mode=4;else if(cls==InputType.TYPE_CLASS_NUMBER||cls==InputType.TYPE_CLASS_DATETIME)mode=3;
  upper=false;locked=false;loadLanguage();if(root!=null)buildKeyboard();
 }
 @Override public void onStartInputView(EditorInfo info,boolean restarting){super.onStartInputView(info,restarting);closing=false;BurnManager.check(this);BurnManager.used(this);if(language!=null)language.setPersonal(store.allWords());if(sameField){sameField=false;if(panel.equals("keyboard")){updateCase();refreshSuggestions();}return;}surface.reload();buildKeyboard();registerClipboard();catchUp();if(!privateMode())clipboard.items();if(LockManager.consumeGrant()){LockManager.unlockKeyboard();clipboardPanel();}}
 @Override public void onFinishInputView(boolean finishing){saveAim();countWord();closing=true;inputSerial++;voice.stop(true);unregisterUnlessPrivate();LockManager.relockKeyboard();BurnManager.used(this);localField=null;super.onFinishInputView(finishing);}
 @Override public void onFinishInput(){countWord();voice.stop(true);inputSerial++;super.onFinishInput();}
 @Override public void onWindowHidden(){saveAim();closing=true;inputSerial++;voice.stop(true);unregisterUnlessPrivate();LockManager.relockKeyboard();super.onWindowHidden();}
 @Override public void onDestroy(){destroyed=true;unregisterClipboard();if(!BurnManager.selected(this)){if(prefs.b("burn_switch"))BurnManager.burn(this,"Keyboard switched");BurnManager.state(this).edit().putBoolean("ime_selected",false).commit();}else if(prefs.b("burn_switch"))BurnManager.checkSoon(this);voice.close();worker.shutdownNow();if(surface!=null)surface.dispose();current.clear();super.onDestroy();}
 @Override public void onUpdateSelection(int oldStart,int oldEnd,int newStart,int newEnd,int composingStart,int composingEnd){super.onUpdateSelection(oldStart,oldEnd,newStart,newEnd,composingStart,composingEnd);if(surface!=null&&localField==null&&panel.equals("keyboard")){updateCase();refreshSuggestions();}}
 @Override public boolean onEvaluateFullscreenMode(){return false;}
 @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);if(root!=null)buildKeyboard();}
 private void registerClipboard(){if(!clipboardListening&&(prefs.b("private_clipboard")||(prefs.b("clipboard_history")&&!privateMode()))){manager.addPrimaryClipChangedListener(clipListener);clipboardListening=true;}}
 private void unregisterUnlessPrivate(){if(!prefs.b("private_clipboard"))unregisterClipboard();}
 /** Settings changed the clipboard options: start or stop listening straight away. */
 public void refreshClipboardListener(){ui.post(()->{if(prefs.b("private_clipboard")){registerClipboard();catchUp();}else if(!isInputViewShown())unregisterClipboard();else{unregisterClipboard();registerClipboard();}});}
 /** Private clipboard: anything left on Android's clipboard (copied while KeeBoard Pro wasn't running) is taken in and wiped. */
 private void catchUp(){if(prefs.b("private_clipboard"))privateCopy();}
 /** Private clipboard: keep the copy in the keyboard's own vault, then empty Android's clipboard (now, or after the grace time). */
 private void privateCopy(){
  final ClipData clip;try{clip=manager.getPrimaryClip();}catch(Exception e){return;}
  if(ClipboardVault.empty(clip))return;
  final long stamp=clip.getDescription().getTimestamp();if(stamp==failedStamp||stamp==takenStamp)return;takenStamp=stamp;final boolean sensitive=ClipboardVault.sensitive(clip),memoryOnly=sensitive||incognito;
  worker.execute(()->{boolean ok=memoryOnly?ClipboardVault.hold(clip,sensitive):clipboard.save(clip);ui.post(()->{
   if(destroyed)return;
   if(!ok){failedStamp=stamp;toast("That copy couldn't be kept privately, so it was left on Android's clipboard");return;}
   BurnManager.schedule(this);
   if(prefs.b("private_grace"))ui.postDelayed(()->wipeIf(stamp),prefs.n("private_grace_seconds")*1000L);else wipeIf(stamp);
   if(panel.equals("Clipboard")&&root!=null&&!LockManager.keyboardLocked(this))clipboardPanel();
  });});
 }
 private void wipeIf(long stamp){try{ClipData now=manager.getPrimaryClip();if(now!=null&&now.getDescription().getTimestamp()==stamp)manager.clearPrimaryClip();}catch(Exception ignored){}}
 /** A burn just ran: rebuild from what is left. */
 public void afterBurn(){if(destroyed)return;ui.post(()->{if(destroyed)return;loadAim();pendingWord=null;if(language!=null)language.setPersonal(store.allWords());if(root!=null&&surface!=null){surface.reload();if(panel.equals("Clipboard"))clipboardPanel();else buildKeyboard();}});}
 private void unregisterClipboard(){if(clipboardListening){manager.removePrimaryClipChangedListener(clipListener);clipboardListening=false;}}
 /** Ordinary text: not an email address, web address or a field that asks for no suggestions. */
 private boolean plainText(){EditorInfo info=getCurrentInputEditorInfo();if(info==null)return true;int t=info.inputType;if((t&InputType.TYPE_MASK_CLASS)!=InputType.TYPE_CLASS_TEXT)return false;int v=t&InputType.TYPE_MASK_VARIATION;return v!=InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS&&v!=InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS&&v!=InputType.TYPE_TEXT_VARIATION_URI&&(t&InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)==0;}
 private boolean privateMode(){EditorInfo info=getCurrentInputEditorInfo();return secret||incognito||(info!=null&&(info.imeOptions&EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0);}
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private int height(){boolean landscape=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;return Math.round(dp(prefs.n(landscape?"landscape_height":"height"))*keyScale());}
 /** Emoji, GIF, clipboard and other panels: the same total height as the keyboard (title row 49 dp, toolbar 46 dp, suggestion bar 34 dp). */
 private int panelHeight(){return height()-dp(3)+(prefs.b("suggestions")&&prefs.b("word_suggestions")?dp(34):0);}
 /** Key rows only: the suggestion bar and toolbar keep their size. */
 private float keyScale(){return Math.max(70,Math.min(120,prefs.n("key_height")))/100f;}
 private TextView text(String value,int size){TextView t=new TextView(this);t.setText(value);t.setTextColor(surface.foregroundColour());// The rows have fixed heights: large system text is followed up to 130%, beyond that it would be cut off.
  t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,size*Math.min(1.3f,getResources().getConfiguration().fontScale));t.setGravity(Gravity.CENTER_VERTICAL);return t;}
 private android.graphics.drawable.Drawable rounded(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 private int tileColour(){return surface.keyColourValue();}
 private TextView button(String label,Runnable action){TextView b=text(label,15);b.setGravity(Gravity.CENTER);b.setPadding(dp(10),dp(8),dp(10),dp(8));b.setBackground(rounded(tileColour(),14));b.setContentDescription(label);b.setOnClickListener(v->action.run());return b;}
 private void addButton(LinearLayout row,String label,Runnable action){TextView b=button(label,action);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(43),1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(b,lp);}
 private void detachSurface(){if(surface.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)surface.getParent()).removeView(surface);}
 private void applyWidth(){String layout=prefs.s("layout");int width=getResources().getDisplayMetrics().widthPixels;LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(layout.equals("standard")||layout.equals("split")?-1:(int)(width*(layout.equals("floating")?prefs.n("floating_width")/100f:.82f)),-2);root.setLayoutParams(lp);frame.setGravity(Gravity.BOTTOM|(layout.equals("left")||layout.equals("floating")?Gravity.START:Gravity.END));if(layout.equals("floating")){int spare=Math.max(0,width-lp.width);root.setTranslationX(spare*prefs.n("float_offset")/100f);}else root.setTranslationX(0);}
 private void buildToolbar(){
  toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER);root.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(46)));fillToolbar();
 }
 private void fillToolbar(){
  if(toolbar==null)return;toolbar.removeAllViews();toolbarChips=false;
  String[] labels={"▦","☺","GIF","⚙","▤","●","🔥"};String[] descriptions={"Keyboard tools","Emojis and stickers","Offline GIFs","KeeBoard Pro settings","Clipboard","Offline voice typing","Panic burn. Hold for 2 seconds"};
  Runnable[] actions={this::tools,()->emojiPanel("Recent"),()->mediaPanel("gif"),()->settings("home"),this::clipboardPanel,this::startVoice,this::panicBurn};
  for(int i=0;i<labels.length;i++){if(i==5&&!prefs.b("voice"))continue;if(i==6&&!prefs.b("burn_panic"))continue;final int index=i;ToolIcon b=new ToolIcon(this,i,surface.foregroundColour(),surface.accentColour(),descriptions[i],actions[index]);toolbar.addView(b,new LinearLayout.LayoutParams(0,-1,1));}
 }
 /** Panic button: held for 2 seconds, burns everything ticked in Burn straight away. */
 private void panicBurn(){worker.execute(()->{BurnManager.burn(this,"Panic button");ui.post(()->toast("Burned"));});}
 private void buildKeyboard(){
  if(root==null)return;localField=null;panel="keyboard";root.removeAllViews();detachSurface();applyWidth();root.setBackgroundColor(surface.backgroundColour());paintNavigation();
  // Fixed bar while predictive text is on, so the keyboard never changes height. Private fields leave it blank.
  if(prefs.b("suggestions")&&prefs.b("word_suggestions")){suggestions=new LinearLayout(this);root.addView(suggestions,new LinearLayout.LayoutParams(-1,dp(34)));}else suggestions=null;
  buildToolbar();root.addView(surface,new LinearLayout.LayoutParams(-1,height()));updateCase();refreshSuggestions();
 }
 /** Samsung and Android 15+ draw the navigation bar over the keyboard window: fill it with the keyboard background. */
 private void paintNavigation(){
  int bg=surface.backgroundColour();if(frame instanceof NavigationSafeFrame)((NavigationSafeFrame)frame).setNavColour(bg|0xff000000);
  try{Window w=getWindow().getWindow();if(w==null)return;w.setNavigationBarColor(bg|0xff000000);boolean light=Color.luminance(bg|0xff000000)>.5f;
   if(Build.VERSION.SDK_INT>=30){WindowInsetsController c=w.getInsetsController();if(c!=null)c.setSystemBarsAppearance(light?WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS:0,WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);}
   else{View v=w.getDecorView();int f=v.getSystemUiVisibility();v.setSystemUiVisibility(light?f|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:f&~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
  }catch(RuntimeException ignored){}
 }
 private static final int CAPITALS=InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_CAP_WORDS|InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS;
 private void updateCase(){
  InputConnection ic=getCurrentInputConnection();if(!locked&&prefs.b("auto_caps")&&ic!=null&&mode==0&&!secret&&localField==null){EditorInfo info=getCurrentInputEditorInfo();int flags=info==null?0:info.inputType;int var=flags&InputType.TYPE_MASK_VARIATION;
   // Capitals only where the app asks for them, and the kind it asks for: sentences, every word (names) or every letter (postcodes).
   if((flags&InputType.TYPE_MASK_CLASS)==InputType.TYPE_CLASS_TEXT&&(flags&CAPITALS)!=0&&var!=InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS&&var!=InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS&&var!=InputType.TYPE_TEXT_VARIATION_URI)upper=ic.getCursorCapsMode(flags&CAPITALS)!=0;}
  surface.state(mode,upper||locked,locked,actionLabel(),secret);
 }
 private String actionLabel(){EditorInfo e=getCurrentInputEditorInfo();if(localField!=null)return "✓";if(e==null)return "↵";switch(e.imeOptions&EditorInfo.IME_MASK_ACTION){case EditorInfo.IME_ACTION_SEARCH:return "⌕";case EditorInfo.IME_ACTION_SEND:return "➤";case EditorInfo.IME_ACTION_GO:return "→";case EditorInfo.IME_ACTION_DONE:return "✓";case EditorInfo.IME_ACTION_NEXT:return "⇥";default:return "↵";}}
 private CharSequence before(int count){InputConnection ic=getCurrentInputConnection();CharSequence b=ic==null?null:ic.getTextBeforeCursor(count,0);return b==null?"":b;}
 private void commit(String value){
  if(localField!=null&&localField.hasFocus()){Editable e=localField.getText();int start=Math.max(0,localField.getSelectionStart()),end=Math.max(start,localField.getSelectionEnd());e.replace(start,end,value);localField.setSelection(start+value.length());return;}
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;ic.commitText(value,1);noteUse();lastInserted=value;lastDeleted="";undoDeleted=autoSpace=spaceTyped=false;glideCandidates=Collections.emptyList();ui.post(this::refreshSuggestions);
 }
 /** Typing counts as use for the inactivity burn, noted at most every 20 seconds. A burn already overdue still runs first. */
 private void noteUse(){if(!prefs.b("burn_inactivity"))return;long now=System.currentTimeMillis(),last=BurnManager.state(this).getLong("last_used",0);if(now>=last&&now-last<20_000)return;if(BurnClock.isDue(BurnClock.inactivityDue(last,prefs.n("inactivity_minutes")),now))BurnManager.check(this);BurnManager.used(this);}
 /** True while the cursor is still right after what a suggestion, swipe or auto-space put in. */
 private boolean justInserted(){return autoSpace&&!lastInserted.isEmpty()&&before(lastInserted.length()).toString().equals(lastInserted);}
 @Override public void key(String value){
  noteUse();final boolean afterSpace=spaceTyped;final String tidy=tidied;tidied=null;AimLearner.Tap tap=surface==null?null:surface.takeTap();if(!value.equals("SPACE"))spaceTyped=false;
  if(!value.equals("BACK")&&!value.equals("SHIFT")&&!value.equals("CAPS"))correctionContext=null;
  InputConnection ic=getCurrentInputConnection();switch(value){
   case "SHIFT":long now=SystemClock.uptimeMillis();if(now-lastShift<350){locked=!locked;upper=locked;}else{locked=false;upper=!upper;}lastShift=now;surface.state(mode,upper,locked,actionLabel(),secret);return;
   case "CAPS":locked=!locked;upper=locked;surface.state(mode,upper,locked,actionLabel(),secret);return;
   case "MODE":mode=mode==0?1:0;surface.state(mode,upper||locked,locked,actionLabel(),secret);return;
   case "MORE":mode=mode==1?2:1;surface.state(mode,upper||locked,locked,actionLabel(),secret);return;
   case "NUM":mode=3;surface.state(mode,false,false,actionLabel(),secret);return;
   case "EMOJI":if(localField!=null)localField.clearFocus();emojiPanel("Recent");return;
   case "BACK":delete();return;
   case "SPACE":space();return;
   case "ENTER":if(localField!=null){localField.clearFocus();detachSurface();return;}if(ic!=null){aimWord(LanguageEngine.trailingWord(before(100).toString()),null);wordDone(null,false);EditorInfo info=getCurrentInputEditorInfo();int act=info==null?EditorInfo.IME_ACTION_NONE:info.imeOptions&EditorInfo.IME_MASK_ACTION;if(info!=null&&(info.imeOptions&EditorInfo.IME_FLAG_NO_ENTER_ACTION)==0&&act!=EditorInfo.IME_ACTION_NONE&&act!=EditorInfo.IME_ACTION_UNSPECIFIED){autoSpace=false;countWord();ic.performEditorAction(act);if(act==EditorInfo.IME_ACTION_DONE)requestHideSelf(0);}else commit("\n");autoSpace=false;}updateCase();return;
  }
  // More typed straight onto a finished word (john.smith, a word gone back to): it wasn't a word of its own.
  if(pendingWord!=null&&localField==null&&!".,!?;:)\"”".contains(value)&&before(pendingWord.length()+4).toString().replaceAll("[.,!?;:)\"”]+$","").endsWith(pendingWord))pendingWord=null;
  // ".5", ".com" or "!=" after a space: the space was meant, so put it back.
  if(tidy!=null&&localField==null&&ic!=null&&!".,!?;:)\"”'’".contains(value)&&before(40).toString().equals(tidy)){String mark=tidy.substring(tidy.length()-1);ic.beginBatchEdit();ic.deleteSurroundingText(1,0);commit(" "+mark);ic.endBatchEdit();}
  if(value.length()==1&&Character.isLetter(value.charAt(0))){aimLetter(value,tap);if(localField==null&&justInserted()&&!lastInserted.endsWith(" "))commit(" ");autoSpace=false;if(upper||locked)value=value.toUpperCase(Locale.ROOT);commit(value);if(!locked)upper=false;EditorInfo info=getCurrentInputEditorInfo();if(info!=null&&(info.inputType&InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS)!=0)updateCase();else surface.state(mode,upper||locked,locked,actionLabel(),secret);}
  else{
   if(".,!?;:)\"”".contains(value))wordDone(null,false);
   if(".,!?;:".contains(value)&&localField==null&&ic!=null&&justInserted()&&lastInserted.endsWith(" "))ic.deleteSurroundingText(1,0);
   // "valves ." -> "valves.": a space typed just before the mark is taken out.
   boolean took=false;if(".,!?".contains(value)&&localField==null&&ic!=null&&afterSpace&&!justInserted()&&prefs.b("tidy_spaces")&&plainText()){String b=before(3).toString();int n=b.length();if(n>1&&b.charAt(n-1)==' '&&(Character.isLetterOrDigit(b.charAt(n-2))||")\"”'’".indexOf(b.charAt(n-2))>=0)){ic.deleteSurroundingText(1,0);took=true;}}
   aimWord(LanguageEngine.trailingWord(before(100).toString()),null);commit(value);if(took)tidied=before(40).toString();autoSpace=false;if(prefs.b("apostrophe_switch")&&value.equals("'")&&mode!=0){mode=0;surface.state(mode,upper||locked,locked,actionLabel(),secret);}if(prefs.b("auto_space_punctuation")&&plainText()&&".,!?;:".contains(value)&&localField==null){commit(" ");autoSpace=true;}updateCase();
  }
  ui.post(this::refreshSuggestions);
 }
 private void space(){
  if(localField!=null){commit(" ");return;}InputConnection ic=getCurrentInputConnection();if(ic==null)return;
  // A suggestion or auto-space already put this space in.
  if(justInserted()&&lastInserted.endsWith(" ")){autoSpace=false;spaceTyped=true;updateCase();return;}
  boolean second=spaceTyped;String before=before(100).toString(),word=LanguageEngine.trailingWord(before);
  // A second space straight after a full stop or comma isn't needed. A third press still adds one.
  if(second&&prefs.b("tidy_spaces")&&plainText()&&before.length()>1&&before.endsWith(" ")&&".,!?;:…".indexOf(before.charAt(before.length()-2))>=0){spaceTyped=autoSpace=false;updateCase();return;}
  String corrected=null;
  if(prefs.b("autocorrect")&&plainText()&&!privateMode()&&language!=null&&!before.equals(rejectedContext)&&acceptableCase(before,word)){corrected=language.obviousCorrection(word,LanguageEngine.previousWord(before));if(corrected==null)corrected=pronounI(word);}
  aimWord(word,corrected);if(corrected!=null)replaceWord(corrected,false);
  if(corrected==null)wordDone(before,before.equals(rejectedContext));else countWord();
  rejectedContext=null;
  if(second&&prefs.b("double_space")&&plainText()&&before.endsWith(" ")&&before.length()>1&&Character.isLetterOrDigit(before.charAt(before.length()-2))){ic.deleteSurroundingText(1,0);commit(". ");}else{commit(" ");spaceTyped=true;}autoSpace=false;updateCase();
  if(corrected!=null){correctionOriginal=word;correctionContext=before(100).toString();}
 }
 /** The word before the cursor has just been finished. If Learned words is on and the dictionary doesn't know it, it is held to be counted.
  *  Never in password, private, Incognito, email or web boxes. 'kept': the user put it back after an auto-correction, so it is no slip. */
 private void wordDone(String text,boolean kept){
  countWord();if(!prefs.b("learn_words")||localField!=null||language==null||!plainText()||privateMode())return;
  String before=text!=null?text:before(100).toString(),typed=LanguageEngine.trailingWord(before),w=WordLearner.candidate(typed);if(w==null||language.contains(typed)||language.contains(w))return;
  int at=before.length()-typed.length();if(at>0&&!Character.isWhitespace(before.charAt(at-1))&&"\"“‘'’([".indexOf(before.charAt(at-1))<0)return;
  InputConnection ic=getCurrentInputConnection();CharSequence next=ic==null?null:ic.getTextAfterCursor(1,0);if(next!=null&&next.length()>0&&Character.isLetterOrDigit(next.charAt(0)))return;
  if(!kept&&language.obviousCorrection(w,LanguageEngine.previousWord(before))!=null)return;
  pendingWord=w;pendingStart=WordLearner.sentenceStart(before.substring(0,at));pendingBurns=store.burns();
 }
 private void countWord(){
  if(pendingWord==null)return;final String w=pendingWord;final boolean start=pendingStart;final int burns=pendingBurns;pendingWord=null;if(!prefs.b("learn_words"))return;
  worker.execute(()->{if(store.learn(w,start,System.currentTimeMillis()/86_400_000L,burns))ui.post(()->{if(!destroyed&&language!=null){language.setPersonal(store.allWords());refreshSuggestions();}});});
 }
 /** After a deletion: a finished word that has been gone back to is not counted yet. */
 private void checkPending(){if(pendingWord==null)return;String b=before(60).toString();int i=b.length();while(i>0&&!Character.isLetter(b.charAt(i-1)))i--;if(i==b.length()||!b.substring(0,i).endsWith(pendingWord))pendingWord=null;}
 /** A lone lower-case i (and i'm, i'll, i've, i'd) is always the pronoun I. */
 private static String pronounI(String word){switch(word){case "i":return "I";case "i'm":case "i’m":return "I'm";case "i'll":case "i’ll":return "I'll";case "i've":case "i’ve":return "I've";case "i'd":case "i’d":return "I'd";default:return null;}}
 /** Never auto-correct names: a capital is allowed only at the start of a sentence. */
 private static boolean acceptableCase(String before,String word){
  if(word.isEmpty())return false;for(int i=1;i<word.length();i++)if(Character.isUpperCase(word.charAt(i)))return false;
  if(!Character.isUpperCase(word.charAt(0)))return true;String head=before.substring(0,before.length()-word.length()).trim();
  return head.isEmpty()||".!?".indexOf(head.charAt(head.length()-1))>=0;
 }
 /** Backspace straight after an auto-correction puts back what was typed, and that word is then left alone. */
 private boolean undoCorrection(InputConnection ic){
  if(correctionContext==null||ic==null)return false;String now=before(100).toString();if(!now.equals(correctionContext)||!now.endsWith(" ")){correctionContext=null;return false;}
  CharSequence selected=ic.getSelectedText(0);if(selected!=null&&selected.length()>0)return false;
  String fixed=LanguageEngine.trailingWord(now.substring(0,now.length()-1));if(fixed.isEmpty()){correctionContext=null;return false;}
  ic.beginBatchEdit();ic.deleteSurroundingText(fixed.length()+1,0);commit(correctionOriginal);ic.endBatchEdit();
  correctionContext=null;rejectedContext=before(100).toString();lastInserted="";autoSpace=false;updateCase();refreshSuggestions();return true;
 }
 /** Text of the box up to a mark whose space was just taken out, so the space can go back if more follows straight on. */
 private String tidied;
 /** Learned aim for this layout, the taps of the word being typed, taps that were deleted, and a finished word waiting to be counted. */
 private AimLearner aim;private String aimSlot="";private boolean aimChanged;private final List<AimLearner.Tap> taps=new ArrayList<>();private final Map<Integer,AimLearner.Tap> dropped=new HashMap<>();private List<AimLearner.Tap> aimReady;private String aimMeant;
 private boolean aimLearns(){return aim!=null&&localField==null&&!privateMode()&&plainText();}
 private void forgetTaps(){taps.clear();dropped.clear();aimReady=null;}
 /** Reads the aim saved for this layout, or turns it off. Kept apart from the settings, on this phone only. */
 public void loadAim(){
  boolean land=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;aimSlot=prefs.s("layout")+(land?"_wide":"_tall");forgetTaps();aimChanged=false;
  aim=prefs.b("learn_aim")&&!prefs.s("layout").equals("split")?AimLearner.load(Prefs.aim(this).getString(aimSlot,"")):null;if(surface!=null)surface.aim(aim);
 }
 private void saveAim(){if(aim!=null&&aimChanged)Prefs.aim(this).edit().putString(aimSlot,aim.save()).apply();aimChanged=false;forgetTaps();}
 private void aimLetter(String value,AimLearner.Tap tap){
  if(!aimLearns()){forgetTaps();return;}
  if(aimReady!=null){aim.learnWord(aimReady,aimMeant);aimReady=null;aimChanged=true;}
  char c=Character.toLowerCase(value.charAt(0));AimLearner.Tap missed=dropped.remove(taps.size());
  // Deleted and typed again as the letter next door: the first tap was meant for this one.
  if(missed!=null&&missed.c!=c&&tap!=null){aim.learn(missed,c);aimChanged=true;}
  taps.add(tap==null?new AimLearner.Tap(-9,-9,'-'):tap);
 }
 private void aimBack(){aimReady=null;if(!taps.isEmpty()){AimLearner.Tap t=taps.remove(taps.size()-1);if(t.c!='-')dropped.put(taps.size(),t);}}
 /** A word is finished: hold its taps with the word that was meant. They count once the next letter is typed, unless the word is changed first. */
 private void aimWord(String typed,String corrected){
  if(!aimLearns()||language==null||taps.isEmpty()){taps.clear();dropped.clear();return;}StringBuilder b=new StringBuilder();for(AimLearner.Tap t:taps)b.append(t.c);
  String w=corrected!=null?corrected:language.contains(typed)?typed:null;aimReady=null;if(w!=null&&typed.toLowerCase(Locale.ROOT).equals(b.toString())){aimReady=new ArrayList<>(taps);aimMeant=w;}taps.clear();dropped.clear();
 }
 private void delete(){
  if(localField!=null&&localField.hasFocus()){Editable e=localField.getText();int a=Math.max(0,localField.getSelectionStart()),b=Math.max(a,localField.getSelectionEnd());if(a!=b)e.delete(a,b);else if(a>0)e.delete(graphemeStart(e.toString(),a),a);return;}
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;if(undoCorrection(ic)){forgetTaps();return;}aimBack();CharSequence selected=ic.getSelectedText(0);if(selected!=null&&selected.length()>0){lastDeleted=selected.toString();ic.commitText("",1);}else{String s=before(128).toString();if(!s.isEmpty()){int start=graphemeStart(s,s.length());lastDeleted=s.substring(start);ic.deleteSurroundingText(s.length()-start,0);}else{lastDeleted="";sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);}}
  checkPending();lastInserted="";undoDeleted=true;autoSpace=false;updateCase();refreshSuggestions();
 }
 private static int graphemeStart(String text,int end){android.icu.text.BreakIterator b=android.icu.text.BreakIterator.getCharacterInstance(Locale.ROOT);b.setText(text);int n=b.preceding(end);return n<0?0:n;}
 /** Moves by whole characters, so the cursor never lands inside an emoji and splits it. */
 private static int step(String t,int pos,int delta){android.icu.text.BreakIterator b=android.icu.text.BreakIterator.getCharacterInstance(Locale.ROOT);pos=Math.max(0,Math.min(t.length(),pos));
  for(int i=Math.abs(delta);i>0&&(delta<0?pos>0:pos<t.length());i--){int from=Math.max(0,pos-64);b.setText(t.substring(from,Math.min(t.length(),pos+64)));int n=delta<0?b.preceding(pos-from):b.following(pos-from);if(n==android.icu.text.BreakIterator.DONE)break;pos=from+n;}return pos;}
 @Override public void cursor(int delta){
  correctionContext=null;spaceTyped=false;
  if(localField!=null){localField.setSelection(step(localField.getText().toString(),localField.getSelectionEnd(),delta));return;}
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;ExtractedText e=ic.getExtractedText(new ExtractedTextRequest(),0);if(e!=null&&e.text!=null){int pos=step(e.text.toString(),e.selectionEnd,delta);ic.setSelection(e.startOffset+pos,e.startOffset+pos);}else for(int i=0;i<Math.min(Math.abs(delta),10);i++)sendDownUpKeyEvents(delta<0?KeyEvent.KEYCODE_DPAD_LEFT:KeyEvent.KEYCODE_DPAD_RIGHT);refreshSuggestions();
 }
 @Override public void deleteGesture(){
  if(localField!=null){delete();return;}InputConnection ic=getCurrentInputConnection();if(ic==null)return;String b=before(256).toString();int end=b.length();while(end>0&&Character.isWhitespace(b.charAt(end-1)))end--;int start=end;while(start>0&&!Character.isWhitespace(b.charAt(start-1)))start--;forgetTaps();lastDeleted=b.substring(start);lastInserted="";undoDeleted=true;ic.deleteSurroundingText(b.length()-start,0);checkPending();refreshSuggestions();
 }
 @Override public void longSpace(){tools();}
 @Override public void glide(java.util.List<float[]> points){
  if(language==null||privateMode()||localField!=null)return;final int serial=inputSerial;LanguageEngine engine=language;
  worker.execute(()->{java.util.List<String> result=engine.glide(points,3);ui.post(()->{if(serial!=inputSerial||closing||result.isEmpty())return;String b=before(1).toString();if(b.length()>0&&!Character.isWhitespace(b.charAt(0)))commit(" ");String value=result.get(0);if(locked)value=value.toUpperCase(Locale.ROOT);else if(upper)value=Character.toUpperCase(value.charAt(0))+value.substring(1);commit(value);glideCandidates=result;autoSpace=true;if(!locked)upper=false;refreshSuggestions();surface.state(mode,upper,locked,actionLabel(),secret);});});
 }
 private void replaceWord(String word,boolean space){
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;String old=LanguageEngine.trailingWord(before(100).toString());if(!old.isEmpty()&&Character.isUpperCase(old.charAt(0))&&!word.isEmpty())word=Character.toUpperCase(word.charAt(0))+word.substring(1);
  // A suggestion tapped with the cursor inside a word replaces all of it, and uses the space already there.
  if(space)aimWord(old,word.length()>old.length()&&word.toLowerCase(Locale.ROOT).startsWith(old.toLowerCase(Locale.ROOT))?old:word);final boolean picked=space;int rest=0;if(space){CharSequence after=ic.getTextAfterCursor(41,0);int n=after==null?0:after.length();if(!old.isEmpty())while(rest<n&&(Character.isLetter(after.charAt(rest))||(rest+1<n&&(after.charAt(rest)=='\''||after.charAt(rest)=='’')&&Character.isLetter(after.charAt(rest+1)))))rest++;if(rest<n&&after.charAt(rest)==' ')space=false;}
  ic.beginBatchEdit();ic.deleteSurroundingText(old.length(),rest);commit(word+(space?" ":""));ic.endBatchEdit();autoSpace=picked;refreshSuggestions();
 }
 /** Android 11+: ask autofill (Google, Samsung Pass) to send its offers here as chips instead of a floating bubble. Android draws each chip; KeeBoard never sees the details. */
 @Override public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(Bundle uiExtras){
  // Always asked for (even with the suggestion strip off or offers set to Off), so Android never falls back to its floating bubble.
  if(Build.VERSION.SDK_INT<30||prefs==null)return null;
  Bundle style=new Bundle();style.putBoolean("style_v1",true);Bundle styles=new Bundle();ArrayList<String> versions=new ArrayList<>();versions.add("androidx.autofill.inline.ui.version:v1");
  styles.putStringArrayList("androidx.autofill.inline.ui.version:key",versions);styles.putBundle("androidx.autofill.inline.ui.version:v1",style);
  android.widget.inline.InlinePresentationSpec spec=new android.widget.inline.InlinePresentationSpec.Builder(new android.util.Size(dp(56),dp(28)),new android.util.Size(dp(320),dp(28))).setStyle(styles).build();
  return new InlineSuggestionsRequest.Builder(Collections.singletonList(spec)).setMaxSuggestionCount(6).build();
 }
 @Override public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response){
  final int serial=++inlineSerial;final List<InlineSuggestion> list=response.getInlineSuggestions();
  if(list.isEmpty()){inlineViews.clear();refreshSuggestions();return true;}
  final View[] made=new View[list.size()];final int[] left={list.size()};
  for(int i=0;i<list.size();i++){final int index=i;try{list.get(i).inflate(this,new android.util.Size(ViewGroup.LayoutParams.WRAP_CONTENT,dp(28)),getMainExecutor(),view->{made[index]=view;if(--left[0]==0&&serial==inlineSerial){inlineViews.clear();for(View v:made)if(v!=null)inlineViews.add(v);refreshSuggestions();}});}catch(RuntimeException e){if(--left[0]==0&&serial==inlineSerial){inlineViews.clear();for(View v:made)if(v!=null)inlineViews.add(v);refreshSuggestions();}}}
  return true;
 }
 private void refreshSuggestions(){
  if(!panel.equals("keyboard"))return;boolean chips=!inlineViews.isEmpty()&&autofillAllowed();
  if(suggestions==null){if(chips)showToolbarChips();else if(toolbarChips)fillToolbar();return;}
  suggestions.removeAllViews();
  if(chips){suggestions.addView(chipRow(),new LinearLayout.LayoutParams(-1,-1));return;}
if(privateMode()||language==null||!prefs.b("word_suggestions"))return;
  String context=before(100).toString(),word=LanguageEngine.trailingWord(context);
  // Swipe alternatives belong to the word just swiped: drop them once the cursor is somewhere else.
  if(!glideCandidates.isEmpty()&&glideCandidates.stream().noneMatch(word::equalsIgnoreCase))glideCandidates=Collections.emptyList();
  java.util.List<String> options=!glideCandidates.isEmpty()?glideCandidates:word.isEmpty()?(prefs.b("next_words")?language.nextWords(context):Collections.emptyList()):language.suggest(word,3,LanguageEngine.previousWord(context));
  // Next words follow Shift and auto-capitals, so a new sentence is offered "The" rather than "the". Caps Lock applies to every suggestion.
  if(locked||(upper&&word.isEmpty())){java.util.List<String> up=new java.util.ArrayList<>();for(String o:options)up.add(locked?o.toUpperCase(Locale.ROOT):Character.toUpperCase(o.charAt(0))+o.substring(1));options=up;}
  // Best choice in the middle and in bold, the next two either side, as on most phone keyboards.
  if(options.size()==3){options=java.util.Arrays.asList(options.get(1),options.get(0),options.get(2));}
  int bestSlot=options.size()==3?1:0;
  for(int slot=0;slot<options.size();slot++){final String s=options.get(slot);TextView t=text(s,15);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);if(slot==bestSlot)t.setTypeface(Typeface.DEFAULT_BOLD);if(prefs.b("spellcheck")&&!word.isEmpty()&&!language.contains(word))t.setTextColor(surface.accentColour());t.setOnClickListener(v->{if(word.isEmpty()){commit((needsSpace()?" ":"")+s+" ");autoSpace=true;}else replaceWord(s,true);});t.setOnLongClickListener(v->{if(!privateMode())addWord(s,"Added to your personal dictionary");return true;});suggestions.addView(t,new LinearLayout.LayoutParams(0,-1,1));}
  if(!word.isEmpty()&&!language.contains(word)){TextView add=text("+",20);add.setGravity(Gravity.CENTER);add.setContentDescription("Add typed word to personal dictionary");add.setOnClickListener(v->{addWord(word,"Word added");refreshSuggestions();});suggestions.addView(add,new LinearLayout.LayoutParams(dp(36),-1));}
  showEmojis(context,options.isEmpty(),word.isEmpty()||language.contains(word));
 }
 /** Emojis for the word just typed, at the end of the bar: tap adds one after the word, hold swaps the word for it. */
 private void showEmojis(String context,boolean alone,boolean room){
  if(!prefs.b("emoji_suggestions")||emojiWords==null||!plainText())return;final EmojiWords.Match m=emojiWords.find(context);if(m==null)return;
  InputConnection ic=getCurrentInputConnection();CharSequence next=ic==null?null:ic.getTextAfterCursor(1,0);if(next!=null&&next.length()>0&&Character.isLetterOrDigit(next.charAt(0)))return;
  if(alone)suggestions.addView(new View(this),new LinearLayout.LayoutParams(0,-1,1));
  int width=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels,most=room&&width>=dp(320)?2:1;
  for(int i=0;i<Math.min(most,m.emojis.size());i++){final String e=m.emojis.get(i);TextView t=text(e,19);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setTypeface(emojiFont());t.setContentDescription(e+" for "+m.text+". Tap to add, hold to swap the word");
   t.setOnClickListener(v->{wordDone(null,false);String b=before(1).toString();commit((b.isEmpty()||Character.isWhitespace(b.charAt(0))?"":" ")+e);emojiUsed(e);});
   t.setOnLongClickListener(v->{InputConnection c=getCurrentInputConnection();String whole=m.text+m.tail;if(c==null||!before(whole.length()).toString().equals(whole))return true;c.beginBatchEdit();c.deleteSurroundingText(whole.length(),0);commit(e+m.tail);c.endBatchEdit();emojiUsed(e);return true;});
   suggestions.addView(t,new LinearLayout.LayoutParams(dp(38),-1));}
 }
 private void emojiUsed(String e){autoSpace=true;if(!privateMode())store.remember("emoji_recent",e,100);refreshSuggestions();}
 private Typeface emojiFont(){if(emojiTypeface==null)try{emojiTypeface=Typeface.createFromAsset(getAssets(),"NotoColorEmoji.ttf");}catch(RuntimeException e){return Typeface.DEFAULT;}return emojiTypeface;}
 /** Adds a personal word and says what really happened. */
 private void addWord(String w,String done){boolean ok=store.addWord(w);language.setPersonal(store.allWords());toast(ok?done:store.error().isEmpty()?"That word can't be added. Use letters and apostrophes, up to 40 characters":store.error());}
 /** A next word tapped straight after a word, number or punctuation mark needs its own space first. */
 private boolean needsSpace(){String b=before(1).toString();return !b.isEmpty()&&(Character.isLetterOrDigit(b.charAt(0))||",;:.!?)]}%…".indexOf(b.charAt(0))>=0);}
 /** Android-drawn autofill chips in a sideways-scrolling row. KeeBoard only holds the views, never the saved details. */
 private View chipRow(){HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(4),0,dp(4),0);
  for(View v:inlineViews){if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(28));lp.setMargins(dp(3),0,dp(3),0);row.addView(v,lp);}
  scroll.addView(row,new FrameLayout.LayoutParams(-2,-1));return scroll;}
 /** Suggestion strip off: chips take the toolbar row for now (same height), with a cross to bring the tools back. */
 private void showToolbarChips(){if(toolbar==null)return;toolbar.removeAllViews();toolbarChips=true;toolbar.addView(chipRow(),new LinearLayout.LayoutParams(0,-1,1));
  TextView close=text("✕",18);close.setGravity(Gravity.CENTER);close.setContentDescription("Hide autofill offers");close.setOnClickListener(v->{inlineSerial++;inlineViews.clear();fillToolbar();});toolbar.addView(close,new LinearLayout.LayoutParams(dp(44),-1));}
 /** Settings > Suggestions > Autofill offers: "forms" (default) only in sign-in, name, email, address, phone and card boxes; "everywhere"; "off".
  *  Offers that are not shown are still taken in and dropped, so Android does not draw its own bubble instead. */
 private boolean autofillAllowed(){String m=prefs.s("autofill");if(m.equals("off"))return false;if(m.equals("everywhere"))return true;return autofillField(getCurrentInputEditorInfo());}
 private static final String[] AUTOFILL_WORDS={"name","email","e-mail","user","login","log in","sign in","signin","account","password","passcode","address","street","postcode","post code","city","town","county","phone","mobile","card","expiry","cvv","cvc","one-time","verification","security code"};
 private static final String[] AUTOFILL_TOKENS={"pin","otp","zip","code"};
 static boolean autofillField(EditorInfo info){
  if(info==null)return false;int t=info.inputType,c=t&InputType.TYPE_MASK_CLASS,v=t&InputType.TYPE_MASK_VARIATION;
  if(c==InputType.TYPE_CLASS_PHONE)return true;
  if(c==InputType.TYPE_CLASS_NUMBER&&v==InputType.TYPE_NUMBER_VARIATION_PASSWORD)return true;
  if(c==InputType.TYPE_CLASS_TEXT&&(v==InputType.TYPE_TEXT_VARIATION_PERSON_NAME||v==InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS||v==InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS||v==InputType.TYPE_TEXT_VARIATION_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS))return true;
  // Message and chat boxes (several lines) never count from their wording alone.
  if(c==InputType.TYPE_CLASS_TEXT&&(t&InputType.TYPE_TEXT_FLAG_MULTI_LINE)!=0)return false;
  String words=((info.hintText==null?"":info.hintText.toString())+" "+(info.label==null?"":info.label.toString())+" "+(info.fieldName==null?"":info.fieldName)).toLowerCase(Locale.ROOT);
  for(String w:AUTOFILL_WORDS)if(words.contains(w))return true;
  for(String token:words.split("[^a-z0-9]+"))for(String w:AUTOFILL_TOKENS)if(token.equals(w))return true;
  return false;}
 private LinearLayout beginPanel(String title){
  voice.stop(true);localField=null;root.removeAllViews();detachSurface();suggestions=null;panel=title;applyWidth();LinearLayout head=new LinearLayout(this);addButton(head,"‹ ABC",this::buildKeyboard);TextView t=text(title,17);t.setGravity(Gravity.CENTER);head.addView(t,new LinearLayout.LayoutParams(0,dp(45),2));addButton(head,"⌫",this::delete);root.addView(head);
  body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setFocusableInTouchMode(true);body.requestFocus();root.addView(body,new LinearLayout.LayoutParams(-1,panelHeight()));return body;
 }
 private EditText searchBox(LinearLayout parent,String hint,Runnable changed){
  EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setTextColor(surface.foregroundColour());e.setHintTextColor(0xff9aa0a6);e.setHint(hint);e.setPadding(dp(16),0,dp(16),0);e.setBackground(rounded(tileColour(),22));e.setShowSoftInputOnFocus(false);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);parent.addView(e,new LinearLayout.LayoutParams(-1,dp(42)));
  e.setOnFocusChangeListener((v,focus)->{if(focus){localField=e;detachSurface();boolean land=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;body.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(land?120:220)));root.addView(surface,new LinearLayout.LayoutParams(-1,dp(land?145:185)));mode=0;surface.state(0,false,false,"✓",false);}else{localField=null;detachSurface();body.setLayoutParams(new LinearLayout.LayoutParams(-1,panelHeight()));}});
  e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){changed.run();}public void afterTextChanged(Editable s){}});return e;
 }
 private void ensureEmoji(){if(emojiCatalog!=null)return;try{emojiCatalog=new JSONArray(readAsset("emoji.json"));emojiFont();}catch(Exception e){emojiCatalog=new JSONArray();}}
 private String readAsset(String name)throws IOException{try(InputStream in=getAssets().open(name)){return new String(SecureStore.read(in,4*1024*1024),StandardCharsets.UTF_8);}}
 private void emojiPanel(String group){
  ensureEmoji();emojiGroup=group;LinearLayout parent=beginPanel("Emojis");final EditText[] query={null};final GridView grid=new GridView(this);int across=root.getLayoutParams()!=null&&root.getLayoutParams().width>0?root.getLayoutParams().width:getResources().getDisplayMetrics().widthPixels;grid.setNumColumns(Math.max(3,across/dp(prefs.n("emoji_size")+20)));grid.setVerticalSpacing(dp(5));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
  final Runnable render=()->renderEmoji(grid,query[0]==null?"":query[0].getText().toString());query[0]=searchBox(parent,"Search built-in emojis",render);
  HorizontalScrollView categories=new HorizontalScrollView(this);LinearLayout cats=new LinearLayout(this);String[] groups={"Recent","Favourites","Smileys & Emotion","People & Body","Animals & Nature","Food & Drink","Travel & Places","Activities","Objects","Symbols","Flags","All"};String[] labels={"◷","★","☺","☝","♧","☕","✈","⚽","⌘","♯","⚑","All"};
  for(int i=0;i<groups.length;i++){final String g=groups[i];TextView b=button(labels[i],()->{emojiGroup=g;for(int k=0;k<cats.getChildCount();k++)((TextView)cats.getChildAt(k)).setTextColor(groups[k].equals(g)?surface.accentColour():surface.foregroundColour());if(query[0].length()>0)query[0].setText("");else render.run();});b.setContentDescription(g);if(g.equals(group))b.setTextColor(surface.accentColour());cats.addView(b,new LinearLayout.LayoutParams(dp(45),dp(40)));}categories.addView(cats);parent.addView(categories);parent.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout tabs=new LinearLayout(this);addButton(tabs,"☺",()->emojiPanel("All"));addButton(tabs,"GIF",()->mediaPanel("gif"));addButton(tabs,"Stickers",()->mediaPanel("sticker"));addButton(tabs,":-)",this::emoticons);parent.addView(tabs);render.run();
 }
 private void renderEmoji(GridView grid,String query){
  String q=query.toLowerCase(Locale.ROOT).trim();java.util.List<JSONObject> list=new ArrayList<>();JSONArray rec=privateMode()?new JSONArray():store.array(emojiGroup.equals("Favourites")?"emoji_favourites":"emoji_recent");Set<String> selected=new HashSet<>();for(int i=0;i<rec.length();i++)selected.add(rec.optString(i));
  for(int i=0;i<emojiCatalog.length();i++){JSONObject o=emojiCatalog.optJSONObject(i);if(o==null)continue;boolean match=q.isEmpty()?(emojiGroup.equals("All")||((emojiGroup.equals("Recent")||emojiGroup.equals("Favourites"))?selected.contains(o.optString("e")):emojiGroup.equals(o.optString("c")))):(o.optString("n")+" "+o.optString("s")+" "+o.optString("k")).toLowerCase(Locale.ROOT).contains(q);if(match)list.add(o);}
  if(q.isEmpty()&&emojiGroup.equals("Recent")&&list.isEmpty())for(int i=0;i<Math.min(80,emojiCatalog.length());i++)list.add(emojiCatalog.optJSONObject(i));
  if(q.isEmpty()&&(emojiGroup.equals("Recent")||emojiGroup.equals("Favourites"))&&!selected.isEmpty()){java.util.List<String> order=new ArrayList<>();for(int i=0;i<rec.length();i++)order.add(rec.optString(i));list.sort(Comparator.comparingInt(o->order.indexOf(o.optString("e"))));}
  grid.setAdapter(new BaseAdapter(){public int getCount(){return list.size();}public Object getItem(int i){return list.get(i);}public long getItemId(int i){return i;}public View getView(int i,View convert,ViewGroup parent){JSONObject o=list.get(i);TextView t=new TextView(KeeBoardService.this);t.setText(o.optString("e"));t.setTextColor(surface.foregroundColour());t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,prefs.n("emoji_size"));t.setTypeface(emojiTypeface);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(prefs.n("emoji_size")+18));t.setContentDescription(o.optString("n")+", hold to favourite");return t;}});
  grid.setOnItemClickListener((p,v,pos,id)->{String e=list.get(pos).optString("e");if(localField!=null){localField.clearFocus();localField=null;}commit(e);if(!privateMode())store.remember("emoji_recent",e,100);});grid.setOnItemLongClickListener((p,v,pos,id)->{if(privateMode()){toast("Favourites are hidden in private mode");return true;}store.toggleFavourite(list.get(pos).optString("e"));toast("Favourite updated");return true;});
 }
 private void mediaPanel(String kind){
  LinearLayout parent=beginPanel(kind.equals("gif")?"Offline GIFs":"Stickers");if(privateMode()){parent.addView(text("Media tools are hidden in private fields.",15));return;}try{if(mediaCatalog==null)mediaCatalog=new JSONArray(readAsset("media.json"));}catch(Exception e){mediaCatalog=new JSONArray();}
  final EditText[] query={null};GridView grid=new GridView(this);grid.setNumColumns(2);grid.setHorizontalSpacing(dp(5));grid.setVerticalSpacing(dp(5));Runnable render=()->renderMedia(grid,kind,query[0]==null?"":query[0].getText().toString());query[0]=searchBox(parent,"Search your offline collection",render);parent.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout actions=new LinearLayout(this);addButton(actions,kind.equals("gif")?"Stickers":"GIF",()->mediaPanel(kind.equals("gif")?"sticker":"gif"));addButton(actions,"Import",()->settings("media"));addButton(actions,"Emojis",()->emojiPanel("All"));parent.addView(actions);render.run();
 }
 private void renderMedia(GridView grid,String kind,String query){
  java.util.List<JSONObject> list=new ArrayList<>();String q=query.toLowerCase(Locale.ROOT);
  for(int i=0;i<mediaCatalog.length();i++){JSONObject o=mediaCatalog.optJSONObject(i);if(o!=null&&kind.equals(o.optString("kind"))&&o.optString("tags").toLowerCase(Locale.ROOT).contains(q))list.add(o);}
  File[] files=MediaProvider.directory(this).listFiles();if(files!=null)for(File f:files)if(f.getName().startsWith("user_")&&(kind.equals("gif")==f.getName().endsWith(".gif"))&&(q.isEmpty()||f.getName().contains(q)))try{JSONObject o=new JSONObject();o.put("file",f.getName());o.put("tags","Your imported image");list.add(o);}catch(Exception ignored){}
  grid.setAdapter(new BaseAdapter(){public int getCount(){return list.size();}public Object getItem(int i){return list.get(i);}public long getItemId(int i){return i;}public View getView(int i,View old,ViewGroup p){JSONObject o=list.get(i);ImageView image=new ImageView(KeeBoardService.this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1,dp(135)));image.setBackground(rounded(tileColour(),14));image.setContentDescription(o.optString("tags"));try{String f=o.optString("file");File file=f.startsWith("user_")?new File(MediaProvider.directory(KeeBoardService.this),f):MediaProvider.bundled(KeeBoardService.this,"media/"+f);Drawable d=ImageDecoder.decodeDrawable(ImageDecoder.createSource(file),(decoder,info,source)->decoder.setTargetSampleSize(Math.max(1,info.getSize().getWidth()/dp(180))));image.setImageDrawable(d);if(d instanceof AnimatedImageDrawable)((AnimatedImageDrawable)d).start();}catch(Exception ignored){}return image;}});grid.setOnItemClickListener((p,v,pos,id)->sendMedia(list.get(pos).optString("file")));
 }
 private void sendMedia(String filename){
  if(privateMode()){toast("Media tools are disabled in private fields");return;}try{
   File f=new File(MediaProvider.directory(this),filename);if(!f.exists())f=MediaProvider.bundled(this,"media/"+filename);Uri uri=MediaProvider.uri(f.getName());InputConnection ic=getCurrentInputConnection();EditorInfo editor=getCurrentInputEditorInfo();String mime=MediaProvider.type(f.getName());boolean supports=false;if(editor!=null&&editor.contentMimeTypes!=null)for(String m:editor.contentMimeTypes)if(ClipDescription.compareMimeTypes(mime,m)){supports=true;break;}
   if(ic!=null&&supports){InputContentInfo content=new InputContentInfo(uri,new ClipDescription("KeeBoard Pro image",new String[]{mime}),null);if(ic.commitContent(content,InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null))return;}
   Intent share=new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);share.setClipData(ClipData.newUri(getContentResolver(),"KeeBoard Pro image",uri));startActivity(Intent.createChooser(share,"Share image").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }catch(Exception e){toast("This app could not accept that image");}
 }
 private void emoticons(){LinearLayout parent=beginPanel("Text faces");ScrollView sc=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);String[] faces={":-)",":-D",";‑)",":‑P",":‑(","¯\\_(ツ)_/¯","(╯°□°）╯︵ ┻━┻","(づ｡◕‿‿◕｡)づ","(•‿•)","ʕ•ᴥ•ʔ","(ง'̀-'́)ง","♡"};for(String f:faces){TextView b=button(f,()->commit(f));list.addView(b,new LinearLayout.LayoutParams(-1,dp(46)));}sc.addView(list);parent.addView(sc,new LinearLayout.LayoutParams(-1,-1));}
 private void clipboardPanel(){
  if(LockManager.keyboardLocked(this)){pinPanel(this::clipboardPanel);return;}
  LinearLayout parent=beginPanel("Clipboard");if(privateMode()&&!prefs.b("private_clipboard")){parent.addView(text("Clipboard is hidden in private fields.",15));return;}
  boolean priv=prefs.b("private_clipboard");String expiry=prefs.b("clip_expiry_on")?BurnClock.describe(prefs.n("clipboard_expiry")):null;
  if(!prefs.b("clipboard_history")){TextView explain=text("Save copied items privately"+(expiry==null?"":" for "+expiry)+". Pinned items stay until deleted. History is captured only while KeeBoard Pro is visible.",15);explain.setPadding(dp(14),dp(10),dp(14),dp(10));parent.addView(explain);parent.addView(button("Enable clipboard history",()->{prefs.put("clipboard_history",true);registerClipboard();worker.execute(()->{clipboard.capture(manager.getPrimaryClip());ui.post(this::clipboardPanel);});}));parent.addView(button("Paste current clipboard",()->{ClipData c=manager.getPrimaryClip();if(c!=null&&c.getItemCount()>0){CharSequence t=c.getItemAt(0).getText();if(t!=null)commit(t.toString());}}));return;}
  if(priv){TextView note=text("🔒 Private clipboard: other apps can't see these. Tap one to paste it.",13);note.setPadding(dp(14),dp(4),dp(14),dp(4));parent.addView(note);}
  final EditText[] query={null};ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);Runnable render=()->{list.removeAllViews();JSONArray a=clipboard.everything();int shown=0;for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String value=o.optString("text"),file=o.optString("file"),id=o.optString("id");boolean memory=o.optBoolean("memory"),sensitive=o.optBoolean("sensitive");if(query[0]!=null&&query[0].getText().length()>0&&(sensitive||!value.toLowerCase(Locale.ROOT).contains(query[0].getText().toString().toLowerCase(Locale.ROOT))))continue;shown++;LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(8),dp(4),dp(8),dp(4));String label=!file.isEmpty()?"▧ Copied image":sensitive?"•••••••• Sensitive copy":value;TextView b=button(label,()->{if(!file.isEmpty())sendMedia(file);else{if(localField!=null)localField.clearFocus();commit(value);}});b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setMaxLines(3);card.addView(b,new LinearLayout.LayoutParams(-1,-2));if(memory){TextView m=text("Held in memory only. Gone within 2 minutes.",12);m.setPadding(dp(10),dp(2),dp(10),dp(2));card.addView(m);}LinearLayout controls=new LinearLayout(this);if(!memory)addButton(controls,o.optBoolean("pin")?"Unpin":"Pin",()->{clipboard.pin(id);clipboardPanel();});addButton(controls,"Delete",()->{clipboard.remove(id);clipboardPanel();});card.addView(controls);if(prefs.b("clipboard_extract")&&!value.isEmpty()&&!sensitive)for(String part:clipboard.extract(value))card.addView(button(part,()->{if(localField!=null)localField.clearFocus();commit(part);}));list.addView(card);}if(shown==0)list.addView(text(a.length()==0?"Your clipboard is empty.":"Nothing matches.",15));};query[0]=searchBox(parent,"Search clipboard",render);parent.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));parent.addView(button("Clear clipboard, including pinned items",()->{clipboard.clear();clipboardPanel();}));render.run();
 }
 private void padKey(LinearLayout row,String label,Runnable action){TextView b=button(label,action);b.setPadding(dp(4),0,dp(4),0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(b,lp);}
 /** PIN pad drawn inside the keyboard, so the PIN never reaches the app being typed in. */
 private void pinPanel(Runnable onOk){
  LinearLayout p=beginPanel("Unlock");View head=root.getChildAt(0);if(head instanceof LinearLayout&&((LinearLayout)head).getChildCount()>2)((LinearLayout)head).getChildAt(2).setVisibility(View.INVISIBLE);StringBuilder pin=new StringBuilder();TextView status=text("Enter your KeeBoard Pro PIN",15);status.setGravity(Gravity.CENTER);p.addView(status,new LinearLayout.LayoutParams(-1,dp(30)));
  long wait=LockManager.waitLeft(this);if(wait>0)status.setText("Too many wrong PINs. Try again in "+(wait/1000+1)+" s");
  final boolean[] confirmForgot={false};final boolean[] busy={false};final String prompt="Enter your KeeBoard Pro PIN";
  Runnable show=()->status.setText(pin.length()==0?prompt:"●".repeat(pin.length()));
  Runnable submit=()->{if(busy[0]||pin.length()==0)return;busy[0]=true;String value=pin.toString();pin.setLength(0);status.setText("Checking…");worker.execute(()->{LockManager.Result r=LockManager.check(this,value);ui.post(()->{busy[0]=false;if(!panel.equals("Unlock"))return;switch(r){case OK:LockManager.unlockKeyboard();onOk.run();break;case WRONG:status.setText("Wrong PIN. "+(LockManager.MAX_FAILS-LockManager.fails(this))+" tries left"+(prefs.b("burn_wrong_pin")?" before a burn":""));break;case WAIT:status.setText("Too many wrong PINs. Try again in "+(LockManager.waitLeft(this)/1000+1)+" s");break;default:status.setText("Wrong PIN too many times. Your data was burned.");}});});};
  LinearLayout grid=new LinearLayout(this);grid.setOrientation(LinearLayout.VERTICAL);p.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
  String[][] rows={{"1","2","3"},{"4","5","6"},{"7","8","9"},{"⌫","0","OK"}};
  for(String[] row:rows){LinearLayout r=new LinearLayout(this);for(String k:row)padKey(r,k,()->{if(k.equals("OK"))submit.run();else{if(k.equals("⌫")){if(pin.length()>0)pin.setLength(pin.length()-1);}else if(pin.length()<12)pin.append(k);show.run();}});grid.addView(r,new LinearLayout.LayoutParams(-1,0,1));}
  LinearLayout extra=new LinearLayout(this);
  if(LockManager.fingerprint(this))padKey(extra,"Fingerprint",()->{try{startActivity(new Intent(this,UnlockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION));}catch(Exception e){toast("Fingerprint isn't available");}});
  padKey(extra,"Forgot PIN",()->{if(!confirmForgot[0]){confirmForgot[0]=true;status.setText("Burns all personal data and removes the lock. Tap again to confirm.");return;}worker.execute(()->{LockManager.forgot(this);ui.post(()->{toast("Data burned and lock removed");buildKeyboard();});});});
  grid.addView(extra,new LinearLayout.LayoutParams(-1,0,1));
 }
 private void tools(){
  LinearLayout parent=beginPanel("Keyboard tools");ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);parent.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout r=new LinearLayout(this);addButton(r,"Select all",()->contextAction(android.R.id.selectAll));addButton(r,"Copy",()->contextAction(android.R.id.copy));addButton(r,"Paste",this::paste);list.addView(r);
  r=new LinearLayout(this);addButton(r,"Cut",()->contextAction(android.R.id.cut));addButton(r,"Undo",this::undo);addButton(r,"Redo",()->contextAction(android.R.id.redo));list.addView(r);
  r=new LinearLayout(this);addButton(r,"←",()->cursor(-1));addButton(r,"→",()->cursor(1));addButton(r,"Home",()->sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME));addButton(r,"End",()->sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END));list.addView(r);
  list.addView(button((incognito?"✓ ":"")+"Incognito · no history or personalisation",()->{incognito=!incognito;if(incognito&&!prefs.b("private_clipboard"))unregisterClipboard();else registerClipboard();buildKeyboard();}));
  list.addView(button("Date / time",this::datePanel));list.addView(button("Text shortcuts",this::shortcutPanel));list.addView(button("Favourite symbols",this::symbolsPanel));list.addView(button("Grammar checks",this::grammarPanel));list.addView(button("Layout and size",this::layouts));list.addView(button("Switch keyboard",()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker()));list.addView(button("Help",()->settings("help")));
 }
 /** Paste: with private clipboard on, the newest private item is typed in (after unlocking, if the lock is on). */
 private void paste(){
  if(!prefs.b("private_clipboard")){contextAction(android.R.id.paste);return;}
  if(LockManager.keyboardLocked(this)){clipboardPanel();return;}
  JSONObject o=clipboard.newest();if(o==null){toast("Your private clipboard is empty");return;}
  if(!o.optString("file").isEmpty())sendMedia(o.optString("file"));else commit(o.optString("text"));
 }
 private void contextAction(int id){InputConnection ic=getCurrentInputConnection();if(ic!=null&&!ic.performContextMenuAction(id))toast("This app does not support that editing action");}
 private void undo(){InputConnection ic=getCurrentInputConnection();if(ic==null)return;if(undoDeleted&&!lastDeleted.isEmpty()){ic.commitText(lastDeleted,1);lastInserted=lastDeleted;lastDeleted="";undoDeleted=false;}else if(!lastInserted.isEmpty()&&before(lastInserted.length()).toString().equals(lastInserted)){lastDeleted=lastInserted;ic.deleteSurroundingText(lastInserted.length(),0);lastInserted="";undoDeleted=true;}else contextAction(android.R.id.undo);}
 /** A panel whose contents scroll, for short keyboards and landscape. */
 private LinearLayout scrollingPanel(String title){LinearLayout p=beginPanel(title);ScrollView sc=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);sc.addView(list);p.addView(sc,new LinearLayout.LayoutParams(-1,-1));return list;}
 private void datePanel(){LinearLayout p=scrollingPanel("Date and time");for(String format:new String[]{"dd/MM/yyyy","d MMMM yyyy","HH:mm","dd/MM/yyyy HH:mm","EEEE d MMMM yyyy"}){String value=new SimpleDateFormat(format,Locale.UK).format(new Date());p.addView(button(value,()->commit(value)));}}
 private void shortcutPanel(){LinearLayout p=beginPanel("Text shortcuts");if(privateMode()){p.addView(text("Personal shortcuts are hidden in private fields.",15));return;}ScrollView sc=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(1);JSONArray a=store.array("shortcuts");for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)list.addView(button(o.optString("key")+" → "+o.optString("text"),()->commit(o.optString("text"))));}if(a.length()==0)list.addView(text("Add reusable text in Settings → Dictionary → Text shortcuts.",15));list.addView(button("Manage shortcuts",()->settings("dictionary")));sc.addView(list);p.addView(sc,new LinearLayout.LayoutParams(-1,-1));}
 private void symbolsPanel(){LinearLayout p=beginPanel("Favourite symbols");GridView grid=new GridView(this);grid.setNumColumns(7);String[] symbols=prefs.s("symbols").split("\\s+");grid.setAdapter(new BaseAdapter(){public int getCount(){return symbols.length;}public Object getItem(int i){return symbols[i];}public long getItemId(int i){return i;}public View getView(int i,View v,ViewGroup parent){TextView t=text(symbols[i],24);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(45));return t;}});grid.setOnItemClickListener((a,v,i,id)->commit(symbols[i]));p.addView(grid,new LinearLayout.LayoutParams(-1,-1));}
 private void grammarPanel(){LinearLayout p=scrollingPanel("Local grammar checks");if(privateMode()){p.addView(text("Grammar tools are disabled in private fields.",15));return;}if(!prefs.b("grammar")){p.addView(button("Enable basic grammar checks",()->{prefs.put("grammar",true);grammarPanel();}));return;}String content=before(2000).toString();java.util.List<String> notes=language==null?Collections.emptyList():language.grammar(content);TextView intro=text("Basic offline rules for text before the cursor. Suggestions are advisory; text is never sent anywhere.",15);intro.setPadding(dp(12),dp(8),dp(12),dp(8));p.addView(intro);for(String note:notes)p.addView(text("• "+note,16));if(notes.isEmpty())p.addView(text("No issues found by the available basic rules.",16));}
 private void layouts(){LinearLayout p=scrollingPanel("Layout and size");String[] modes={"standard","left","right","floating","split"},names={"Standard","One-handed left","One-handed right","Floating","Split"};LinearLayout row=null;for(int i=0;i<modes.length;i++){String value=modes[i];if(i%2==0){row=new LinearLayout(this);p.addView(row);}addButton(row,(value.equals(prefs.s("layout"))?"✓ ":"")+names[i],()->{prefs.put("layout",value);buildKeyboard();});}TextView label=text("Keyboard height",15);p.addView(label);boolean land=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;String key=land?"landscape_height":"height";int low=land?130:180;SeekBar bar=new SeekBar(this);bar.setContentDescription("Keyboard height");bar.setMax(land?200:240);bar.setProgress(prefs.n(key)-low);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user)prefs.put(key,n+low);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){buildKeyboard();}});p.addView(bar);p.addView(button("More layout settings",()->settings("preferences")));}
 private void startVoice(){
  if(privateMode()){toast("Voice typing is disabled in private fields");return;}if(!prefs.b("voice"))return;
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){startActivity(new Intent(this,SettingsActivity.class).putExtra("microphone",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));return;}
  LinearLayout p=beginPanel("Offline voice");voiceStatus=text("Preparing offline voice…",18);voiceStatus.setPadding(dp(16),dp(16),dp(16),dp(16));p.addView(voiceStatus,new LinearLayout.LayoutParams(-1,0,1));p.addView(button("Stop",()->voice.stop(false)));final int serial=inputSerial;
  voice.start(new VoiceController.Listener(){public void status(String s){if(serial==inputSerial&&voiceStatus!=null)voiceStatus.setText(s);}public void text(String s){if(serial==inputSerial&&!closing&&!privateMode()){String b=before(1).toString();if(!b.isEmpty()&&!Character.isWhitespace(b.charAt(0)))s=" "+s;commit(s+" ");}}public void stopped(){if(serial==inputSerial&&voiceStatus!=null)voiceStatus.append("\n\nStopped. Tap ABC to return to typing.");}});
 }
 private void settings(String page){voice.stop(true);Intent i=new Intent(this,SettingsActivity.class).putExtra("page",page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(i);}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
