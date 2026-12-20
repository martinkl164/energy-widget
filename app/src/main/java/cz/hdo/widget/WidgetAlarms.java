package cz.hdo.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.zone.ZoneOffsetTransition;

/** Plánování překreslení widgetu. */
final class WidgetAlarms {

    static final String ACTION_TICK = "cz.hdo.widget.TICK";

    private static final int REQ_SWITCH = 1;
    private static final int REQ_MARKER = 2;
    /** Jak často posunout čáru „teď“, když je displej zapnutý. */
    static final long MARKER_REFRESH_MS = 10 * 60_000L;
    /** Jak často překreslit vzhled s odpočtem („ještě 18 min“), když je displej zapnutý. */
    static final long COUNTDOWN_REFRESH_MS = 60_000L;

    private WidgetAlarms() {}

    /**
     * Překreslit při přepnutí tarifu / o půlnoci (probudí telefon, přesně, pokud je to povoleno)
     * a po refreshMs kvůli čáře „teď“ a odpočtu (jen když telefon stejně běží).
     */
    static void schedule(Context context, LocalDateTime redrawAt, long refreshMs) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        PendingIntent switchIntent = tick(context, REQ_SWITCH);
        PendingIntent markerIntent = tick(context, REQ_MARKER);
        am.cancel(switchIntent);
        am.cancel(markerIntent);
        if (redrawAt == null) return;

        long at = alarmMillis(redrawAt, ZoneId.systemDefault()) + 2_000;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, switchIntent);
        } else {
            // Bez oprávnění k přesným alarmům se widget přepne s několikaminutovým zpožděním.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, switchIntent);
        }
        am.set(AlarmManager.RTC, System.currentTimeMillis() + refreshMs, markerIntent);
    }

    /**
     * Okamžik pro čas na hodinách. Čas, který při jarním posunu neexistuje (02:00–02:59),
     * nastane v okamžiku posunu (03:00), ne o hodinu později jako u atZone.
     */
    static long alarmMillis(LocalDateTime t, ZoneId zone) {
        ZoneOffsetTransition transition = zone.getRules().getTransition(t);
        Instant at = transition != null && transition.isGap()
                ? transition.getInstant()
                : t.atZone(zone).toInstant();
        return at.toEpochMilli();
    }

    static void cancel(Context context) {
        schedule(context, null, MARKER_REFRESH_MS);
    }

    private static PendingIntent tick(Context context, int requestCode) {
        Intent i = new Intent(context, HdoWidget.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(context, requestCode, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
