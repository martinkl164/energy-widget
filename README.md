**Česky** · [English](README.en.md)

# Widget HDO: kdy běží levná elektřina

Widget na plochu Androidu pro zákazníky ČEZ Distribuce s **HDO** (hromadné dálkové ovládání, dvoutarifní sazba). Ukazuje, jestli teď běží **nízký tarif (NT)**, kdy se příště přepne a celý dnešní rozvrh na první pohled.

<p align="center">
  <img src="docs/img/widget-day.gif" width="456" alt="Celý den na ploše: widget je během nízkého tarifu zelený a během vysokého tmavý, čára „teď“ se posouvá po liště">
</p>

<p align="center">
  <b><a href="https://martinkl164.github.io/energy-widget/">Stránka projektu</a></b> ·
  <b><a href="https://martinkl164.github.io/energy-widget/demo/">Vyzkoušet simulátor</a></b> ·
  <b><a href="https://github.com/martinkl164/energy-widget/releases/latest/download/hdo-widget.apk">Stáhnout APK</a></b> ·
  <a href="navod-instalace.pdf">Návod k instalaci (PDF)</a>
</p>

## Co umí

Časy spínání se mění každý den a ČEZ je zveřejňuje jen asi týden dopředu, a to za CAPTCHA kódem. Aplikace proto vystačí s **jednou krátkou návštěvou týdně**:

1. **Jednou týdně opište kód.** Zadejte EAN (z faktury za elektřinu) a znaky z obrázku. Aplikace stáhne časy vašeho signálu HDO na dalších ~7 dní.
2. **Widget se přepíná sám.** Naplánuje si překreslení na každé přepnutí a na půlnoc, takže zezelená přesně ve chvíli, kdy začne nízký tarif, a internet k tomu nepotřebuje. Na Androidu 12 a novějším k tomu potřebuje oprávnění k přesným alarmům (aplikace na něj ukáže tlačítko); bez něj se může přepnout o pár minut později.
3. **Poslední den dat upozorní.** Stejně tak den před dnem, který ČEZ nezveřejnil. Klepněte na widget, opište nový kód a je hotovo.

## Widget

Widget má tři vzhledy. Vyberete je v aplikaci v nabídce ⋮ → Vzhled widgetu; volba platí pro všechny widgety na ploše.

<p align="center">
  <img src="docs/img/looks.png" width="840" alt="Tři vzhledy widgetu 4×2 na vysoké ploše při nízkém tarifu: Barevný (zelená karta s lištou dne), Ciferník (tmavá karta s 24h kruhem a časem 14:30) a Odpočet (světlá karta s velkým „ještě 1 h“)">
</p>

- **Barevný**: celá karta v barvě tarifu, lišta dne a další úseky NT (původní vzhled).
- **Ciferník**: tmavá karta, celý den jako kruh s časem dalšího přepnutí, vedle zbývající čas a další úseky.
- **Odpočet**: světlá karta, velký zbývající čas, pod ním čas přepnutí a lišta dne s hodinami.

Každý vzhled má rozložení pro šířku 2×2, 3×2 a 4×2, každé v nízké a vysoké podobě. Nízká je pro spouštěče s nízkými buňkami (Pixel), vysoká pro vyšší plochu (Samsung One UI, 4×3 a větší): větší časy a data, obsah sahá od horního k dolnímu okraji. Na Androidu 12 a novějším si spouštěč sám vybere tu, která se do widgetu vejde, i po změně velikosti nebo otočení. Starší Android má jedno rozložení pro obě otočení, tak se řídí nižší výškou (na šířku), aby se widget vešel v obou. Při velkém písmu v systému dostane widget menší rozložení, ve kterém se text vejde celý.

Níže je Barevný. Lišta je dnešek od půlnoci do půlnoci: světlé úseky jsou nízký tarif, černobílá čára je teď.

| Běží nízký tarif | Vysoký tarif |
|---|---|
| <img src="docs/img/state-low.png" width="400" alt="Zelený widget: NÍZKÝ TARIF, do 14:30"> | <img src="docs/img/state-high.png" width="400" alt="Tmavý widget: Vysoký tarif, NT 20:00–22:00"> |
| **Data docházejí**: spodní řádek žádá o obnovení | **Vypršelo**: klepnutím stáhnete nové časy |
| <img src="docs/img/state-ending.png" width="400" alt="Zelený widget s upozorněním Data jen do 18. 12."> | <img src="docs/img/state-expired.png" width="400" alt="Oranžový widget: Časy vypršely, Klepněte a obnovte, Platily do 16. 12."> |

## Aplikace

<img src="docs/img/app-calendar.png" width="300" align="right" alt="Obrazovka aplikace: karta se stavem a kalendář časů nízkého tarifu na sedm dní">

Klepnutím na widget otevřete aplikaci: co běží teď a pak karta pro každý den s úseky nízkého tarifu a celkovým počtem hodin.

- Dnešní uplynulé úseky jsou přeškrtnuté, právě běžící je zvýrazněný. Uplynulá část dne na liště vybledne, ve widgetu i v aplikaci.
- S platnými časy je kalendář hned nahoře. Když časy docházejí nebo chybí, je nahoře formulář pro stažení a karta stavu na to upozorní.
- Víkendy jsou podbarvené; den, který ČEZ nezveřejnil, ukazuje „chybí data“. Když je to dnešek, widget zoranžoví a požádá o obnovení.
- Máte víc signálů HDO (bojler, topení)? Vyberte ten, který má widget sledovat.
- Časy jsou plán ČEZ Distribuce. Tarif ve skutečnosti přepíná signál HDO v elektroměru a ČEZ smí pásmo nízkého tarifu kdykoliv posunout (celková délka zůstává). Když nové stažení přinese jiné časy, karta stavu napíše „ČEZ změnil vaše časy“ a dotčené dny dostanou štítek „nové časy“. Dole je vidět, kdy se časy stahovaly.
- Z telefonu odchází jen váš EAN, a to jen na ČEZ.

<br clear="right">

## Vyzkoušejte v prohlížeči

[Simulátor](https://martinkl164.github.io/energy-widget/demo/) používá stejnou logiku jako aplikace. Můžete posouvat čas nebo přehrát celý den, přepínat scénáře dat (čerstvá, končí dnes, vypršela, po instalaci, chybí zítřek, chybí dnešek, den s mnoha přepnutími, ČEZ změnil časy), vzhledy, šířky a výšky widgetu a vyzkoušet si stažení s falešnou CAPTCHA.

[![Simulátor: telefon s widgetem vedle ovládání času a scénářů](docs/img/simulator.png)](https://martinkl164.github.io/energy-widget/demo/)

## Instalace

**Stažení:** [hdo-widget.apk](https://github.com/martinkl164/energy-widget/releases/latest/download/hdo-widget.apk) (vždy nejnovější verze, Android 8+). Všechny verze a co se v nich změnilo najdete v [Releases](https://github.com/martinkl164/energy-widget/releases). Aplikace sama ukáže, když vyjde nová verze. Chybu nebo nápad pošlete odkazem dole v aplikaci, nebo e-mailem na support@hopsell.app.

Návod krok za krokem pro telefony Samsung: [PDF](navod-instalace.pdf) · [web](https://martinkl164.github.io/energy-widget/navod-instalace.html). Anglicky: [PDF](install-guide.pdf) · [web](https://martinkl164.github.io/energy-widget/install-guide.html). APK se instaluje ze souboru, ne z Obchodu Play.

> [!WARNING]
> **Instalací ze souboru vypínáte část ochrany telefonu.** Abyste mohli APK nainstalovat, musíte na Samsungu vypnout **Automatické blokování** (Auto Blocker) a u aplikace, ze které soubor otevíráte, povolit **instalaci neznámých aplikací**. Dokud jsou vypnuté, je telefon méně chráněný před škodlivými aplikacemi.
>
> - Vypínejte je jen na dobu instalace a **hned potom obojí zase zapněte** (krok 5 návodu). Nainstalovaná aplikace funguje i se zapnutou ochranou.
> - Google Play Protect nechte zapnutý.
> - APK stahujte jen z [Releases](https://github.com/martinkl164/energy-widget/releases) tohoto repozitáře, nebo ho mějte přímo od autora. Nikdy neinstalujte APK od někoho, koho neznáte.
>
> Děláte to na vlastní riziko. Viz [Vyloučení odpovědnosti](#vyloučení-odpovědnosti).

## Sestavení

Potřebujete JDK 17+ a Android SDK (cesta v `local.properties`, který není v repozitáři).

```sh
./gradlew testDebugUnitTest assembleRelease
```

Release build se podepisuje klíčem ve složce `signing/` (`keystore.properties` + `.jks`). Ta složka **není** v repozitáři a nikdy tam nesmí být. Bez ní vznikne nepodepsaný `app-release-unsigned.apk`. Lokální build má verzi `0.0.0-dev`. Aby šel nainstalovat přes vydanou verzi, zadejte vyšší, než je poslední vydání, např. po 1.6.0 `-PappVersion=1.6.1`.

## Vydání

Verze má tvar `X.Y.Z`, každá část 0–99. Verze se nebere ze souboru, ale z vydání: `versionName` je `X.Y.Z` a `versionCode` je `X*10000 + Y*100 + Z`. Každá vyšší verze se tak nainstaluje přes předchozí.

1. Změny zapisujte průběžně do [CHANGELOG.md](CHANGELOG.md) pod `## Další verze (nevydáno)`, nejdřív česky, pak anglicky, v obou jazycích stejný počet odrážek. Když tam ta sekce není, přidejte ji nahoru. Verzi ani datum nepište. Odrážky ukazuje i aplikace (⋮ → Co je nového) a stránka projektu.
2. Na GitHubu otevřete **Actions › Release › Run workflow** a spusťte. Nic se nepíše: workflow zvýší prostřední číslo poslední verze (1.6.0 → 1.7.0). Pro malou opravu vyberte `last` (1.6.1), pro velké vydání `first` (2.0.0).
3. Workflow doplní do changelogu verzi a dnešní datum, spustí testy, sestaví a podepíše APK a ověří, že je podepsané klíčem HDO. Teprve pak uloží changelog do `main`, vytvoří tag `vX.Y.Z`, zveřejní vydání se soubory `hdo-widget-X.Y.Z.apk` a `hdo-widget.apk` a nechá znovu sestavit stránku projektu. Odkazy ke stažení vedou vždy na nejnovější vydání.
4. Číslo vydané verze najdete v souhrnu běhu. Dejte vědět kamarádům. Aplikace ukazuje svou verzi dole na obrazovce.

Když je něco špatně (chybí odrážky, neprojdou testy, někdo mezitím pushnul do `main`), workflow skončí dřív, než cokoli zveřejní, a napíše proč. Opravte to a spusťte ho znovu. Když selže až zveřejnění, spusťte ho také znovu: vydá stejnou verzi.

Testy se spouští i při pushi do `main` a u pull requestů, pokud se nemění jen dokumenty (`.github/workflows/test.yml`).

### Jednorázové nastavení: tajné údaje pro podpis

V **Settings › Environments** vytvořte prostředí `release`. V části *Deployment branches and tags* zvolte **Selected branches** a přidejte `main`. Pak přidejte tyto tajné údaje (environment secrets):

| Secret | Hodnota |
|---|---|
| `KEYSTORE_BASE64` | soubor `.jks` jako base64: `base64 -w0 signing/hdo-release.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("signing\hdo-release.jks"))`) |
| `KEYSTORE_PASSWORD` | `storePassword` ze `signing/keystore.properties` |
| `KEY_ALIAS` | `keyAlias` ze stejného souboru |
| `KEY_PASSWORD` | `keyPassword` ze stejného souboru |

Složku `signing/` mějte zálohovanou mimo počítač. Když se klíč ztratí, žádná aktualizace se přes aplikaci nenainstaluje a všichni ji budou muset odinstalovat a nainstalovat znovu.

Obrázky do README se nahrávají ze simulátoru: `python tools/capture_images.py .`

## Kód

Čistá Java, žádné závislosti, Android 8+ (minSdk 26).

| Soubor | Co dělá |
|---|---|
| `TimesDownload` | celé stažení: kontrola EAN a kódu, dotaz, uložení, zpráva a nový kód; obrazovka jen ukazuje jeho stav; bez Androidu, testuje se |
| `CezSession`, `CezApi` | jedna relace s ČEZ (jeden obrázek s kódem, jeden pokus) a její podoba přes HTTP |
| `CezResponse` | přečte odpověď ČEZ: řádky časů, nebo chyba s českým textem; bez sítě a Androidu, testuje se |
| `SignalRow` | jeden řádek časů (signál, datum, časy), čtený z odpovědi ČEZ i z uložených dat |
| `ScheduleSource` | uložené řádky, EAN a vybraný signál; rozvrh z nich parsuje jednou a drží ho; po změně nechá překreslit widget; bez Androidu, testuje se |
| `ScheduleChanges` | dny, kterým nové stažení změnilo časy (testuje se přes `ScheduleSource`) |
| `HdoStore` | soubor s uloženými daty v telefonu: vzhled widgetu, kontrola verze a úložiště pro `ScheduleSource` |
| `HdoPrefs` | všechny klíče souboru s uloženými daty na jednom místě; existující se nemění, hlídá to test |
| `HdoSchedule` | úseky nízkého tarifu po dnech: běží teď, další přepnutí, mezery v datech |
| `TariffClock` | český čas pro widget i aplikaci v libovolném pásmu telefonu: co je teď, kolik minut zbývá a kdy čas z rozvrhu nastane; bez Androidu, testuje se |
| `TariffStatus` | jeden stav pro widget i kalendář: text, další překreslení, docházející data |
| `TariffBar` | kreslí lištu dne; zná všechny její vzhledy (Barevný, Odpočet, kalendář) |
| `WidgetStyle` | vzhledy widgetu (Barevný, Ciferník, Odpočet) a jejich uložené klíče |
| `WidgetModel` | co widget ukáže: tvar podle šířky a výšky (2×2, 3×2, 4×2 × nízký, vysoký), texty, viditelnost a velikosti písma, pruhu a kruhu z tabulky pro každý vzhled, a obraz dne pro lištu a kruh i s textem pro čtečku; bez Androidu, testuje se |
| `WidgetLayout` | které rozložení patří ke vzhledu a tvaru |
| `TariffDial` | kreslí 24h kruh vzhledu Ciferník |
| `HdoWidget`, `WidgetAlarms` | přenese model do widgetu a plánuje překreslení (přepnutí, půlnoc, čára „teď“; Ciferník a Odpočet každou minutu) |
| `CalendarModel` | co ukáže obrazovka aplikace: karta stavu, dny, patička; bez Androidu, testuje se |
| `HdoCalendar`, `MainActivity` | obrazovka aplikace s kalendářem |
| `Changelog`, `ChangelogActivity` | čte CHANGELOG.md a ukazuje ho v aplikaci jako Co je nového |
| `UpdateCheck` | odkazy na projekt a dotaz na GitHub, jestli nevyšla nová verze |
| `Feedback` | předvyplněný e-mail autorovi, bez EAN a údajů z ČEZ |
| `HdoFormat`, `Segment` | české texty časů a dat; jeden úsek nízkého tarifu ve dni |

`demo/index.html` je ruční přepis stejné logiky do JavaScriptu a drží se v souladu s kódem v Javě. Hlídá to CI: unit testy zapíšou zlaté soubory do `app/src/test/fixtures` a `node tools/check_demo.mjs` ověří, že simulátor dá pro každý scénář stejné texty a velikosti. Stejně `node tools/check_changelog.mjs` hlídá, že stránka projektu (`index.html`) čte changelog jako aplikace.

## Vyloučení odpovědnosti

Jde o neoficiální hobby projekt, který není spojen s ČEZ Distribuce ani jí podporován. Časy pocházejí z její veřejné stránky „Časy spínání HDO“ a zobrazují se jen pro informaci. Mohou být opožděné, chybné nebo chybět; závazný je rozvrh zveřejněný ČEZ Distribuce.

Aplikace i tento kód se poskytují **„tak, jak jsou“, bez jakékoli záruky**, výslovné či předpokládané. Instalujete a používáte je **na vlastní riziko**. Autor neodpovídá za žádnou škodu ani ztrátu vzniklou jejich použitím, včetně škody na telefonu nebo datech, bezpečnostních problémů způsobených vypnutím ochrany telefonu kvůli instalaci aplikace a nákladů na elektřinu.

## Licence

[MIT](LICENSE).
