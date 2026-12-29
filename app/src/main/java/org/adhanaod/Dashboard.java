package org.adhanaod;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.icu.util.IslamicCalendar;
import android.icu.util.ULocale;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.*;

final class Dashboard {
    static final int WIDTH=480,HEIGHT=438;
    // Shared cut boundaries for a dedicated weather-only RemoteViews touch region.
    static final int HEADER_HEIGHT=58,WEATHER_BOTTOM=180,WEATHER_LEFT=246;
    static final int WHITE=0xffffffff,DIM=0xffeeeeee,GREEN=0xff87ffb8,GOLD=0xffffdd9a;
    static class Result{Bitmap bitmap;String alt;Result(Bitmap b,String a){bitmap=b;alt=a;}}
    static class Next {String label="—";int row=-1;ZonedDateTime at=null;}
    static boolean friday(LocalDate date){return date.getDayOfWeek()==DayOfWeek.FRIDAY;}
    static String prayerName(LocalDate date,int row,boolean arabic){
        if(row==2&&friday(date))return arabic?"الجمعة":"Jummah";
        return arabic?Timetable.AR[row]:Timetable.NAMES[row];
    }
    static Next next(Timetable t,ZonedDateTime now,boolean iqama){
        Next n=new Next();LocalDate today=now.toLocalDate();
        for(int day=0;day<3;day++){
            LocalDate d=today.plusDays(day);
            for(int i=0;i<6;i++){
                if(i==1||(iqama&&i==2&&friday(d)))continue;
                ZonedDateTime at=t.event(d,iqama?Timetable.IQAMA[i]:Timetable.ADHAN[i]);
                if(at!=null&&at.isAfter(now)&&(n.at==null||at.isBefore(n.at))){
                    n.at=at;n.row=i;n.label=prayerName(d,i,false);
                }
            }
            if(iqama&&friday(d))for(int col=12;col<=13;col++){
                ZonedDateTime at=t.event(d,col);
                if(at!=null&&at.isAfter(now)&&(n.at==null||at.isBefore(n.at))){
                    n.at=at;n.row=2;n.label="Jummah "+(col-11);
                }
            }
        }
        return n;
    }
    static String countdown(Next n,ZonedDateTime now){
        if(n.at==null)return "—";long m=Math.max(0,(Duration.between(now,n.at).getSeconds()+59)/60);
        return String.format(Locale.US,"%dh%02dm",m/60,m%60);
    }
    static boolean isToday(Next n,LocalDate today){
        return n.at!=null&&n.at.toLocalDate().equals(today);
    }
    // Locate the countdown immediately before the earliest upcoming event's
    // prayer row. A next-day event goes before the first row, not today's last row.
    static int remainingRow(Next adhan,Next iqama,LocalDate today){
        Next n=adhan.at==null?iqama:iqama.at==null?adhan:
            adhan.at.isAfter(iqama.at)?iqama:adhan;
        if(n.at==null)return 6;
        return isToday(n,today)?n.row:0;
    }
    static String remainingText(Next n,Next other,ZonedDateTime now){
        if(n.at==null)return "—";
        boolean tomorrow=!isToday(n,now.toLocalDate());
        boolean different=other.at!=null&&
            (n.row!=other.row||!n.at.toLocalDate().equals(other.at.toLocalDate()));
        String name=n.label.startsWith("Jummah ")?n.label.replace("Jummah ","J"):(different||tomorrow?n.label:"");
        return (name.isEmpty()?"":name+" ")+countdown(n,now)+(tomorrow?" +"+java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(),n.at.toLocalDate())+"d":"");
    }
    static void remaining(Canvas c,Paint p,float baseline,Next a,Next i,ZonedDateTime now,boolean mono,boolean transparent){
        int color=mono?WHITE:GREEN;
        if(!transparent){p.setColor(0xff153422);c.drawRoundRect(8,baseline-25,472,baseline+5,5,5,p);}
        fit(c,p,"Remaining",12,baseline,23,144,color,true,Paint.Align.LEFT);
        fit(c,p,remainingText(a,i,now),222,baseline,25,130,color,true,Paint.Align.CENTER);
        fit(c,p,remainingText(i,a,now),390,baseline,25,174,color,true,Paint.Align.CENTER);
    }
    static String fmt(String s,boolean h24){
        if(s==null||s.isEmpty())return "—";
        return LocalTime.parse(s).format(DateTimeFormatter.ofPattern(h24?"HH:mm":"h:mm a",Locale.US));
    }
    static String jummahTimes(String first,String second,boolean h24){
        String a=fmt(first,h24),b=fmt(second,h24);
        if(a.equals("—"))return b;
        if(b.equals("—"))return a;
        if(!h24&&a.substring(a.length()-2).equals(b.substring(b.length()-2)))
            a=a.substring(0,a.length()-3);
        return a+"/"+b;
    }
    static String iqamaDisplay(Timetable t,LocalDate date,int row,boolean h24){
        return row==2&&friday(date)?jummahTimes(t.get(date,12),t.get(date,13),h24):
            fmt(t.get(date,Timetable.IQAMA[row]),h24);
    }
    static void text(Canvas c,Paint p,String s,float x,float y,float size,int color,boolean bold,Paint.Align align){
        p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        p.setTextSize(size);p.setTextAlign(align);
        // A thin black outline preserves contrast on bright lock-screen wallpaper.
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.2f);p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(0xe6000000);c.drawText(s,x,y,p);
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawText(s,x,y,p);
    }
    static void fit(Canvas c,Paint p,String s,float x,float y,float size,float max,int color,boolean bold,Paint.Align align){
        p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);
        float w=p.measureText(s);if(w>max)size*=max/w;text(c,p,s,x,y,size,color,bold,align);
    }
    static void line(Canvas c,Paint p,float y){p.setColor(0xff777777);p.setStrokeWidth(1.2f);c.drawLine(16,y,464,y,p);}
    static double phase=0;
    static double lunar(ZonedDateTime now){
        double days=(now.toInstant().toEpochMilli()-Instant.parse("2000-01-06T18:14:00Z").toEpochMilli())/86400000.0;
        double v=days/29.530588853;return v-Math.floor(v);
    }
    static String phaseName(double f){String[] a={"New moon","Waxing crescent","First quarter","Waxing gibbous","Full moon","Waning gibbous","Last quarter","Waning crescent"};return a[((int)Math.floor(f*8+0.5))%8];}
    static Bitmap moon(double f){
        int n=100;Bitmap b=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);int[] px=new int[n*n];
        Random r=new Random(2026);double[][] craters=new double[28][4];
        for(double[] a:craters){a[0]=r.nextDouble()*1.7-.85;a[1]=r.nextDouble()*1.7-.85;a[2]=.035+r.nextDouble()*.16;a[3]=10+r.nextDouble()*45;}
        double angle=2*Math.PI*f, sx=Math.sin(angle),sz=-Math.cos(angle);
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){
            double xx=(x-49.5)/46,yy=(y-49.5)/46,zz=1-xx*xx-yy*yy;if(zz<0)continue;
            double z=Math.sqrt(zz),lit=Math.max(0,xx*sx+z*sz);
            double texture=200+17*Math.sin(xx*10+yy*3)*Math.cos(yy*8)+r.nextInt(12);
            for(double[] q:craters){double d=Math.hypot(xx-q[0],yy-q[1]);if(d<q[2])texture-=q[3]*(1-d/q[2]*.5);else if(d<q[2]*1.13)texture+=12;}
            int v=(int)Math.min(242,Math.max(11,texture*(.09+.91*Math.pow(lit,.55))));px[y*n+x]=Color.rgb(v,v,v);
        }
        b.setPixels(px,0,n,0,0,n,n);return b;
    }
    static void icon(Canvas c,Paint p,int i,float x,float y,float r,boolean mono){
        int[] colors={0xffb5c8ff,0xffffc8a1,0xffffdd79,0xffffd187,0xffffab91,0xffd4c4ff};
        int color=mono?WHITE:colors[Math.min(i,5)];
        int layer=i==3?c.saveLayer(x-r*2,y-r*2,x+r*2,y+r*2,null):-1;
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f);p.setStrokeCap(Paint.Cap.ROUND);
        if(i==0||i==5){
            Path moon=new Path();moon.moveTo(x+r*.35f,y-r*.9f);moon.cubicTo(x-r*.9f,y-r,x-r,y+r*.65f,x+r*.30f,y+r*.86f);moon.cubicTo(x-r*.25f,y+r*.3f,x-r*.22f,y-r*.48f,x+r*.35f,y-r*.9f);c.drawPath(moon,p);
            float ax=x+r*.62f,ay=y-r*.38f;c.drawLine(ax-2,ay,ax+2,ay,p);c.drawLine(ax,ay-2,ax,ay+2,p);
        }else{
            float cy=y+(i==1||i==4?r*.22f:0);
            if(i==1||i==4){c.drawArc(x-r*.6f,cy-r*.6f,x+r*.6f,cy+r*.6f,180,180,false,p);c.drawLine(x-r,cy,x+r,cy,p);c.drawLine(x-r*.6f,cy+4,x+r*.6f,cy+4,p);}
            else c.drawCircle(x,cy,r*.54f,p);
            for(int k=0;k<8;k++){double a=k*Math.PI/4;if((i==1||i==4)&&Math.sin(a)>.1)continue;
                c.drawLine(x+(float)Math.cos(a)*r*.75f,cy+(float)Math.sin(a)*r*.75f,x+(float)Math.cos(a)*r,cy+(float)Math.sin(a)*r,p);}
            if(i==3){p.setStyle(Paint.Style.FILL);p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));c.drawOval(x-r*.2f,y,x+r*1.05f,y+r*.75f,p);p.setXfermode(null);p.setColor(color);p.setStyle(Paint.Style.STROKE);c.drawArc(x-r*.2f,y,x+r*1.05f,y+r*.75f,0,360,false,p);}
        }
        p.setStyle(Paint.Style.FILL);if(layer!=-1)c.restoreToCount(layer);
    }
    static void weatherIcon(Canvas c,Paint p,int code,boolean day,float x,float y,boolean mono){
        if(code==0){icon(c,p,day?2:5,x,y,15,mono);return;}
        if(code<=2)icon(c,p,day?2:5,x-6,y-6,10,mono);
        p.setColor(mono?WHITE:0xffc3d0df);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
        c.drawRoundRect(x-15,y-2,x+16,y+10,6,6,p);c.drawArc(x-9,y-11,x+8,y+5,180,180,false,p);
        if(code>=51){for(int i=-1;i<2;i++)c.drawLine(x+i*8,y+13,x+i*8-2,y+17,p);}
        if(code>=71&&code<=77){for(int i=-1;i<2;i++)c.drawCircle(x+i*8,y+17,1.5f,p);}
        p.setStyle(Paint.Style.FILL);
    }
    static Result draw(Context context,Timetable t){
        SharedPreferences s=Weather.prefs(context);boolean h24=s.getBoolean("h24",false),arabic=s.getBoolean("arabic",false),mono=s.getBoolean("mono",false),showWeather=s.getBoolean("show_weather",true),showMoon=s.getBoolean("show_moon",true);
        boolean transparent=s.getBoolean("transparent_background",false);
        int highlight=mono?WHITE:GREEN;ZonedDateTime now=ZonedDateTime.now(t.zone);LocalDate today=now.toLocalDate();
        Bitmap b=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(transparent?Color.TRANSPARENT:Color.BLACK,PorterDuff.Mode.SRC);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setFilterBitmap(true);
        StringBuilder alt=new StringBuilder(t.mosque);
        fit(c,p,t.mosque,240,28,27,456,WHITE,true,Paint.Align.CENTER);
        fit(c,p,now.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy",Locale.US))+" · "+now.format(DateTimeFormatter.ofPattern("z",Locale.US)),240,52,20,456,WHITE,true,Paint.Align.CENTER);
        int offset=s.getInt("hijri_offset",0);
        IslamicCalendar hic=new IslamicCalendar(android.icu.util.TimeZone.getTimeZone(t.zone.getId()),ULocale.ENGLISH);
        hic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);hic.setTimeInMillis(now.plusDays(offset).toInstant().toEpochMilli());
        String[] en={"Muharram","Safar","Rabi I","Rabi II","Jumada I","Jumada II","Rajab","Sha'ban","Ramadan","Shawwal","Dhul Qi'dah","Dhul Hijjah"};
        String[] ar={"محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة","رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة"};
        int m=hic.get(IslamicCalendar.MONTH),d=hic.get(IslamicCalendar.DAY_OF_MONTH),y=hic.get(IslamicCalendar.YEAR);
        String date=d+" "+en[m]+" "+y;String adate=String.format(new Locale("ar"),"%d %s %d",d,ar[m],y);
        double f=lunar(now);int lit=(int)Math.round((1-Math.cos(f*2*Math.PI))*50);
        float hx=showWeather?123:240;
        if(showMoon)c.drawBitmap(moon(f),null,new RectF(hx-24,60,hx+24,108),p);
        fit(c,p,date,hx,showMoon?130:111,22,showWeather?232:456,mono?WHITE:GOLD,true,Paint.Align.CENTER);
        fit(c,p,adate,hx,showMoon?152:139,21,showWeather?232:456,mono?WHITE:GOLD,true,Paint.Align.CENTER);
        if(showMoon)fit(c,p,phaseName(f)+" · "+lit+"%",hx,174,18,showWeather?232:456,WHITE,true,Paint.Align.CENTER);
        alt.append(" ").append(date);
        if(showWeather){
            JSONObject o=Weather.cached(context,t);String temperature="Weather unavailable",condition="",high="",low="";
            String location=s.getString("weather_name",t.weatherName);
            if(o!=null){try{JSONObject cur=o.getJSONObject("current"),daily=o.getJSONObject("daily");int code=cur.getInt("weather_code");
                temperature=Weather.temp(cur.getDouble("temperature_2m")).replace(" / ","/");
                condition=Weather.description(code);high="H "+Weather.temp(daily.getJSONArray("temperature_2m_max").getDouble(0)).replace(" / ","/");
                low="L "+Weather.temp(daily.getJSONArray("temperature_2m_min").getDouble(0)).replace(" / ","/");
                weatherIcon(c,p,code,cur.optInt("is_day",1)==1,363,76,mono);
                if(System.currentTimeMillis()-s.getLong("weather_at",0)>90*60_000)condition+=" (cached)";
            }catch(Exception ignored){}}
            fit(c,p,temperature,363,112,30,222,WHITE,true,Paint.Align.CENTER);
            fit(c,p,location+" "+condition,363,133,18,222,WHITE,true,Paint.Align.CENTER);
            fit(c,p,high,363,153,18,222,WHITE,true,Paint.Align.CENTER);
            fit(c,p,low,363,174,18,222,WHITE,true,Paint.Align.CENTER);
            alt.append(" ").append(temperature);
        }
        line(c,p,180);
        Next a=next(t,now,false),i=next(t,now,true);
        alt.append("; Next Adhan ").append(a.label).append(" ").append(countdown(a,now))
            .append("; Next Iqama ").append(i.label).append(" ").append(countdown(i,now));
        text(c,p,"PRAYER",46,204,17,WHITE,true,Paint.Align.LEFT);
        text(c,p,"ADHAN",222,204,17,WHITE,true,Paint.Align.CENTER);
        fit(c,p,friday(today)?"IQAMA / KHUTBAH":"IQAMA",390,204,17,174,WHITE,true,Paint.Align.CENTER);
        if(!t.days.containsKey(today)){
            fit(c,p,"No timetable for today",240,302,26,454,GOLD,true,Paint.Align.CENTER);
            fit(c,p,"Open Adhan AOD to import a schedule",240,335,20,454,WHITE,true,Paint.Align.CENTER);
            return new Result(b,alt.append("; No timetable for today").toString());
        }
        int remainingAt=remainingRow(a,i,today);
        for(int row=0;row<6;row++){
            if(row==remainingAt)remaining(c,p,232+row*32,a,i,now,mono,transparent);
            float baseline=232+(row+(row>=remainingAt?1:0))*32;
            boolean activeAdhan=a.row==row&&isToday(a,today);
            boolean activeIqama=i.row==row&&isToday(i,today);
            boolean active=activeAdhan||activeIqama;
            icon(c,p,row,24,baseline-8,12,mono);
            String at=t.get(today,Timetable.ADHAN[row]);boolean estimate=false;
            if(row==1&&at.isEmpty()){LocalTime rise=t.sunrise(today);if(rise!=null){at=rise.format(DateTimeFormatter.ofPattern("HH:mm"));estimate=true;}}
            String name=prayerName(today,row,arabic),iq=iqamaDisplay(t,today,row,h24);
            int col=active?highlight:WHITE;
            fit(c,p,name,46,baseline,26,115,col,true,Paint.Align.LEFT);
            fit(c,p,fmt(at,h24)+(estimate?" *":""),222,baseline,25,130,activeAdhan?highlight:WHITE,true,Paint.Align.CENTER);
            fit(c,p,iq,390,baseline,25,174,activeIqama?highlight:WHITE,true,Paint.Align.CENTER);
            alt.append("; ").append(name).append(" ").append(fmt(at,h24)).append(" ").append(iq);
        }
        if(remainingAt==6)remaining(c,p,232+6*32,a,i,now,mono,transparent);
        return new Result(b,alt.toString());
    }
    static Result error(String message,boolean transparent){
        Bitmap b=Bitmap.createBitmap(WIDTH,140,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(transparent?Color.TRANSPARENT:Color.BLACK,PorterDuff.Mode.SRC);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        text(c,p,"Adhan AOD",240,42,26,WHITE,true,Paint.Align.CENTER);fit(c,p,message,240,76,18,450,GOLD,false,Paint.Align.CENTER);text(c,p,"Open Adhan AOD from the app drawer",240,106,16,DIM,false,Paint.Align.CENTER);return new Result(b,message);
    }
}
