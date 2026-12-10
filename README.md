# TikTok Auto-Scroll

Kleine Android-App ohne Werbung, ohne In-App-Käufe und ohne Internetzugriff. Sie wischt in TikTok nach einer einstellbaren Zeit automatisch zum nächsten Video.

## Funktionen

- Intervall von 2 bis 120 Sekunden, optional mit leichter Zufallsabweichung (±20 %)
- Schwebender Steuerknopf in TikTok mit Countdown
  - antippen: Start/Pause
  - lange drücken: sofort zum nächsten Video
  - ziehen: verschieben (Position wird gespeichert)
- Wischst du selbst, beginnt der Countdown von vorn (abschaltbar)
- Pausiert automatisch, wenn TikTok nicht im Vordergrund ist oder der Bildschirm ausgeht
- Funktioniert auf Innen- und Außendisplay von Foldables

## APK bauen lassen (ohne Android Studio)

1. Auf GitHub ein neues Repository anlegen, z. B. `tiktok-autoscroll`.
2. Den gesamten Inhalt dieses Ordners hochladen, **einschließlich** des Ordners `.github` und der Datei `signing.keystore.b64`.
3. Unter **Actions** läuft der Bau automatisch an (dauert ca. 3 Minuten).
4. Danach liegt die fertige `TikTokAutoScroll.apk` unter **Releases** zum Herunterladen bereit.

## Installation und Einrichtung

1. APK auf dem Handy öffnen und installieren (Installation aus unbekannten Quellen erlauben).
2. App öffnen, **Bedienungshilfen öffnen** antippen, unter *Installierte Apps* „Auto-Scroll“ einschalten.
3. Ist der Schalter ausgegraut (Android 13 und neuer bei selbst installierten Apps): **App-Infos öffnen**, oben rechts ⋮ antippen, **Eingeschränkte Einstellungen zulassen**, dann Schritt 2 wiederholen.
4. TikTok öffnen und den Steuerknopf antippen.

## Technik

Die App nutzt einen Android-Bedienungshilfedienst (`AccessibilityService`). Er erkennt, ob TikTok im Vordergrund ist, und führt eine Wischgeste von unten nach oben aus. Inhalte werden nicht ausgelesen oder gespeichert. Unterstützte Pakete: `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill`, `com.zhiliaoapp.musically.go`.

Der Signaturschlüssel liegt Base64-kodiert als `signing.keystore.b64` bewusst im Repository, damit jede neu gebaute Version sich über die vorherige installieren lässt. Er dient nur dem privaten Sideloading.

Mindestversion: Android 11.

## Lizenz

MIT, siehe `LICENSE`.
