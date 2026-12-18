# HDO widget – nízký tarif ČEZ na ploše Androidu

Widget na plochu, který ukazuje, jestli teď běží **nízký tarif (NT)**, kdy se přepne a jak vypadá dnešní den. Aplikace k němu má kalendář časů NT na celý stažený týden.

Časy bere z veřejné stránky „Časy spínání HDO“ ČEZ Distribuce. Ta je zveřejňuje zhruba týden dopředu a při každém stažení chce opsat kód z obrázku. Jednou týdně proto kód opíšete v aplikaci a zbytek týdne widget ukazuje NT sám.

> Neoficiální aplikace, není spojena s ČEZ Distribuce. EAN se ukládá jen v telefonu a posílá se jen na stránku ČEZ.

## Instalace

Návod pro telefon (Samsung): [navod-instalace.pdf](navod-instalace.pdf) nebo [navod-instalace.html](navod-instalace.html).

## Simulátor

[demo/index.html](demo/index.html) je interaktivní simulátor widgetu a aplikace v prohlížeči: posunujete čas a přepínáte scénáře dat (čerstvá, končící, vypršelá data, chybějící den). Výpočet je přepsaný z Java kódu a musí s ním zůstat ve shodě.

## Sestavení

Potřebujete JDK 17+ a Android SDK (cesta v `local.properties`, ten se necommituje).

```sh
./gradlew testDebugUnitTest assembleRelease
```

Release se podepisuje klíčem ze složky `signing/` (`keystore.properties` + `.jks`). Ta v repozitáři **není** a nesmí být. Bez ní vznikne nepodepsané `app-release-unsigned.apk`.

## Kód

Čistá Java bez závislostí, minSdk 26.

| Soubor | Co dělá |
|---|---|
| `CezApi` | stažení kódu z obrázku a časů NT od ČEZ |
| `HdoStore` | uložené řádky, EAN a zvolený signál |
| `HdoSchedule` | rozvrh NT po dnech: je teď NT, další přepnutí, díry v datech |
| `TariffStatus` | stav pro widget i kalendář: text, kdy překreslit, končící data |
| `TariffBar` | kreslení pruhu dne (widget i kalendář) |
| `HdoWidget`, `WidgetAlarms` | widget a plánování překreslení (přepnutí, půlnoc, čára „teď“) |
| `HdoCalendar`, `MainActivity` | obrazovka aplikace s kalendářem |
