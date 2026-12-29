package org.adhanaod;

import org.junit.Test;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import static org.junit.Assert.*;

public class DashboardTest {
    private static final LocalDate FRIDAY=LocalDate.of(2027,1,1);
    private static final LocalDate THURSDAY=FRIDAY.minusDays(1);
    private static Timetable timetable(){
        Timetable t=new Timetable();
        for(LocalDate d:new LocalDate[]{THURSDAY,FRIDAY,FRIDAY.plusDays(1)}){
            t.days.put(d,new String[]{d.toString(),"06:17","06:30","07:27","12:32","12:50","15:13","16:15","17:33","17:40","18:45","20:00","13:00","14:15","test"});
        }
        return t;
    }
    private static ZonedDateTime at(Timetable t,LocalDate d,int h,int m){return d.atTime(h,m).atZone(t.zone);}
    @Test public void fridayRowKeepsTrueAdhanAndFormatsBothServices(){
        Timetable t=timetable();
        assertEquals("Jummah",Dashboard.prayerName(FRIDAY,2,false));
        assertEquals("الجمعة",Dashboard.prayerName(FRIDAY,2,true));
        assertEquals("12:32",t.get(FRIDAY,Timetable.ADHAN[2]));
        assertEquals("1:00/2:15 PM",Dashboard.iqamaDisplay(t,FRIDAY,2,false));
        assertEquals("13:00/14:15",Dashboard.iqamaDisplay(t,FRIDAY,2,true));
        assertEquals("11:45 AM/1:00 PM",Dashboard.jummahTimes("11:45","13:00",false));
        assertEquals("1:00 PM",Dashboard.jummahTimes("13:00","",false));
        assertEquals("—",Dashboard.jummahTimes("","",false));
    }
    @Test public void fridayCountdownUsesBothKhutbahsNotOrdinaryDhuhrIqama(){
        Timetable t=timetable();
        ZonedDateTime before=at(t,FRIDAY,12,0);
        Dashboard.Next adhan=Dashboard.next(t,before,false);
        assertEquals("Jummah",adhan.label);
        assertEquals(at(t,FRIDAY,12,32),adhan.at);
        Dashboard.Next first=Dashboard.next(t,before,true);
        assertEquals("Jummah 1",first.label);
        assertEquals(at(t,FRIDAY,13,0),first.at);
        Dashboard.Next second=Dashboard.next(t,at(t,FRIDAY,13,1),true);
        assertEquals("Jummah 2",second.label);
        assertEquals(at(t,FRIDAY,14,15),second.at);
        assertEquals("Asr",Dashboard.next(t,at(t,FRIDAY,14,16),true).label);
        assertEquals("1h00m",Dashboard.countdown(first,before));
    }
    @Test public void weekdayKeepsDhuhrAndNormalIqama(){
        Timetable t=timetable();
        assertEquals("Dhuhr",Dashboard.prayerName(THURSDAY,2,false));
        assertEquals("12:50 PM",Dashboard.iqamaDisplay(t,THURSDAY,2,false));
        assertEquals(at(t,THURSDAY,12,50),Dashboard.next(t,at(t,THURSDAY,12,40),true).at);
    }
    @Test public void missingFridayServiceIsNotInvented(){
        Timetable t=timetable();
        t.days.get(FRIDAY)[12]="";t.days.get(FRIDAY)[13]="";
        assertEquals("—",Dashboard.iqamaDisplay(t,FRIDAY,2,true));
        assertEquals("Asr",Dashboard.next(t,at(t,FRIDAY,12,0),true).label);
    }
}
