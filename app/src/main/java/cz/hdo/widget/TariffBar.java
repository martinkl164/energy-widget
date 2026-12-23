package cz.hdo.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

import java.util.List;

/**
 * 24h pruh dne: dráha, úseky NT, rysky po 6 h a čára „teď“. Zná všechny své vzhledy; volající řekne který,
 * co je za den a jak velký pruh nakreslit. Stejné vzhledy má BAR_LOOKS v demo/index.html.
 */
final class TariffBar {

    /** Výška pohledu s pruhem v kalendáři aplikace; dráha je nižší, čára „teď“ sahá přes celou. */
    static final int CALENDAR_VIEW_DP = 20;

    enum Look { CLASSIC_LOW, CLASSIC_HIGH, COUNTDOWN, CALENDAR }

    private int trackColor, segmentColor, activeSegmentColor, tickColor, markerColor, markerOutlineColor;
    /** Výška dráhy jako díl výšky pruhu; zbytek nahoře a dole přesahuje čára „teď“. */
    private float trackShare = 1;
    private float tickWidth, tickInset, markerWidth, markerOutline, markerRadius;
    /** Jak moc zprůhlednit uběhlou část dne před čárou „teď“ (0 = vůbec, 1 = úplně). */
    private float pastFade = 0.55f;
    /** Nejmenší šířka úseku NT, aby byl vidět i krátký (0 = skutečná délka). */
    private float minSegmentWidth;
    /** Svislé zploštění oblých konců a obrysu čáry „teď“ (1 = kruhové). */
    private float flatten = 1;

    /** @param dp kolik pixelů plátna má 1 dp */
    TariffBar(Context context, Look look, float dp) {
        switch (look) {
            case CLASSIC_LOW:
            case CLASSIC_HIGH:
                trackColor = context.getColor(R.color.classic_bar_track);
                segmentColor = context.getColor(look == Look.CLASSIC_LOW ? R.color.classic_bar_segment_low : R.color.tariff_low_light);
                tickColor = context.getColor(R.color.classic_bar_tick);
                markerColor = context.getColor(R.color.classic_bar_marker);
                markerOutlineColor = context.getColor(R.color.classic_bar_marker_outline);
                trackShare = 7 / 12f;
                tickWidth = 5 / 6f * dp;
                tickInset = 2.5f * dp;
                markerWidth = 5 / 3f * dp;
                markerOutline = 5 / 6f * dp;
                markerRadius = 5 / 6f * dp;
                minSegmentWidth = 2.5f * dp; // i 15 min úsek je vidět
                break;
            case COUNTDOWN:
                trackColor = context.getColor(R.color.countdown_bar_track);
                segmentColor = context.getColor(R.color.tariff_low);
                tickColor = context.getColor(R.color.countdown_bar_tick); // rysky po 6 h jako úzké mezery v pruhu
                markerColor = context.getColor(R.color.countdown_bar_marker);
                markerOutlineColor = context.getColor(R.color.countdown_bar_marker_outline);
                tickWidth = 5 / 4f * dp;
                markerWidth = 25 / 12f * dp;
                markerOutline = 5 / 4f * dp;
                markerRadius = 5 / 12f * dp;
                pastFade = 0.6f;
                minSegmentWidth = 5 / 3f * dp;
                flatten = 0.8f;
                break;
            case CALENDAR:
                trackColor = context.getColor(R.color.calendar_bar_track);
                segmentColor = context.getColor(R.color.tariff_low_light);
                activeSegmentColor = context.getColor(R.color.tariff_low);
                tickColor = context.getColor(R.color.calendar_bar_tick);
                markerColor = context.getColor(R.color.calendar_bar_marker);
                markerOutlineColor = context.getColor(R.color.calendar_bar_marker_outline);
                // kreslí se přímo na obrazovku, 12 dp dráha uprostřed pohledu: celé pixely, ať jsou tenké čáry ostré
                trackShare = Math.round(12 * dp) / (float) Math.round(CALENDAR_VIEW_DP * dp);
                tickWidth = Math.max(1, Math.round(dp));
                tickInset = Math.round(3 * dp);
                markerWidth = Math.round(3 * dp);
                markerOutline = Math.round(1.5f * dp);
                markerRadius = Math.round(2 * dp);
                break;
        }
    }

    /**
     * @param nowMinute     minuta dne pro čáru „teď“, nebo null (jiný den než dnes)
     * @param activeSegment index běžícího úseku, který se má zvýraznit, nebo null (vzhledy widgetu ho nezvýrazňují)
     */
    void draw(Canvas canvas, float width, float viewHeight, List<Segment> segments, Integer nowMinute, Integer activeSegment) {
        // vlastní vrstva, aby vyblednutí (DST_OUT) zprůhlednilo jen pruh, ne pozadí pod view; jen když se bledne
        int saved = nowMinute != null ? canvas.saveLayer(0, 0, width, viewHeight, null) : canvas.save();
        canvas.scale(1, flatten);
        float height = viewHeight / flatten;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r = new RectF();
        float trackHeight = height * trackShare;
        float top = (height - trackHeight) / 2, bottom = top + trackHeight, radius = trackHeight / 2;

        p.setColor(trackColor);
        r.set(0, top, width, bottom);
        canvas.drawRoundRect(r, radius, radius, p);

        for (int i = 0; i < segments.size(); i++) {
            Segment seg = segments.get(i);
            p.setColor(activeSegment != null && i == activeSegment ? activeSegmentColor : segmentColor);
            float x1 = width * seg.start / 1440f;
            r.set(x1, top, Math.max(width * seg.end / 1440f, Math.min(x1 + minSegmentWidth, width)), bottom);
            float rr = Math.min(radius, r.width() / 2);
            canvas.drawRoundRect(r, rr, rr, p);
        }

        p.setColor(tickColor);
        for (int hour = 6; hour < 24; hour += 6) {
            float x = width * hour / 24f;
            canvas.drawRect(x - tickWidth / 2, top + tickInset, x + tickWidth / 2, bottom - tickInset, p);
        }

        if (nowMinute != null) {
            float x = width * nowMinute / 1440f, half = markerWidth / 2;
            // uběhlá část vybledne: zprůhlední už nakreslené, takže prosvítá pozadí widgetu či karty
            Paint fade = new Paint();
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            fade.setAlpha(Math.round(255 * pastFade));
            canvas.drawRect(0, 0, x, height, fade);

            p.setColor(markerOutlineColor);
            r.set(x - half - markerOutline, 0, x + half + markerOutline, height);
            canvas.drawRoundRect(r, markerRadius + markerOutline, markerRadius + markerOutline, p);
            p.setColor(markerColor);
            r.set(x - half, markerOutline, x + half, height - markerOutline);
            canvas.drawRoundRect(r, markerRadius, markerRadius, p);
        }
        canvas.restoreToCount(saved);
    }
}
