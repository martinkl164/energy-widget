package cz.hdo.widget;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

/** 24h ciferník pro widget „Ciferník“: půlnoc nahoře, úseky NT na kruhu, tečka „teď“. Text uprostřed jsou TextView. */
final class TariffDial {

    /** Barvy kruhu (z barev aplikace). */
    static final class Colors {
        int track, segment, dot;
        /** Obrys tečky „teď“ v barvě plochy widgetu. */
        int dotOutline;
    }

    private TariffDial() {}

    /**
     * @param day úseky NT dneška a minuta pro tečku „teď“, nebo null (bez dat: jen prázdný kruh)
     */
    static void draw(Canvas canvas, float size, WidgetModel.DayPicture day, Colors colors) {
        float c = size / 2, r = size * 0.40f, width = size * 0.115f;
        RectF oval = new RectF(c - r, c - r, c + r, c + r);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.BUTT);

        int layer = canvas.saveLayer(0, 0, size, size, null);
        p.setColor(colors.track);
        canvas.drawArc(oval, 0, 360, false, p);
        if (day != null) {
            p.setColor(colors.segment);
            for (Segment g : day.segments) canvas.drawArc(oval, angle(g.start), sweep(g.end - g.start), false, p);
        }
        // rysky po 6 h jako mezery v kruhu, uběhlá část vybledne (prosvítá plocha widgetu)
        Paint cut = new Paint(p);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        cut.setStrokeWidth(width + 2);
        cut.setColor(Color.BLACK); // maska: záleží jen na krytí
        for (int h = 0; h < 24; h += 6) canvas.drawArc(oval, angle(h * 60 - 4), sweep(8), false, cut);
        if (day != null) {
            cut.setAlpha(Math.round(255 * 0.55f));
            canvas.drawArc(oval, angle(0), sweep(day.nowMinute), false, cut);
        }
        canvas.restoreToCount(layer);

        if (day != null) {
            double a = Math.toRadians(angle(day.nowMinute));
            float x = c + r * (float) Math.cos(a), y = c + r * (float) Math.sin(a);
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(colors.dot);
            canvas.drawCircle(x, y, width * 0.62f, dot);
            dot.setStyle(Paint.Style.STROKE);
            dot.setStrokeWidth(size * 0.018f);
            dot.setColor(colors.dotOutline);
            canvas.drawCircle(x, y, width * 0.62f, dot);
        }
    }

    /** Úhel v stupních pro drawArc (0° = vpravo, po směru hodin); půlnoc je nahoře. */
    private static float angle(int minute) {
        return -90f + minute * 360f / 1440f;
    }

    private static float sweep(int minutes) {
        return minutes * 360f / 1440f;
    }
}
