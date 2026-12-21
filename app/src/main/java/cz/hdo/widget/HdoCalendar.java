package cz.hdo.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.ScaleAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** Kalendář časů NT v aplikaci: stav teď, osa hodin a karta pro každý den (stejně jako demo/index.html). */
final class HdoCalendar {

    private static final int TRACK = 0xFFE8EAED, CARD_LINE = 0xFFE3E6E8, GRAY_BG = 0xFFF1F3F4, WEEKEND_BG = 0xFFFDF3E6;
    private static final int MUTED = 0xFF80868B, SECONDARY = 0xFF5F6368, TEXT = 0xFF202124;
    private static final int CHIP_BG = 0xFFE6F4EA, CHIP_TEXT = 0xFF137333, CHIP_PAST = 0xFF9AA0A6;
    /** Štítek „nové časy“: stejné oranžové jako „chybí časy“ ve widgetu. */
    private static final int CHANGED_BG = 0xFFFEF0E1, CHANGED_TEXT = 0xFF9A4D00;
    private static final int DATE_COL_DP = 58, MAIN_PAD_LEFT_DP = 10, MAIN_PAD_RIGHT_DP = 8, BORDER_DP = 1;
    /** Sloupec se součtem hodin NT vpravo od pruhu. */
    private static final int SUM_COL_DP = 44;
    private static final Locale CS = Locale.forLanguageTag("cs");

    private HdoCalendar() {}

    /** Karta „teď běží…“ nahoře v aplikaci; bez stažených dat se skryje. */
    static void renderStatus(LinearLayout box, CalendarModel m) {
        box.removeAllViews();
        box.setVisibility(m.hasData ? View.VISIBLE : View.GONE);
        if (m.hasData) box.addView(statusCard(box.getContext(), m));
    }

    static void render(LinearLayout root, CalendarModel m) {
        Context ctx = root.getContext();
        root.removeAllViews();

        // bez dat je nahoře jen formulář pro stažení; prázdný kalendář by nic neřekl
        if (!m.hasData) return;

        root.addView(new AxisView(ctx), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 16)));
        for (CalendarModel.Day day : m.days) root.addView(dayCard(ctx, day));

        TextView foot = text(ctx, m.footText, 12, SECONDARY, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(ctx, 6), 0, dp(ctx, 2));
        root.addView(foot);

        TextView source = text(ctx, m.sourceText, 11, MUTED, false);
        source.setGravity(Gravity.CENTER);
        source.setPadding(0, 0, 0, dp(ctx, 4));
        root.addView(source);
    }

    // ------------------------------------------------------------------ stav

    private static View statusCard(Context ctx, CalendarModel m) {
        String title = m.statusTitle, sub = m.statusDetail, warning = m.statusWarning, notice = m.statusNotice;
        int color = ctx.getColor(m.tone == CalendarModel.StatusTone.LOW ? R.color.tariff_low
                : m.tone == CalendarModel.StatusTone.HIGH ? R.color.tariff_high : R.color.tariff_expired);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.TOP); // tečka u nadpisu, i když je pod ním varování
        card.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        card.setBackground(rounded(color, dp(ctx, 14)));

        // tečka 12dp s kroužkem 4dp; u nízkého tarifu kroužek pulzuje (jako box-shadow v HTML)
        FrameLayout dot = new FrameLayout(ctx);
        View ring = new View(ctx);
        ring.setBackground(oval(0x40FFFFFF));
        dot.addView(ring, new FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER));
        View core = new View(ctx);
        core.setBackground(oval(Color.WHITE));
        dot.addView(core, new FrameLayout.LayoutParams(dp(ctx, 12), dp(ctx, 12), Gravity.CENTER));
        if (m.tone == CalendarModel.StatusTone.LOW) ring.startAnimation(pulse());
        card.addView(dot, new LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26)));

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(ctx, 9), dp(ctx, 4), 0, 0); // 12dp od tečky: 3dp z rezervy pro pulz + 9dp; nadpis na střed tečky
        texts.addView(text(ctx, title, 15, Color.WHITE, true));
        if (sub != null) texts.addView(text(ctx, sub, 13, 0xE6FFFFFF, false));
        if (warning != null) {
            TextView warningText = text(ctx, warning, 13, Color.WHITE, true);
            warningText.setPadding(0, dp(ctx, 6), 0, 0);
            texts.addView(warningText);
        }
        if (notice != null) {
            TextView noticeText = text(ctx, notice, 13, Color.WHITE, true);
            noticeText.setPadding(0, dp(ctx, 6), 0, 0);
            texts.addView(noticeText);
        }
        card.addView(texts);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 16);
        card.setLayoutParams(lp);
        return card;
    }

    private static Animation pulse() {
        AnimationSet set = new AnimationSet(true);
        ScaleAnimation grow = new ScaleAnimation(1f, 1.3f, 1f, 1.3f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        AlphaAnimation fade = new AlphaAnimation(1f, 0.2f);
        for (Animation a : new Animation[]{grow, fade}) {
            a.setDuration(800);
            a.setRepeatMode(Animation.REVERSE);
            a.setRepeatCount(Animation.INFINITE);
            set.addAnimation(a);
        }
        return set;
    }

    // ------------------------------------------------------------------ den

    private static View dayCard(Context ctx, CalendarModel.Day day) {
        boolean isToday = day.today;
        int green = ctx.getColor(R.color.tariff_low);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = rounded(Color.WHITE, dp(ctx, 12));
        bg.setStroke(dp(ctx, isToday ? 2 : BORDER_DP), isToday ? green : CARD_LINE);
        card.setBackground(bg);
        card.setClipToOutline(true);
        int border = dp(ctx, isToday ? 2 : BORDER_DP);
        card.setPadding(border, border, border, border);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(ctx, 8);
        card.setLayoutParams(cardLp);

        // sloupec s datem
        LinearLayout date = new LinearLayout(ctx);
        date.setOrientation(LinearLayout.VERTICAL);
        date.setGravity(Gravity.CENTER);
        date.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), dp(ctx, 8));
        date.setBackgroundColor(isToday ? green : day.weekend ? WEEKEND_BG : GRAY_BG);
        int dateText = isToday ? Color.WHITE : TEXT;
        TextView dayName = text(ctx, day.name.toUpperCase(CS), 10, dateText, false);
        dayName.setLetterSpacing(0.03f);
        date.addView(dayName);
        date.addView(text(ctx, day.dayOfMonth, 22, dateText, true));
        TextView month = text(ctx, day.month, 9, dateText, false);
        month.setAlpha(0.7f);
        date.addView(month);
        card.addView(date, new LinearLayout.LayoutParams(dp(ctx, DATE_COL_DP), ViewGroup.LayoutParams.MATCH_PARENT));

        // hlavní část: pruh + časy. Pruh je 12dp vysoký uprostřed 20dp view (rezerva pro čáru „teď“),
        // takže horní padding 5dp dá stejných 9dp nad pruhem jako v HTML.
        LinearLayout main = new LinearLayout(ctx);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(ctx, MAIN_PAD_LEFT_DP), dp(ctx, 5), dp(ctx, MAIN_PAD_RIGHT_DP), dp(ctx, 8));

        // řádek pruhu: pruh + součet hodin NT vpravo (bez dat pro den prázdný pruh bez čáry „teď“)
        LinearLayout barRow = new LinearLayout(ctx);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        barRow.addView(new DayBarView(ctx, day.segments, day.nowMinute, day.activeSegment), new LinearLayout.LayoutParams(0, dp(ctx, 20), 1f));
        TextView sum = text(ctx, day.total == null ? "" : day.total, 11, MUTED, false);
        sum.setGravity(Gravity.END);
        sum.setSingleLine(true); // při velkém písmu se zkrátí, nezalomí
        sum.setFontFeatureSettings("tnum");
        barRow.addView(sum, new LinearLayout.LayoutParams(dp(ctx, SUM_COL_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(barRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FlowLayout chips = new FlowLayout(ctx, dp(ctx, 4));
        for (CalendarModel.Chip c : day.chips) {
            switch (c.state) {
                case ACTIVE: chips.addView(chip(ctx, c.label, green, Color.WHITE, false)); break;
                case PAST: chips.addView(chip(ctx, c.label, GRAY_BG, CHIP_PAST, true)); break;
                case NONE:
                case MISSING: chips.addView(chip(ctx, c.label, GRAY_BG, SECONDARY, false)); break;
                case CHANGED: chips.addView(chip(ctx, c.label, CHANGED_BG, CHANGED_TEXT, false)); break;
                default: chips.addView(chip(ctx, c.label, CHIP_BG, CHIP_TEXT, false));
            }
        }
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.topMargin = dp(ctx, 3); // + 4dp rezerva pod pruhem = 7dp mezera pod pruhem (v HTML 4px + 3px)
        main.addView(chips, chipsLp);

        card.addView(main, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private static TextView chip(Context ctx, String label, int bg, int fg, boolean strike) {
        TextView t = text(ctx, label, 11, fg, true);
        t.setFontFeatureSettings("tnum");
        t.setPadding(dp(ctx, 7), dp(ctx, 4), dp(ctx, 7), dp(ctx, 4));
        t.setBackground(rounded(bg, dp(ctx, 10)));
        if (strike) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        return t;
    }

    // ------------------------------------------------------------------ pomocné

    private static TextView text(Context ctx, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    // ------------------------------------------------------------------ vlastní view

    /** Popisky 0 6 12 18 24 zarovnané přesně nad pruhy v kartách. */
    private static final class AxisView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        AxisView(Context ctx) {
            super(ctx);
            paint.setColor(MUTED);
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, ctx.getResources().getDisplayMetrics()));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Context ctx = getContext();
            float left = dp(ctx, BORDER_DP + DATE_COL_DP + MAIN_PAD_LEFT_DP);
            float right = getWidth() - dp(ctx, BORDER_DP + MAIN_PAD_RIGHT_DP + SUM_COL_DP);
            float baseline = getHeight() - dp(ctx, 4);
            for (int hour = 0; hour <= 24; hour += 6) {
                String label = String.valueOf(hour);
                float w = paint.measureText(label);
                float x = left + (right - left) * hour / 24f;
                float textX = hour == 0 ? x : hour == 24 ? x - w : x - w / 2;
                canvas.drawText(label, textX, baseline, paint);
            }
        }
    }

    private static final class DayBarView extends View {
        private final List<Segment> segments;
        private final Integer nowMinute;
        private final int activeSegment;
        private final TariffBar.Style style = new TariffBar.Style();

        DayBarView(Context ctx, List<Segment> segments, Integer nowMinute, Integer activeSegment) {
            super(ctx);
            this.segments = segments;
            this.nowMinute = nowMinute;
            this.activeSegment = activeSegment == null ? -1 : activeSegment;
            style.trackColor = TRACK;
            style.segmentColor = ctx.getColor(R.color.tariff_low_light);
            style.activeSegmentColor = ctx.getColor(R.color.tariff_low);
            style.tickColor = 0x2E000000;
            style.markerColor = TEXT;
            style.markerOutlineColor = Color.WHITE;
            style.trackHeight = dp(ctx, 12);
            style.tickWidth = Math.max(1, dp(ctx, 1));
            style.tickInset = dp(ctx, 3);
            style.markerWidth = dp(ctx, 3);
            style.markerOutline = dp(ctx, 1.5f);
            style.markerRadius = dp(ctx, 2);
            style.pastFade = 0.55f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            TariffBar.draw(canvas, getWidth(), getHeight(), segments, nowMinute, activeSegment, style);
        }
    }

    /** Zalamování čipů do řádků. */
    private static final class FlowLayout extends ViewGroup {
        private final int gap;

        FlowLayout(Context ctx, int gap) {
            super(ctx);
            this.gap = gap;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int maxW = MeasureSpec.getSize(widthSpec);
            int x = 0, y = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                measureChild(ch, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), heightSpec);
                int cw = ch.getMeasuredWidth();
                if (x > 0 && x + cw > maxW) { x = 0; y += lineH + gap; lineH = 0; }
                x += cw + gap;
                lineH = Math.max(lineH, ch.getMeasuredHeight());
            }
            setMeasuredDimension(maxW, y + lineH);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l;
            int x = 0, y = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) { x = 0; y += lineH + gap; lineH = 0; }
                lineH = Math.max(lineH, chh);
                ch.layout(x, y, x + cw, y + chh);
                x += cw + gap;
            }
        }
    }
}
