package org.adhanaod;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.*;
import android.widget.RemoteViews;
import android.view.View;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import java.time.*;

public class PrayerWidget extends AppWidgetProvider {
    private static final String REFRESH="org.adhanaod.REFRESH";
    static int[] ids(Context c){return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,PrayerWidget.class));}
    // Samsung Weather may have its app-drawer icon hidden. Try its normal package
    // launch entry first, then its known exported main activity if discoverable.
    static Intent weatherIntent(Context c){
        PackageManager pm=c.getPackageManager();
        String samsung="com.sec.android.daemonapp";
        Intent target=pm.getLaunchIntentForPackage(samsung);
        if(target==null){
            Intent direct=new Intent(Intent.ACTION_MAIN).setClassName(samsung,samsung+".app.MainActivity");
            ResolveInfo info=pm.resolveActivity(direct,0);
            if(info!=null&&info.activityInfo!=null&&info.activityInfo.exported&&info.activityInfo.enabled
                &&info.activityInfo.permission==null)target=direct;
        }
        if(target==null)target=pm.getLaunchIntentForPackage("com.google.android.apps.weather");
        if(target!=null)target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return target;
    }
    static CharSequence clockPattern(boolean h24){
        if(h24)return "HH:mm";
        SpannableString pattern=new SpannableString("h:mm a");
        pattern.setSpan(new RelativeSizeSpan(.32f),4,6,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return pattern;
    }
    static void render(Context c,Timetable t){
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        boolean transparent=Weather.prefs(c).getBoolean("transparent_background",false);
        int background=transparent?Color.TRANSPARENT:Color.BLACK;
        Dashboard.Result d=t==null?Dashboard.error("Timetable could not be read",transparent):Dashboard.draw(c,t);
        boolean showWeather=t!=null&&Weather.prefs(c).getBoolean("show_weather",true);
        RemoteViews rv;
        if(showWeather){
            // Every slice occupies the same relative rectangle as the source bitmap.
            // The weather image is the only view with a PendingIntent.
            rv=new RemoteViews(c.getPackageName(),R.layout.widget_weather);
            rv.setInt(R.id.weather_widget_root,"setBackgroundColor",background);
            int w=Dashboard.WIDTH,h=Dashboard.HEIGHT,y=Dashboard.HEADER_HEIGHT,b=Dashboard.WEATHER_BOTTOM,x=Dashboard.WEATHER_LEFT;
            rv.setImageViewBitmap(R.id.widget_header,Bitmap.createBitmap(d.bitmap,0,0,w,y));
            rv.setImageViewBitmap(R.id.widget_calendar,Bitmap.createBitmap(d.bitmap,0,y,x,b-y));
            rv.setImageViewBitmap(R.id.widget_weather,Bitmap.createBitmap(d.bitmap,x,y,w-x,b-y));
            rv.setImageViewBitmap(R.id.widget_prayers,Bitmap.createBitmap(d.bitmap,0,b,w,h-b));
            rv.setContentDescription(R.id.widget_prayers,d.alt);
            Intent weather=weatherIntent(c);
            rv.setContentDescription(R.id.widget_weather,weather!=null?"Open weather app":"Weather forecast");
            if(weather!=null)rv.setOnClickPendingIntent(R.id.widget_weather,PendingIntent.getActivity(c,2,weather,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            else rv.setOnClickPendingIntent(R.id.widget_weather,null);
        }else{
            rv=new RemoteViews(c.getPackageName(),R.layout.widget);
            rv.setInt(R.id.widget_root,"setBackgroundColor",background);
            rv.setImageViewBitmap(R.id.dashboard,d.bitmap);
            rv.setContentDescription(R.id.dashboard,d.alt);
            // Remove the old whole-widget settings action, including on recycled hosts.
            rv.setOnClickPendingIntent(R.id.widget_root,null);
            rv.setOnClickPendingIntent(R.id.dashboard,null);
        }
        int root=showWeather?R.id.weather_widget_root:R.id.widget_root;
        boolean showClock=Weather.prefs(c).getBoolean("show_clock",true);
        boolean h24=Weather.prefs(c).getBoolean("h24",false);
        rv.setViewVisibility(R.id.widget_clock,showClock?View.VISIBLE:View.GONE);
        rv.setCharSequence(R.id.widget_clock,"setFormat12Hour",clockPattern(h24));
        rv.setCharSequence(R.id.widget_clock,"setFormat24Hour",clockPattern(h24));
        rv.setOnClickPendingIntent(R.id.widget_clock,null);
        int radius=Math.round(5*c.getResources().getDisplayMetrics().density);
        int[] pad=pixelPadding(System.currentTimeMillis()/60_000,radius,
            Weather.prefs(c).getBoolean("pixel_shift",true));
        rv.setViewPadding(root,pad[0],pad[1],pad[2],pad[3]);
        for(int id:ids(c))mgr.updateAppWidget(id,rv);
    }
    // 25 distinct, gently shifted positions. Equal opposite padding preserves
    // size and moves the live clock, all writing and the weather touch target together.
    static int[] pixelPadding(long epochMinute,int radius,boolean enabled){
        if(!enabled)return new int[]{0,0,0,0};
        int index=(int)Math.floorMod(epochMinute*7L,25L);
        int left=(index%5)*radius/2,top=(index/5)*radius/2;
        return new int[]{left,top,2*radius-left,2*radius-top};
    }
    static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,1,new Intent(c,PrayerWidget.class).setAction(REFRESH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void schedule(Context c,Timetable t){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(ids(c).length==0){a.cancel(alarm(c));return;}
        long now=System.currentTimeMillis(),when=(now/60_000+1)*60_000;
        if(t!=null){ZonedDateTime current=ZonedDateTime.now(t.zone);Dashboard.Next ad=Dashboard.next(t,current,false),iq=Dashboard.next(t,current,true);
            for(Dashboard.Next n:new Dashboard.Next[]{ad,iq})if(n.at!=null)when=Math.min(when,n.at.toInstant().toEpochMilli()+1000);
            when=Math.min(when,current.toLocalDate().plusDays(1).atStartOfDay(t.zone).toInstant().toEpochMilli()+1000);
        }
        // Request the next minute without waking the sleeping device or
        // requesting exact-alarm access. Doze/LockStar may defer delivery.
        a.set(AlarmManager.RTC,Math.max(now+1000,when),alarm(c));
    }
    static void update(Context c,boolean force){
        Timetable t=null;try{t=Timetable.load(c);}catch(Exception ignored){}
        try{render(c,t);if(t!=null&&Weather.prefs(c).getBoolean("show_weather",true)){if(Weather.update(c,t,force))render(c,t);}}finally{schedule(c,t);}
    }
    @Override public void onReceive(Context c,Intent i){
        super.onReceive(c,i);String a=i.getAction();
        if(REFRESH.equals(a)||AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(a)||AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED.equals(a)||Intent.ACTION_BOOT_COMPLETED.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a)||Intent.ACTION_TIMEZONE_CHANGED.equals(a)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)){
            if(ids(c).length==0)return;
            PendingResult result=goAsync();new Thread(()->{try{update(c,false);}finally{result.finish();}},"adhan-refresh").start();
        }
    }
    @Override public void onDisabled(Context c){((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(alarm(c));}
}
