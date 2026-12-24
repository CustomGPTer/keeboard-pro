// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import java.io.*;import java.util.*;
/** Learned words and emoji suggestions: the rules, without a phone. */
public final class WordTests {
 static int passed=0;static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
 private static String learn(long day,Object... uses){Map<String,String> m=new LinkedHashMap<>();String out=null;for(int i=0;i<uses.length;i+=2)out=WordLearner.count(m,(String)uses[i],(Boolean)uses[i+1],day);return out;}
 private static String emoji(EmojiWords w,String text){EmojiWords.Match m=w.find(text);return m==null?null:m.emojis.get(0);}
 public static void main(String[] args)throws Exception{
  for(String[] w:new String[][]{{"Siobhan","Siobhan"},{"Siobhan's","Siobhan"},{"Siobhan’s","Siobhan"},{"O'Neill","O'Neill"},{"rebar","rebar"},{"BMWs","BMWs"},{"lads'","lads"},{"hmmm",null},{"Nooo",null},{"ok",null},{"",null},{"M4gate",null},{"kwikfit.com",null},{null,null}})check(Objects.equals(w[1],WordLearner.candidate(w[0])),"Word to learn from "+w[0]+": "+w[1]);
  check(WordLearner.candidate("abcdefghijklmnopqrstuvwxy")==null,"Nothing over 24 letters");
  check(learn(1,"Siobhan",false,"Siobhan",false)==null,"Twice is not enough");check("Siobhan".equals(learn(1,"Siobhan",false,"Siobhan",false,"Siobhan",false)),"A name typed 3 times is learned with its capital");
  check("rebar".equals(learn(1,"rebar",false,"Rebar",true,"rebar",false)),"A sentence start doesn't give a word a capital");check("rebar".equals(learn(1,"Rebar",true,"Rebar",true,"rebar",false)),"One use inside a sentence settles it");
  check("Siobhan".equals(learn(1,"Siobhan",true,"Siobhan",true,"Siobhan",true)),"Only ever at the start of a message: kept as typed");check("COSHH".equals(learn(1,"COSHH",true,"COSHH",false,"COSHH",true)),"Initials keep their capitals, even at the start");
  Map<String,String> m=new LinkedHashMap<>();WordLearner.count(m,"rebar",false,10);WordLearner.count(m,"rebar",false,20);check(WordLearner.count(m,"rebar",false,20+WordLearner.FORGET_DAYS+1)==null,"A count is dropped after "+WordLearner.FORGET_DAYS+" days without a use");
  check(WordLearner.count(m,"rebar",false,100)==null&&"rebar".equals(WordLearner.count(m,"rebar",false,101))&&!m.containsKey("rebar"),"Then it starts again, and goes from the counts once learned");
  m.clear();for(int i=0;i<WordLearner.MAX_COUNTING+50;i++)WordLearner.count(m,"w"+(char)('a'+i/26/26)+(char)('a'+i/26%26)+(char)('a'+i%26),false,i/10);check(m.size()==WordLearner.MAX_COUNTING&&!m.containsKey("waaa"),"No more than "+WordLearner.MAX_COUNTING+" words are being counted, the oldest dropped first");
  m.clear();WordLearner.count(m,"rebar",false,500);check(WordLearner.count(m,"other",false,100)==null&&!m.containsKey("rebar"),"A clock moved back doesn't keep a count alive");m.put("odd","rubbish");check(WordLearner.count(m,"odd",false,100)==null,"Damaged counts are survived");
  for(Object[] s:new Object[][]{{"",true},{"Hi. ",true},{"Really? ",true},{"with ",false},{"Hi, ",false},{"first line\n",true},{"done.\n",true},{"said \"",false}})check(WordLearner.sentenceStart((String)s[0])==(Boolean)s[1],"Sentence start after ["+((String)s[0]).replace("\n","⏎")+"]: "+s[1]);

  EmojiWords w=new EmojiWords();w.load(new FileReader(args[0]+"/assets/emoji_words.txt"));check(w.size()>1500,"Emoji words loaded: "+w.size());
  for(String[] e:new String[][]{{"pizza","🍕"},{"Pizza ","🍕"},{"want a PIZZA","🍕"},{"pizza!","🍕"},{"pizza? ","🍕"},{"pizzas","🍕"},{"dogs","🐶"},{"puppies","🐶"},{"foxes","🦊"},{"happy birthday","🎂"},{"Happy birthday! ","🎂"},{"happy new year","🎆"},{"fish and chips ","🐟"},{"some fish","🐟"},{"thank you","🙏"},{"(beer","🍺"},{"\"beer","🍺"},{"line\nbeer","🍺"},{"good night","😴"},{"ice cream","🍦"},{"hot dog","🌭"},{"england","🏴󠁧󠁢󠁥󠁮󠁧󠁿"},{"france","🇫🇷"},
   {"piz",null},{"pizza  ",null},{"pizza\n",null},{"@pizza",null},{"www.pizza",null},{"a/pizza",null},{"#pizza",null},{"pizza1",null},{"",null},{" ",null},{"!!!",null},{"mate",null},{"sake",null},{"jordan",null},{"I saw",null},{"this",null},{"does",null},{"news1",null},{"is",null}})check(Objects.equals(e[1],emoji(w,e[0])),"Emoji for ["+e[0].replace("\n","⏎")+"]: "+e[1]);
  EmojiWords.Match h=w.find("so happy birthday! ");check(h.text.equals("happy birthday")&&h.tail.equals("! "),"The whole phrase is matched, and what follows it is kept");
  String common="the to and of a in is it you that for on with this be i are have was but not they at from we he my so what if can just all about out up get there like do your me no one or when time will more go would think know make how see good them than then some now her him who want come had could an as by our us did over back";
  int shown=0;StringBuilder list=new StringBuilder();for(String c:common.split(" "))if(w.find(c)!=null){shown++;list.append(c).append(' ');}check(shown<=2,"Everyday words stay quiet ("+list.toString().trim()+")");
  Set<String> known=new HashSet<>();try(BufferedReader r=new BufferedReader(new FileReader(args[0]+"/assets/emoji.json"))){String all=r.readLine();java.util.regex.Matcher x=java.util.regex.Pattern.compile("\\{\"e\":\"([^\"]+)\"").matcher(all);while(x.find())known.add(x.group(1));}
  try(BufferedReader r=new BufferedReader(new FileReader(args[0]+"/assets/emoji_words.txt"))){String l;while((l=r.readLine())!=null){String[] p=l.split("\t");if(p.length!=2||p[1].split(" ").length>2)throw new AssertionError(l);for(String e:p[1].split(" "))if(!known.contains(e))throw new AssertionError("Not in the emoji panel: "+l);}}check(true,"Every suggested emoji is one the keyboard has");
  System.out.println("TOTAL PASSED: "+passed);
 }
}
