package cz.hdo.widget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

import java.util.List;

/** 24h pruh dne: dráha, úseky NT, rysky po 6 h a čára „teď“. Společný pro widget i kalendář. */
final class TariffBar {

    /** Vzhled pruhu; rozměry v pixelech plátna. */
    static final class Style {
        int trackColor, segmentColor, activeSegmentColor, tickColor, markerColor, markerOutlineColor;
        float trackHeight, tickWidth, tickInset, markerWidth, markerOutline, markerRadius;
        /** Jak moc zprůhlednit uběhlou část dne před čárou „teď“ (0 = vůbec, 1 = úplně). */
        float pastFade;
        /** Nejmenší šířka úseku NT, aby byl vidět i krátký (0 = skutečná délka). */
        float minSegmentWidth;
    }

    private TariffBar() {}

    /**
     * @param nowMinute minuta dne pro čáru „teď“ a zvýraznění běžícího úseku, nebo null (jiný den než dnes)
     */
    static void draw(Canvas canvas, float width, float height, List<Segment> segments, Integer nowMinute, Style st) {
        int active = -1;
        for (int i = 0; nowMinute != null && i < segments.size(); i++) {
            if (segments.get(i).contains(nowMinute)) active = i;
        }
        draw(canvas, width, height, segments, nowMinute, active, st);
    }

    /**
     * Jako výše, ale běžící úsek určí volající (index do segments, -1 žádný), třeba z CalendarModel.
     */
    static void draw(Canvas canvas, float width, float height, List<Segment> segments, Integer nowMinute,
                     int activeSegment, Style st) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r = new RectF();
        // vlastní vrstva, aby vyblednutí (DST_OUT) zprůhlednilo jen pruh, ne pozadí pod view; jen když se bledne
        boolean fadePast = nowMinute != null && st.pastFade > 0;
        int layer = fadePast ? canvas.saveLayer(0, 0, width, height, null) : -1;
        float top = (height - st.trackHeight) / 2, bottom = top + st.trackHeight, radius = st.trackHeight / 2;

        p.setColor(st.trackColor);
        r.set(0, top, width, bottom);
        canvas.drawRoundRect(r, radius, radius, p);

        for (int i = 0; i < segments.size(); i++) {
            Segment seg = segments.get(i);
            p.setColor(i == activeSegment ? st.activeSegmentColor : st.segmentColor);
            float x1 = width * seg.start / 1440f;
            r.set(x1, top, Math.max(width * seg.end / 1440f, Math.min(x1 + st.minSegmentWidth, width)), bottom);
            float rr = Math.min(radius, r.width() / 2);
            canvas.drawRoundRect(r, rr, rr, p);
        }

        p.setColor(st.tickColor);
        for (int hour = 6; hour < 24; hour += 6) {
            float x = width * hour / 24f;
            canvas.drawRect(x - st.tickWidth / 2, top + st.tickInset, x + st.tickWidth / 2, bottom - st.tickInset, p);
        }

        if (fadePast) {
            // uběhlou část vybledne: zprůhlední už nakreslené, takže prosvítá pozadí widgetu či karty
            Paint fade = new Paint();
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            fade.setAlpha(Math.round(255 * st.pastFade));
            canvas.drawRect(0, 0, width * nowMinute / 1440f, height, fade);
        }

        if (nowMinute != null) {
            float x = width * nowMinute / 1440f, half = st.markerWidth / 2;
            p.setColor(st.markerOutlineColor);
            r.set(x - half - st.markerOutline, 0, x + half + st.markerOutline, height);
            canvas.drawRoundRect(r, st.markerRadius + st.markerOutline, st.markerRadius + st.markerOutline, p);
            p.setColor(st.markerColor);
            r.set(x - half, st.markerOutline, x + half, height - st.markerOutline);
            canvas.drawRoundRect(r, st.markerRadius, st.markerRadius, p);
        }
        if (fadePast) canvas.restoreToCount(layer);
    }
}
