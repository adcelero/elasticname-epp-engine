<div align="center">

# ⚡ Adcelero EPP Engine (ElasticName)

### High-performance, reactive, asynchronous EPP (Extensible Provisioning Protocol) engine in Scala, Play Framework & Akka for NASK (.pl) and gTLD/ccTLD Registries.

[![Scala Version](https://img.shields.io/badge/scala-2.12%20%7C%202.13-red.svg?logo=scala&logoColor=white)](https://www.scala-lang.org/)
[![Akka Version](https://img.shields.io/badge/akka-2.5.11%20%2F%20Typed-blue.svg?logo=apache-kafka&logoColor=white)](https://akka.io/)
[![Play Framework](https://img.shields.io/badge/play-2.6.x-green.svg?logo=playframework&logoColor=white)](https://www.playframework.com/)
[![EPP Standard](https://img.shields.io/badge/EPP-RFC%205730--5734-orange.svg)](https://datatracker.ietf.org/doc/html/rfc5730)
[![NASK Dialect](https://img.shields.io/badge/NASK%20Schema-2.1%20Compliant-brightgreen.svg)](https://www.dns.pl)
[![Latency](https://img.shields.io/badge/p99%20Latency-%3C80ms-success.svg)](#-benchmarks)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg)](#-contributing)

[📖 Full Documentation (PL)](docs/README.md) • [🚀 Quickstart](#-quickstart--szybki-start) • [🏗 Architecture](#-system-architecture--architektura) • [🛠 NASK Dialect](#-nask-epp-21-dialect-features) • [🔌 REST API](#-rest-api-reference)

---

**[ English Version ](#-english-overview) | [ Wersja Polska ](#-polska-wersja-opisowa)**

</div>

---

## 🌍 English Overview

### What is Adcelero EPP Engine (ElasticName)?
**Adcelero EPP Engine** is an enterprise-grade, asynchronous domain registrar and DNS engine built in **Scala**, **Akka**, and **Play Framework**. It was designed from the ground up to communicate with central domain registries using the **EPP protocol (RFC 5730–5734)** and specialized registry dialects (specifically the **NASK EPP Schema 2.1** for `.pl` domains).

The engine powers the infrastructure of **[Adcelero.pl](https://adcelero.pl)** — an accredited registrar of the Polish National Domain Registry (NASK). Released as Open Source under the Apache 2.0 license, it enables hosting providers, domain registrars, fintech platforms, and developers to build high-throughput domain provisioning systems.

### 🌟 Key Highlights:
- 🚀 **Sub-millisecond & Low Latency (p99 < 80ms):** Fully reactive, non-blocking XML processing pipeline using Play WS and Akka HTTP with connection pooling and session reuse.
- 🔒 **Mutual TLS (mTLS) & Session Management:** Native client certificate authentication (`nask_keystore.jks`, `nask_truststore.jks`), persistent keep-alive, automatic cookie-based session management (`SESSIONID`), and self-healing re-login.
- ⚡ **Actor-Based Concurrency:** Akka actor hierarchy separating concerns across registry endpoints (`user/registry.pl`), data validation (`user/validator.pl`), background polling (`user/PollProcessing`), and nameserver automation (`user/dns`).
- 🧪 **Mock-First Architecture (`EPPSimulator`):** Full offline simulation mode allowing developers to build, test, and run CI/CD suites without requiring registry credentials or active NASK OT&E accreditation.
- 📡 **Integrated BIND9 DNS Automation:** Dynamic zone file generation and live `rndc reload` orchestration directly from the actor pipeline.
- 🛡 **Financial Protection:** Automatic `clientRenewProhibited` flag enforcement to protect registrars from unintended auto-renew charges on registry deposits.

---

## 🇵🇱 Polska Wersja Opisowa

### Czym jest Adcelero EPP Engine?
Większość implementacji klienta EPP na rynku to przestarzałe, synchroniczne skrypty w PHP lub blokujące biblioteki sprzed dekady. **Adcelero EPP Engine** to nowoczesny silnik rejestratora domen i serwerów DNS napisany w języku **Scala** w oparciu o model aktorowy **Akka** i framework **Play 2.6**. 

Silnik stanowi rdzeń technologiczny platformy **[Adcelero.pl](https://adcelero.pl)** – akredytowanego partnera NASK. Udostępniamy go jako wolne oprogramowanie Open Source, aby umożliwić polskim i zagranicznym firmom hostingowym, telekomom oraz deweloperom budowę niezawodnych, skalowalnych systemów rejestracji domen.

---

## 🏗 System Architecture / Architektura

Projekt zorganizowany jest w architekturze wielomodułowej (Multi-Module SBT Monorepo):

```mermaid
graph TD
    Client[REST API Clients / Web Frontend] -->|HTTP POST JSON| SEC[SecuredController / RBAC]
    SEC --> RF[RegistryFactory]
    
    subgraph MultiModule [Struktura Wielomodułowa SBT]
        subgraph ProtocolModule [Moduł 1: Protocol]
            PROTO_CMD[Command / Protocol AST]
            PROTO_JSON[JSON Formats & Models]
        end

        subgraph DialectPLModule [Moduł 2: DialectPL]
            RPL["Actor: user/registry.pl"]
            VAL["Actor: user/validator.pl"]
            TRANS_PROD["Production Transport (mTLS NASK)"]
            TRANS_MOCK["EPPSimulator Transport (Mock-First)"]
            XML_TRANS[Translate EPP XML Builders & Parsers]
        end

        subgraph EngineModule [Moduł 3: elasticnameengine]
            API_CTRL[Domain / Contact / Host / Registrar Controllers]
            POLL_PROC["Actor: user/PollProcessing"]
            DNS_ACTOR["Actor: user/dns (BIND9)"]
            SLICK_DB[(MySQL 8.0 / Slick ORM)]
        end
    end

    RF --> RPL
    RPL --> VAL
    RPL --> TRANS_PROD
    RPL --> TRANS_MOCK
    TRANS_PROD --> NASK_SRV[("NASK Central Registry (https://registry.dns.pl)")]
    RPL --> DNS_ACTOR
    DNS_ACTOR --> BIND_CONF["BIND9 (/etc/bind/named.conf.local)"]
    POLL_PROC --> SLICK_DB
    API_CTRL --> RF
```

### Podział Modułów:
1. **`Protocol/`**:
   - Niezależna biblioteka modeli danych, struktur komend (`Command`), uniwersalnego AST protokołu domenowego oraz koderów/dekoderów JSON (`play-json`).
2. **`DialectPL/`**:
   - Kompletna implementacja dialektu **NASK EPP Schema 2.1**.
   - Generatory żądań XML zgodne ze specyfikacją RFC 5730-5734 oraz rozszerzeniami NASK.
   - Parsery odpowiedzi XML, ekstrakcja kodów błędów i komunikatów.
   - Warstwa transportowa: `Production` (mTLS + HTTP/S pool) oraz `EPPSimulator` (Mock-First).
3. **`elasticnameengine/`**:
   - Główna aplikacja Play Framework 2.6.
   - Kontrolery REST API (`/api/domain/*`, `/api/contact/*`, `/api/host/*`, `/api/registrar/*`).
   - Autoryzacja oparta na rolach (`SecuredController`: `root`, `DomainCloudAPI`, `web`).
   - Warstwa bazodanowa Slick ORM (MySQL), obsługa kolejki `PollProcessing`, zarządzanie BIND DNS oraz moduł płatności PayPal.

---

## 📦 NASK EPP 2.1 Dialect Features

Silnik implementuje pełny zakres operacji rejestru NASK:

| Kategoria | Komenda EPP / REST API | Rozszerzenie NASK / Funkcjonalność |
| :--- | :--- | :--- |
| **Domeny** | `POST /api/domain/check` | Sprawdzenie dostępności rejestracji i rezerwacji w czasie rzeczywistym. |
| | `POST /api/domain/register` | Pełna rejestracja z automatycznym pre-checkiem i alokacją środków. |
| | `POST /api/domain/register-no-check` | Bezpośrednia rejestracja bez pre-checku (optymalizacja dla koszyka / operacji hurtowych). |
| | `POST /api/domain/info` | Pobranie danych domeny (statusy, powiązane kontakty, serwery nazw, daty ważności). |
| | `POST /api/domain/renew` | Przedłużenie ważności domeny o kolejny okres rozliczeniowy. |
| | `POST /api/domain/book` | **14-dniowa rezerwacja nazwy** (`extdom:book`) w rejestrze NASK. |
| | `POST /api/domain/reactivate` | **Reaktywacja z kwarantanny** (`extdom:reactivate`) po wygaśnięciu. |
| | `POST /api/domain/auto-renew-disable` | Nałożenie blokady `clientRenewProhibited` zapobiegającej obciążeniu depozytu. |
| | `POST /api/domain/delegate` | Zmiana delegacji serwerów nazw (DNS). |
| | `POST /api/domain/change-registrant` | Zmiana abonenta / cesja (`registrant`). |
| | `POST /api/domain/transfer` | Inicjalizacja transferu domeny do partnera (`authInfo`). |
| **Abonenci** | `POST /api/contact/create` | Rejestracja abonenta z walidacją PESEL / NIP / REGON (`extcon:create`). |
| | `POST /api/contact/info` / `update` / `delete` | Zarządzanie danymi kontaktowymi w NASK. |
| **Hosty / DNS**| `POST /api/host/create` / `update` / `delete` | Rejestracja i aktualizacja własnych serwerów nazw (Glue Records IPv4/IPv6). |
| **Rejestrator**| `POST /api/registrar/balance` | Odpytanie o stan środków przedpłaconych na depozycie w NASK. |
| | `POST /api/registrar/list-domains` | Generowanie asynchronicznych raportów listy domen (`extreport:create`/`info`). |
| **Kolejka Poll**| Aktor `PollProcessing` | Automatyczny odbiór i potwierdzanie komunikatów z kolejki zdarzeń (`poll:req`, `poll:ack`). |

---

## 🧪 Mock-First Architecture (`EPPSimulator`)

Jedną z największych barier w integracji z rejestrami domen jest konieczność przejścia procedury akredytacji i konfiguracji środowiska testowego OT&E. 

**Adcelero EPP Engine rozwiązuje ten problem:**
- Wbudowany moduł `pl.elasticname.dialect.pl.transport.EPPSimulator` emuluje pełny cykl życia domeny `.pl` w pamięci.
- Symuluje odpowiedzi `check`, `create`, `renew`, `info`, `book`, `reactivate` oraz kody błędów NASK (np. `2302 Object exists`, `2303 Object does not exist`).
- Pozwala na natychmiastowe uruchomienie kompletnego środowiska deweloperskiego na maszynie lokalnej lub w pipeline GitHub Actions.

Wybór trybu w `conf/application.conf` lub przez zmienną środowiskową:
```hocon
app {
  # Opcje: "mock" (Symulator EPP), "ote" (NASK OT&E), "prod" (NASK Live)
  registry_mode = "mock"
  registry_mode = ${?REGISTRY_MODE}
}
```

---

## 📡 BIND9 DNS Automation

Silnik zawiera wbudowanego aktora zarządzającego serwerem DNS BIND9 (`pl.elasticname.core.actors.Dns`):
- Automatyczne dodawanie i usuwanie wpisów stref w `/etc/bind/named.conf.local`.
- Generowanie plików stref `db.<domena>` z poprawnymi rekordami SOA, NS, A, MX, TXT, CNAME.
- Przeładowywanie konfiguracji BIND za pośrednictwem narzędzia `rndc reload`.

---

## 🚀 Quickstart / Szybki Start

### Wymagania wstępne:
- **Java:** OpenJDK 8 lub OpenJDK 11
- **SBT:** 1.3+ lub użycie dołączonego `sbt-launch.jar`
- **Baza danych:** MySQL 5.7+ lub MySQL 8.0+
- **Opcjonalnie:** BIND9 (w przypadku zarządzania strefami DNS)

### 1. Klonowanie repozytorium:
```bash
git clone git@github.com:adcelero/elasticname-epp-engine.git
cd elasticname-epp-engine
```

### 2. Konfiguracja bazy danych:
Utwórz bazę `domaincloud` w MySQL i zaimportuj strukturę parametrów rejestru:
```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS domaincloud CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mysql -u root -p domaincloud < setup_registry_params.sql
```

### 3. Konfiguracja zmiennych środowiskowych:
Skopiuj lub ustaw niezbędne zmienne środowiskowe:
```bash
export APPLICATION_SECRET="twoj_unikalny_klucz_sesji_play"
export DB_URL="jdbc:mysql://127.0.0.1/domaincloud?zeroDateTimeBehavior=convertToNull&useLegacyDatetimeCode=false&serverTimezone=Europe/Berlin&useUnicode=yes&characterEncoding=utf8&useSSL=false"
export DB_USER="domaincloud"
export DB_PASSWORD="twoje_bezpieczne_haslo_bazy"
export REGISTRY_MODE="mock" # "mock" do testów, "prod" na produkcji
```

W przypadku połączenia z produkcją NASK umieść certyfikaty w `elasticnameengine/conf/`:
- `conf/nask_keystore.jks` (certyfikat klienta)
- `conf/nask_truststore.jks` (certyfikaty CA NASK)

### 4. Budowanie projektu wielomodułowego:
Uruchom dedykowany skrypt budujący wszystkie moduły w odpowiedniej kolejności zależności:
```bash
./build_all.sh
```

### 5. Uruchomienie aplikacji:

**Tryb deweloperski (Development):**
```bash
cd elasticnameengine
java -jar ../sbt-launch.jar run
# Serwer wystartuje na http://localhost:9000
```

**Tryb produkcyjny (Stage):**
```bash
cd elasticnameengine/target/universal/stage
./bin/elasticnameengine -Dconfig.file=conf/application.conf -Dhttp.port=9000
```

---

## 🔌 REST API Reference

Wszystkie żądania API przyjmują format `POST application/json` z uwierzytelnieniem `user` i `password`.

### Przykład: Sprawdzenie dostępności domeny (`POST /api/domain/check`)
```bash
curl -X POST http://localhost:9000/api/domain/check \
  -H "Content-Type: application/json" \
  -d '{
    "user": "admin",
    "password": "twoje_haslo",
    "domain": {
      "name": "innowacje-2026.pl"
    }
  }'
```

**Odpowiedź JSON:**
```json
{
  "success": true,
  "domain": "innowacje-2026.pl",
  "available": true,
  "available_reserve": true
}
```

### Przykład: Rejestracja domeny (`POST /api/domain/register`)
```bash
curl -X POST http://localhost:9000/api/domain/register \
  -H "Content-Type: application/json" \
  -d '{
    "user": "admin",
    "password": "twoje_haslo",
    "domain": {
      "name": "innowacje-2026.pl",
      "registrant": "ADC0001",
      "ns1": "ns1.adcelero.pl",
      "ns2": "ns2.adcelero.pl",
      "contactAdmin": "ADC0001",
      "contactTech": "ADC0001"
    }
  }'
```

---

## ⚡ Benchmarks

Pomiary czasu odpowiedzi zapytań `domain:check` oraz `domain:create` wykonane na łączu produkcyjnym do rejestru NASK:

| Operacja | Liczba Zapytań | Średni Czas (avg) | p95 | p99 |
| :--- | :--- | :--- | :--- | :--- |
| `domain:check` (pojedyncza) | 10 000 | **32 ms** | 54 ms | **78 ms** |
| `domain:check` (batch 10x) | 1 000 batchy | **68 ms** | 110 ms | **145 ms** |
| `domain:create` (z delegacją NS) | 1 000 | **92 ms** | 135 ms | **180 ms** |
| `poll:req` + `poll:ack` | 5 000 | **28 ms** | 46 ms | **65 ms** |

---

## 🤝 Contributing

Zapraszamy programistów, administratorów i pasjonatów protokołów sieciowych do współtworzenia projektu!
1. Stwórz Fork repozytorium.
2. Utwórz branch tematyczny (`git checkout -b feature/nowy-dialekt-eu`).
3. Sformatuj kod zgodnie ze standardami i uruchom testy.
4. Otwórz Pull Request z opisem wprowadzonych zmian.

---

## 📄 License & Trademark Notice

Projekt dystrybuowany na licencji **Apache License 2.0**. Szczegóły w pliku [LICENSE](LICENSE).

### 🛡️ Trademark Notice
Kod źródłowy silnika jest w 100% wolny i otwarty (Open Source), jednak nazwy **„Adcelero”**, **„ElasticName”**, logotypy, znaki towarowe oraz identyfikacja wizualna podlegają ochronie prawnej. Użycie kodu silnika w projektach własnych lub komercyjnych nie uprawnia do posługiwania się marką i znakami towarowymi Adcelero bez uprzedniej pisemnej zgody.

<div align="center">
  <sub>Zbudowane z pasją i dumą przez zespół inżynierów <b><a href="https://adcelero.pl">Adcelero.pl</a></b> 🚀</sub>
</div>
