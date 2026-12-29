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
    @Test public void remainingRowBeforeDhuhrWithAlignedCountdowns(){
        Timetable t=timetable();ZonedDateTime now=at(t,THURSDAY,12,19);
        Dashboard.Next a=Dashboard.next(t,now,false),i=Dashboard.next(t,now,true);
        assertEquals(2,Dashboard.remainingRow(a,i,now.toLocalDate()));
        assertEquals("0h13m",Dashboard.remainingText(a,i,now));
        assertEquals("0h31m",Dashboard.remainingText(i,a,now));
    }
    @Test public void differentPrayerTargetsHaveTheirOwnCountdownLabels(){
        Timetable t=timetable();ZonedDateTime now=at(t,THURSDAY,12,40);
        Dashboard.Next a=Dashboard.next(t,now,false),i=Dashboard.next(t,now,true);
        assertEquals(2,Dashboard.remainingRow(a,i,now.toLocalDate()));
        assertEquals("Asr 2h33m",Dashboard.remainingText(a,i,now));
        assertEquals("Dhuhr 0h10m",Dashboard.remainingText(i,a,now));
    }
    @Test public void tomorrowCountdownAppearsBeforeFirstRow(){
        Timetable t=timetable();ZonedDateTime now=at(t,THURSDAY,21,0);
        Dashboard.Next a=Dashboard.next(t,now,false),i=Dashboard.next(t,now,true);
        assertEquals(0,Dashboard.remainingRow(a,i,now.toLocalDate()));
        assertEquals("Fajr 9h17m +1d",Dashboard.remainingText(a,i,now));
        assertEquals("Fajr 9h30m +1d",Dashboard.remainingText(i,a,now));
    }
    @Test public void fridayCountdownIdentifiesSecondKhutbah(){
        Timetable t=timetable();ZonedDateTime now=at(t,FRIDAY,13,1);
        Dashboard.Next a=Dashboard.next(t,now,false),i=Dashboard.next(t,now,true);
        assertEquals(2,Dashboard.remainingRow(a,i,now.toLocalDate()));
        assertEquals("J2 1h14m",Dashboard.remainingText(i,a,now));
    }
    @Test public void shiftUses25UniquePositionsAndPreservesSize(){
        java.util.Set<String> seen=new java.util.HashSet<>();
        for(int m=0;m<25;m++){
            int[] p=PrayerWidget.pixelPadding(m,10,true);
            assertEquals(20,p[0]+p[2]);assertEquals(20,p[1]+p[3]);
            for(int v:p)assertTrue(v>=0&&v<=20);
            assertTrue(seen.add(java.util.Arrays.toString(p)));
        }
        assertArrayEquals(PrayerWidget.pixelPadding(0,10,true),PrayerWidget.pixelPadding(25,10,true));
        assertArrayEquals(new int[]{0,0,0,0},PrayerWidget.pixelPadding(0,10,false));
    }
}
