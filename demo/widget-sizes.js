// Velikosti widgetu: JEDINÝ zdroj pravdy o velikostech písma (sp), pruhu a kruhu (dp), počtech úseků
// a nejmenších šířkách pro každý vzhled a tvar. Nikde jinde se nesmí opisovat.
//
// Je zdrojem všeho, co widget vykreslí za běhu; LayoutSizesTest hlídá, že s ním sedí pevné dp a textSize (sp)
// v res/layout/*.xml (referenční tvar: 3×2 rozložení, jinak jeho jediný tvar; sp tam určují náhled ve výběru widgetů).
//
// Čtou ho:
//  - demo/index.html (simulátor) přes <script src="widget-sizes.js">; funguje z disku (file://) i z GitHub Pages,
//  - tools/check_demo.mjs spustí tento soubor před modelem dema,
//  - app/build.gradle (úloha generateWidgetSizes) z něj při sestavení vygeneruje Javu WidgetSizesTable
//    pro WidgetModel.Sizes a WidgetModel.minWidthDp; chybějící nebo neznámé pole sestavení zastaví.
// LayoutSizesTest navíc hlídá, že pevné dp v res/layout/*.xml s tabulkou sedí.
//
// Formát (v tomto komentáři složené závorky nejsou, ať je pravidlo jednoznačné): všechno od první otevírací po poslední zavírací složenou závorku je přísný JSON (uvozovky u klíčů, bez koncových čárek
// a bez komentářů); zbytek jen zpřístupní JSON jako proměnnou WIDGET_SIZES.
//
// Klíč řádku je „šířka.výška“: šířka small (2×2) | medium (3×2) | wide (4×2), výška compact | tall.
// Pole „note“ je jen poznámka pro lidi, nikdo ji nečte.
//
// Barevný (classic): titleSp nadpis, headlineSp čas přepnutí (noTodaySp výzva bez dat), listSp řádek pod pruhem,
//   barDp pruh, periods úseků v NT, laterPeriods úseků po nejbližším ve VT.
// Ciferník (dial): ringDp kruh, ringLabelSp popisek v kruhu (ringLabelLongSp delší popisek 2×2), ringTimeSp čas v kruhu,
//   titleSp štítek, headlineSp zbývající čas, listSp úseky, periods úseků.
// Odpočet (countdown): titleSp štítek, cornerSp roh, headlinePrefixSp „ještě“, headlineSp odpočet, subSp „do …“,
//   barDp pruh, axisSp osa, listSp varování a kontext bez dat.
// Nízké tvary mají velikosti z 1.4.0; vysoké mají časy a data aspoň 14 sp a osu aspoň 12 sp. Pruh je ve všech
// nízkých i ve všech vysokých tvarech vzhledu stejný (výšku pohledu před Androidem 12 nastaví jen rozložení).
// tallMinHeightDp: výška, od které widget dostane vysoký tvar; minWidthDp: šířka, od které se tvar vzhledu vejde.
const WIDGET_SIZES = {
  "tallMinHeightDp": 165,
  "minWidthDp": {
    "classic": { "medium": 210, "wide": 300 },
    "dial": { "medium": 270, "wide": 315 },
    "countdown": { "medium": 265, "wide": 300 }
  },
  "sizes": {
    "classic": {
      "small.compact": { "titleSp": 20, "headlineSp": 19, "noTodaySp": 16, "listSp": 12, "barDp": 20, "periods": 2, "laterPeriods": 1 },
      "medium.compact": { "titleSp": 20, "headlineSp": 19, "noTodaySp": 16, "listSp": 12, "barDp": 20, "periods": 3, "laterPeriods": 2 },
      "wide.compact": { "titleSp": 20, "headlineSp": 19, "noTodaySp": 16, "listSp": 12, "barDp": 20, "periods": 4, "laterPeriods": 3 },
      "small.tall": { "titleSp": 20, "headlineSp": 20, "noTodaySp": 17, "listSp": 14, "barDp": 26, "periods": 2, "laterPeriods": 1 },
      "medium.tall": { "titleSp": 22, "headlineSp": 24, "noTodaySp": 18, "listSp": 14, "barDp": 26, "periods": 2, "laterPeriods": 1, "note": "3 úseky by se při 210 dp nevešly do 2 řádků" },
      "wide.tall": { "titleSp": 22, "headlineSp": 28, "noTodaySp": 20, "listSp": 16, "barDp": 26, "periods": 4, "laterPeriods": 3 }
    },
    "dial": {
      "small.compact": { "ringDp": 96, "ringLabelSp": 11, "ringLabelLongSp": 9, "ringTimeSp": 18, "titleSp": 11, "headlineSp": 13, "listSp": 12, "periods": 2 },
      "medium.compact": { "ringDp": 104, "ringLabelSp": 10, "ringLabelLongSp": 10, "ringTimeSp": 20, "titleSp": 11, "headlineSp": 15, "listSp": 12, "periods": 2 },
      "wide.compact": { "ringDp": 104, "ringLabelSp": 10, "ringLabelLongSp": 10, "ringTimeSp": 20, "titleSp": 11, "headlineSp": 18, "listSp": 12, "periods": 2, "note": "4×2: větší text vedle kruhu; v 1.4.0 20/13 sp, to se při 150 dp nevešlo (4 řádky úseků přetekly kartu)" },
      "small.tall": { "ringDp": 100, "ringLabelSp": 12, "ringLabelLongSp": 10, "ringTimeSp": 22, "titleSp": 11, "headlineSp": 15, "listSp": 14, "periods": 2 },
      "medium.tall": { "ringDp": 104, "ringLabelSp": 11, "ringLabelLongSp": 11, "ringTimeSp": 22, "titleSp": 12, "headlineSp": 16, "listSp": 14, "periods": 2 },
      "wide.tall": { "ringDp": 120, "ringLabelSp": 12, "ringLabelLongSp": 12, "ringTimeSp": 26, "titleSp": 13, "headlineSp": 18, "listSp": 14, "periods": 2 }
    },
    "countdown": {
      "small.compact": { "titleSp": 11, "cornerSp": 12, "headlinePrefixSp": 13, "headlineSp": 22, "subSp": 12, "barDp": 14, "axisSp": 10, "listSp": 12 },
      "medium.compact": { "titleSp": 11, "cornerSp": 12, "headlinePrefixSp": 15, "headlineSp": 30, "subSp": 13, "barDp": 14, "axisSp": 10, "listSp": 12 },
      "wide.compact": { "titleSp": 11, "cornerSp": 12, "headlinePrefixSp": 15, "headlineSp": 30, "subSp": 13, "barDp": 14, "axisSp": 10, "listSp": 12 },
      "small.tall": { "titleSp": 12, "cornerSp": 14, "headlinePrefixSp": 14, "headlineSp": 24, "subSp": 14, "barDp": 20, "axisSp": 12, "listSp": 14 },
      "medium.tall": { "titleSp": 11, "cornerSp": 14, "headlinePrefixSp": 17, "headlineSp": 34, "subSp": 16, "barDp": 20, "axisSp": 12, "listSp": 14, "note": "štítek 11 sp: jinak se roh při 265 dp nevejde" },
      "wide.tall": { "titleSp": 12, "cornerSp": 14, "headlinePrefixSp": 20, "headlineSp": 40, "subSp": 18, "barDp": 20, "axisSp": 13, "listSp": 15 }
    }
  }
};
