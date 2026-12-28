// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import java.util.*;

/** Learns where the thumbs land on each letter key and moves the edges between letters to match.
 *  It holds two averages and a count for each letter, never what was typed. Distances are in keys: 0.2 is a fifth of a key. No Android dependencies. */
public final class AimLearner {
 /** Taps needed before any edge moves, most an edge can move, how many taps before a key's own average is trusted, and how far back the averages look. */
 static final double START=30,MOST_X=.25,MOST_Y=.2,TRUST=10,SIDE_TRUST=20,MEMORY=300;
 private static final String LETTERS="qwertyuiopasdfghjklzxcvbnm",LEFT="qwertasdfgzxcv";
 private final double[] n=new double[26],x=new double[26],y=new double[26];
 private final double[] moveX=new double[26],moveY=new double[26];
 /** A tap: where it landed (keys across, rows down from the top letter row, as in LanguageEngine.coord) and the letter it gave. */
 public static final class Tap{public final float x,y;public final char c;public Tap(float x,float y,char c){this.x=x;this.y=y;this.c=c;}}
 private static double limit(double v,double most){return Math.max(-most,Math.min(most,v));}
 /** The letter meant by a tap at x,y. Only letters are weighed, and only ones the tap is close to. */
 public char pick(float px,float py,char under){
  if(taps()<START)return under;char best=under;double least=Double.MAX_VALUE;
  for(int i=0;i<26;i++){char c=LETTERS.charAt(i);float[] k=LanguageEngine.coord(c);double dx=px-k[0]-moveX[i],dy=(py-k[1]-moveY[i])*.9;if(Math.abs(dx)>1.2||Math.abs(dy)>1.2)continue;double d=dx*dx+dy*dy;if(d<least-1e-9){least=d;best=c;}}
  return best;
 }
 /** One tap known to be meant for 'meant'. Taps more than about a key away say nothing about aim. */
 public void learn(Tap t,char meant){
  int i=LETTERS.indexOf(meant);if(i<0)return;float[] k=LanguageEngine.coord(meant);double dx=t.x-k[0],dy=t.y-k[1];if(Math.abs(dx)>.95||Math.abs(dy)>.95)return;
  n[i]=Math.min(MEMORY,n[i]+1);x[i]+=(dx-x[i])/n[i];y[i]+=(dy-y[i])/n[i];settle();
 }
 /** A finished word against its taps: the letters that were meant, including one a correction changed. Words that gained or lost letters are skipped. */
 public void learnWord(List<Tap> taps,String word){
  String w=word.toLowerCase(Locale.ROOT).replace("'","").replace("’","");if(taps.size()!=w.length()||w.length()<2)return;int changed=0;
  for(int i=0;i<w.length();i++){char c=w.charAt(i);if(LETTERS.indexOf(c)<0)return;if(taps.get(i).c!=c){changed++;if(i+1<w.length()&&taps.get(i+1).c==c&&taps.get(i).c==w.charAt(i+1))return;}}
  if(changed>1)return;for(int i=0;i<w.length();i++)learn(taps.get(i),w.charAt(i));
 }
 /** Works out how far each key moves: its own average once there are enough taps, until then the average for that hand. */
 private void settle(){
  double[] sx=new double[2],sy=new double[2],sn=new double[2];for(int i=0;i<26;i++){int h=LEFT.indexOf(LETTERS.charAt(i))>=0?0:1;sx[h]+=x[i]*n[i];sy[h]+=y[i]*n[i];sn[h]+=n[i];}
  for(int i=0;i<26;i++){int h=LEFT.indexOf(LETTERS.charAt(i))>=0?0:1;double q=sn[h]+SIDE_TRUST,hx=sx[h]/q,hy=sy[h]/q,t=n[i]/(n[i]+TRUST);moveX[i]=limit(t*x[i]+(1-t)*hx,MOST_X);moveY[i]=limit(t*y[i]+(1-t)*hy,MOST_Y);}
 }
 public double taps(){double t=0;for(double v:n)t+=v;return t;}
 public double[] move(char c){int i=LETTERS.indexOf(c);return new double[]{moveX[i],moveY[i]};}
 /** Saved form: for each letter its count and two averages. */
 public String save(){StringBuilder b=new StringBuilder();for(int i=0;i<26;i++)b.append(i==0?"":";").append(Math.round(n[i])).append(',').append(Math.round(x[i]*1000)).append(',').append(Math.round(y[i]*1000));return b.toString();}
 public static AimLearner load(String s){
  AimLearner a=new AimLearner();if(s==null||s.isEmpty())return a;
  try{String[] keys=s.split(";");if(keys.length!=26)return a;AimLearner b=new AimLearner();for(int i=0;i<26;i++){String[] v=keys[i].split(",");b.n[i]=Math.max(0,Math.min(MEMORY,Integer.parseInt(v[0])));b.x[i]=limit(Integer.parseInt(v[1])/1000.0,1);b.y[i]=limit(Integer.parseInt(v[2])/1000.0,1);}b.settle();return b;}catch(RuntimeException e){return a;}
 }
}
