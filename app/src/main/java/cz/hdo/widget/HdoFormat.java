package cz.hdo.widget;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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

    /** Délka v hodinách: 600 → "10 h", 630 → "10,5 h", 615 → "10,25 h". */
    static String hours(int minutes) {
        String n = new BigDecimal(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString().replace('.', ',');
        return n + " h";
    }

    /** Upozornění na docházející data: "⚠ Data jen do 18. 12. – " + výzva (widget: "klepněte a obnovte"). */
    static String dataOnlyUntil(LocalDate last, String action) {
        return "⚠ Data jen do " + dayMonth(last) + " – " + action;
    }

    /** "⚠ Data jen do 21. 12." bez výzvy, datum se nezalomí (Ciferník; výzvu říká klepnutí na kartu). */
    static String dataOnlyUntil(LocalDate last) {
        return "⚠ Data jen do " + unbreakableDate(last);
    }

    /** "18. 12." */
    static String dayMonth(LocalDate d) {
        return d.getDayOfMonth() + ". " + d.getMonthValue() + ".";
    }

    /** "16.\u00A012." – datum se nezalomí mezi dnem a měsícem. */
    static String unbreakableDate(LocalDate d) {
        return dayMonth(d).replace(". ", ".\u00A0");
    }

    /** Zbývající čas: 45 → "45 min", 135 → "2 h 15 min", 180 → "3 h". */
    static String remaining(long minutes) {
        long h = minutes / 60, r = minutes % 60;
        if (h == 0) return r + " min";
        return r == 0 ? h + " h" : h + " h " + r + " min";
    }

    /** Úsek "13:00–15:00" se nezalomí uprostřed. */
    static String unbreakableLabel(Segment g) {
        return unbreakableRanges(g.label());
    }

    /** "13:00–15:00" se nezalomí uprostřed: řádek se láme jen mezi úseky. */
    static String unbreakableRanges(String ranges) {
        return ranges.replace("–", "\u2060–\u2060");
    }

    static String weekdayLong(LocalDate d) {
        return WEEKDAY_LONG[d.getDayOfWeek().getValue() - 1];
    }

    /** Kdy nastane okamžik t z pohledu now: "15:00", "zítra 06:00", "so 06:00" („půlnoci“ říká TariffStatus). */
    static String when(LocalDateTime now, LocalDateTime t) {
        int minute = minuteOfDay(t);
        LocalDate today = now.toLocalDate();
        if (t.toLocalDate().equals(today)) return time(minute);
        if (t.toLocalDate().equals(today.plusDays(1))) return "zítra " + time(minute);
        return WEEKDAY_SHORT[t.getDayOfWeek().getValue() - 1] + " " + time(minute);
    }

    /**
     * Nejvýš max úseků oddělených separator, zbytek jako „+5 další“:
     * "11:30–12:30, 14:00–14:35, +5 další". Úsek ani „+5 další“ se nezalomí uprostřed.
     */
    static String periods(List<Segment> segments, int max, String separator) {
        StringBuilder b = new StringBuilder();
        int shown = Math.min(max, segments.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) b.append(separator);
            b.append(unbreakableLabel(segments.get(i)));
        }
        if (segments.size() > shown) b.append(separator).append('+').append(segments.size() - shown).append("\u00A0další"); // „+5 další“ se nezalomí
        return b.toString();
    }
}
