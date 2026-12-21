package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stav tarifu v jednom okamžiku. Počítá se na jednom místě pro widget i aplikaci. */
final class TariffStatus {

    /** MISSING_TODAY: pro dnešek ČEZ časy nedal, ale pro některý další den ano. */
    enum Kind { NO_DATA, EXPIRED, MISSING_TODAY, LOW, HIGH }

    final Kind kind;
    /** "do 15:00", "NT od 13:00", "do půlnoci (dál chybí data)"; prázdné bez dnešních dat. */
    final String detail;
    /**
     * Kdy widget překreslit: přepnutí tarifu nebo nejbližší půlnoc, co nastane dřív.
     * Pro MISSING_TODAY nejbližší půlnoc; null pro NO_DATA a EXPIRED.
     */
    final LocalDateTime nextRedraw;
    /** Na zítřek data nejsou (konec stažených dat nebo chybějící den) – je čas je obnovit. */
    final boolean expiringSoon;
    /** LOW/HIGH: kdy se tarif přepne, nebo kdy dojdou data (viz {@link #switches}); jinak null. */
    final LocalDateTime changeAt;
    /** changeAt je přepnutí tarifu (false: konec dat, tarif se do té doby nemění). */
    final boolean switches;
    /** LOW/HIGH: celé minuty do changeAt, zaokrouhleno dolů (hodiny ukazují celé minuty); jinak 0. */
    final long minutesLeft;
    /** LOW/HIGH: changeAt je dnešní půlnoc (přelom dne). */
    final boolean changeAtMidnight;
    /** Platí varování „data docházejí“: dnešní data jsou, na zítřek ne. Bez dnešních dat je místo něj výzva k obnově. */
    final boolean expiringWarning;
    /** LOW/HIGH: úseky NT, které teprve začnou – zbytek dneška, a když žádný není, zítřek; jinak prázdné. */
    final List<Segment> upcoming;
    /** upcoming jsou úseky ze zítřka (dnes už žádný nezačne). */
    final boolean upcomingTomorrow;

    private TariffStatus(Kind kind, String detail, LocalDateTime nextRedraw, boolean expiringSoon,
                         LocalDateTime changeAt, boolean switches, long minutesLeft, boolean changeAtMidnight,
                         List<Segment> upcoming, boolean upcomingTomorrow) {
        this.kind = kind;
        this.detail = detail;
        this.nextRedraw = nextRedraw;
        this.expiringSoon = expiringSoon;
        this.changeAt = changeAt;
        this.switches = switches;
        this.minutesLeft = minutesLeft;
        this.changeAtMidnight = changeAtMidnight;
        this.expiringWarning = expiringSoon && (kind == Kind.LOW || kind == Kind.HIGH);
        this.upcoming = upcoming;
        this.upcomingTomorrow = upcomingTomorrow;
    }

    private static TariffStatus without(Kind kind, LocalDateTime nextRedraw, boolean expiringSoon) {
        return new TariffStatus(kind, "", nextRedraw, expiringSoon, null, false, 0, false,
                Collections.emptyList(), false);
    }

    static TariffStatus of(HdoSchedule s, LocalDateTime now) {
        if (s == null) return without(Kind.NO_DATA, null, false);
        LocalDate today = now.toLocalDate();
        LocalDateTime midnight = today.plusDays(1).atStartOfDay();
        if (!s.hasData(today)) {
            return s.lastDate().isAfter(today)
                    ? without(Kind.MISSING_TODAY, midnight, true)
                    : without(Kind.EXPIRED, null, true);
        }

        boolean low = s.isLow(now);
        LocalDateTime next = s.nextSwitch(now);
        String detail;
        LocalDateTime changeAt;
        if (next != null) {
            detail = (low ? "do " : "NT od ") + HdoFormat.when(now, next);
            changeAt = next;
        } else {
            LocalDateTime end = s.dataEnd(now);
            detail = (low ? "do " : "bez NT do ") + HdoFormat.when(now, end) + " (dál chybí data)";
            changeAt = end;
        }
        LocalDateTime redraw = changeAt.isBefore(midnight) ? changeAt : midnight;
        boolean expiring = !s.hasData(today.plusDays(1));

        int minute = HdoFormat.minuteOfDay(now);
        List<Segment> later = new ArrayList<>();
        for (Segment g : s.segments(today)) {
            if (g.start > minute) later.add(g);
        }
        boolean tomorrow = false;
        if (later.isEmpty()) {
            List<Segment> tomorrows = s.segments(today.plusDays(1));
            if (tomorrows != null) {
                later = tomorrows;
                tomorrow = true;
            }
        }
        long left = ChronoUnit.MINUTES.between(now.truncatedTo(ChronoUnit.MINUTES), changeAt);
        return new TariffStatus(low ? Kind.LOW : Kind.HIGH, detail, redraw, expiring, changeAt, next != null,
                left, changeAt.equals(midnight), later, tomorrow);
    }

    /** Appka má nabídnout stažení: dnešní časy chybí, nebo brzy dojdou. */
    boolean needsFreshData() {
        return !hasToday() || expiringSoon;
    }

    boolean hasToday() {
        return kind == Kind.LOW || kind == Kind.HIGH;
    }
}
