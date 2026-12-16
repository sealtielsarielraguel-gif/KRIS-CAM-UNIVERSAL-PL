# LSC Smart Solar Camera SI M25601 / 3222494 — integracja KRIS CAM

## Identyfikacja
Na tabliczce urządzenia: LSC Smart Solar Camera, model SI M25601, numer produktu 3222494, Wi-Fi 2,4 GHz 802.11 b/g/n, zasilanie 5 V / 1,5 A, IP65.

## Ważne rozróżnienie: oprogramowanie fabryczne i lokalny strumień
Instrukcja producenta opisuje parowanie kamery z aplikacją LSC Smart Connect przez Wi-Fi 2,4 GHz i kod QR. Nie dokumentuje standardowego lokalnego adresu RTSP ani usługi ONVIF. Dlatego samo dodanie kamery do Wi-Fi lub wykrycie jej adresu IP nie gwarantuje, że KRIS CAM otrzyma obraz.

Publiczny projekt społecznościowy `Niek/lsc-solar-ip-camera` opisuje dodatkowe lokalne usługi dla produktu 3222494 (wariant 1K):
- RTSP: `rtsp://ADRES_IP:8554/main_ch` (1920×1080).
- ONVIF: `http://ADRES_IP:8899/onvif/device_service`.
- Toolkit wymaga przygotowania karty SD i procedury zależnej od wersji firmware. Autor podaje testy na firmware 6.2712.35 oraz 6.2712.43 dla modelu 3222494.

To rozwiązanie jest nieoficjalnym modyfikowaniem środowiska kamery. KRIS CAM nie instaluje firmware/toolkitu, nie wykonuje rootowania i nie zmienia konfiguracji kamery.

## Co dodano w KRIS CAM
Skaner LAN sprawdza teraz porty 554, 8554, 80, 443, 8080, 8443, 8000 i 8899. Jeśli host udostępnia jednocześnie TCP 8554 i 8899, aplikacja pokaże profil zgodny z LSC SI M25601 / 3222494 i podstawi:
- RTSP `rtsp://IP:8554/main_ch`
- ONVIF `http://IP:8899/onvif/device_service`

To jest identyfikacja heurystyczna na podstawie pary portów, a nie kryptograficzne potwierdzenie modelu. Po wykryciu trzeba uruchomić test połączenia i sprawdzić obraz.

## Bezpieczeństwo
Dokumentacja toolkitu opisuje ONVIF z domyślnymi danymi `admin/admin` oraz usługę SSH z logowaniem root bez hasła. Są to ustawienia wysokiego ryzyka. Nie wpisujemy tych danych na stałe do kodu, nie obchodzimy uwierzytelniania i nie zalecamy wystawiania portów kamery do Internetu. Usługi lokalne należy uruchamiać wyłącznie w zaufanej, odizolowanej sieci. Jeśli toolkit zostanie użyty, należy sprawdzić jego aktualny kod, integralność plików i możliwość zmiany/wyłączenia niebezpiecznych usług przed podłączeniem kamery do zwykłej sieci.

## Wymagane do testu użytkownika
1. Sparować kamerę w aplikacji LSC Smart Connect z siecią Wi-Fi 2,4 GHz.
2. Telefon z KRIS CAM musi być w tej samej sieci lokalnej (nie tylko w sieci komórkowej).
3. Uruchomić w KRIS CAM wyszukiwanie urządzeń LAN/ONVIF.
4. Jeśli kamera nie pokaże portów 8554 i 8899, lokalny RTSP/ONVIF nie jest dostępny w aktualnym stanie firmware/usług. Nie oznacza to awarii skanera.
5. Jeśli profil zostanie znaleziony, dodać urządzenie i wykonać test RTSP. Dostępność może zależeć od trybu oszczędzania energii kamery i tego, czy kamera jest wybudzona.

## Źródła zewnętrzne
- LSC Smart Connect / Action — instrukcje i FAQ producenta: https://www.action.com/de-de/kundendienstseite/faq/lsc-smart-connect/
- Społecznościowy toolkit i macierz zgodności modelu 3222494: https://github.com/Niek/lsc-solar-ip-camera
