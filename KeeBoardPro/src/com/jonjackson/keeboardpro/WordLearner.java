// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import java.util.*;

/** The rules for learning words: what counts as a word, how often it must be typed, how it is spelt with capitals, and when a count is dropped.
 *  Only single words the dictionary doesn't know ever get here, and only when Learned words is on. */
public final class WordLearner {
    private WordLearner(){}
    /** Typed this many times, a word is learned. */
    public static final int USES=3;
    public static final int MAX_LEARNED=2000,MAX_COUNTING=300,MAX_BLOCKED=1000;
    /** A word not typed again for this many days stops being counted. */
    public static final int FORGET_DAYS=60;

    /** The word itself, without 's on the end (Siobhan's gives Siobhan), or null when it isn't something to learn. */
    public static String candidate(String typed){
        if(typed==null)return null;String w=typed.replace('’','\'');
        while(w.endsWith("'"))w=w.substring(0,w.length()-1);
        if(w.length()>2&&(w.endsWith("'s")||w.endsWith("'S")))w=w.substring(0,w.length()-2);
        if(w.length()<3||w.length()>24||!w.matches("[\\p{L}]+(?:'[\\p{L}]+)?"))return null;
        // Drawn-out noises (hmmm, nooo) are not words worth keeping.
        for(int i=2;i<w.length();i++)if(low(w.charAt(i))==low(w.charAt(i-1))&&low(w.charAt(i))==low(w.charAt(i-2)))return null;
        return w;
    }
    private static char low(char c){return Character.toLowerCase(c);}

    /** True when a word here would get its capital only because it starts a sentence or a line. */
    public static boolean sentenceStart(String textBeforeWord){
        String t=textBeforeWord.trim();if(t.isEmpty())return true;
        if(textBeforeWord.indexOf('\n',textBeforeWord.lastIndexOf(t.charAt(t.length()-1)))>=0)return true;
        return ".!?".indexOf(t.charAt(t.length()-1))>=0;
    }

    /** Counts one use. 'counting' holds "uses|lower|capital|day|spelling" under each word in lower case.
     *  Returns the spelling to learn once the word has been typed often enough, or null. */
    public static String count(Map<String,String> counting,String word,boolean start,long day){
        for(Iterator<Map.Entry<String,String>> it=counting.entrySet().iterator();it.hasNext();){long d=part(it.next().getValue(),3);if(day-d>FORGET_DAYS||d>day)it.remove();}
        String key=word.toLowerCase(Locale.ROOT),old=counting.get(key);long uses=1,lower=0,capital=0;String form="";
        if(old!=null){uses=part(old,0)+1;lower=part(old,1);capital=part(old,2);form=old.substring(old.lastIndexOf('|')+1);}
        // A capital at the start of a sentence says nothing: the spelling comes from uses inside one.
        if(word.equals(key))lower++;else if(!start||!word.substring(1).equals(key.substring(1))){capital++;form=word;}else if(form.isEmpty()&&lower==0)form=word;
        if(uses>=USES){counting.remove(key);return lower>0&&lower>=capital?key:form;}
        counting.put(key,uses+"|"+lower+"|"+capital+"|"+day+"|"+form);
        while(counting.size()>MAX_COUNTING){String oldest=null;long best=Long.MAX_VALUE;for(Map.Entry<String,String> e:counting.entrySet())if(!e.getKey().equals(key)&&part(e.getValue(),3)<best){best=part(e.getValue(),3);oldest=e.getKey();}if(oldest==null)break;counting.remove(oldest);}
        return null;
    }
    private static long part(String value,int index){try{return Long.parseLong(value.split("\\|",-1)[index]);}catch(RuntimeException e){return 0;}}
}
