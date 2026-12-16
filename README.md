# TheSpearMace's Donutmod - Ultimate Edition 2.0 (build 3.0.0)  -  Fabric, Minecraft 26.3

Lees ook: KNOWN_LIMITATIONS.md, FEATURES.md, TEST_RESULTS.md, CHANGELOG.md.

## De jar maken (aanbevolen: een NIEUWE repo, dan zitten er geen oude bestanden tussen)
1. Ga naar github.com -> rechtsboven **+ -> New repository**. Naam bijvoorbeeld `donutmod3`. Maak hem aan met **Create repository**.
2. Klik op **uploading an existing file**.
3. Pak deze zip uit. Open de map `TheSpearMaces-Donutmod-3.0`. Selecteer daarin **alles** (`Ctrl + A`) en sleep het naar GitHub.
   Je moet ook de verborgen map `.github` meenemen (Windows: Beeld -> Verborgen items aan; Mac: `Cmd + Shift + .`).
4. Klik onderaan op **Commit changes**.
5. Tabblad **Actions** -> wacht op het groene vinkje -> onderaan **Artifacts** downloaden -> uitpakken.
6. Gebruik `TheSpearMaces-Donutmod-3.0.0.jar` (de jar met `-sources` laat je weg).
Faalt de build? Stuur de rode foutregels.

## Installeren
- Fabric Loader + Fabric API voor 26.3, Java 25.
- **Verwijder alle oude `donuthud-*.jar` en `TheSpearMaces-*.jar` uit `.minecraft/mods`.** Zet alleen de nieuwe jar erin.
- In het menu staat bovenin `build 3.0.0` als je de goede draait.

## Gebruiken
- Menu: **\** (backslash) of `/dhud`. De toets verander je onder Options -> Controls -> Key Binds -> *TheSpearMace's Donutmod*.
- Alles in het menu is een gewone Minecraft-knop: klik links in de zijbalk op een pagina, gebruik `< Prev` / `Next >` onderaan voor meer opties.
- **TikTok**: pagina *TikTok LIVE* -> typ je naam in het tekstvak -> **Connect**. Eerst Node.js (nodejs.org, LTS) installeren.
- **Giveaway**: pagina *Games* -> Giveaway -> kijkers typen `!join` -> *Start / draw / flip*.
- **Pay Confirm**: pagina *Pay Confirm* -> aan. Daarna houdt de mod jouw `/pay` vast tot je **Y** of **N** drukt.
- **Panelen verplaatsen**: pagina *HUD & Layout* -> sub-pagina 2 en 3 (-/+ knoppen).
- **Profit HUD testen**: typ `/dhud test`. **Betaling niet geteld?** Kopieer de regel uit de chat en typ `/dhud line <die regel>`.
- Zonder klikken kan het ook: `/dhud toggle hud`, `/dhud sky 6`, `/dhud theme 0`, `/dhud goal 1000000`, `/dhud tiktok connect jouwnaam`, `/dhud game race`.
