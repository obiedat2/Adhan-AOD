package org.adhanaod;
import android.content.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class Weather {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("settings",Context.MODE_PRIVATE);}
    static String key(Context c,Timetable t){
        SharedPreferences p=prefs(c);return p.getString("weather_lat",""+t.lat)+","+p.getString("weather_lon",""+t.lon);
    }
    static JSONObject cached(Context c,Timetable t){
        SharedPreferences p=prefs(c);
        if(!key(c,t).equals(p.getString("cache_key","")))return null;
        try{return new JSONObject(p.getString("weather_json",""));}catch(Exception e){return null;}
    }
    static synchronized boolean update(Context c,Timetable t,boolean force){
        SharedPreferences p=prefs(c);String key=key(c,t);
        if(!force&&key.equals(p.getString("cache_key",""))&&System.currentTimeMillis()-p.getLong("weather_at",0)<30*60_000)return false;
        long now=System.currentTimeMillis();
        if(!force&&key.equals(p.getString("weather_attempt_key",""))&&now-p.getLong("weather_attempt_at",0)<15*60_000)return false;
        p.edit().putString("weather_attempt_key",key).putLong("weather_attempt_at",now).apply();
        HttpURLConnection con=null;
        try{
            String[] k=key.split(",");
            double lat=Double.parseDouble(k[0]),lon=Double.parseDouble(k[1]);
            if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)return false;
            String q=String.format(Locale.US,"https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",lat,lon);
            con=(HttpURLConnection)new URL(q).openConnection();con.setConnectTimeout(4000);con.setReadTimeout(4000);
            if(con.getResponseCode()!=200)return false;
            String json=new String(Timetable.limited(con.getInputStream(),100_000),StandardCharsets.UTF_8);
            JSONObject o=new JSONObject(json);o.getJSONObject("current").getDouble("temperature_2m");o.getJSONObject("daily");
            p.edit().putString("weather_json",json).putString("cache_key",key).putLong("weather_at",System.currentTimeMillis()).apply();
            return true;
        }catch(Exception ignored){return false;}finally{if(con!=null)con.disconnect();}
    }
    static String temp(double c){return Math.round(c*1.8+32)+"°F / "+Math.round(c)+"°C";}
    static String description(int code){
        if(code==0)return "Clear";if(code<=2)return "Partly cloudy";if(code==3)return "Cloudy";
        if(code<=48)return "Fog";if(code<=57)return "Drizzle";if(code<=67)return "Rain";if(code<=77)return "Snow";
        if(code<=82)return "Showers";if(code<=86)return "Snow showers";return "Thunderstorm";
    }
}
