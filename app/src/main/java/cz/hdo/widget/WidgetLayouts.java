package cz.hdo.widget;

/**
 * Které rozložení (res/layout) patří vzhledu a tvaru. Čistá logika bez Androidu, aby test mohl ověřit,
 * že pevné rozměry v rozloženích sedí s tabulkou velikostí (viz LayoutSizesTest); {@link HdoWidget}
 * z výsledku jen vybere {@code R.layout}.
 */
enum WidgetLayouts {
    CLASSIC("widget"), CLASSIC_TALL("widget_tall"),
    DIAL("widget_dial"), DIAL_TALL("widget_dial_tall"), DIAL_WIDE_TALL("widget_dial_wide_tall"),
    DIAL_SMALL("widget_dial_small"), DIAL_SMALL_TALL("widget_dial_small_tall"),
    COUNTDOWN("widget_countdown"), COUNTDOWN_TALL("widget_countdown_tall");

    /** Název souboru v res/layout bez „.xml“. */
    final String fileName;

    WidgetLayouts(String fileName) {
        this.fileName = fileName;
    }

    /** Rozložení tvaru: vysoké tvary mají vlastní (výšku pohledů před Androidem 12 nastaví jen rozložení). */
    static WidgetLayouts of(WidgetStyle look, WidgetModel.Form form) {
        boolean tall = form.tall();
        switch (look) {
            case DIAL:
                if (form.width == WidgetModel.Width.SMALL) return tall ? DIAL_SMALL_TALL : DIAL_SMALL;
                if (!tall) return DIAL;
                return form.width == WidgetModel.Width.WIDE ? DIAL_WIDE_TALL : DIAL_TALL;
            case COUNTDOWN:
                return tall ? COUNTDOWN_TALL : COUNTDOWN;
            default:
                return tall ? CLASSIC_TALL : CLASSIC;
        }
    }
}
