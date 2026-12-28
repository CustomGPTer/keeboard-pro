// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import java.io.*;
import java.util.*;

/** KeeBoard's word engine: dictionary, word frequencies, next-word pairs, typo-tolerant suggestions and strict auto-correction.
 *  Everything is worked out on the phone. No Android or network dependencies. */
public final class LanguageEngine {
    private String[] words=new String[0];
    /** Word frequency on the Zipf scale times ten (0-90); 30 is rare, 50 everyday, 70 very common. */
    private byte[] zipf=new byte[0];
    private final Map<String,Integer> index=new HashMap<>();
    private final Set<String> personal=new HashSet<>();
    /** Lower-case form to the way it is written, for words always written with capitals (London, I'm) and personal words. */
    private final Map<String,String> cased=new HashMap<>(),personalCased=new HashMap<>();
    /** Best words (by frequency) for every 1-3 letter start, so short or mistyped starts are answered instantly. */
    private final Map<String,int[]> topByPrefix=new HashMap<>();
    /** Words that commonly follow a word: indices in likelihood order, with how much more likely each is there (tenths of a power of ten). */
    private final Map<String,int[]> nextIndex=new HashMap<>();
    private final Map<String,byte[]> nextBoost=new HashMap<>();
    private boolean modelLoaded;
    /** Real names and words the dictionary doesn't hold (Theo, yoghurt, Southwark): never auto-corrected. */
    private final Set<String> keep=new HashSet<>();
    private static final Set<String> CALENDAR=new HashSet<>(Arrays.asList("monday","tuesday","wednesday","thursday","friday","saturday","sunday","january","february","march","april","june","july","august","september","october","november","december","christmas","easter"));
    /** Run-together or chat spellings that people type on purpose: never auto-corrected. */
    private static final Set<String> INFORMAL=new HashSet<>(Arrays.asList("noone","alot","aswell","gonna","wanna","gotta","kinda","sorta","dunno","lemme","gimme","innit","yeah","yep","nope","nah","lol","tho","thru","cos","coz","tbh","imo","btw","omg","ffs","idk","nite","luv","pls","plz","thx","ty","u","ur","ya","yh","ok","okey"));
    /** Words never volunteered (swear words), and words offered only once four letters of them have been typed. Typing them is never changed. */
    private final Set<String> hidden=new HashSet<>(),quiet=new HashSet<>();
    /** Next words for the commonest words, chosen for everyday British messages; these come before the counted pairs. */
    private final Map<String,String[]> nextFirst=new HashMap<>();
    /** True for the UK dictionary: American forms it also holds (license, gray) are offered in their British form. */
    private boolean british;
    private static final Map<String,String> BRITISH=new HashMap<>();
    /** Missing apostrophes with only one sensible reading. its, lets, id, ill, well, were, wed, shed, hell and shell are words of their own, so they are only suggested. */
    private static final Map<String,String> APOSTROPHE=new HashMap<>();
    static {
        for(String w:"that's there's he's she's what's where's who's here's how's I'm I've you're you've you'll you'd they're they've they'll they'd we've can't won't don't doesn't didn't isn't aren't wasn't weren't haven't hasn't hadn't couldn't wouldn't shouldn't mustn't needn't it'll it'd that'll that'd there'll there'd who'll who'd who've what'll could've would've should've might've ain't o'clock".split(" "))APOSTROPHE.put(w.replace("'","").toLowerCase(Locale.ROOT),w);
        for(String p:"license=licence licenses=licences gray=grey grays=greys tire=tyre tires=tyres".split(" "))BRITISH.put(p.substring(0,p.indexOf('=')),p.substring(p.indexOf('=')+1));
    }
    private static final Map<String,Integer> COMMON=new HashMap<>();
    static {
        String text="the be to of and a in that have i it for not on with he as you do at this but his by from they we say her she or an will my one all would there their what so up out if about who get which go me when make can like time no just him know take people into year your good some could them see other than then now look only come its over think also back after use two how our work first well way even new want because any these give day most us is are was were been being has had did does said more very much many such may might must should shall yes please thanks thank hello hi hey morning afternoon evening today tomorrow yesterday tonight sorry okay ok great nice love happy help need sure really still right here home phone message call email send reply meeting next week month job school family friend best better hope enjoy take care see soon let know going doing getting looking working waiting coming back away around again together something anything everything nothing someone anyone everyone nobody somewhere anywhere everywhere welcome cheers dear regards sincerely appointment address number name place house road street town city country office shop money card bank car train bus travel dinner lunch breakfast coffee tea water food drink weather rain sunny cold hot warm night sleep tired busy ready done fine sorry clear change check confirm update start stop open close save delete copy paste undo redo select search find word text keyboard private privacy dictionary emoji voice clip image picture photo video file folder settings colour color centre center organise organize cancelled canceled favourite favorite licence license realise realize recognise recognize travelling traveling programme program cannot don't doesn't didn't can't couldn't won't wouldn't isn't aren't wasn't weren't haven't hasn't hadn't shouldn't I'm I'll I've I'd you're you'll you've we're we'll we've they're they'll they've it's that's there's what's let's isn't aren't";
        int rank=10000;for(String w:text.toLowerCase(Locale.ROOT).split("\\s+")){if(!COMMON.containsKey(w))COMMON.put(w,rank);rank-=12;}
    }
    public void load(Reader reader)throws IOException {
        TreeSet<String> sorted=new TreeSet<>();try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){l=l.trim().toLowerCase(Locale.ROOT);if(!l.isEmpty())sorted.add(l);}}
        synchronized(this){words=sorted.toArray(new String[0]);index.clear();zipf=new byte[words.length];
            for(int i=0;i<words.length;i++){index.put(words[i],i);Integer r=COMMON.get(words[i]);zipf[i]=(byte)(r!=null?Math.min(70,40+r/350):Math.max(5,24-words[i].length()));}
            nextIndex.clear();nextBoost.clear();modelLoaded=false;british=index.containsKey("colour")&&!index.containsKey("color");buildPrefixTable();}
    }
    /** Optional extra words ("word TAB zipf x 10"), written as they should appear. Load after the dictionary and before the model. Lines starting # are notes. */
    public synchronized void loadExtra(Reader reader)throws IOException{
        TreeMap<String,Byte> all=new TreeMap<>();for(int i=0;i<words.length;i++)all.put(words[i],zipf[i]);
        try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){int t=l.indexOf('\t');if(t<=0||l.charAt(0)=='#')continue;String shown=l.substring(0,t),w=normalize(shown);if(all.containsKey(w))continue;all.put(w,(byte)Math.max(1,Math.min(90,Integer.parseInt(l.substring(t+1).trim()))));if(!shown.equals(w))cased.put(w,shown);}}
        words=all.keySet().toArray(new String[0]);zipf=new byte[words.length];index.clear();for(int i=0;i<words.length;i++){index.put(words[i],i);zipf[i]=all.get(words[i]);}buildPrefixTable();
    }
    /** Optional list of words not to volunteer; ~ before a word means offer it once four letters are typed. */
    public synchronized void loadQuiet(Reader reader)throws IOException{try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){l=l.trim();if(l.isEmpty()||l.charAt(0)=='#')continue;if(l.charAt(0)=='~')quiet.add(l.substring(1));else hidden.add(l);}}}
    /** Optional hand-picked next words ("word TAB next next next"). */
    public synchronized void loadNextFirst(Reader reader)throws IOException{try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){int t=l.indexOf('\t');if(t<=0||l.charAt(0)=='#')continue;nextFirst.put(l.substring(0,t),l.substring(t+1).trim().split(" "));}}}
    /** May this word be offered for what has been typed? Always, if it is exactly what was typed or the user added it. */
    private boolean offered(String w,String typed){if(w.equals(typed)||personal.contains(w))return true;if(hidden.contains(w))return false;return !quiet.contains(w)||typed.length()>=4&&w.startsWith(typed);}
    /** The form to offer: can't for cant, licence for license in the UK dictionary. What the user typed is never swapped here. */
    private String preferred(String w,String typed){
        if(w.equals(typed)||personal.contains(w))return w;String a=APOSTROPHE.get(w);if(a!=null&&index.containsKey(normalize(a)))return normalize(a);
        if(british){String b=BRITISH.get(w);if(b!=null&&index.containsKey(b))return b;}return w;
    }
    /** The s form of a word (pump -> pumps, box -> boxes, delivery -> deliveries) when the dictionary has it and it is an everyday word, or null. */
    private String plural(String w){
        if(w.length()<3||w.indexOf('\'')>=0||APOSTROPHE.containsKey(w+"s"))return null;char last=w.charAt(w.length()-1),before=w.charAt(w.length()-2);
        String s=last=='y'&&"aeiou".indexOf(before)<0?w.substring(0,w.length()-1)+"ies":last=='s'||last=='x'||last=='z'||w.endsWith("ch")||w.endsWith("sh")?w+"es":w+"s";
        return index.containsKey(s)&&!hidden.contains(s)&&!quiet.contains(s)&&z(s)>=(!modelLoaded?0:w.length()>=5?15:24)&&z(w)-z(s)<=20?s:null;
    }
    /** Optional word frequencies ("word TAB zipf x 10") and next-word pairs ("word TAB next:boost next:boost ..."). */
    public synchronized void loadModel(Reader frequencies,Reader pairs)throws IOException{
        if(frequencies!=null)try(BufferedReader br=new BufferedReader(frequencies)){String l;while((l=br.readLine())!=null){int t=l.indexOf('\t');if(t<=0)continue;Integer i=index.get(l.substring(0,t));if(i!=null)zipf[i]=(byte)Math.max(1,Math.min(90,Integer.parseInt(l.substring(t+1).trim())));}}
        if(pairs!=null)try(BufferedReader br=new BufferedReader(pairs)){String l;int[] idx=new int[4096];byte[] boost=new byte[4096];
            while((l=br.readLine())!=null){int t=l.indexOf('\t');if(t<=0)continue;String prev=l.substring(0,t);int n=0;
                for(String item:l.substring(t+1).split(" ")){int c=item.lastIndexOf(':');if(c<=0||n>=idx.length)continue;Integer i=index.get(item.substring(0,c));if(i==null)continue;idx[n]=i;boost[n]=(byte)Integer.parseInt(item.substring(c+1));n++;}
                if(n>0){nextIndex.put(prev,Arrays.copyOf(idx,n));nextBoost.put(prev,Arrays.copyOf(boost,n));}}}
        modelLoaded=true;buildPrefixTable();
    }
    /** Optional list of real names and words, one per line, that auto-correction must leave alone. */
    public synchronized void loadKeep(Reader reader)throws IOException{try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){l=l.trim();if(!l.isEmpty())keep.add(l);}}}
    public synchronized boolean hasModel(){return modelLoaded;}
    private void buildPrefixTable(){
        topByPrefix.clear();Integer[] order=new Integer[words.length];for(int i=0;i<order.length;i++)order[i]=i;
        Arrays.sort(order,(a,b)->zipf[b]-zipf[a]);Map<String,int[]> fill=new HashMap<>();
        for(int i:order){String w=words[i];for(int k=1;k<=3&&k<=w.length();k++){String p=w.substring(0,k);int[] list=fill.get(p);if(list==null){list=new int[9];fill.put(p,list);}if(list[0]<8){list[0]++;list[list[0]]=i;}}}
        for(Map.Entry<String,int[]> e:fill.entrySet()){int[] l=e.getValue();topByPrefix.put(e.getKey(),Arrays.copyOfRange(l,1,1+l[0]));}
    }
    /** Optional list of words that are always written with capitals, one per line. */
    public synchronized void loadCase(Reader reader)throws IOException{try(BufferedReader br=new BufferedReader(reader)){String l;while((l=br.readLine())!=null){l=l.trim();if(!l.isEmpty())cased.put(l.toLowerCase(Locale.ROOT),l);}}}
    /** How a dictionary word is shown and typed: London, Monday, I'm, or a personal word as it was added. */
    public synchronized String display(String w){String p=personalCased.get(w);if(p!=null)return p;String c=cased.get(w);return c==null?w:c;}
    public int size(){return words.length;}
    public synchronized void setPersonal(Collection<String> values){personal.clear();personalCased.clear();for(String s:values){String low=normalize(s);personal.add(low);if(!s.equals(low))personalCased.put(low,s.replace('’','\''));}}
    public synchronized boolean contains(String word){String n=normalize(word);return index.containsKey(n)||personal.contains(n);}
    public static String normalize(String s){return s.toLowerCase(Locale.ROOT).replace('’','\'');}
    /** The letters just before the cursor, without an opening quote mark: 'hel gives hel. */
    public static String trailingWord(String s){int i=s.length();while(i>0){char c=s.charAt(i-1);if(!Character.isLetter(c)&&c!='\''&&c!='’')break;i--;}while(i<s.length()&&!Character.isLetter(s.charAt(i)))i++;return s.substring(i);}
    /** The word before the one being typed (or before the cursor after a space), lower case; empty at the start of a sentence. */
    public static String previousWord(String before){
        int i=before.length();while(i>0&&(Character.isLetter(before.charAt(i-1))||before.charAt(i-1)=='\''||before.charAt(i-1)=='’'))i--;
        int j=i;while(j>0&&before.charAt(j-1)==' ')j--;if(j==i&&i>0)return "";
        String w=trailingWord(before.substring(0,j));return normalize(w);
    }
    public static int distance(String a,String b,int cap){
        if(Math.abs(a.length()-b.length())>cap)return cap+1;
        // Edit distance in which swapping two neighbouring letters (teh -> the) counts as one edit.
        int[] older=new int[b.length()+1],prev=new int[b.length()+1],cur=new int[b.length()+1];for(int j=0;j<prev.length;j++)prev[j]=j;
        for(int i=1;i<=a.length();i++){cur[0]=i;int min=i;for(int j=1;j<=b.length();j++){cur[j]=Math.min(Math.min(cur[j-1]+1,prev[j]+1),prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));if(i>1&&j>1&&a.charAt(i-1)==b.charAt(j-2)&&a.charAt(i-2)==b.charAt(j-1))cur[j]=Math.min(cur[j],older[j-2]+1);min=Math.min(min,cur[j]);}if(min>cap)return cap+1;int[] swap=older;older=prev;prev=cur;cur=swap;}return prev[b.length()];
    }
    /** Frequency of a word on the Zipf scale times ten; personal words count as everyday words. */
    private int z(String w){Integer i=index.get(w);if(i!=null)return Math.max(zipf[i],personal.contains(w)?55:0);return personal.contains(w)?55:0;}
    public synchronized int frequency10(String w){return z(normalize(w));}
    /** Kept for older callers: larger is more common. */
    public static int frequency(String w){return COMMON.getOrDefault(w,Math.max(0,1400-w.length()*75));}
    private static int lowerBound(String[] a,String value){int l=0,h=a.length;while(l<h){int m=(l+h)>>>1;if(a[m].compareTo(value)<0)l=m+1;else h=m;}return l;}
    /** Keys that sit next to each other on the letter layout (one key over, or the touching key in the row above or below). */
    static boolean nearKeys(char a,char b){float[] x=coord(a),y=coord(b);return x!=null&&y!=null&&a!=b&&dist(x,y)<1.2;}
    /** How the word before changes the odds of 'next', in powers of ten: the pair's own likelihood blended half and half with the
     *  word's general frequency, so rare pairs nudge rather than shout. 0 when there is no word before or nothing is known about it. */
    private double pairBoost(String prev,String next){
        if(prev==null||prev.isEmpty())return 0;int[] list=nextIndex.get(prev);if(list==null)return 0;Integer i=index.get(next);
        if(i!=null){byte[] b=nextBoost.get(prev);for(int k=0;k<list.length;k++)if(list[k]==i)return Math.log10(.5*Math.pow(10,b[k]/10.0)+.5);}
        return -.3;
    }
    /** Typo-aware candidates: every word reachable from what was typed by at most one slip, plus completions of each.
     *  Cost is in powers of ten: a neighbouring key is about ten times less likely than the key you meant. */
    private Map<String,Double> candidates(String p,boolean completions){
        Map<String,Double> cost=new HashMap<>();
        consider(cost,p,0,completions);
        if(p.length()>=2){
            int n=p.length();
            for(int i=0;i<n;i++){
                double first=i==0?.6:0;char c=p.charAt(i);
                // An extra key pressed (doubled, or a neighbour caught on the way).
                boolean slip=(i>0&&(p.charAt(i-1)==c||nearKeys(p.charAt(i-1),c)))||(i+1<n&&(p.charAt(i+1)==c||nearKeys(p.charAt(i+1),c)));
                consider(cost,p.substring(0,i)+p.substring(i+1),(slip?1.0:1.6)+first,completions);
                if(i+1<n&&p.charAt(i)!=p.charAt(i+1))consider(cost,p.substring(0,i)+p.charAt(i+1)+p.charAt(i)+p.substring(i+2),1.0+first,completions);
                for(char r='a';r<='z';r++)if(r!=c)consider(cost,p.substring(0,i)+r+p.substring(i+1),nearKeys(c,r)?1.0+first:(i==0?3.5:2.3),completions);
            }
            for(int i=0;i<=n;i++){
                for(char r='a';r<='z';r++){double k=(i>0&&p.charAt(i-1)==r)||(i<n&&p.charAt(i)==r)?.6:1.5;consider(cost,p.substring(0,i)+r+p.substring(i),k+(i==0?.8:0),completions);}
                if(i>0&&i<n)consider(cost,p.substring(0,i)+'\''+p.substring(i),.1,completions);
            }
        }
        return cost;
    }
    private void consider(Map<String,Double> cost,String q,double c,boolean completions){
        if(q.isEmpty())return;
        if(index.containsKey(q)||personal.contains(q))put(cost,q,c);
        if(!completions||q.length()<=2&&c>1.0||q.length()<2&&c>0)return;
        double extra=c+.1;
        for(String w:personal)if(w.length()>q.length()&&w.startsWith(q))put(cost,w,extra);
        if(q.length()<=3){int[] top=topByPrefix.get(q);if(top!=null)for(int i:top)if(words[i].length()>q.length())put(cost,words[i],extra);return;}
        int start=lowerBound(words,q),bestN=0;int[] best=new int[6];
        for(int i=start,seen=0;i<words.length&&seen<1500&&words[i].startsWith(q);i++,seen++){
            if(words[i].length()==q.length())continue;
            if(bestN<best.length){best[bestN++]=i;continue;}
            int low=0;for(int k=1;k<bestN;k++)if(zipf[best[k]]<zipf[best[low]])low=k;if(zipf[i]>zipf[best[low]])best[low]=i;
        }
        for(int k=0;k<bestN;k++)put(cost,words[best[k]],extra);
    }
    private static void put(Map<String,Double> cost,String w,double c){Double old=cost.get(w);if(old==null||c<old)cost.put(w,c);}
    /** Words always written with capitals (names, places) are offered for a lower-case start only when clearly meant. */
    private double casePenalty(String w,boolean typedCapital){
        if(typedCapital||personal.contains(w))return 0;String shown=display(w);if(shown.equals(w))return 0;
        if(w.equals("i")||w.startsWith("i'")||CALENDAR.contains(w))return 0;
        return Character.isUpperCase(shown.charAt(0))&&shown.length()>1&&Character.isUpperCase(shown.charAt(1))?1.2:.7;
    }
    private List<Map.Entry<String,Double>> rank(String input,String prev,boolean completions){
        String p=normalize(input);if(p.length()==0||p.length()>32)return Collections.emptyList();
        boolean capital=Character.isUpperCase(input.charAt(0));
        Map<String,Double> cost=candidates(p,completions);Map<String,Double> score=new HashMap<>();
        // Words that often follow the word before and start with what was typed (space ba -> bar).
        if(completions&&prev!=null){int[] list=nextIndex.get(prev);if(list!=null)for(int i:list)if(words[i].startsWith(p)&&words[i].length()>p.length())put(cost,words[i],.1);}
        for(Map.Entry<String,Double> e:cost.entrySet()){String w=e.getKey();
            double s=z(w)/10.0-e.getValue()-casePenalty(w,capital)+pairBoost(prev,w);
            if(w.equals(p))s+=.8;
            score.put(w,s);}
        List<Map.Entry<String,Double>> sorted=new ArrayList<>(score.entrySet());
        sorted.sort((a,b)->{int x=Double.compare(b.getValue(),a.getValue());return x!=0?x:a.getKey().compareTo(b.getKey());});
        return sorted;
    }
    public synchronized List<String> suggest(String input,int limit){return suggest(input,limit,null);}
    /** Up to 'limit' words for what is being typed, best first, using the word before it when there is one. */
    public synchronized List<String> suggest(String input,int limit,String previous){
        String p=normalize(input);if(p.isEmpty())return new ArrayList<>();List<Map.Entry<String,Double>> ranked=rank(input,previous==null?null:normalize(previous),true);
        List<String> out=new ArrayList<>();for(Map.Entry<String,Double> e:ranked){if(out.size()>=limit)break;if(!offered(e.getKey(),p))continue;String w=preferred(e.getKey(),p);if(!out.contains(w))out.add(w);}
        // Keep the best completion of what was typed in view (mond -> Monday beside short corrections), when it is a real contender.
        if(p.length()>=3&&limit>1&&!ranked.isEmpty()){double top=ranked.get(0).getValue();for(Map.Entry<String,Double> e:ranked){String w=e.getKey();if(w.length()>p.length()&&w.startsWith(p)&&offered(w,p)&&w.equals(preferred(w,p))){if(!out.contains(w)&&e.getValue()>top-2.5&&(!modelLoaded||z(w)>=30)){out.remove(out.size()-1);out.add(Math.min(1,out.size()),w);}break;}}}
        // What pressing space would correct to leads (thats -> that's, ladderd -> ladders). A whole word keeps its plural in view (pump -> pumps).
        String fix=apostrophe(p,previous);if(fix==null&&modelLoaded&&p.length()>=4&&nearS(p.charAt(p.length()-1))&&!contains(p)&&index.containsKey(p.substring(0,p.length()-1)+"s"))fix=obviousCorrection(p,previous);if(fix!=null){fix=normalize(fix);out.remove(fix);out.add(0,fix);if(out.size()>limit)out.remove(out.size()-1);}
        else if(limit>=3&&(index.containsKey(p)||personal.contains(p))){String s=plural(p);if(s!=null&&!out.contains(s)){if(out.size()>=limit)out.remove(out.size()-1);out.add(s);}}
        for(int i=0;i<out.size();i++)out.set(i,display(out.get(i)));return out;
    }
    public synchronized String obviousCorrection(String typed){return obviousCorrection(typed,null);}
    /** An obvious misspelling and its one fix, or null. Letters only; 3+ letters; not a known or personal word; the fix is one slip away
     *  (a neighbouring key, a swapped pair, a doubled or missing letter) and clearly more likely than anything else. */
    /** The word with its missing apostrophe put back, when there is only one sensible reading (thats, hes, im, cant), or null. */
    private String apostrophe(String p,String previous){
        String a=APOSTROPHE.get(p);if(a==null||personal.contains(p)||keep.contains(p)||!index.containsKey(normalize(a))&&!a.equals("o'clock"))return null;
        // "the cant of the track", "his wont": a noun after one of these.
        if((p.equals("cant")||p.equals("wont"))&&previous!=null&&Arrays.asList("the","a","an","of","track","rail","his","her","their","as").contains(normalize(previous)))return null;return a;
    }
    /** A last letter that could be a missed s: a key touching s. */
    private static boolean nearS(char c){return "adwezx".indexOf(c)>=0;}
    public synchronized String obviousCorrection(String typed,String previous){
        if(typed!=null){String a=apostrophe(normalize(typed),previous);if(a!=null)return a;}
        if(typed==null||typed.length()<3||typed.length()>24)return null;for(int i=0;i<typed.length();i++)if(!Character.isLetter(typed.charAt(i)))return null;
        String p=normalize(typed);if(contains(p)||hidden.contains(p)||quiet.contains(p)||keep.contains(p)||INFORMAL.contains(p))return null;
        List<Map.Entry<String,Double>> ranked=rank(typed,previous==null?null:normalize(previous),false);ranked.removeIf(e->hidden.contains(e.getKey())||quiet.contains(e.getKey()));
        // A slip off the last s (ladderd, valvew) means the plural: never "fix" it by taking the s away.
        String stem=p.substring(0,p.length()-1),many=stem+"s";
        if(p.length()>=4&&nearS(p.charAt(p.length()-1))&&index.containsKey(stem)&&index.containsKey(many)&&!hidden.contains(many)){
            boolean twice=p.charAt(p.length()-1)==p.charAt(p.length()-2);
            // A key that bounced (wordd) is only clearly the single word when its plural is rare.
            if(!(twice&&z(stem)-z(many)>=10)){
                double plural=Double.NEGATIVE_INFINITY,other=Double.NEGATIVE_INFINITY;for(Map.Entry<String,Double> e:ranked){if(e.getKey().equals(many))plural=Math.max(plural,e.getValue());else if(!e.getKey().equals(stem))other=Math.max(other,e.getValue());}
                if(!twice&&plural-other>=.7&&z(many)>=20)return display(many);
                ranked.removeIf(e->e.getKey().equals(stem)||e.getKey().equals(many));if(ranked.isEmpty()||plural>ranked.get(0).getValue()-.85)return null;
            }
        }
        if(ranked.isEmpty())return null;
        String top=ranked.get(0).getKey();double gap=ranked.size()>1?ranked.get(0).getValue()-ranked.get(1).getValue():9;
        Map<String,Double> cost=candidates(p,false);double slip=cost.get(top);
        if(slip>(p.length()>=7?2.4:1.6)||INFORMAL.contains(p)||keep.contains(p))return null;
        if(!personal.contains(top)&&!display(top).equals(top)&&!(top.equals("i")||top.startsWith("i'"))&&!Character.isUpperCase(typed.charAt(0)))return null;
        boolean classic=slip(p,top);
        if(p.length()==3){if(!(gap>=1.5&&z(top)>=55&&(classic||slip<=1.0)))return null;}
        else if(gap<(classic?.7:.85))return null;
        // Rare words only for the classic slips, or long words where a single slip is unmistakable (seperate, definately).
        if(z(top)<30&&!classic&&p.length()<8)return null;
        if(top.indexOf('\'')>=0&&top.replace("'","").length()!=p.length())return null;
        return display(top);
    }
    /** The classic slips: a swapped pair (teh), or one letter doubled or not doubled (untill, helo). */
    private static boolean slip(String a,String b){return swapped(a,b)||doubling(a,b)||doubling(b,a);}
    private static boolean doubling(String longer,String shorter){if(longer.length()!=shorter.length()+1)return false;for(int i=1;i<longer.length();i++)if(longer.charAt(i)==longer.charAt(i-1)&&(longer.substring(0,i)+longer.substring(i+1)).equals(shorter))return true;return false;}
    /** Two neighbouring letters typed the wrong way round (teh / the). */
    private static boolean swapped(String a,String b){if(a.length()!=b.length())return false;int i=0;while(i<a.length()&&a.charAt(i)==b.charAt(i))i++;return i+1<a.length()&&a.charAt(i)==b.charAt(i+1)&&a.charAt(i+1)==b.charAt(i)&&a.substring(i+2).equals(b.substring(i+2));}
    /** Likely next words after what has been written, best first; after a full stop a few common openers; nothing in an empty box. */
    public synchronized List<String> nextWords(String preceding){
        String t=preceding.replaceAll("\\s+$","");
        if(t.isEmpty())return Collections.emptyList();
        if(".!?".indexOf(t.charAt(t.length()-1))>=0)return Arrays.asList("I","The","Thanks");
        String w=normalize(trailingWord(t));
        if(w.isEmpty()&&Character.isDigit(t.charAt(t.length()-1)))w="0";
        String[] first=nextFirst.get(w);if(first!=null&&first.length>=3&&!personal.contains(w))return Arrays.asList(first[0],first[1],first[2]);
        if(modelLoaded&&!w.isEmpty()){int[] list=nextIndex.get(w);if(list!=null){List<String> out=new ArrayList<>();boolean name=!display(w).equals(w)&&!w.equals("i")&&!w.startsWith("i'");
            for(int i:list){if(out.size()>=3)break;String n=words[i];if(!offered(n,"")||z(n)<30)continue;n=preferred(n,"");
                // Names follow names (New York), not everyday words (van den).
                String s=display(n);if(!name&&!s.equals(n)&&!n.equals("i")&&!n.startsWith("i'")&&!CALENDAR.contains(n))continue;if(!out.contains(s))out.add(s);}
            for(String d:new String[]{"and","the","to"})if(!out.isEmpty()&&out.size()<3&&!out.contains(d)&&!d.equals(w))out.add(d);
            if(out.size()>=3)return out;}}
        switch(w){case "thank":return Arrays.asList("you","goodness","everyone");case "good":return Arrays.asList("morning","luck","night");case "see":return Arrays.asList("you","the","what");case "how":return Arrays.asList("are","is","much");case "i":case "i'm":return w.equals("i")?Arrays.asList("am","have","will"):Arrays.asList("not","sure","going");case "you":return Arrays.asList("are","can","have");case "please":return Arrays.asList("let","send","check");case "let":return Arrays.asList("me","us","them");case "looking":return Arrays.asList("forward","for","at");default:return Arrays.asList("the","and","to");}
    }
    public List<String> grammar(String text){
        List<String> result=new ArrayList<>();if(text.contains("  "))result.add("Repeated spaces");
        if(text.matches("(?is).*\\b(your welcome|your right|your going)\\b.*"))result.add("Check whether ‘you're’ is needed");
        if(text.matches("(?is).*\\b(i|we|they|you) is\\b.*"))result.add("Check subject–verb agreement");
        if(text.matches("(?s).*[a-z][.!?][A-Z].*"))result.add("A space may be missing after punctuation");
        if(text.matches("(?is).*\\b(the|a|an|and|to)\\s+\\1\\b.*"))result.add("Possible repeated word");
        return result;
    }
    public synchronized List<String> glide(List<float[]> trace,int limit){
        if(trace.size()<2)return Collections.emptyList();float[][] actual=resample(trace,32);float[] first=actual[0],last=actual[31];
        PriorityQueue<Scored> queue=new PriorityQueue<>((a,b)->Double.compare(b.score,a.score));
        for(String w:words){if(w.length()<2||w.length()>24||w.indexOf('\'')>=0||hidden.contains(w)&&!personal.contains(w))continue;
            float[] a=coord(w.charAt(0)),b=coord(w.charAt(w.length()-1));if(a==null||b==null||dist(a,first)>1.25||dist(b,last)>1.25)continue;
            ArrayList<float[]> path=new ArrayList<>();for(char c:w.toCharArray()){float[] xy=coord(c);if(xy!=null&&(path.isEmpty()||dist(path.get(path.size()-1),xy)>.01))path.add(xy);}
            float[][] ideal=resample(path,32);double shape=0;for(int i=0;i<32;i++)shape+=dist(actual[i],ideal[i]);
            double score=shape/32+dist(a,first)*.6+dist(b,last)*.6-z(w)/90.0;
            if(queue.size()<limit)queue.add(new Scored(w,score));else if(score<queue.peek().score){queue.poll();queue.add(new Scored(w,score));}
        }
        List<Scored> ranked=new ArrayList<>(queue);ranked.sort(Comparator.comparingDouble(x->x.score));List<String> out=new ArrayList<>();for(Scored s:ranked)out.add(display(s.word));return out;
    }
    private static final class Scored{final String word;final double score;Scored(String w,double s){word=w;score=s;}}
    public static float[] coord(char c){String[] rows={"qwertyuiop","asdfghjkl","zxcvbnm"};float[] offsets={.5f,1f,2f};for(int r=0;r<3;r++){int i=rows[r].indexOf(c);if(i>=0)return new float[]{offsets[r]+i,r};}return null;}
    private static double dist(float[] a,float[] b){return Math.hypot(a[0]-b[0],a[1]-b[1]);}
    private static float[][] resample(List<float[]> p,int count){
        float[][] o=new float[count][2];if(p.size()==0)return o;double[] cum=new double[p.size()];for(int i=1;i<p.size();i++)cum[i]=cum[i-1]+dist(p.get(i-1),p.get(i));double len=cum[cum.length-1];int j=1;
        for(int i=0;i<count;i++){double d=len*i/(count-1);while(j<cum.length-1&&cum[j]<d)j++;if(p.size()==1||len==0){o[i]=p.get(0).clone();continue;}double frac=(d-cum[j-1])/Math.max(.0001,cum[j]-cum[j-1]);for(int k=0;k<2;k++)o[i][k]=(float)(p.get(j-1)[k]+frac*(p.get(j)[k]-p.get(j-1)[k]));}return o;
    }
}
