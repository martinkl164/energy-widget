package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stav tarifu v jednom okamžiku. Počítá se na jednom místě pro widget i aplikaci. */
final class TariffStatus {

    /** ČEZ HDO je jen české: zbývající čas se počítá ve skutečných minutách tohoto pásma (přechod letní/zimní čas). */
    private static final ZoneId ZONE = ZoneId.of("Europe/Prague");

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
        LocalDate tomorrow = today.plusDays(1);
        LocalDateTime midnight = tomorrow.atStartOfDay();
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
            changeAt = next;
            detail = (low ? "do " : "NT od ") + changeWhen(now, changeAt, midnight);
        } else {
            LocalDateTime end = s.dataEnd(now);
            changeAt = end;
            detail = (low ? "do " : "bez NT do ") + changeWhen(now, changeAt, midnight) + " (dál chybí data)";
        }
        LocalDateTime redraw = changeAt.isBefore(midnight) ? changeAt : midnight;
        boolean expiring = !s.hasData(tomorrow);

        int minute = HdoFormat.minuteOfDay(now);
        List<Segment> later = new ArrayList<>();
        for (Segment g : s.segments(today)) {
            if (g.start > minute) later.add(g);
        }
        boolean fromTomorrow = false;
        if (later.isEmpty()) {
            List<Segment> tomorrows = s.segments(tomorrow);
            if (tomorrows != null) {
                later = tomorrows;
                fromTomorrow = true;
            }
        }
        // skutečně uplynulé minuty (ne na hodinách), od celé minuty; nikdy záporné
        long left = Math.max(0, ChronoUnit.MINUTES.between(
                now.truncatedTo(ChronoUnit.MINUTES).atZone(ZONE), changeAt.atZone(ZONE)));
        return new TariffStatus(low ? Kind.LOW : Kind.HIGH, detail, redraw, expiring, changeAt, next != null,
                left, changeAt.equals(midnight), later, fromTomorrow);
    }

    /** Kdy nastane changeAt z pohledu now: "15:00", "půlnoci", "zítra 06:00", "so 06:00". Pravidlo „půlnoc“ je jen tady. */
    private static String changeWhen(LocalDateTime now, LocalDateTime changeAt, LocalDateTime midnight) {
        return changeAt.equals(midnight) ? "půlnoci" : HdoFormat.when(now, changeAt);
    }

    /** Kdy nastane changeAt z pohledu now (LOW/HIGH): "15:00", "půlnoci", "zítra 06:00", "so 06:00". */
    String changeWhen(LocalDateTime now) {
        return changeAtMidnight ? "půlnoci" : HdoFormat.when(now, changeAt);
    }

    /** Appka má nabídnout stažení: dnešní časy chybí, nebo brzy dojdou. */
    boolean needsFreshData() {
        return !hasToday() || expiringSoon;
    }

    boolean hasToday() {
        return kind == Kind.LOW || kind == Kind.HIGH;
    }
}
