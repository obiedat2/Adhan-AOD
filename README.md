# Adhan AOD

Android home/lock-screen app widget designed for Samsung Good Lock / LockStar.
The widget includes an optional live clock. It cannot remove Samsung's system clock or keep the display awake. Hide or minimize the stock clock manually in LockStar if the host permits.

## Install a test build

Open the repository's **Actions** tab, select a successful **Build Adhan AOD APK**
run, and download the artifact. Extract the APK and install it on your phone.
Open it once, check the preview, then open Good Lock → LockStar → Always On
Display → App Widgets → Adhan AOD. Host support and refresh cadence vary; test
actual AOD display on your device. Debug APKs are for testing, not Play Store
distribution; updates from different CI signing keys may require uninstalling the old APK.

## Display and taps (v1.4)

- Open **Adhan AOD** from the app drawer, then use **Display → Transparent background** to switch between AMOLED black and clear. The host may still apply its own background.
- The widget uses large bold high-contrast type, independent inline (T-0h13m) countdowns directly before their own next Adhan or Iqama time, and no timetable or refresh footer. The much larger live clock sits above the date and city. The mosque name is hidden on the widget but remains in the settings and timetable. The moon image has no phase text; the weather condition sits beside its icon and H/L share one line. Next-day events are labeled +1d or +2d and use the next day’s actual time. On Friday the Jummah row retains the true Dhuhr Adhan and displays both scheduled khutbah times separated by a slash in the Iqama column.
- Prayer rows, countdowns, dates and moon phase do not launch the settings app on tap. Tap only the weather block to open Samsung Weather when available, or Google Weather if installed. A secure lock screen may require unlocking first.
- Weather-only hit testing uses independent image regions. With weather disabled the entire dashboard is noninteractive.

## Use for any mosque
The actual bundled template is [IACC-Prayer-Timetable.xlsx](app/src/main/assets/IACC-Prayer-Timetable.xlsx).
It is separate from the code and the app opens it directly. Export it from the app or download this file and edit in Excel:
- **Schedule:** one row per Gregorian date. The header and column order must remain unchanged; use native Excel dates/times or ISO dates and 24-hour HH:mm text. Source notes are optional. Blank sunrise is calculated approximately from mosque coordinates; unknown Iqama is blank, not guessed.
- **Mosque:** edit the mosque name, IANA time zone, coordinates, and default weather label. Keep the sheet order (Schedule first, Mosque second). Use the mosque's local time including DST.
- Save as .xlsx, then open the app and choose **Import Excel timetable**. The app checks dates, required Adhan entries, duplicates and time-zone/coordinate values before replacing the prior schedule. Export or restore IACC from the same menu.
- The included 2026 schedule is derived from the IACC annual timetable. The 2027 schedule was extracted from the prior IACC calendar and is provisional pending official confirmation. The 2027 calendar lacked sunrise and Friday khutbah times; sunrise is computed when blank, and Friday 13:00/14:15 is carried over from 2026. Verify with https://planomasjid.org/ before relying on them.
- Weather requires internet; Open-Meteo receives approximate coordinates. Weather cached when unavailable; no API key needed. Device location is optional and requested only in the settings foreground. Weather is independent of the prayer location.

The Hijri date uses Android Umm al-Qura with a ±2 day adjustment. Moon phase and
illumination use a mean synodic-month approximation and a generated moon image.
The widget supports AMOLED black or a transparent background and muted prayer/weather icons;
An optional built-in TextClock follows the device clock and the 12/24-hour setting. Optional pixel shifting moves the entire widget through 25 small offsets on minute-targeted, non-waking refresh requests. Samsung controls AOD brightness and host refresh; Android can defer these requests, especially in Doze. Countdown and pixel shifting are best effort, not guaranteed every minute. Pixel shifting reduces but does not eliminate OLED burn-in risk. Timetable source information remains in the app and this README.

## Build
GitHub Actions installs Android SDK 35 and Gradle 8.10.2, then builds and verifies
the debug APK. For a local build with those tools, run `gradle :app:assembleDebug`.
