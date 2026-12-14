# KRIS CAM UNIVERSAL PL — Plan Architektury i Implementacji

Kompletny plan budowy natywnej aplikacji Android (**Kotlin + Jetpack Compose + Material 3**) będącej uniwersalnym centrum zarządzania i monitoringu kamer przewodowych (USB Camera2/UVC, Ethernet), bezprzewodowych (Wi-Fi/AP), IP (RTSP, ONVIF, HTTP/HTTPS, NVR/DVR) oraz kamer zdalnych (publiczne IP, DDNS, VPN) z 100% polskim interfejsem użytkownika.

---

## Przegląd decyzji użytkownika i założeń krytycznych

> [!IMPORTANT]
> Poniższe decyzje zostały potwierdzone przez użytkownika w Etapie 1 i stanowią wiążącą podstawę architektury systemu:

- **Przechowywanie danych (Tylko lokalnie)**: Konfiguracje kamer, historia zdarzeń, harmonogramy oraz poświadczenia są zapisywane wyłącznie lokalnie w bazie **Room (SQLite)** oraz **DataStore Preferences**, a hasła i tokeny kamer są szyfrowane sprzętowym kluczem **Android Keystore (AES-256-GCM)** przed zapisem. Brak chmury i kont zewnętrznych.
- **Estetyka i motyw (Ciemne centrum monitoringu + Szmaragd Luxury + Geometria Metatrona)**: Głęboki obsydianowo-grafitowy interfejs nocny z akcentami szlachetnego szmaragdu (`#10B981`, `#059669`, `#064E3B`) oraz precyzyjnymi ramkami, siatkami i ornamentami **Geometrii Metatrona** (Sześcian Metatrona / Święta Geometria) rysowanymi w Canvas w odcieniach metalicznego złota (`#D4AF37`, `#F3D578`) i chłodnego srebra (`#C0C7D1`, `#E2E8F0`).
- **Rdzeń wideo i sprzętu (Media3 + ONVIF + USB Camera2/UVC)**: Natywne odtwarzanie strumieni RTSP/HLS/HTTP przez **Jetpack Media3 ExoPlayer**, dekoder strumieni MJPEG przez **OkHttp**, wykrywanie i profilowanie **ONVIF (WS-Discovery + SOAP)** oraz obsługa kamer podłączanych przez **USB Camera2 (`LENS_FACING_EXTERNAL`) i USB Host OTG (`UsbManager` klasa UVC `0x0E`)**.
- **Zabezpieczenie dostępu (Opcjonalna biometria lub PIN)**: Konfigurowalna w Ustawieniach / Bezpieczeństwie blokada **BiometricPrompt** (odcisk palca / rozpoznawanie twarzy) oraz zapasowy/niezależny **kod PIN** (hashowany PBKDF2 z solą) wraz z automatyczną blokadą sesji po bezczynności.

> [!NOTE]
> **Realistyczne granice sprzętowe i systemowe Android 15/16**:
> - Aplikacja natywnie wykrywa urządzenia USB UVC przez `UsbManager` oraz integruje strumień przez **Android Camera2 (`CameraCharacteristics.LENS_FACING_EXTERNAL`)** na urządzeniach wspierających zewnętrzne kamery w Androidzie. Jeśli konkretny smartfon nie udostępnia zewnętrznej kamery USB przez systemowy Camera2 HAL (brak wsparcia UVC w jądrze/HAL producenta), moduł wyświetli precyzyjny status diagnostyczny USB VID/PID i poinformuje o ograniczeniu sprzętowym urządzenia zamiast symulować obraz.
> - Moduł **WebRTC** oraz autorskie zamknięte protokoły chmurowe P2P producentów bez jawnego strumienia RTSP/ONVIF/HTTP(S) są wyraźnie oznaczone statusem możliwości urządzenia w diagnostyce i konfiguracji kamery.

---

## 1. Koncepcja systemu i grupa docelowa

- **Co robi aplikacja**: Umożliwia wykrywanie, bezpieczne dodawanie, diagnostykę sieciową/TLS, podgląd na żywo (pojedynczy i wielokamerowy), wykonywanie zrzutów ekranu, rejestrację lokalną oraz zarządzanie harmonogramem dla kamer przewodowych, bezprzewodowych, lokalnych IP i zdalnych przez Internet (DDNS/VPN/HTTPS).
- **Odbiorca**: Zaawansowani użytkownicy domowi, instalatorzy CCTV/IP, administratorzy sieci oraz operatorzy mobilni wymagający przejrzystego, w pełni polskiego narzędzia bez reklam, bez chmurowego śledzenia i z pełną kontrolą nad szyfrowaniem lokalnych poświadczeń.
- **Główna wartość**: Połączenie rzeczywistego odtwarzacza strumieni wideo, automatycznego skanera LAN/ONVIF/USB, profesjonalnej diagnostyki połączeń (DNS, porty TCP, certyfikaty TLS, handshake RTSP) oraz luksusowego, czytelnego w warunkach nocnych interfejsu.

---

## 2. Doświadczenie użytkownika (UX) i projekt wizualny

### Tożsamość wizualna i Geometria Metatrona
- **Kierunek estetyczny**: *Luxury Dark Command Center* — ciemne, wielowarstwowe powierzchnie z subtelnymi liniami architektonicznymi opartymi na **Geometrii Metatrona** (13 węzłów okręgów połączonych złotymi liniami konstrukcyjnymi i srebrnymi pierścieniami kalibracyjnymi).
- **Paleta kolorów**:
  - Tło główne i karty: Głęboki Obsydian (`#070B0A`), Ciemny Bazalt (`#0D1512`), Powierzchnia Szmaragdowego Cienia (`#121E1A`).
  - Akcent główny (Luxury Emerald): Szmaragd Królewski (`#10B981`), Głęboki Szmaragd (`#059669`), Szmaragdowy Blask (`#34D399`).
  - Akcenty architektoniczne (Geometria Metatrona): Złoto Królewskie (`#D4AF37`), Jasne Złoto (`#F3D578`), Szczotkowane Srebro (`#C0C7D1`), Stalowy Srebrny (`#94A3B8`).
  - Stany diagnostyczne: Potwierdzony/Online (`#10B981`), Ostrzeżenie/Niestabilny (`#F59E0B`), Błąd/Brak połączenia (`#EF4444`).
- **Typografia (lokalne fonty `.ttf` przez `font-util`)**:
  - Nagłówki i tytuły sekcji: **Cinzel** / **Space Grotesk** — geometryczna elegancja harmonizująca ze złoto-srebrną linią Metatrona.
  - Interfejs i formularze: **Plus Jakarta Sans** — maksymalna czytelność polskich znaków diakrytycznych.
  - Adresy IP, porty, URI RTSP, opóźnienia ms, skróty SHA-256: **JetBrains Mono**.
- **Układ adaptacyjny i ergonomia**:
  - Pełna obsługa `enableEdgeToEdge()` i `WindowInsets` (bezpieczne strefy dla wycięć ekranu i paska gestów Android 15/16).
  - Na smartfonach: dolny pasek nawigacji + szuflada/menu dla wszystkich **11 sekcji** oraz szybki przełącznik między Pulpiem, Kamerami, Podglądem, Wykrywaniem i Więcej (pełna lista 11 modułów dostępna jednym dotknięciem).
  - Na tabletach i ekranach rozkładanych (`WindowSizeClass` Medium/Expanded): boczny `NavigationRail` oraz układ dwupanelowy (lista kamer + podgląd/diagnostyka obok siebie).
  - Niestandardowa adaptacyjna ikona aplikacji (szmaragdowo-złota soczewka kamery wpisana w Sześcian Metatrona na głębokim obsydianowym tle) oraz dedykowane grafiki tła/stanów pustych.

### Przepływy użytkownika — wszystkie 11 sekcji (100% po polsku)
1. **Pulpit główny**: Złoto-srebrny nagłówek z pieczęcią Metatrona i podsumowaniem na żywo (kamery online/offline, aktywny harmonogram, stan skarbca Keystore), kafelki ulubionych kamer, szybkie akcje („Skanuj sieć”, „Dodaj kamerę”, „Widok 4x4”) oraz ostatnie alerty.
2. **Moje kamery**: Karty urządzeń z podziałem na kategorie (*Przewodowe USB/Ethernet*, *Bezprzewodowe Wi-Fi/AP*, *IP RTSP/ONVIF/HTTP/NVR*, *Zdalne DDNS/VPN/Chmura*), wskaźnikiem statusu i protokołu, przełącznikiem ulubionych, testem połączenia, edycją i usuwaniem.
3. **Dodaj kamerę**: Kreator konfiguracji (tryb auto z wykrywania lub ręczny) z wyborem typu połączenia, walidacją IPv4/IPv6/DDNS, portów, pełnego adresu RTSP/HTTP(S)/MJPEG, wyborem kamery USB/Camera2, opcjami zdalnymi (VPN/DDNS/TLS), szyfrowaniem hasła w Keystore oraz przyciskiem „Testuj połączenie” z inteligentnym raportem błędów.
4. **Wyszukiwanie urządzeń**: Rzeczywiste skanowanie w czasie rzeczywistym:
   - **ONVIF WS-Discovery** (multicast UDP `239.255.255.250:3702` + zapytania SOAP o producenta, model, profile i URI strumienia).
   - **Skaner sieci lokalnej LAN** (wykrywanie aktywnych hostów w aktualnej podsieci Wi-Fi/Ethernet oraz otwartych portów RTSP `554/8554`, HTTP/HTTPS `80/443/8080/8443`).
   - **Urządzenia USB OTG / Camera2** (inspekcja magistrali `UsbManager` pod kątem urządzeń UVC klasy wideo `0x0E` oraz systemowych kamer `LENS_FACING_EXTERNAL`).
   - Jedno kliknięcie importuje wykryte urządzenie do formularza dodawania kamery.
5. **Podgląd na żywo**: Odtwarzacz w czasie rzeczywistym (Media3 ExoPlayer dla RTSP/HLS/MP4, natywny strumień MJPEG przez OkHttp, podgląd Camera2 dla USB/lokalnych) z funkcjami:
   - Tryb pełnoekranowy (ukrycie pasków systemowych i kontrolerów), obrót obrazu (`0° / 90° / 180° / 270°`), zmiana jakości/profilu (Główny / Podrzędny), wyciszenie/włączenie dźwięku, automatyczne ponawianie zerwanego połączenia z licznikiem prób.
   - Nakładka telemetryczna w czasie rzeczywistym: opóźnienie połączenia/buforowania (ms), status jakości połączenia, kodek/rozdzielczość/FPS.
   - Przyciski akcji: zrzut obrazu (zapis do lokalnej galerii aplikacji i opcjonalnie MediaStore bez szerokich uprawnień storage), nagrywanie lokalne (realny zapis strumienia Camera2 `VideoCapture` / Media3 lub wyraźny komunikat statusu przy strumieniach wymagających transkodowania), panel informacji technicznych o kamerze.
6. **Monitoring wielokamerowy**: Siatka wielokamerowa (`2×2` lub `1+3`), równoległe zarządzanie wieloma instancjami odtwarzacza z limitem zasobów dekodera sprzętowego, szybkie przełączanie kamer w slotach, przełączanie źródła dźwięku oraz automatyczne odzyskiwanie utraconych strumieni.
7. **Nagrania**: Przeglądarka zapisanych lokalnie zrzutów ekranu i nagrań wideo, wbudowany podgląd zdjęć i odtwarzacz klipów, eksport przez systemowy **Storage Access Framework (SAF)** lub udostępnianie, usuwanie plików.
8. **Historia zdarzeń**: Chronologiczny dziennik zdarzeń z filtrami (*Połączenia*, *Rozłączenia*, *Wykrywanie*, *Bezpieczeństwo*, *Nagrania*), szczegółami technicznymi i możliwością czyszczenia lub eksportu.
9. **Diagnostyka połączeń**: Rozbudowane narzędzie testujące krok po kroku wybraną kamerę lub dowolny host/URI:
   - Rozwiązywanie nazw DNS / DDNS i obsługa IPv4/IPv6.
   - Wykrywanie aktywnego interfejsu sieciowego (Wi-Fi, Ethernet, VPN `TRANSPORT_VPN`).
   - Test osiągalności gniazda TCP + pomiar czasu odpowiedzi RTT (ms).
   - Inspekcja certyfikatu TLS/HTTPS (wystawca, podmiot, ważność dat, odcisk SHA-256).
   - Sonda protokołu RTSP (`OPTIONS` / `DESCRIBE`) oraz weryfikacja SOAP ONVIF.
   - Czytelne komunikaty przyczyn błędów po polsku wraz z sugestiami naprawy.
10. **Ustawienia**: Konfiguracja harmonogramu monitoringu (godziny aktywności, dni tygodnia), powiadomień o utracie połączenia (`POST_NOTIFICATIONS` + kanał powiadomień + WorkManager/monitor sesji), parametrów auto-odzyskiwania połączenia, domyślnej jakości strumienia oraz **eksportu/importu konfiguracji** (plik JSON chroniony przez SAF; eksport domyślnie pomija jawne hasła lub wymaga zdefiniowanego hasła eksportu AES-GCM).
11. **Bezpieczeństwo**: Zarządzanie opcjonalną blokadą **Biometria / PIN** (włączanie/wyłączanie, zmiana PIN, czas auto-blokady), status sprzętowego modułu **Android Keystore**, polityka weryfikacji certyfikatów TLS (domyślnie ścisła weryfikacja systemowa; jawny tryb wyjątku dla lokalnych certyfikatów self-signed z ostrzeżeniem i przypięciem odcisku SHA-256), przegląd aktywnej sesji oraz przycisk bezpiecznego czyszczenia wszystkich zapisanych poświadczeń.

---

## 3. Kluczowe decyzje produktowe i kompromisy architektoniczne

- **Decyzja 1: Lokalna baza Room + sprzętowe szyfrowanie Android Keystore**
  - *Wybrane rozwiązanie*: Wszystkie konfiguracje kamer i logi trafiają do bazy Room, a pola wrażliwe (hasła RTSP/ONVIF/HTTP, tokeny API) są szyfrowane kluczem `AES/GCM/NoPadding` przechowywanym wyłącznie w `AndroidKeyStore`. Ustawienia i hash PIN (PBKDF2WithHmacSHA256) trafiają do `DataStore Preferences`.
  - *Dlaczego*: Zgodność z odpowiedzią użytkownika i najwyższy poziom prywatności — brak przesyłania poświadczeń kamer do chmury oraz brak przechowywania haseł w postaci jawnego tekstu w bazie SQLite.
  - *Odrzucone alternatywy*: Zapis w chmurze Firestore lub nieszyfrowane `SharedPreferences`.

- **Decyzja 2: Hybrydowy silnik strumieniowania (Media3 ExoPlayer + MJPEG OkHttp + Camera2 External/USB)**
  - *Wybrane rozwiązanie*:
    1. **Media3 ExoPlayer** (`media3-exoplayer`, `media3-exoplayer-rtsp`, `media3-exoplayer-hls`, `media3-ui`) dla strumieni RTSP (UDP i wymuszony RTP/TCP za NAT), HLS i progresywnego HTTP(S).
    2. **OkHttp MJPEG Decoder** dla popularnych kamer IP udostępniających strumień `multipart/x-mixed-replace` lub cykliczne migawki HTTP/HTTPS.
    3. **Camera2 + UsbManager** dla kamer USB UVC/OTG podłączonych przewodowo (z kontrolą uprawnień USB i `CAMERA`).
  - *Dlaczego*: Żaden pojedynczy odtwarzacz w Androidzie nie obsługuje jednocześnie RTSP H.264/AAC, surowego HTTP MJPEG oraz fizycznych kamer USB Camera2. Hybrydowa abstrakcja `StreamEngine` dobiera właściwy silnik automatycznie lub według wyboru użytkownika.
  - *Odrzucone alternatywy*: WebView z osadzonym odtwarzaczem (niezgodne z wymogiem aplikacji natywnej) lub ciężkie nieoficjalne wrappery C++/FFmpeg niemożliwe do weryfikacji ABI bez zewnętrznych binariów.

- **Decyzja 3: Zgodność z Google Play Policy i Android 15/16 (SDK 36)**
  - *Wybrane rozwiązanie*: Minimalny zestaw uprawnień (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` dla WS-Discovery, opcjonalnie `CAMERA`, `RECORD_AUDIO`, `POST_NOTIFICATIONS` żądane w runtime tylko przy użyciu danej funkcji). Zapis i przeglądanie zrzutów/nagrań realizowane w katalogu prywatnym aplikacji + eksport przez bezuprawnieniowy **Storage Access Framework (SAF)** oraz **MediaStore** bez deklarowania zabronionych uprawnień `READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES`.
  - *Dlaczego*: Pełna zgodność z Android 15/16 oraz polityką Google Play, brak zbędnych monitów przy pierwszym uruchomieniu.

---

## 4. Architektura techniczna i strategia danych

### Diagram architektury systemu

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                     WARSTWA PREZENTACJI (Jetpack Compose M3)                 │
│  Motyw Luxury Dark + Szmaragd + Złoto-Srebrna Geometria Metatrona (Canvas)   │
│                                                                              │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │ Pulpit /    │  │ Dodaj /     │  │ Podgląd 1x  │  │ Diagnostyka /       │  │
│  │ Moje kamery │  │ Wyszukaj    │  │ & Grid 2x2  │  │ Nagrania / Bezp.    │  │
│  └──────┬──────┘  └──────┬──────┘  └──────┬──────┘  └──────────┬──────────┘  │
│         └────────────────┴────────────────┴────────────────────┘             │
│                                    │ StateFlow / Zdarzenia                   │
│                          ┌─────────▼─────────┐                               │
│                          │  ViewModel (MVVM) │                               │
│                          │  + Bramka PIN/Bio │                               │
│                          └─────────┬─────────┘                               │
└────────────────────────────────────┼─────────────────────────────────────────┘
                                     │
┌────────────────────────────────────▼─────────────────────────────────────────┐
│                   WARSTWA DOMENOWA I INTEGRACJI SPRZĘTOWEJ                   │
│                                                                              │
│  ┌──────────────────────┐  ┌──────────────────────┐  ┌────────────────────┐  │
│  │ Silniki Strumieni    │  │ Wykrywanie i Sieć    │  │ Bezpieczeństwo     │  │
│  │ • Media3 (RTSP/HLS)  │  │ • ONVIF WS-Discovery │  │ • Android Keystore │  │
│  │ • OkHttp MJPEG       │  │ • Skaner LAN / Porty │  │   (AES-256-GCM)    │  │
│  │ • Camera2 / USB UVC  │  │ • Sonda TCP/DNS/TLS  │  │ • BiometricPrompt  │  │
│  └──────────┬───────────┘  └──────────┬───────────┘  │ • PBKDF2 PIN + TLS │  │
│             │                         │              └─────────┬──────────┘  │
└─────────────┼─────────────────────────┼────────────────────────┼─────────────┘
              │                         │                        │
┌─────────────▼─────────────────────────▼────────────────────────▼─────────────┐
│                    WARSTWA DANYCH LOKALNYCH (Repository)                     │
│                                                                              │
│  ┌───────────────────────┐  ┌──────────────────────┐  ┌───────────────────┐  │
│  │ Room Database (SQLite)│  │ DataStore Preferences│  │ Pliki lokalne /   │  │
│  │ • Kamery (szyfr. pass)│  │ • Ustawienia / PIN   │  │ MediaStore + SAF  │  │
│  │ • Historia zdarzeń    │  │ • Harmonogram        │  │ • Zrzuty (PNG/JPG)│  │
│  │ • Nagrania / Zrzuty   │  │ • Polityka TLS/Sesji │  │ • Klipy wideo     │  │
│  └───────────────────────┘  └──────────────────────┘  └───────────────────┘  │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Model danych i stan aplikacji
- **CameraEntity (Room)**: Identyfikator, nazwa, typ połączenia (`WIRED_USB_UVC`, `WIRED_ETHERNET`, `WIRELESS_WIFI`, `IP_NETWORK`, `REMOTE_INTERNET`), protokół (`RTSP`, `ONVIF`, `HTTP_MJPEG`, `HTTPS_HLS`, `CAMERA2_USB`), adres hosta/IP/DDNS, port, ścieżka strumienia głównego i podrzędnego, nazwa użytkownika, **zaszyfrowane hasło (Base64 IV + szyfrogram AES-GCM)**, tryb transportu RTSP (UDP/TCP), producent/model, przypięty odcisk TLS SHA-256, status ulubionej, flaga aktywności w harmonogramie oraz ostatni status diagnostyczny.
- **EventLogEntity (Room)**: Znacznik czasu, powiązana kamera, kategoria zdarzenia (`CONNECTION`, `DISCONNECT`, `DISCOVERY`, `SECURITY`, `RECORDING`, `DIAGNOSTIC`), poziom ważności (`INFO`, `WARNING`, `ERROR`), komunikat i szczegóły techniczne (bez danych wrażliwych).
- **RecordingEntity (Room)**: Typ (`SNAPSHOT` / `VIDEO`), powiązana kamera, lokalna ścieżka / URI, nazwa pliku, rozmiar w bajtach, czas trwania i znacznik czasu.
- **SecuritySettings & AppPreferences (DataStore)**: Flagi włączenia blokady biometrycznej i kodu PIN, sól + skrót PBKDF2 kodu PIN, czas wygaśnięcia sesji, domyślna polityka ponawiania połączenia, harmonogram monitoringu, tryb ścisłej weryfikacji TLS oraz intensywność siatki Geometrii Metatrona.

### Mapowanie interakcji i przepływu stanu
- **Dodawanie i edycja kamery**: Walidacja pól formularza (poprawność IPv4/IPv6/domeny, zakresu portu `1–65535`, schematu URI) -> szyfrowanie hasła w Keystore -> opcjonalny test połączenia na żywo przed zapisem -> zapis do Room i wpis w `EventLogEntity`.
- **Wyszukiwanie urządzeń**: Równoległe uruchomienie korutyn `OnvifDiscoveryClient` (multicast UDP), `LanPortScanner` (pula ograniczona semaforem dla podsieci `/24` bez blokowania wątku UI) oraz `UsbCameraInspector` (`UsbManager` + `CameraManager`) -> strumieniowa aktualizacja listy znalezionych urządzeń z ich rzeczywistymi możliwościami.
- **Podgląd 1× i Wielokamerowy**: Zarządzanie cyklem życia `Player` / dekodera MJPEG powiązane z `LifecycleEventEffect` (pauza/zwolnienie zasobów przy przejściu w tło, ochrona przed wyciekami pamięci), automatyczny licznik ponawiania przy rozłączeniu oraz zapis zrzutów `Bitmap` do prywatnego katalogu + indeksowanie w Room.
- **Bramka bezpieczeństwa**: Przy uruchomieniu (lub powrocie po przekroczeniu czasu sesji), jeśli aktywna jest blokada PIN/Biometria, aplikacja wyświetla szyfrowany ekran odblokowania przed ujawnieniem podglądu kamer i zapisanych konfiguracji.

### Zabezpieczenia i weryfikacja jakości (Etap 4 i 5)
- **Zasady bezpieczeństwa**: Brak kluczy i haseł w kodzie źródłowym, brak logowania haseł i URI z poświadczeniami (`redactedUri` w logach diagnostycznych), weryfikacja certyfikatów TLS z jawnie opisanym trybem zaufania dla lokalnych certyfikatów przypiętych po SHA-256, brak zapytań poza sieć lokalną/skonfigurowane kamery użytkownika.
- **Testy automatyczne**: Zestaw testów jednostkowych i integracyjnych **JUnit + Robolectric** obejmujący: szyfrowanie/deszyfrowanie Android Keystore (lub warstwę testowalną kryptografii), walidację i budowanie bezpiecznych URI RTSP/HTTP (IPv4/IPv6/maskowanie haseł), parser XML odpowiedzi ONVIF WS-Discovery/SOAP, logikę harmonogramu i diagnostyki sieciowej, operacje Room DAO oraz krytyczne ścieżki UI Compose w Robolectric.
