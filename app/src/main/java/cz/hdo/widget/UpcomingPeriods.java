package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Úseky NT, které teprve začnou: zbytek dneška, a když dnes už žádný není, zítřek.
 * Widget ukazuje jen je, ne celý den, aby se vešel i den s mnoha přepnutími.
 */
final class UpcomingPeriods {

    /** Úseky jsou ze zítřka (dnes už žádný nezačne). */
    final boolean tomorrow;
    final List<Segment> segments;

    private UpcomingPeriods(boolean tomorrow, List<Segment> segments) {
        this.tomorrow = tomorrow;
        this.segments = segments;
    }

    /** Volat jen pro den, pro který má rozvrh data. */
    static UpcomingPeriods of(HdoSchedule s, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        int minute = HdoFormat.minuteOfDay(now);
        List<Segment> later = new ArrayList<>();
        for (Segment g : s.segments(today)) {
            if (g.start > minute) later.add(g);
        }
        if (!later.isEmpty()) return new UpcomingPeriods(false, later);
        List<Segment> next = s.segments(today.plusDays(1));
        return next == null
                ? new UpcomingPeriods(false, Collections.emptyList())
                : new UpcomingPeriods(true, next);
    }

    boolean isEmpty() {
        return segments.isEmpty();
    }

    /** Nejbližší úsek; volat jen když {@link #isEmpty()} je false. */
    Segment first() {
        return segments.get(0);
    }

    /** Úseky po tom nejbližším (ze stejného dne). */
    UpcomingPeriods rest() {
        return new UpcomingPeriods(tomorrow, segments.subList(Math.min(1, segments.size()), segments.size()));
    }

    /**
     * Nejvýš max úseků oddělených separator, zbytek jako „+5 další“:
     * "11:30–12:30, 14:00–14:35, +5 další". Úsek ani „+5 další“ se nezalomí uprostřed.
     */
    String text(int max, String separator) {
        StringBuilder b = new StringBuilder();
        int shown = Math.min(max, segments.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) b.append(separator);
            b.append(HdoFormat.unbreakableRanges(segments.get(i).label()));
        }
        if (segments.size() > shown) b.append(separator).append('+').append(segments.size() - shown).append("\u00A0další"); // „+5 další“ se nezalomí
        return b.toString();
    }
}
