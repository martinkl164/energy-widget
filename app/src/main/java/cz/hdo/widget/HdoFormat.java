package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

/** České formátování časů a dat pro widget i aplikaci. Nezávislé na jazyku zařízení. */
final class HdoFormat {

    static final String[] WEEKDAY_SHORT = {"po", "út", "st", "čt", "pá", "so", "ne"};
    static final String[] WEEKDAY_LONG = {"pondělí", "úterý", "středa", "čtvrtek", "pátek", "sobota", "neděle"};
    static final String[] MONTH_ABBR = {"led", "úno", "bře", "dub", "kvě", "čvn", "čvc", "srp", "zář", "říj", "lis", "pro"};

    private HdoFormat() {}

    static int minuteOfDay(LocalDateTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    /** "06:00"; 1440 → "24:00". Vždy ASCII číslice. */
    static String time(int minuteOfDay) {
        return String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    /** "18. 12." */
    static String dayMonth(LocalDate d) {
        return d.getDayOfMonth() + ". " + d.getMonthValue() + ".";
    }

    static String weekdayLong(LocalDate d) {
        return WEEKDAY_LONG[d.getDayOfWeek().getValue() - 1];
    }

    /** Kdy nastane okamžik t z pohledu now: "15:00", "půlnoci", "zítra 06:00", "so 06:00". */
    static String when(LocalDateTime now, LocalDateTime t) {
        int minute = minuteOfDay(t);
        LocalDate today = now.toLocalDate();
        if (t.toLocalDate().equals(today)) return time(minute);
        if (t.toLocalDate().equals(today.plusDays(1))) {
            return minute == 0 ? "půlnoci" : "zítra " + time(minute);
        }
        return WEEKDAY_SHORT[t.getDayOfWeek().getValue() - 1] + " " + time(minute);
    }
}
