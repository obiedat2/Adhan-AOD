package org.adhanaod;

import android.content.Context;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;

final class Timetable {
    final TreeMap<LocalDate,String[]> days=new TreeMap<>();
    String mosque="IACC Plano", weatherName="Plano";
    ZoneId zone=ZoneId.of("America/Chicago");
    double lat=33.05, lon=-96.75;
    static final String[] HEADER={"date","fajr","fajr_iqama","sunrise","dhuhr","dhuhr_iqama","asr","asr_iqama","maghrib","maghrib_iqama","isha","isha_iqama","jummah1","jummah2","source"};
    static final int[] ADHAN={1,3,4,6,8,10}, IQAMA={2,-1,5,7,9,11};
    static final String[] NAMES={"Fajr","Shuruq","Dhuhr","Asr","Maghrib","Isha"};
    static final String[] AR={"الفجر","الشروق","الظهر","العصر","المغرب","العشاء"};

    static Timetable load(Context c) throws Exception {
        File f=new File(c.getFilesDir(),"mosque.xlsx");
        try(InputStream in=f.exists()?new FileInputStream(f):c.getAssets().open("IACC-Prayer-Timetable.xlsx")){return parse(in);}
    }
    static byte[] limited(InputStream in,int max) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Workbook is too large");out.write(b,0,n);}
        return out.toByteArray();
    }
    private static Document xml(byte[] b)throws Exception{
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        String raw=new String(b,java.nio.charset.StandardCharsets.UTF_8);
        if(raw.indexOf(0)>=0||raw.contains("<!DOCTYPE")||raw.contains("<!ENTITY"))throw new IOException("Unsupported XML declaration");
        DocumentBuilder builder=f.newDocumentBuilder();
        builder.setEntityResolver((a,z)->{throw new org.xml.sax.SAXException("External entities disabled");});
        return builder.parse(new ByteArrayInputStream(b));
    }
    private static String contents(Element e,String tag){
        NodeList n=e.getElementsByTagNameNS("*",tag);StringBuilder s=new StringBuilder();
        for(int i=0;i<n.getLength();i++)s.append(n.item(i).getTextContent());
        return s.toString();
    }
    private static List<String[]> sheet(byte[] data,List<String> shared,int columns)throws Exception{
        List<String[]> out=new ArrayList<>();
        NodeList rows=xml(data).getElementsByTagNameNS("*","row");
        if(rows.getLength()>5000)throw new IOException("Too many rows");
        for(int i=0;i<rows.getLength();i++){
            String[] line=new String[columns];Arrays.fill(line,"");
            NodeList cells=((Element)rows.item(i)).getElementsByTagNameNS("*","c");
            for(int j=0;j<cells.getLength();j++){
                Element cell=(Element)cells.item(j);String ref=cell.getAttribute("r");int k=0,pos=0;
                while(pos<ref.length()&&Character.isLetter(ref.charAt(pos))){k=k*26+Character.toUpperCase(ref.charAt(pos++))-'A'+1;}
                k--;if(k<0||k>=columns)continue;
                String t=cell.getAttribute("t"),v=contents(cell,"v");
                if("s".equals(t)&&!v.isEmpty())v=shared.get(Integer.parseInt(v));
                else if("inlineStr".equals(t))v=contents(cell,"t");
                line[k]=v.trim();
            }
            out.add(line);
        }
        return out;
    }
    static Timetable parse(InputStream input)throws Exception {
        Map<String,byte[]> parts=new HashMap<>();
        try(ZipInputStream z=new ZipInputStream(input)){
            ZipEntry e;int total=0,count=0;
            while((e=z.getNextEntry())!=null){
                if(++count>200)throw new IOException("Too many workbook parts");
                String n=e.getName();
                if(n.matches("xl/worksheets/sheet[12]\\.xml")||n.equals("xl/sharedStrings.xml")||n.equals("xl/workbook.xml")){
                    byte[] b=limited(z,6_000_000);total+=b.length;if(total>12_000_000)throw new IOException("Workbook too large");
                    parts.put(n,b);
                }
            }
        }
        if(!parts.containsKey("xl/worksheets/sheet1.xml")||!parts.containsKey("xl/worksheets/sheet2.xml"))throw new IOException("Keep Schedule as first sheet and Mosque as second");
        List<String> shared=new ArrayList<>();
        if(parts.containsKey("xl/sharedStrings.xml")){
            NodeList ss=xml(parts.get("xl/sharedStrings.xml")).getElementsByTagNameNS("*","si");
            for(int i=0;i<ss.getLength();i++)shared.add(contents((Element)ss.item(i),"t"));
        }
        boolean date1904=false;
        if(parts.containsKey("xl/workbook.xml")){
            NodeList pr=xml(parts.get("xl/workbook.xml")).getElementsByTagNameNS("*","workbookPr");
            if(pr.getLength()>0){String a=((Element)pr.item(0)).getAttribute("date1904");date1904=a.equals("1")||a.equalsIgnoreCase("true");}
        }
        List<String[]> lines=sheet(parts.get("xl/worksheets/sheet1.xml"),shared,15);
        if(lines.isEmpty()||!Arrays.equals(lines.get(0),HEADER))throw new IOException("Schedule header changed; use the supplied Excel template.");
        Timetable t=new Timetable();
        for(int i=1;i<lines.size();i++){
            String[] row=lines.get(i);
            if(row[0].isEmpty()){if(Arrays.stream(row).allMatch(String::isEmpty))continue;throw new IOException("Missing date on row "+(i+1));}
            LocalDate d;
            try{d=LocalDate.parse(row[0]);}catch(Exception x){double serial=Double.parseDouble(row[0]);if(!Double.isFinite(serial))throw new IOException("Invalid date");d=(date1904?LocalDate.of(1904,1,1):LocalDate.of(1899,12,30)).plusDays((long)serial);}
            if(d.getYear()<2000||d.getYear()>2100)throw new IOException("Date outside 2000–2100");
            for(int k=1;k<=13;k++)row[k]=normalizeTime(row[k]);
            for(int k:new int[]{1,4,6,8,10})if(row[k].isEmpty())throw new IOException("Missing Adhan on "+d);
            if(t.days.put(d,row)!=null)throw new IOException("Duplicate date "+d);
        }
        if(t.days.isEmpty())throw new IOException("No prayer dates found");
        Map<String,String> meta=new HashMap<>();
        for(String[] r:sheet(parts.get("xl/worksheets/sheet2.xml"),shared,3))meta.put(r[0],r[1]);
        t.mosque=meta.getOrDefault("mosque",t.mosque);t.weatherName=meta.getOrDefault("weather_name",t.weatherName);
        if(t.mosque.trim().isEmpty())throw new IOException("Mosque name is required");
        t.zone=ZoneId.of(meta.getOrDefault("timezone",t.zone.getId()));
        t.lat=Double.parseDouble(meta.getOrDefault("latitude","33.05"));t.lon=Double.parseDouble(meta.getOrDefault("longitude","-96.75"));
        if(!Double.isFinite(t.lat)||!Double.isFinite(t.lon)||Math.abs(t.lat)>90||Math.abs(t.lon)>180)throw new IOException("Invalid mosque coordinates");
        return t;
    }
    static String normalizeTime(String s){
        if(s.isEmpty())return "";
        LocalTime time;
        if(s.contains(":"))time=LocalTime.parse(s.length()==4?"0"+s:s);
        else {double n=Double.parseDouble(s);if(!Double.isFinite(n)||n<0||n>=1)throw new IllegalArgumentException("Time must be HH:mm or Excel time");time=LocalTime.ofSecondOfDay(Math.min(1439,Math.round(n*1440))*60);}
        return String.format(Locale.US,"%02d:%02d",time.getHour(),time.getMinute());
    }
    String get(LocalDate d,int i){String[] r=days.get(d);return r==null||i<0?"":r[i];}
    ZonedDateTime event(LocalDate d,int col){String v=get(d,col);return v.isEmpty()?null:d.atTime(LocalTime.parse(v)).atZone(zone);}
    LocalTime sunrise(LocalDate d){
        // NOAA approximate sunrise, at standard 90.833 degree zenith.
        double n=d.getDayOfYear(), lng=lon/15,t=n+(6-lng)/24,m=0.9856*t-3.289;
        double l=(m+1.916*Math.sin(Math.toRadians(m))+0.020*Math.sin(Math.toRadians(2*m))+282.634+360)%360;
        double ra=Math.toDegrees(Math.atan(0.91764*Math.tan(Math.toRadians(l))));ra=(ra+360)%360;
        ra=(ra+Math.floor(l/90)*90-Math.floor(ra/90)*90)/15;
        double sinDec=0.39782*Math.sin(Math.toRadians(l)),cosDec=Math.cos(Math.asin(sinDec)),phi=Math.toRadians(lat);
        double cosH=(Math.cos(Math.toRadians(90.833))-sinDec*Math.sin(phi))/(cosDec*Math.cos(phi));
        if(!Double.isFinite(cosH)||Math.abs(cosH)>1)return null;
        double h=(360-Math.toDegrees(Math.acos(cosH)))/15,ut=(h+ra-0.06571*t-6.622-lng+48)%24;
        long minutes=Math.round(ut*60);
        ZonedDateTime utc=d.atStartOfDay(ZoneOffset.UTC).plusMinutes(minutes).withZoneSameInstant(zone);
        return utc.toLocalTime();
    }
}
