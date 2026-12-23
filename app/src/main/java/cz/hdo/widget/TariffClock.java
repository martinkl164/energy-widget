package cz.hdo.widget;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.zone.ZoneOffsetTransition;

/**
 * Čas, ve kterém platí rozvrh. ČEZ HDO je jen české, takže „teď“, zbývající minuty i okamžik překreslení
 * jsou vždy v českém čase, ať je telefon v jakémkoli pásmu. Pásmo a pravidla pro noci, kdy se mění čas,
 * zná jen tato třída; ostatní pracují s časem na českých hodinách ({@link LocalDateTime}).
 */
final class TariffClock {

    private static final ZoneId ZONE = ZoneId.of("Europe/Prague");

    /** Hodiny telefonu. */
    static final TariffClock SYSTEM = new TariffClock(Clock.systemUTC());

    private final Clock clock;

    /** Z hodin se bere jen okamžik; na jejich pásmu nezáleží. */
    TariffClock(Clock clock) {
        this.clock = clock;
    }

    /** Co teď ukazují české hodiny. */
    LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZONE);
    }

    /** Dnešní den v Česku. */
    LocalDate today() {
        return now().toLocalDate();
    }

    /**
     * Kdy nastane čas z rozvrhu. Čas, který při jarním posunu neexistuje (02:00–02:59), nastane v okamžiku
     * posunu (03:00), ne o hodinu později jako u atZone; čas, který je na podzim dvakrát, nastane poprvé.
     */
    static Instant instantOf(LocalDateTime t) {
        ZoneOffsetTransition transition = ZONE.getRules().getTransition(t);
        return transition != null && transition.isGap() ? transition.getInstant() : t.atZone(ZONE).toInstant();
    }

    /** Skutečně uplynulé minuty (ne na hodinách) od celé minuty now do t; nikdy záporné. */
    static long minutesUntil(LocalDateTime now, LocalDateTime t) {
        return Math.max(0, ChronoUnit.MINUTES.between(instantOf(now.truncatedTo(ChronoUnit.MINUTES)), instantOf(t)));
    }
}
