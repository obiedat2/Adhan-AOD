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
    static final int WIDTH=480,HEIGHT=462;
    // Shared cut boundaries for a dedicated weather-only RemoteViews touch region.
    static final int HEADER_HEIGHT=48,WEATHER_BOTTOM=163,WEATHER_LEFT=246;
    static final int WHITE=0xffdedede,DIM=0xff8f9396,GREEN=0xff82d7ad,GOLD=0xffdec58d;
    static class Result{Bitmap bitmap;String alt;Result(Bitmap b,String a){bitmap=b;alt=a;}}
    static class Next {String label="—";int row=-1;ZonedDateTime at=null;}
    static Next next(Timetable t,ZonedDateTime now,boolean iqama){
        Next n=new Next();LocalDate today=now.toLocalDate();
        for(int day=0;day<3;day++){
            LocalDate d=today.plusDays(day);
            for(int i=0;i<6;i++){
                if(i==1)continue;
                ZonedDateTime at=t.event(d,iqama?Timetable.IQAMA[i]:Timetable.ADHAN[i]);
                if(at!=null&&at.isAfter(now)&&(n.at==null||at.isBefore(n.at))){n.at=at;n.row=i;n.label=Timetable.NAMES[i];}
            }
            if(iqama&&d.getDayOfWeek()==DayOfWeek.FRIDAY)for(int col=12;col<=13;col++){
                ZonedDateTime at=t.event(d,col);if(at!=null&&at.isAfter(now)&&(n.at==null||at.isBefore(n.at))){n.at=at;n.row=2;n.label="Jummah "+(col-11)+" (khutbah)";}
            }
        }
        return n;
    }
    static String countdown(Next n,ZonedDateTime now){
        if(n.at==null)return "—";long m=Math.max(0,(Duration.between(now,n.at).getSeconds()+59)/60);
        return String.format(Locale.US,"%dh %02dm",m/60,m%60);
    }
    static String fmt(String s,boolean h24){
        if(s==null||s.isEmpty())return "—";
        return LocalTime.parse(s).format(DateTimeFormatter.ofPattern(h24?"HH:mm":"h:mm a",Locale.US));
    }
    static void text(Canvas c,Paint p,String s,float x,float y,float size,int color,boolean bold,Paint.Align align){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        p.setTextSize(size);p.setTextAlign(align);c.drawText(s,x,y,p);
    }
    static void fit(Canvas c,Paint p,String s,float x,float y,float size,float max,int color,boolean bold,Paint.Align align){
        p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);
        float w=p.measureText(s);if(w>max)size*=max/w;text(c,p,s,x,y,size,color,bold,align);
    }
    static void line(Canvas c,Paint p,float y){p.setColor(0xff242729);p.setStrokeWidth(1);c.drawLine(16,y,464,y,p);}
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
        int[] colors={0xff94a7db,0xffe4a676,0xffdec16f,0xffe2b269,0xffe0906d,0xffb0a9df};
        int color=mono?WHITE:colors[Math.min(i,5)];
        int layer=i==3?c.saveLayer(x-r*2,y-r*2,x+r*2,y+r*2,null):-1;
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);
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
        fit(c,p,t.mosque,240,23,19,445,WHITE,true,Paint.Align.CENTER);
        text(c,p,now.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy",Locale.US))+"  •  "+now.format(DateTimeFormatter.ofPattern("z",Locale.US)),240,43,14,DIM,false,Paint.Align.CENTER);
        int offset=s.getInt("hijri_offset",0);
        IslamicCalendar hic=new IslamicCalendar(android.icu.util.TimeZone.getTimeZone(t.zone.getId()),ULocale.ENGLISH);
        hic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);hic.setTimeInMillis(now.plusDays(offset).toInstant().toEpochMilli());
        String[] en={"Muharram","Safar","Rabi I","Rabi II","Jumada I","Jumada II","Rajab","Sha'ban","Ramadan","Shawwal","Dhul Qi'dah","Dhul Hijjah"};
        String[] ar={"محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة","رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة"};
        int m=hic.get(IslamicCalendar.MONTH),d=hic.get(IslamicCalendar.DAY_OF_MONTH),y=hic.get(IslamicCalendar.YEAR);
        String date=d+" "+en[m]+" "+y;String adate=String.format(new Locale("ar"),"%d %s %d",d,ar[m],y);
        double f=lunar(now);int lit=(int)Math.round((1-Math.cos(f*2*Math.PI))*50);
        float hx=showWeather?77:240;
        if(showMoon)c.drawBitmap(moon(f),null,new RectF(hx-26,52,hx+26,104),p);
        float dx=showWeather?136:240;fit(c,p,date,dx,showMoon?118:84,16,showWeather?216:450,mono?WHITE:GOLD,true,Paint.Align.CENTER);
        fit(c,p,adate,dx,showMoon?137:106,15,showWeather?216:450,mono?WHITE:GOLD,false,Paint.Align.CENTER);
        if(showMoon)fit(c,p,phaseName(f)+" · "+lit+"%",dx,154,12,showWeather?216:450,DIM,false,Paint.Align.CENTER);
        alt.append(" ").append(date);
        if(showWeather){
            JSONObject o=Weather.cached(context,t);String temperature="Weather unavailable",condition="",high="",low="";
            String location=s.getString("weather_name",t.weatherName);
            if(o!=null){try{JSONObject cur=o.getJSONObject("current"),daily=o.getJSONObject("daily");int code=cur.getInt("weather_code");
                temperature=Weather.temp(cur.getDouble("temperature_2m"));condition=Weather.description(code);high="H "+Weather.temp(daily.getJSONArray("temperature_2m_max").getDouble(0));low="L "+Weather.temp(daily.getJSONArray("temperature_2m_min").getDouble(0));
                weatherIcon(c,p,code,cur.optInt("is_day",1)==1,351,68,mono);
                if(System.currentTimeMillis()-s.getLong("weather_at",0)>90*60_000)condition+=" (cached)";
            }catch(Exception ignored){}}
            fit(c,p,temperature,356,102,24,218,WHITE,true,Paint.Align.CENTER);
            fit(c,p,location+" "+condition,356,119,12,216,DIM,false,Paint.Align.CENTER);
            fit(c,p,high,356,137,13,216,DIM,false,Paint.Align.CENTER);fit(c,p,low,356,154,13,216,DIM,false,Paint.Align.CENTER);
            alt.append(" ").append(temperature);
        }
        line(c,p,163);
        Next a=next(t,now,false),i=next(t,now,true);
        fit(c,p,"Next Adhan: "+a.label+"  "+countdown(a,now),240,185,19,448,highlight,true,Paint.Align.CENTER);
        fit(c,p,"Next Iqama: "+i.label+"  "+countdown(i,now),240,204,14,448,WHITE,false,Paint.Align.CENTER);
        text(c,p,"PRAYER",44,229,12,DIM,true,Paint.Align.LEFT);
        text(c,p,"ADHAN",278,229,12,DIM,true,Paint.Align.CENTER);
        text(c,p,"IQAMA",397,229,12,DIM,true,Paint.Align.CENTER);
        for(int row=0;row<6;row++){
            float baseline=252+row*27;
            boolean active=a.row==row&&a.at!=null&&a.at.toLocalDate().equals(today);
            if(active&&!transparent){p.setColor(0xff11231b);c.drawRoundRect(12,baseline-20,468,baseline+5,5,5,p);}
            icon(c,p,row,30,baseline-7,10,mono);
            String at=t.get(today,Timetable.ADHAN[row]),iq=t.get(today,Timetable.IQAMA[row]);boolean estimate=false;
            if(row==1&&at.isEmpty()&&t.days.containsKey(today)){LocalTime rise=t.sunrise(today);if(rise!=null){at=rise.format(DateTimeFormatter.ofPattern("HH:mm"));estimate=true;}}
            String name=arabic?Timetable.AR[row]:Timetable.NAMES[row];
            int col=active?highlight:WHITE;fit(c,p,name,48,baseline,18,160,col,active,Paint.Align.LEFT);
            fit(c,p,fmt(at,h24)+(estimate?" *":""),278,baseline,17,108,col,active,Paint.Align.CENTER);
            fit(c,p,fmt(iq,h24),397,baseline,17,108,col,active,Paint.Align.CENTER);
            alt.append("; ").append(name).append(" ").append(fmt(at,h24)).append(" ").append(fmt(iq,h24));
        }
        LocalDate friday=today.with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
        String j1=t.get(friday,12),j2=t.get(friday,13);line(c,p,397);
        fit(c,p,"Jummah khutbah: "+fmt(j1,h24)+"  |  "+fmt(j2,h24),240,417,15,448,mono?WHITE:GOLD,true,Paint.Align.CENTER);
        String src=t.get(today,14);String footer=t.days.containsKey(today)?(src.contains("provisional")?"Provisional 2027 · * estimated sunrise · verify Jummah":src.trim().isEmpty()?"Imported timetable":src):"No timetable for this date — import updated workbook";
        fit(c,p,footer,240,440,11,450,DIM,false,Paint.Align.CENTER);
        text(c,p,"Updated "+now.format(DateTimeFormatter.ofPattern(h24?"HH:mm":"h:mm a",Locale.US)),240,455,10,DIM,false,Paint.Align.CENTER);
        return new Result(b,alt.toString());
    }
    static Result error(String message,boolean transparent){
        Bitmap b=Bitmap.createBitmap(WIDTH,140,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(transparent?Color.TRANSPARENT:Color.BLACK,PorterDuff.Mode.SRC);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        text(c,p,"Adhan AOD",240,42,26,WHITE,true,Paint.Align.CENTER);fit(c,p,message,240,76,18,450,GOLD,false,Paint.Align.CENTER);text(c,p,"Open Adhan AOD from the app drawer",240,106,16,DIM,false,Paint.Align.CENTER);return new Result(b,message);
    }
}
