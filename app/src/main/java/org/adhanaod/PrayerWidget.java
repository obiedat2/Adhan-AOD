package org.adhanaod;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.widget.RemoteViews;
import java.time.*;

public class PrayerWidget extends AppWidgetProvider {
    private static final String REFRESH="org.adhanaod.REFRESH";
    static int[] ids(Context c){return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,PrayerWidget.class));}
    static void render(Context c,Timetable t){
        AppWidgetManager mgr=AppWidgetManager.getInstance(c);
        Dashboard.Result d=t==null?Dashboard.error("Timetable could not be read"):Dashboard.draw(c,t);
        RemoteViews rv=new RemoteViews(c.getPackageName(),R.layout.widget);
        rv.setImageViewBitmap(R.id.dashboard,d.bitmap);rv.setContentDescription(R.id.dashboard,d.alt);
        Intent open=new Intent(c,MainActivity.class);rv.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        for(int id:ids(c))mgr.updateAppWidget(id,rv);
    }
    static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,1,new Intent(c,PrayerWidget.class).setAction(REFRESH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void schedule(Context c,Timetable t){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(ids(c).length==0){a.cancel(alarm(c));return;}
        long now=System.currentTimeMillis(),when=now+15*60_000;
        if(t!=null){ZonedDateTime current=ZonedDateTime.now(t.zone);Dashboard.Next ad=Dashboard.next(t,current,false),iq=Dashboard.next(t,current,true);
            for(Dashboard.Next n:new Dashboard.Next[]{ad,iq})if(n.at!=null)when=Math.min(when,n.at.toInstant().toEpochMilli()+1000);
            when=Math.min(when,current.toLocalDate().plusDays(1).atStartOfDay(t.zone).toInstant().toEpochMilli()+1000);
        }
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(now+60_000,when),alarm(c));
    }
    static void update(Context c,boolean force){
        Timetable t=null;try{t=Timetable.load(c);}catch(Exception ignored){}
        try{render(c,t);if(t!=null&&Weather.prefs(c).getBoolean("show_weather",true)){Weather.update(c,t,force);render(c,t);}}finally{schedule(c,t);}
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
