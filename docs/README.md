# Kompletna Dokumentacja Techniczna Systemu ElasticNameEngine (Adcelero)

Witaj w oficjalnej, modułowej dokumentacji technicznej systemu **ElasticNameEngine** – platformy rejestracji, utrzymania i zarządzania domenami internetowymi (ze szczególnym uwzględnieniem rejestru **NASK** dla domeny `.pl`) stworzonej przez firmę **adcelero**.

---

## 🗺️ Mapa Systemu i Spis Treści Dokumentacji

Dokumentacja została podzielona na 6 logicznych obszarów tematycznych, obejmujących pełen przekrój od procesów biznesowych NASK po szczegóły wdrożeniowe i operacyjne (DevOps).

```mermaid
graph TD
    A[ElasticName Platform] --> B[01. Biznes i Domena]
    A --> C[02. Architektura Systemu]
    A --> D[03. Model Danych i Baza]
    A --> E[04. Interfejsy i API]
    A --> F[05. Integracja NASK i EPP]
    A --> G[06. Instalacja i DevOps]

    B --> B1[01. Rola Rejestratora NASK]
    B --> B2[02. Procesy Domenowe]

    C --> C1[01. Przegląd Komponentów]
    C --> C2[02. Model Aktorowy i EPP]
    C --> C3[03. Bezpieczeństwo i TLS]

    D --> D1[01. Schemat Bazy Slick]
    D --> D2[02. Kolejkowanie i Finanse]

    E --> E1[01. REST API Referencja]
    E --> E2[02. Portal Webowy]

    F --> F1[01. Protokół EPP i Dialekty]

    G --> G1[01. Środowisko i Build]
    G --> G2[02. Skrypty Narzędziowe]
```

### 1. [Biznes i Domena](01_biznes_i_domena/01_rola_rejestratora_nask.md)
- **[01. Rola Rejestratora NASK](01_biznes_i_domena/01_rola_rejestratora_nask.md)** – Akredytacja NASK Partner, model rejestratora, cykl życia domeny `.pl`, statusy EPP (`clientRenewProhibited`, `ok`, itp.), kwarantanna i procedury rejestru.
- **[02. Procesy Domenowe](01_biznes_i_domena/02_procesy_domenowe.md)** – Cykle operacyjne: Rejestracja, Renew (przedłużenie), Reactivate (odzyskanie z kwarantanny), Transfer/Cesja abonentów, Delegacja serwerów DNS, mechanizm wielopoziomowych cenników (`pricelist`, `pricelist_map`).

### 2. [Architektura Systemu](02_architektura_systemu/01_przeglad_komponentow.md)
- **[01. Przegląd Komponentów](02_architektura_systemu/01_przeglad_komponentow.md)** – Podział trójmodułowy (`Protocol`, `DialectPL`, `ElasticNameEngine`), przepływ żądań od wejścia HTTP do rejestru NASK.
- **[02. Model Aktorowy i Asynchroniczność](02_architektura_systemu/02_model_aktorowy_i_epp.md)** – Drzewo aktorów Akka (`RegistryFactory`, `registry.pl`, `registry.config`, `validator.pl`, `PollProcessing`, `dns`), komunikacja asynchroniczna z mechanizmem `ask (?)` i `Future`.
- **[03. Bezpieczeństwo i Certyfikaty](02_architektura_systemu/03_bezpieczenstwo_i_certyfikaty.md)** – Szyfrowanie TLS/SSL dla EPP, Keystore i Truststore JKS (`nask_keystore.jks`, `nask_truststore.jks`), autoryzacja API (`SecuredController`, hasze MD5, tokeny jednorazowe nonce), uprawnienia ról (`root`, `DomainCloudAPI`, `web`).

### 3. [Model Danych i Baza](03_model_danych_i_baza/01_schemat_bazy_slick.md)
- **[01. Schemat Bazy MySQL i Mapowanie Slick](03_model_danych_i_baza/01_schemat_bazy_slick.md)** – Tabele bazy `domaincloud` (`domains`, `domains_history`, `contacts`, `hosts`, `users`, `transactions`, `payments`, `payment_transaction`, `pricelist_map`, `dns_records`, `command_buffer`, itp.) oraz warstwa ORM Slick 3.2.
- **[02. Kolejkowanie i Finanse](03_model_danych_i_baza/02_kolejkowanie_i_finanse.md)** – Mechanizm buforowania komend offline (`CommandBuffer`), transakcyjność finansowa (`PaidTransaction`), atomowe pobieranie środków i automatyczny zwrot (refund/withdraw) w przypadku niepowodzenia w rejestrze.

### 4. [Interfejsy i API](04_interfejsy_i_api/01_rest_api_referencja.md)
- **[01. Referencja REST API](04_interfejsy_i_api/01_rest_api_referencja.md)** – Pełna specyfikacja endpointów JSON `/api/domain/*`, `/api/contact/*`, `/api/host/*`, `/api/registrar/*`, kody odpowiedzi, formaty żądań i translacja kodów błędów NASK.
- **[02. Portal Webowy i Frontend](04_interfejsy_i_api/02_portal_webowy.md)** – Struktura routingu Play (`conf/routes`), kontrolery strefy publicznej (`web.pub`) i klienta (`web.client`), szablony Twirl, wyszukiwarka domen z podpowiedziami (`Suggestions`), integracja koszyka i bramki płatności PayPal SDK.

### 5. [Integracja NASK i EPP](05_integracja_nask_i_epp/01_protokol_epp_i_dialekty.md)
- **[01. Protokół EPP i Dialekt Polski](05_integracja_nask_i_epp/01_protokol_epp_i_dialekty.md)** – Architektura połączenia TCP/TLS over HTTP/HTTPS do rejestru NASK, zarządzanie sesjami (`SESSIONID`, `JSESSIONID`), obsługa zmiany haseł NASK, generatory i parser XML EPP 2.1, cykliczny proces kolejki wiadomości (`PollProcessing`).

### 6. [Instalacja, Uruchomienie i DevOps](06_instalacja_uruchomienie_devops/01_srodowisko_i_build.md)
- **[01. Środowisko i Proces Budowania](06_instalacja_uruchomienie_devops/01_srodowisko_i_build.md)** – Wymagania (OpenJDK 8/11, Scala 2.12.10, SBT 1.3.13), konfiguracja `application.conf`, skrypt nadrzędny `build_all.sh` oraz mechanizm `publishLocal`.
- **[02. Skrypty Narzędziowe i Eksploatacja](06_instalacja_uruchomienie_devops/02_skrypty_narzedziowe.md)** – Skrypty automatyzacji: `deploy.sh` (rsync GCP), `balance.php`, `korekta_statusu.php`, `uzupelnienie.php`, tunele SSH dla NASK (`ssh_nask.sh`, `ssh_nask_test.sh`), narzędzia Python i skrypty SQL.

---

## 🛠️ Macierz Technologiczna

| Komponent | Technologia / Wersja | Rola w Systemie |
| :--- | :--- | :--- |
| **Język Programowania** | Scala 2.12.10 | Główny język backendu i protokołów |
| **Środowisko Uruchomieniowe** | OpenJDK 8 / OpenJDK 11 | Maszyna wirtualna JVM |
| **Framework Aplikacji** | Play Framework 2.6.15 (PlayScala) | Kontrolery HTTP, Routing, DI Guice, Twirl |
| **Silnik Asynchroniczny** | Akka Actor 2.5.11 | Aktorzy obsługi EPP, DNS i konfiguracji |
| **Warstwa Danych / ORM** | Slick 3.2.0-M2 (MySQLProfile) | Asynchroniczny dostęp do bazy relacyjnej |
| **Baza Danych** | MySQL 5.7 / 8.0 (InnoDB, utf8/utf8mb4) | Magazyn danych domen, kontaktów, płatności |
| **Klient HTTP / TLS** | Play WS (Standalone WS Client) | Komunikacja TLS z endpointem EPP NASK |
| **Płatności Online** | PayPal Checkout Java SDK 1.0.1 | Doładowania salda i płatności za domeny |
| **DNS Management** | BIND9 (Zone parser/writer) | Lokalne zarządzanie strefami DNS (`/etc/bind/`) |
| **Protokół Rejestru** | EPP 2.1 (NASK Schema) | Standard IETF / NASK komunikacji z rejestrem |
