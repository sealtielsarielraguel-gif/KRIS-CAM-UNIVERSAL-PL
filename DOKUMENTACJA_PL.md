# KRIS CAM UNIVERSAL PL — Dokumentacja Techniczna i Raport Wdrożenia

## 1. Architektura i moduły aplikacji
Natywna aplikacja Android napisana w **Kotlin + Jetpack Compose + Material 3** (Android SDK 36, minSdk 24, obsługa Android 15 i 16, pełne `enableEdgeToEdge()`).

- **Warstwa interfejsu (11 sekcji w 100% po polsku)**:
  1. Pulpit główny (podsumowanie statusu, ulubione kamery, szybkie akcje, ostatnie zdarzenia)
  2. Moje kamery (filtrowanie po typie połączenia, wyszukiwarka, zarządzanie ulubionymi, edycja i usuwanie)
  3. Dodaj kamerę (kreator uniwersalny: USB/OTG, Ethernet, Wi-Fi/AP, IP LAN, Zdalne DDNS/VPN + test przed zapisem)
  4. Wyszukiwanie urządzeń (ONVIF WS-Discovery multicast `239.255.255.250:3702`, skaner portów podsieci LAN, inspekcja USB OTG UVC / Camera2 EXTERNAL)
  5. Podgląd na żywo (Media3 ExoPlayer RTSP/HLS/HTTPS, dekoder OkHttp MJPEG, podgląd USB Camera2, pełny ekran, obrót 0–270°, wybór jakości, audio, zrzuty ekranu, nagrywanie USB, telemetria opóźnień/FPS)
  6. Monitoring wielokamerowy (układy `2×2` i `1+3`, przypisywanie kanałów, przełączanie audio)
  7. Nagrania (przeglądarka zrzutów PNG i klipów MP4, udostępnianie przez `FileProvider`)
  8. Historia zdarzeń (dziennik połączeń, rozłączeń, skanowania, diagnostyki i bezpieczeństwa)
  9. Diagnostyka połączeń (DNS/DDNS, IPv4/IPv6, TCP RTT, inspekcja certyfikatów TLS/X.509 z SHA-256, sonda RTSP `OPTIONS`, detekcja VPN)
  10. Ustawienia (harmonogram monitoringu, powiadomienia, auto-odzyskiwanie, intensywność Geometrii Metatrona, eksport/import JSON przez SAF)
  11. Bezpieczeństwo (skarbiec Android Keystore AES-256-GCM, opcjonalna biometria `BiometricPrompt`, kod PIN PBKDF2-SHA256, polityka TLS)

## 2. Zabezpieczenia i prywatność
- Hasła kamer są szyfrowane lokalnie w **Android Keystore (AES-256-GCM)** przed zapisem do bazy Room.
- Identyfikatory i hasła w adresach URI są maskowane w logach diagnostycznych i historii zdarzeń.
- Opcjonalna blokada aplikacji obsługuje biometrię systemową oraz hashowany kod PIN (PBKDF2WithHmacSHA256, 100 000 iteracji).
- Wyłączono nieszyfrowaną kopię zapasową w chmurze (`android:allowBackup="false"`).
- Eksport konfiguracji domyślnie pomija hasła, a opcjonalnie szyfruje je hasłem użytkownika (PBKDF2 + AES-GCM).

## 3. Instrukcja instalacji APK
1. Wygenerowany pakiet instalacyjny znajduje się w katalogu kompilacji: `app/build/outputs/apk/debug/app-debug.apk` (lub można wyeksportować APK/AAB z menu ustawień AI Studio).
2. Na telefonie z systemem Android włącz instalację z zaufanego źródła lub zainstaluj przez ADB: `adb install -r app-debug.apk`.
3. Przy pierwszym użyciu funkcji USB Camera2 lub powiadomień zaakceptuj odpowiednie uprawnienia systemowe.

## 4. Raport testów i znane ograniczenia
- **Wynik kompilacji i testów**:
  - Kompilacja projektu i pakowanie APK: Zakończone powodzeniem (`app-debug.apk`).
  - Testy jednostkowe i integracyjne Robolectric + JUnit: 10/10 zakończonych statusem PASS (`ExampleRobolectricTest`, `KrisCamSecurityAndProtocolTest`, `ExampleUnitTest`).
- **Znane ograniczenia sprzętowe i protokołowe**:
  - **Kamery USB UVC**: Wykrywanie magistrali USB OTG (`UsbManager`) działa na każdym urządzeniu z USB Host, natomiast podgląd wideo korzysta z natywnego `Camera2 EXTERNAL`. Smartfony pozbawione sterownika UVC w warstwie Camera2 HAL producenta pokażą komunikat diagnostyczny zamiast obrazu.
  - **Nagrywanie MP4**: Bezpośrednie nagrywanie MP4 w pamięci urządzenia jest aktywne dla kamer USB Camera2. Dla strumieni sieciowych RTSP/MJPEG aplikacja wykonuje zrzuty obrazu PNG (bezpośredni remux strumieni RTSP do MP4 wymagałby zewnętrznych natywnych kodeków transkodujących).
  - **WebRTC**: Protokół WebRTC oznaczono jako wymagający dedykowanego serwera sygnalizacji ICE/SDP producenta; zalecane jest połączenie przez RTSP lub ONVIF.
