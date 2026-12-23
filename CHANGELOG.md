# Changelog

Each release has a section `## X.Y.Z – date`. Write it for the people installing the app: `**Co je nového**` with Czech bullets first, then `**What's new**` with the same bullets in English.

The notes appear in three places:
- the GitHub release: the Release workflow copies the whole section;
- the app: ⋮ → Co je nového lists the Czech bullets of every release (the APK carries this file);
- the project page: the section Co je nového / What's new lists the bullets in the chosen language.

Changes not released yet go under `## Další verze (nevydáno)` at the top; add that section if it isn't there. Leave the heading as it is: the Release workflow replaces it with the version and the date, and refuses to run when the section is missing, has no bullets, or has a different number of Czech and English ones. The tests name any heading the app can't read.

## Další verze (nevydáno)

**Co je nového**
- Widget i aplikace ukazují vždy český čas, i když je telefon v jiném časovém pásmu: tarif, zbývající čas i přepnutí odpovídají tomu, co platí doma. Správně je i zbývající čas v noci, kdy se na jaře mění čas.
- Stahování časů doběhne, i když aplikaci hned zavřete, a widget pak sám ukáže nové časy.

**What's new**
- The widget and the app always use Czech time, even when the phone is in another time zone: the tariff, the time left and the switch match what applies at home. The time left is also right on the night of the spring clock change.
- A download of the times finishes even if you close the app right away, and the widget then shows the new times by itself.

## 1.6.0 – 2026-12-21

**Co je nového**
- Aplikace říká totéž co widget: „Dnes chybí časy“ a „Časy vypršely“ místo „Dnes chybí data“ a „Data vypršela“.
- Když ČEZ změní vaše časy, aplikace to po dalším stažení řekne: karta stavu napíše „ČEZ změnil vaše časy“ a dotčené dny mají štítek „nové časy“.
- Dole v aplikaci je vidět, kdy se časy stahovaly, a že jde o plán ČEZ: tarif ve skutečnosti přepíná signál HDO v elektroměru.

**What's new**
- The app now words these states like the widget: "Dnes chybí časy" and "Časy vypršely" instead of "Dnes chybí data" and "Data vypršela".
- When ČEZ changes your times, the app tells you after the next download: the status card says "ČEZ změnil vaše časy" and the affected days get a "nové časy" tag.
- The bottom of the app shows when the times were downloaded, and that they are ČEZ's plan: the tariff is actually switched by the HDO signal at the meter.

## 1.5.0 – 2026-12-21

**Co je nového**
- Widget lépe využije vyšší plochu, třeba 4×2 na telefonech Samsung s Androidem 12 a novějším: větší časy, úseky a data, obsah sahá od horního k dolnímu okraji a nic se neořízne.
- Barevný má široké rozložení 4×2 a vypíše v něm víc úseků NT. Odpočet má na vysoké ploše 4×2 větší odpočet.
- Při velkém písmu v systému widget zvolí menší rozložení, ve kterém se text vejde celý.
- Ciferník nezalomí zbývající čas uprostřed („ještě 1 h / 25 min“).
- Co je nového v aplikaci: odrážky jsou zase pod sebou, už neujíždějí každá o kus víc doprava.

**What's new**
- The widget makes better use of taller space, such as 4×2 on Samsung phones with Android 12 and newer: larger times, periods and dates, content reaching from the top to the bottom edge, and nothing cut off.
- Barevný has a wide 4×2 layout that lists more low-tariff periods. On a tall 4×2, Odpočet shows a larger countdown.
- With a large system font, the widget picks a smaller layout in which the text fits in full.
- Ciferník no longer breaks the remaining time in the middle ("ještě 1 h / 25 min").
- Co je nového in the app: the bullets line up again instead of each one moving further to the right.

## 1.4.0 – 2026-12-21

**Co je nového**
- V aplikaci najdete změny všech verzí: nabídka ⋮ → Co je nového, nebo odkaz dole na obrazovce. Funguje i bez internetu.
- Stránka projektu ukazuje změny v posledních verzích, česky i anglicky.

Instalace: otevřete stažený soubor a klepněte na Instalovat. Nic se nemaže a stažené časy zůstanou.

**What's new**
- The app lists the changes in every version: ⋮ menu → Co je nového, or the link at the bottom of the screen. It works offline.
- The project page shows the changes in the latest versions, in Czech and English.

To update, open the downloaded file and tap Install. Nothing is uninstalled and the downloaded times stay.

## 1.3.0 – 2026-12-20

**Co je nového**
- Dva nové vzhledy widgetu. Přepnete je v aplikaci v nabídce ⋮ → Vzhled widgetu:
  - **Ciferník**: tmavý, celý den jako kruh, uprostřed čas dalšího přepnutí, vedle zbývající čas a další úseky NT.
  - **Odpočet**: světlý, velký zbývající čas („ještě 1 h 25 min“) a lišta dne s hodinami.
  - Původní vzhled zůstává jako **Barevný** a je nastavený, dokud nevyberete jiný.
- Widget ukazuje jen nadcházející úseky NT („Další NT: …, +5 další“), ne celý den. Vejde se tak i den s mnoha přepnutími; celý den je vidět na liště.
- I velmi krátký úsek NT (např. 15 minut) je na liště vidět.
- **Barevný** při vysokém tarifu řekne nejbližší NT jednou, pod nadpisem („NT 20:00–22:00“), a dole jen to, co přijde po něm („Pak NT: …“). Čas je větší a tučnější.
- **Odpočet** při nízkém tarifu ukazuje vpravo nahoře další úsek NT; čas přepnutí je pod velkým odpočtem.
- Malý widget (2×2) je přehlednější: Ciferník píše v kruhu „NT do“ nebo „VT do“ a upozorní, když data končí, Odpočet má víc místa a nic se neořízne.
- Když časy chybí nebo vypršely, widget řekne, co se stalo, a pod tím, co udělat („Časy vypršely – Klepněte a obnovte“). Barevný přidá i kontext: do kdy časy platily, nebo odkdy zase jsou.
- **Ciferník** ve velikosti 4×2 má větší text vedle kruhu.
- Tmavší zelená a šedá: texty ve widgetu jsou lépe čitelné (kontrast podle WCAG AA). Zelená se změnila i v aplikaci.
- Widget pozná svou skutečnou velikost: na Androidu 12 a novějším si spouštěč vybere rozložení, které se vejde, i po změně velikosti nebo otočení. Widget 3×2 tak nedostane stísněné rozložení pro 2×2 a 4×2 má větší text.
- Všechny tři vzhledy říkají totéž stejnými slovy: když časy chybí nebo vypršely, každý vzhled řekne, do kdy platily, odkdy zase jsou, nebo že ke stažení stačí EAN z vyúčtování.
- Když data končí, Odpočet a Ciferník to řeknou jen jednou.
- Simulátor na webu ukazuje widget přesně jako telefon: stejné velikosti, texty a zaokrouhlení zbývajícího času.
- Když vyjde nová verze, aplikace to při otevření ukáže a nabídne stažení.
- Dole v aplikaci je odkaz na stránku projektu s návodem.
- Chybu nebo nápad pošlete odkazem dole v aplikaci. Otevře se e-mail s vyplněnou verzí aplikace a telefonem, stačí dopsat zprávu.

Instalace: otevřete stažený soubor a klepněte na Instalovat. Nic se nemaže a stažené časy zůstanou.

**What's new**
- Two new widget looks. Switch them in the app under the ⋮ menu → Vzhled widgetu:
  - **Ciferník** (dial): dark, the whole day as a ring with the next switch time in the middle, plus the time left and the next low-tariff periods.
  - **Odpočet** (countdown): light, a big time-left figure ("ještě 1 h 25 min") and the day bar with an hour scale.
  - The original look stays as **Barevný** (coloured) and is used until you pick another one.
- The widget lists only the upcoming low-tariff periods ("Další NT: …, +5 další"), not the whole day, so busy days with many switches fit. The bar still shows the whole day.
- Even a very short low-tariff period (e.g. 15 minutes) is visible on the bar.
- In high tariff, **Barevný** names the next low-tariff period once, under the title ("NT 20:00–22:00"), and below lists only what comes after it ("Pak NT: …"). The time is larger and bolder.
- In low tariff, **Odpočet** shows the next low-tariff period in the top corner; the switch time now sits under the big countdown.
- The small widget (2×2) is clearer: Ciferník says "NT do" or "VT do" inside the ring and warns when the data is running out; Odpočet has more room and nothing is cut off.
- When the times are missing or have expired, the widget says what happened and, below it, what to do ("Časy vypršely – Klepněte a obnovte"). Barevný also says until when the times were valid, or from when they start again.
- **Ciferník** at 4×2 has larger text next to the ring.
- Darker green and grey make the widget text easier to read (WCAG AA contrast). The green changed in the app too.
- The widget knows its real size: on Android 12 and newer the launcher picks the arrangement that fits, also after a resize or a rotation. A 3×2 widget no longer gets the cramped 2×2 arrangement, and 4×2 gets the larger text.
- All three looks say the same thing in the same words: when the times are missing or have expired, every look says until when they were valid, from when they start again, or that the EAN from your bill is all you need to download them.
- When the data is running out, Odpočet and Ciferník say so only once.
- The web simulator shows the widget exactly as the phone does: the same sizes, texts and rounding of the time left.
- When a new version is out, the app says so when opened and offers the download.
- The bottom of the app links to the project page with the install guide.
- Send a bug or an idea from the link at the bottom of the app. It opens an email with the app version and phone filled in; just add your message.

To update, open the downloaded file and tap Install. Nothing is uninstalled and the downloaded times stay.

## 1.2.0 – 2026-12-18

**Co je nového**
- Nový vzhled aplikace: nahoře je vždy karta se stavem, pod ní kalendář. Formulář pro stažení je karta s přehlednými poli a tlačítky.
- Když časy docházejí nebo chybí, přesune se formulář nahoru a karta stavu upozorní „Data jen do …“.
- Uplynulá část dne na liště vybledne, ve widgetu i v kalendáři.
- Součet hodin nízkého tarifu je vedle lišty dne, takže se do obrazovky vejde víc dní.
- Ve widgetu se řádek „Dnes NT“ už nezalomí uprostřed času.
- Zprávy po stažení mají správnou barvu (úspěch zeleně, chyba červeně) a u EAN je nápověda, kde ho najdete.
- Náhled ve výběru widgetů ukazuje lištu dne; na Androidu 12 a novějším má widget stejné rohy jako ostatní.

Instalace: otevřete stažený soubor a klepněte na Instalovat. Nic se nemaže a stažené časy zůstanou.

**What's new**
- A new look for the app: the status card is always at the top, with the calendar below it. The download form is a card with clearer fields and buttons.
- When the times are running out or missing, the form moves to the top and the status card warns "Data jen do …".
- The part of the day that has passed fades on the bar, in the widget and in the calendar.
- The day's total low-tariff hours sit next to its bar, so more days fit on the screen.
- The widget's "Dnes NT" line no longer breaks in the middle of a time.
- Download messages have the right colour (success green, error red), and the EAN field says where to find it.
- The widget picker preview shows the day bar; on Android 12 and newer the widget has the same corners as other widgets.

To update, open the downloaded file and tap Install. Nothing is uninstalled and the downloaded times stay.

## 1.1.0 – 2026-12-18

**Co je nového**
- Když ČEZ nezveřejní časy na dnešek, widget zoranžoví („Dnes chybí časy – klepněte a obnovte“) a o půlnoci se sám vrátí, jakmile data pokračují.
- Upozornění „Data jen do …“ přijde poslední den dat a také den před chybějícím dnem.
- Přepnutí v noci, kdy se mění čas na letní, už nepřijde o hodinu pozdě.
- EAN se už nezálohuje do Googlu.
- Dole v aplikaci je vidět její verze.

Instalace: otevřete stažený soubor a klepněte na Instalovat. Nic se nemaže a stažené časy zůstanou.

**What's new**
- If ČEZ didn't publish today's times, the widget turns orange ("Dnes chybí časy") and switches back by itself at midnight once the data continues.
- The "Data jen do …" warning comes on the last day of data, and also the day before a missing day.
- A switch during the spring clock change no longer fires an hour late.
- The EAN is no longer included in Google backup.
- The app screen shows its version.

To update, open the downloaded file and tap Install. Nothing is uninstalled and the downloaded times stay.

## 1.0 – 2026-12-18

The first build, shared directly with friends as a file. It isn't on GitHub Releases.
