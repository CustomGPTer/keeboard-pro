// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import java.util.*;

/** Pure timing rules for burn timers. No Android classes, so it is tested on a computer. */
public final class BurnClock {
    private BurnClock(){}
    public static final long MINUTE=60_000L;
    /** Longest timer the user can set: 365 days, in minutes. */
    public static final int MAX_MINUTES=365*24*60;
    /** One-tap presets, in minutes: 5 min, 15 min, 1 h, 6 h, 24 h, 7 days, 30 days. */
    public static final int[] PRESETS={5,15,60,360,1440,10080,43200};

    public static int clampMinutes(long minutes){return (int)Math.max(1,Math.min(MAX_MINUTES,minutes));}

    /** Minutes from a number and a unit: 0 minutes, 1 hours, 2 days. Returns -1 when out of range. */
    public static int toMinutes(long amount,int unit){
        if(amount<1||amount>MAX_MINUTES)return -1;long m=unit==2?amount*1440:unit==1?amount*60:amount;
        return m>MAX_MINUTES?-1:(int)m;
    }

    /** "5 minutes", "1 hour", "90 minutes", "7 days", "36 hours". */
    public static String describe(int minutes){
        if(minutes%1440==0){int d=minutes/1440;return d+(d==1?" day":" days");}
        if(minutes%60==0){int h=minutes/60;return h+(h==1?" hour":" hours");}
        return minutes+(minutes==1?" minute":" minutes");
    }

    /** "03:00" from minute of the day. */
    public static String clock(int minuteOfDay){int m=Math.floorMod(minuteOfDay,1440);return String.format(Locale.UK,"%02d:%02d",m/60,m%60);}

    /** The next time a daily burn at minuteOfDay happens strictly after now, in the given time zone. */
    public static long nextDaily(long now,int minuteOfDay,TimeZone zone){
        Calendar c=Calendar.getInstance(zone,Locale.UK);c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY,Math.floorMod(minuteOfDay,1440)/60);c.set(Calendar.MINUTE,Math.floorMod(minuteOfDay,1440)%60);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
        if(c.getTimeInMillis()<=now)c.add(Calendar.DAY_OF_YEAR,1);
        return c.getTimeInMillis();
    }

    /** A daily burn after the phone's clock or time zone changed: moved to the new local time, unless it is already overdue. That one still has to run. */
    public static long dailyAfterClockChange(long due,long now,int minuteOfDay,TimeZone zone){return isDue(due,now)?due:nextDaily(now,minuteOfDay,zone);}

    /** A repeating interval burn after the clock changed: never further away than one whole interval, so moving the clock back can't put it off. */
    public static long intervalAfterClockChange(long due,long now,int intervalMinutes){return Math.min(due,now+Math.max(1,intervalMinutes)*MINUTE);}

    /** The first repeat of an interval timer after now, keeping the original rhythm (due, due+interval, ...). */
    public static long nextInterval(long due,int intervalMinutes,long now){
        long step=Math.max(1,intervalMinutes)*MINUTE;
        if(due<=0)return now+step;
        if(due>now)return due;
        long missed=(now-due)/step+1;return due+missed*step;
    }

    /** When an inactivity burn falls due: last use plus the timer, or 0 when there is no last use yet. */
    public static long inactivityDue(long lastUsed,int minutes){return lastUsed<=0?0:lastUsed+Math.max(1,minutes)*MINUTE;}

    /** When a copied item expires. */
    public static long clipDue(long copied,int minutes){return copied+Math.max(1,minutes)*MINUTE;}

    public static boolean isDue(long due,long now){return due>0&&now>=due;}

    /** The earliest of several times, ignoring zero (not set). Returns 0 when none is set. */
    public static long earliest(long... times){long best=0;for(long t:times)if(t>0&&(best==0||t<best))best=t;return best;}
}
