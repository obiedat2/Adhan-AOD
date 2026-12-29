package org.adhanaod;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;

public class MainActivity extends Activity {
    private LinearLayout root;
    private ImageView preview;
    private TextClock previewClock;
    private TextView status;
    private EditText lat,lon,weatherName,offset;
    private android.content.SharedPreferences p;
    private static final int IMPORT=101,EXPORT=102,LOC=103;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String text,int size){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(0xffdddddd);return v;
    }
    private void heading(String s){TextView v=label(s,20);v.setPadding(0,dp(20),0,dp(6));root.addView(v);}
    private void note(String s){TextView v=label(s,14);v.setPadding(0,dp(4),0,dp(8));root.addView(v);}
    private Button button(String text,Runnable r){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->r.run());root.addView(b);return b;}
    private EditText field(String hint,String value){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setSingleLine(true);root.addView(e);return e;}
    private void check(String text,String key,boolean initial){
        Switch sw=new Switch(this);sw.setText(text);sw.setChecked(p.getBoolean(key,initial));root.addView(sw);sw.setOnCheckedChangeListener((b,on)->{p.edit().putBoolean(key,on).apply();refresh(false);});
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);p=Weather.prefs(this);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(Color.BLACK);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(28),dp(20),dp(28));sc.addView(root);setContentView(sc);
        if(Build.VERSION.SDK_INT>=35)sc.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets ins=insets.getInsets(WindowInsets.Type.systemBars());root.setPadding(dp(20),ins.top+dp(14),dp(20),ins.bottom+dp(18));return insets;});
        TextView title=label("Adhan AOD",30);title.setTypeface(null,1);root.addView(title);note("Native Android widget for Samsung LockStar. Preview uses the saved timetable and settings.");
        previewClock=new TextClock(this);previewClock.setTextColor(Color.WHITE);previewClock.setTextSize(96);previewClock.setMaxLines(1);previewClock.setAutoSizeTextTypeUniformWithConfiguration(20,128,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        previewClock.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);previewClock.setGravity(Gravity.CENTER);
        previewClock.setShadowLayer(2,0,1,Color.BLACK);root.addView(previewClock,new LinearLayout.LayoutParams(-1,dp(124)));
        preview=new ImageView(this);preview.setAdjustViewBounds(true);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(preview,new LinearLayout.LayoutParams(-1,dp(300)));
        status=label("",14);root.addView(status);
        button("Refresh now",()->refresh(true));
        heading("Mosque timetable");
        note("Import an Excel workbook with Schedule and Mosque tabs. The file includes daily local prayer times, time zone, coordinates and Friday services. Friday uses the actual Dhuhr Adhan and the two scheduled Jummah khutbah times. An asterisk marks calculated sunrise. The bundled 2027 schedule remains provisional; verify it with IACC.");
        button("Import Excel timetable",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,IMPORT);
        });
        button("Export current Excel timetable",()->{
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"Mosque-Prayer-Timetable.xlsx");startActivityForResult(i,EXPORT);
        });
        button("Restore bundled IACC timetable",()->new android.app.AlertDialog.Builder(this).setMessage("Replace the imported timetable with the bundled IACC schedule?").setNegativeButton("Cancel",null).setPositiveButton("Restore",(a,v)->{
            new File(getFilesDir(),"mosque.xlsx").delete();p.edit().remove("weather_lat").remove("weather_lon").remove("weather_name").apply();loadWeatherFields();refresh(true);
        }).show());
        heading("Display");
        check("Transparent background","transparent_background",false);
        note("When enabled, the widget background is clear. Open Adhan AOD directly to change settings; only the weather area is tappable on the widget.");
        check("Show built-in clock","show_clock",true);
        check("Burn-in protection (pixel shifting)","pixel_shift",true);
        note("The widget shifts a few pixels on minute refresh requests, without waking the phone. Samsung may delay updates in AOD or Doze. This reduces, but cannot prevent, burn-in.");
        check("24-hour time","h24",false);check("Arabic prayer names","arabic",false);check("Monochrome icons","mono",false);check("Show moon image","show_moon",true);check("Show weather","show_weather",true);
        note("Hijri date uses Umm al-Qura and may differ from local sighting. Adjust by up to two days.");
        offset=field("Hijri offset",String.valueOf(p.getInt("hijri_offset",0)));offset.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        button("Save Hijri offset",()->{try{int n=Integer.parseInt(offset.getText().toString());if(n< -2||n>2)throw new Exception();p.edit().putInt("hijri_offset",n).apply();refresh(false);}catch(Exception e){toast("Enter a value from -2 to 2.");}});
        heading("Weather");
        note("Tap the weather section on the widget to open Samsung Weather (if installed). Weather defaults to the mosque coordinates. Optionally use device location (foreground only) or enter a different location. Coordinates are rounded and sent to Open-Meteo.");
        weatherName=field("Location label","");lat=field("Latitude","");lon=field("Longitude","");
        lat.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);lon.setInputType(lat.getInputType());loadWeatherFields();
        button("Use my current location",()->locate());
        button("Save weather location",()->{
            try{double a=Double.parseDouble(lat.getText().toString()),o=Double.parseDouble(lon.getText().toString());if(!Double.isFinite(a)||!Double.isFinite(o)||Math.abs(a)>90||Math.abs(o)>180)throw new Exception();
                p.edit().putString("weather_lat",String.format(Locale.US,"%.3f",a)).putString("weather_lon",String.format(Locale.US,"%.3f",o)).putString("weather_name",weatherName.getText().toString().trim()).apply();refresh(true);
            }catch(Exception e){toast("Enter valid latitude and longitude.");}
        });
        button("Use mosque weather location",()->{p.edit().remove("weather_lat").remove("weather_lon").remove("weather_name").apply();loadWeatherFields();refresh(true);});
        heading("Add to Always On Display");note("Good Lock → LockStar → Always On Display → App Widgets → Adhan AOD. Resize to fit the built-in clock. Hide the Samsung clock in LockStar if your version offers that option; otherwise minimize it or disable the widget clock. Samsung may pause or delay updates while the screen is off.");
        refresh(false);
    }
    private void loadWeatherFields(){
        if(lat==null)return;
        try{Timetable t=Timetable.load(this);weatherName.setText(p.getString("weather_name",t.weatherName));lat.setText(p.getString("weather_lat",""+t.lat));lon.setText(p.getString("weather_lon",""+t.lon));}catch(Exception ignored){}
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void locate(){
        if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION},LOC);return;}
        LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);Location best=null;
        try{for(String provider:lm.getProviders(true)){Location l=lm.getLastKnownLocation(provider);if(l!=null&&(best==null||l.getTime()>best.getTime()))best=l;}}catch(Exception ignored){}
        if(best!=null&&System.currentTimeMillis()-best.getTime()<3600_000){setLocation(best);return;}
        if(Build.VERSION.SDK_INT>=30){try{String provider=lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)?LocationManager.NETWORK_PROVIDER:LocationManager.GPS_PROVIDER;lm.getCurrentLocation(provider,null,getMainExecutor(),l->{if(l!=null)setLocation(l);else toast("Location unavailable. Enter coordinates instead.");});return;}catch(Exception ignored){}}
        toast("Location unavailable. Enter coordinates instead.");
    }
    private void setLocation(Location l){lat.setText(String.format(Locale.US,"%.3f",l.getLatitude()));lon.setText(String.format(Locale.US,"%.3f",l.getLongitude()));weatherName.setText("My location");toast("Tap Save weather location to apply.");}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==LOC&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)locate();}
    @Override protected void onActivityResult(int r,int result,Intent data){
        super.onActivityResult(r,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(r==IMPORT){
            try(InputStream in=getContentResolver().openInputStream(data.getData())){
                if(in==null)throw new IOException("Cannot read file");
                byte[] bytes=Timetable.limited(in,8_000_000);Timetable t=Timetable.parse(new ByteArrayInputStream(bytes));
                android.util.AtomicFile f=new android.util.AtomicFile(new File(getFilesDir(),"mosque.xlsx"));
                FileOutputStream out=f.startWrite();try{out.write(bytes);f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
                p.edit().remove("weather_lat").remove("weather_lon").remove("weather_name").apply();loadWeatherFields();toast("Imported "+t.days.size()+" dates for "+t.mosque);refresh(true);
            }catch(Exception e){toast("Import rejected: "+e.getMessage());}
        }else if(r==EXPORT){
            File f=new File(getFilesDir(),"mosque.xlsx");
            try(InputStream in=f.exists()?new FileInputStream(f):getAssets().open("IACC-Prayer-Timetable.xlsx");OutputStream out=getContentResolver().openOutputStream(data.getData())){
                if(out==null)throw new IOException("Unable to save");out.write(Timetable.limited(in,8_000_000));toast("Excel timetable exported.");
            }catch(Exception e){toast("Export failed: "+e.getMessage());}
        }
    }
    private int generation=0;
    private void refresh(boolean force){
        final int g=++generation;
        boolean h24=p.getBoolean("h24",false);
        previewClock.setFormat12Hour(PrayerWidget.clockPattern(h24));previewClock.setFormat24Hour(PrayerWidget.clockPattern(h24));
        previewClock.setVisibility(p.getBoolean("show_clock",true)?View.VISIBLE:View.GONE);
        previewClock.setBackgroundColor(p.getBoolean("transparent_background",false)?0xff25292f:Color.BLACK);
        new Thread(()->{
            try{
                Timetable t=Timetable.load(this);
                Dashboard.Result d=Dashboard.draw(this,t);
                runOnUiThread(()->{if(g==generation){preview.setBackgroundColor(p.getBoolean("transparent_background",false)?0xff25292f:Color.BLACK);preview.setImageBitmap(d.bitmap);status.setText(t.mosque+": "+t.days.firstKey()+" to "+t.days.lastKey());}});
                if(p.getBoolean("show_weather",true))Weather.update(this,t,force);
                Dashboard.Result next=Dashboard.draw(this,t);
                runOnUiThread(()->{if(g==generation)preview.setImageBitmap(next.bitmap);});
                PrayerWidget.render(this,t);PrayerWidget.schedule(this,t);
            }catch(Exception e){runOnUiThread(()->{if(g==generation)status.setText("Timetable error: "+e.getMessage());});}
        },"preview-update").start();
    }
}
