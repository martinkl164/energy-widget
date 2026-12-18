package cz.hdo.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Widget na plochu: jen vykreslení stavu. Výpočet je v {@link TariffStatus}, plánování ve {@link WidgetAlarms}. */
public class HdoWidget extends AppWidgetProvider {

    private static final int BAR_W = 720, BAR_H = 48;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String a = intent.getAction();
        if (WidgetAlarms.ACTION_TICK.equals(a)
                || Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            updateAll(context);
        }
    }

    @Override
    public void onDisabled(Context context) {
        WidgetAlarms.cancel(context);
    }

    /** Překreslí všechny widgety a naplánuje další překreslení. */
    public static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, HdoWidget.class));
        if (ids.length == 0) return;

        HdoSchedule schedule = HdoStore.load(context);
        LocalDateTime now = LocalDateTime.now();
        TariffStatus status = TariffStatus.of(schedule, now);
        RemoteViews views = render(context, schedule, status, now);
        for (int id : ids) manager.updateAppWidget(id, views);
        WidgetAlarms.schedule(context, status.nextRedraw);
    }

    private static RemoteViews render(Context context, HdoSchedule s, TariffStatus status, LocalDateTime now) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));

        boolean low = status.kind == TariffStatus.Kind.LOW;
        switch (status.kind) {
            case NO_DATA:
                v.setInt(R.id.root, "setBackgroundResource", R.drawable.bg_high);
                v.setTextViewText(R.id.status, "HDO");
                v.setTextViewText(R.id.detail, "Klepněte a stáhněte časy NT");
                break;
            case EXPIRED:
            case MISSING_TODAY:
                v.setInt(R.id.root, "setBackgroundResource", R.drawable.bg_expired);
                v.setTextViewText(R.id.status, "HDO");
                v.setTextViewText(R.id.detail, status.kind == TariffStatus.Kind.EXPIRED
                        ? "Časy vypršely – klepněte a obnovte"
                        : "Dnes chybí časy – klepněte a obnovte");
                break;
            default:
                v.setInt(R.id.root, "setBackgroundResource", low ? R.drawable.bg_low : R.drawable.bg_high);
                v.setTextViewText(R.id.status, low ? "NÍZKÝ TARIF" : "Vysoký tarif");
                v.setTextViewText(R.id.detail, status.detail);
        }

        int bodyVisibility = status.hasToday() ? View.VISIBLE : View.GONE;
        v.setViewVisibility(R.id.bar, bodyVisibility);
        v.setViewVisibility(R.id.today, bodyVisibility);
        if (!status.hasToday()) return v;

        LocalDate today = now.toLocalDate();
        Bitmap bar = Bitmap.createBitmap(BAR_W, BAR_H, Bitmap.Config.ARGB_8888);
        TariffBar.draw(new Canvas(bar), BAR_W, BAR_H, s.segments(today), HdoFormat.minuteOfDay(now),
                barStyle(context, low));
        v.setImageViewBitmap(R.id.bar, bar);
        v.setContentDescription(R.id.bar, "Dnes nízký tarif: " + s.describeDay(today));

        // Varování nahradí řádek s dnešními časy (ty jsou vidět v pruhu), aby se vešlo i do malého widgetu.
        v.setTextViewText(R.id.today, status.expiringSoon
                ? HdoFormat.dataOnlyUntil(today, "klepněte a obnovte")
                : "Dnes NT: " + unbreakableRanges(s.describeDay(today)));
        return v;
    }

    /** "13:00–15:00" se nezalomí uprostřed: řádek se láme jen za čárkou mezi úseky. */
    private static String unbreakableRanges(String text) {
        return text.replace("–", "\u2060–\u2060");
    }

    private static TariffBar.Style barStyle(Context context, boolean low) {
        TariffBar.Style st = new TariffBar.Style();
        int segment = low ? 0xFFFFFFFF : context.getColor(R.color.tariff_low_light);
        st.trackColor = 0x40FFFFFF;
        st.segmentColor = segment;
        st.activeSegmentColor = segment;
        st.tickColor = 0x60000000;
        st.markerColor = 0xFFFFFFFF;
        st.markerOutlineColor = 0xFF000000;
        st.trackHeight = 28;
        st.tickWidth = 2;
        st.tickInset = 6;
        st.markerWidth = 4;
        st.markerOutline = 2;
        st.markerRadius = 2;
        st.pastFade = 0.55f;
        return st;
    }
}
