# 📅 Kalendae

**Offline, személyes naptár Androidra. Nincs internet engedély, nincs követés.**

A név a római naptár *kalendae* szavából ered, amely a hónap első napját jelölte.

[![Legfrissebb kiadás](https://img.shields.io/github/v/release/kalmar-imre-ai/naptar)](https://github.com/kalmar-imre-ai/naptar/releases/latest)
![Platform: Android](https://img.shields.io/badge/platform-Android-3DDC84)

<p align="center">
  <img src="docs/screenshot.png" alt="A Kalendae főképernyője" width="300">
</p>

## ✨ Főbb jellemzők

- 🔒 **Adatvédelem:** nincs internet engedély és nincs követés
- 📱 **Helyi adattárolás:** az adataid csak a telefonodon vannak
- 🗓️ **Havi nézet:** hétfővel induló rács, hétszámokkal; a hónapok között nyilakkal vagy ujjal húzva lehet lépkedni
- 🔁 **Ismétlődő bejegyzések:** naponta, hetente, havonta, negyedévente vagy évente
  - az ismétlés vége: örökké, egy megadott napig, vagy megadott számú alkalommal
  - a hónap 29–31. napjára eső ismétlés a rövidebb hónapokban az utolsó napra esik
- 🗑️ **Szelektív törlés:** ismétlődő bejegyzésnél törölhető csak az adott előfordulás, az összes korábbi, vagy a teljes sorozat
- ⏰ **Emlékeztetők:** pontos időzítésű hangjelzés szundi és elvetés gombbal; az értesítésre koppintva megnyílik az app
- 🇭🇺 **Ünnepnapok:** magyar ünnepnapok és munkaszüneti napok (Nagypéntek, Húsvét és Pünkösd minden évre kiszámolva)
- 💾 **Biztonsági mentés:** a bejegyzések fájlba menthetők és visszatölthetők, az app jelzi, mikor volt az utolsó mentés

## 📥 Telepítés

Android 8.0 vagy újabb rendszer szükséges.

### Közvetlen letöltés

1. Töltsd le a legutóbbi `.apk` fájlt a [Releases](https://github.com/kalmar-imre-ai/naptar/releases/latest) oldalról.
2. Nyisd meg a telefonon.
3. Ha kéri a telefon, engedélyezd az ismeretlen forrásból való telepítést.

### Obtainiumon keresztül

Add hozzá a tárolót az [Obtainium](https://github.com/ImranR98/Obtainium) alkalmazásban:

```
https://github.com/kalmar-imre-ai/naptar
```

## 💾 Adatok és biztonsági mentés

Az alkalmazás nem használja az Android automatikus mentését, ezért az adatok **az app eltávolításakor vagy telefoncserénél elvesznek**. Ezért érdemes időnként a **Mentés** gombbal fájlba menteni a bejegyzéseket, és új telefonon a **Betöltés** gombbal visszatölteni őket. A betöltés összefésüli a mentést a meglévő bejegyzésekkel: az azonos azonosítójú bejegyzések felülíródnak, a többi megmarad.

## 🔐 Aláírás ellenőrzése

Az alkalmazás aláírásának SHA256 ujjlenyomata:

```
E4:97:4B:01:28:AD:DD:A0:6C:EA:56:AE:4A:13:0D:C5:E6:C1:10:8C:1E:CE:F3:64:E3:5B:76:D9:DF:A8:50:E6
```

## 🛠️ Saját építés

Szükséges: JDK 17, Android SDK és Gradle 8.7.

```
gradle assembleDebug
```

Az elkészült APK az `app/build/outputs/apk/debug/` mappában lesz. A kiadás (aláírt APK) a GitHub Actions **Build APK** munkafolyamatával készül kézi indításra, a kulcsot a repository titkaiból olvassa.

Minden feltöltésnél a **Check** munkafolyamat lefuttatja az egységteszteket és lefordítja az alkalmazást. A tesztek az ismétlődési szabályokat ellenőrzik, helyben így futtathatók:

```
gradle testDebugUnitTest
```

## ⚠️ Megjegyzés

Ez egy kísérleti, személyes célú alkalmazás. Az emlékeztetők pontos időzítésűek, de egyes telefongyártók agresszív akkumulátor-takarékossága ettől még késleltetheti őket. Érdemes egyszer kipróbálni egy emlékeztetőt, és ha késik, az app akkumulátor-beállításainál kivenni a korlátozásból.

A magyar ünnepnapok listája nem tartalmazza az áthelyezett munkanapokat.

## 📄 Licenc

MIT licenc, részletek a [LICENSE](LICENSE) fájlban.
