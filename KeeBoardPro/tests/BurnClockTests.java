// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
import com.jonjackson.keeboardpro.BurnClock;
import java.util.*;

/** Checks the burn timer rules on a computer. Run: javac -d out src/com/jonjackson/keeboardpro/BurnClock.java tests/BurnClockTests.java && java -cp out BurnClockTests */
public final class BurnClockTests {
    static int pass,fail;
    static void check(String name,boolean ok){if(ok){pass++;System.out.println("PASS "+name);}else{fail++;System.out.println("FAIL "+name);}}
    static long at(String zone,int y,int mo,int d,int h,int mi){Calendar c=Calendar.getInstance(TimeZone.getTimeZone(zone),Locale.UK);c.clear();c.set(y,mo-1,d,h,mi,0);return c.getTimeInMillis();}
    public static void main(String[] a){
        long M=BurnClock.MINUTE;TimeZone london=TimeZone.getTimeZone("Europe/London");
        // Presets and limits
        check("Presets are 5 min, 15 min, 1 h, 6 h, 24 h, 7 days, 30 days",Arrays.equals(BurnClock.PRESETS,new int[]{5,15,60,360,1440,10080,43200}));
        check("Maximum is 365 days",BurnClock.MAX_MINUTES==525600);
        check("Custom 90 minutes",BurnClock.toMinutes(90,0)==90);
        check("Custom 36 hours",BurnClock.toMinutes(36,1)==2160);
        check("Custom 365 days allowed",BurnClock.toMinutes(365,2)==525600);
        check("Custom 366 days refused",BurnClock.toMinutes(366,2)==-1);
        check("Custom 0 refused",BurnClock.toMinutes(0,0)==-1);
        check("Custom huge number refused without overflow",BurnClock.toMinutes(Long.MAX_VALUE/2,2)==-1);
        check("Clamp below 1",BurnClock.clampMinutes(0)==1);
        check("Clamp above max",BurnClock.clampMinutes(10_000_000)==525600);
        // Wording
        check("1 hour",BurnClock.describe(60).equals("1 hour"));
        check("6 hours",BurnClock.describe(360).equals("6 hours"));
        check("1 day",BurnClock.describe(1440).equals("1 day"));
        check("30 days",BurnClock.describe(43200).equals("30 days"));
        check("90 minutes",BurnClock.describe(90).equals("90 minutes"));
        check("1 minute",BurnClock.describe(1).equals("1 minute"));
        check("36 hours",BurnClock.describe(2160).equals("36 hours"));
        check("Clock 03:00",BurnClock.clock(180).equals("03:00"));
        check("Clock 23:59",BurnClock.clock(1439).equals("23:59"));
        // Daily
        long t=at("Europe/London",2026,12,16,10,0);
        check("Daily 03:00 after 10:00 is tomorrow 03:00",BurnClock.nextDaily(t,180,london)==at("Europe/London",2026,12,17,3,0));
        check("Daily 22:30 after 10:00 is today",BurnClock.nextDaily(t,1350,london)==at("Europe/London",2026,12,16,22,30));
        long exact=at("Europe/London",2026,12,16,3,0);
        check("Daily exactly now moves to tomorrow",BurnClock.nextDaily(exact,180,london)==at("Europe/London",2026,12,17,3,0));
        long beforeSpring=at("Europe/London",2027,3,27,12,0);
        check("Daily 03:00 across spring clock change stays 03:00 local",BurnClock.nextDaily(beforeSpring,180,london)==at("Europe/London",2027,3,28,3,0));
        long beforeAutumn=at("Europe/London",2027,10,30,12,0);
        check("Daily 03:00 across autumn clock change stays 03:00 local",BurnClock.nextDaily(beforeAutumn,180,london)==at("Europe/London",2027,10,31,3,0));
        check("Year end rolls over",BurnClock.nextDaily(at("Europe/London",2026,12,31,23,0),180,london)==at("Europe/London",2027,1,1,3,0));
        // Interval
        long due=t;
        check("Interval not yet due keeps its time",BurnClock.nextInterval(due+5*M,60,t)==due+5*M);
        check("Interval just due moves one step",BurnClock.nextInterval(due,60,due)==due+60*M);
        check("Interval after phone was off keeps rhythm",BurnClock.nextInterval(due,60,due+150*M)==due+180*M);
        check("Interval with no due starts from now",BurnClock.nextInterval(0,60,t)==t+60*M);
        // Inactivity and clips
        check("Inactivity due is last use plus timer",BurnClock.inactivityDue(t,1440)==t+1440*M);
        check("Inactivity with no use is not set",BurnClock.inactivityDue(0,1440)==0);
        check("Clip expires 1 hour after copy",BurnClock.clipDue(t,60)==t+60*M);
        check("Due exactly now counts",BurnClock.isDue(t,t));
        check("Not due a moment before",!BurnClock.isDue(t,t-1));
        check("Unset is never due",!BurnClock.isDue(0,t));
        check("Earliest ignores unset times",BurnClock.earliest(0,t+5,t+3,0)==t+3);
        check("Earliest of nothing is unset",BurnClock.earliest(0,0)==0);
        // Clock changes (1.0.8): an overdue daily burn still runs, any other moves to the new local time
        check("Clock change keeps an overdue daily burn",BurnClock.dailyAfterClockChange(t-5*M,t,180,TimeZone.getTimeZone("Europe/London"))==t-5*M);
        check("Clock change moves a daily burn that isn't due",BurnClock.dailyAfterClockChange(t+5*M,t,180,TimeZone.getTimeZone("Asia/Tokyo"))==BurnClock.nextDaily(t,180,TimeZone.getTimeZone("Asia/Tokyo")));
        check("Clock change sets a daily burn that had no time yet",BurnClock.dailyAfterClockChange(0,t,180,TimeZone.getTimeZone("Europe/London"))==BurnClock.nextDaily(t,180,TimeZone.getTimeZone("Europe/London")));
        check("Clock moved back: an interval burn is at most one interval away",BurnClock.intervalAfterClockChange(t+500*M,t,60)==t+60*M);
        check("Clock moved forward: an interval burn keeps its time",BurnClock.intervalAfterClockChange(t+20*M,t,60)==t+20*M);
        System.out.println(pass+" passed, "+fail+" failed");
        if(fail>0)System.exit(1);
    }
}
