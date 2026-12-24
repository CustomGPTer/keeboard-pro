// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import java.io.*;
import java.util.*;

/** Emojis for the word or short phrase just typed: pizza, happy birthday, dogs. The list is in the app; nothing typed is kept. */
public final class EmojiWords {
    /** What was found: the emojis, best first, and how much of the text before the cursor they stand for. */
    public static final class Match{
        public final List<String> emojis;public final String text,tail;
        Match(List<String> emojis,String text,String tail){this.emojis=emojis;this.text=text;this.tail=tail;}
    }
    private final Map<String,String[]> map=new HashMap<>();

    /** One entry per line: word or phrase, TAB, emojis separated by spaces. */
    public synchronized void load(Reader reader)throws IOException{try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){int t=l.indexOf('\t');if(t>0)map.put(l.substring(0,t),l.substring(t+1).trim().split(" "));}}}
    public synchronized int size(){return map.size();}

    /** The match at the end of this text, or null. One space or a closing ! ? . may follow the word. */
    public synchronized Match find(String before){
        int end=before.length();if(end>0&&before.charAt(end-1)==' ')end--;
        while(end>0&&"!?.".indexOf(before.charAt(end-1))>=0&&before.length()-end<4)end--;
        if(end==0||!letter(before.charAt(end-1)))return null;
        // Where each of the last three words starts.
        int[] starts=new int[3];int n=0,i=end;
        while(n<3){int s=i;while(s>0&&letter(before.charAt(s-1)))s--;if(s==i)break;starts[n++]=s;if(s>0&&before.charAt(s-1)==' ')i=s-1;else break;}
        for(int k=n-1;k>=0;k--){
            int s=starts[k];if(s>0&&!Character.isWhitespace(before.charAt(s-1))&&"\"“‘'([".indexOf(before.charAt(s-1))<0)continue;
            String[] e=look(before.substring(s,end).toLowerCase(Locale.ROOT).replace('’','\''));
            if(e!=null)return new Match(Arrays.asList(e),before.substring(s,end),before.substring(end));
        }
        return null;
    }
    private static boolean letter(char c){return Character.isLetter(c)||c=='\''||c=='’';}
    /** The entry itself, or the one for its singular: dogs, foxes, puppies. */
    private String[] look(String w){
        while(w.startsWith("'"))w=w.substring(1);
        String[] e=map.get(w);if(e!=null||w.length()<4||!w.endsWith("s"))return e;
        e=map.get(w.substring(0,w.length()-1));if(e!=null)return e;
        if(w.endsWith("ies")&&w.length()>4)return map.get(w.substring(0,w.length()-3)+"y");
        return w.endsWith("es")&&w.length()>4?map.get(w.substring(0,w.length()-2)):null;
    }
}
