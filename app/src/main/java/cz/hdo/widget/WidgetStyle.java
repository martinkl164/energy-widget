package cz.hdo.widget;

/** Vzhled widgetu na ploše; volí se v aplikaci v nabídce ⋮. */
enum WidgetStyle {
    /** Celá karta v barvě tarifu, pruh dne a další úseky NT (původní vzhled). */
    CLASSIC("classic", R.id.look_classic, "Barevný", "barva podle tarifu"),
    /** Tmavá karta, 24h ciferník s úseky NT, zbývající čas a další úseky. */
    DIAL("dial", R.id.look_dial, "Ciferník", "tmavý, 24h kruh"),
    /** Světlá karta, velký zbývající čas a pruh dne s osou hodin. */
    COUNTDOWN("countdown", R.id.look_countdown, "Odpočet", "světlý, zbývající čas");

    /** Hodnota uložená v nastavení; neměnit, jinak se volba po aktualizaci ztratí. */
    final String key;
    /** Položka v nabídce ⋮. */
    final int menuId;
    final String title;
    final String description;

    WidgetStyle(String key, int menuId, String title, String description) {
        this.key = key;
        this.menuId = menuId;
        this.title = title;
        this.description = description;
    }

    /** Ukazuje odpočet do přepnutí, takže potřebuje překreslovat každou minutu. */
    boolean showsCountdown() {
        return this != CLASSIC;
    }

    /** Neznámá nebo prázdná hodnota (první spuštění) je původní vzhled. */
    static WidgetStyle fromKey(String key) {
        for (WidgetStyle s : values()) {
            if (s.key.equals(key)) return s;
        }
        return CLASSIC;
    }

    /** Vzhled podle položky nabídky ⋮, nebo null (jiná položka). */
    static WidgetStyle fromMenuId(int menuId) {
        for (WidgetStyle s : values()) {
            if (s.menuId == menuId) return s;
        }
        return null;
    }
}
