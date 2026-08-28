# Architektura Systemu i Przegląd Komponentów

Platforma **ElasticNameEngine** została zaprojektowana w oparciu o architekturę modułową i asynchroniczny model reaktywny w języku **Scala 2.12**. Całość rozwiązania składa się z trzech ściśle współpracujących projektów/modułów SBT.

---

## 1. Modułowy Podział Architektury

```mermaid
graph TD
    subgraph Moduł 1: Protocol [pl.elasticname:protocol:1.0.2]
        P_CMD[Command & Login]
        P_OBJ[Domain, Contact, Host, User]
        P_PARAM[RegistryParams]
        P_SYNTAX[JsExpressions & NameExtensions]
    end

    subgraph Moduł 2: DialectPL [pl.elasticname.dialect:pl:0.4.8]
        D_REG[Aktor Registry - registry.pl]
        D_VAL[Aktor Validator - validator.pl]
        D_TRANS[Transport Production.scala]
        D_XML[EPP XML Generators & Parsers]
        D_REACT[ReactTo - zdarzenia Poll]
    end

    subgraph Moduł 3: ElasticNameEngine [ElasticNameEngine:1.0.1]
        E_API[REST API Controllers]
        E_WEB[Web Controllers: pub & client]
        E_SEC[SecuredController]
        E_SERV[Domain, Contact, Host Services]
        E_EXEC[Executor & PaidTransaction]
        E_FACT[RegistryFactory & ValidatorFactory]
        E_CONF[RegistryConfigFactory]
        E_POLL[PollProcessing]
        E_DNS[Aktor DNS & BIND9 Zones]
        E_DB[Slick ORM & MySQL Database]
        E_PAY[PayPal SDK Integration]
    end

    E_API --> E_SEC
    E_WEB --> E_SEC
    E_SEC --> E_SERV
    E_SERV --> E_FACT
    E_SERV --> E_EXEC
    E_EXEC --> D_REG
    E_FACT --> D_VAL
    D_REG --> D_TRANS
    D_TRANS --> D_XML
    D_TRANS --> D_REACT
    D_REACT --> E_POLL
    E_SERV --> E_DB
    E_EXEC --> E_DB
    E_WEB --> E_DNS
    E_WEB --> E_PAY

    DialectPL -.->|zależy od| Protocol
    ElasticNameEngine -.->|zależy od| Protocol
    ElasticNameEngine -.->|zależy od| DialectPL
```

---

## 2. Szczegółowy Opis Modułów

### A. Moduł `Protocol` (`pl.elasticname.protocol`)
Biblioteka bazowa definiująca uniwersalny protokół komunikacyjny niezależny od konkretnego rejestru domen:
- **`Command` & `Login`:** Abstrakcja komendy bilingowo-domenowej przekazywanej w systemie wraz z metadanymi żądającego użytkownika (`User`) oraz stronicowaniem (`Paging`).
- **Modele Domenowe:** Niezmienne i rozszerzalne obiekty `Domain`, `Contact`, `Host`, `User`, `RegistryParams`.
- **Rozszerzenia Składniowe (Syntax Sugar):**
  - `JsExpressions`: Wygodne operatory `>` (pobranie pola tekstowego jako String) oraz `~` (pobranie jako `Option[String]`) dla `JsValue`.
  - `NameExtensions`: Metody pomocnicze dla domen: `headLevel`, `tailLevel`, `tld`, `isIDN` (wykrywanie znaków narodowych).
- **Pomocniki (`helpers`):** `Hash` (generowanie losowych tokenów alfanumerycznych, skrótów MD5 i SHA-256).

### B. Moduł `DialectPL` (`pl.elasticname.dialect.pl`)
Warstwa integracyjna dedykowana dla Rejestru Krajowego **NASK (.pl)**:
- **`Registry` (Aktor Akka `registry.pl`):** Przyjmuje uniwersalne obiekty `Command` i deleguje wykonanie do komponentu transportowego.
- **`Validator` (Aktor Akka `validator.pl`):** Weryfikuje specyficzne dla NASK reguły walidacji (formaty nazw IDN, wymagane pola kontaktu, poprawność adresów IP serwerów nazw).
- **`Production` (Transport):** Zarządza sesjami HTTP/TLS, logowaniem (`Login`), wylogowaniem (`Logout`), powitaniem (`Greet`), zmianą haseł oraz cyklicznym odpytywaniem kolejki (`Poll`).
- **Generatory i Parsery EPP:** Pakiety `epp.domain.*`, `epp.contact.*`, `epp.host.*`, `epp.root.*`, `epp.report.*` transformujące żądania na ramki XML EPP 2.1 i parsujące odpowiedzi na format JSON.

### C. Moduł `ElasticNameEngine`
Główna aplikacja serwerowa oparta o **Play Framework 2.6**:
- **Warstwa Kontrolerów:**
  - `pl.elasticname.api.*`: Bezstanowe API REST (`Domain`, `Contact`, `Host`, `Registrar`).
  - `pl.elasticname.web.pub.*`: Publiczny portal (strona główna, cenniki, regulamin, rejestracja, logowanie, reset hasła).
  - `pl.elasticname.web.client.*`: Panel klienta (dashboard, lista domen aktywnych/wygasających, koszyk, płatności, faktury, delegacje i przekierowania).
- **Warstwa Bezpieczeństwa:** `SecuredController` (uwierzytelnianie API przez hasła/hasze MD5 oraz ochrona sesji panelu webowego).
- **Silnik Wykonawczy i Finanse:** `Executor` powiązany z `PaidTransaction` zapewniający atomowość pobierania opłat i automatyczne zwroty.
- **Model Aktorowy Akka:**
  - `RegistryConfigFactory` (`registry.config`) – dynamiczne dostarczanie konfiguracji rejestrów z bazy.
  - `PollProcessing` – asynchroniczne przetwarzanie zdarzeń z kolejki NASK.
  - `DNS` – zarządzanie plikami stref serwera BIND9.
- **Warstwa Bazy Danych:** Asynchroniczny ORM **Slick 3.2** operujący na puli bazy MySQL `domaincloud`.
- **Płatności Elektroniczne:** Integracja z **PayPal Checkout Java SDK**.

---

## 3. Całościowy Przepływ Żądania (End-to-End Request Lifecycle)

```mermaid
sequenceDiagram
    autonumber
    actor Client as Klient API / Przeglądarka
    participant Route as Play routes & SecuredController
    participant Service as DomainService / ContactService
    participant ValFact as ValidatorFactory & validator.pl
    participant Exec as Executor & PaidTransaction
    participant RegFact as RegistryFactory & registry.pl
    participant Trans as Production (WSClient TLS)
    participant NASK as Serwer NASK EPP
    participant DB as MySQL (Slick DB)

    Client->>Route: POST /api/domain/register (JSON + Auth)
    Route->>Route: Weryfikacja użytkownika i uprawnień roli
    Route->>Service: przekazanie obiektu Command
    Service->>ValFact: validate(cmd)
    ValFact->>ValFact: validator.pl sprawdza syntaktykę i reguły NASK
    ValFact-->>Service: Walidacja pomyślna
    Service->>Exec: execute(cmd)
    Exec->>DB: Sprawdzenie salda usera (Pricelist) i pobranie środków
    DB-->>Exec: Środki zablokowane (Paid)
    Exec->>RegFact: registry.run(cmd)
    RegFact->>Trans: apply(cmd)
    Trans->>Trans: Sprawdzenie/uzyskanie sesji TLS (SESSIONID)
    Trans->>NASK: HTTP POST z ramką EPP <domain:create>
    NASK-->>Trans: EPP Response XML (kod 1000)
    Trans->>Trans: Translacja XML do JSON (Read/Translate)
    Trans-->>RegFact: JSON Response
    RegFact-->>Exec: JSON { success: true, createDate, expireDate }
    Exec-->>Service: Wynik sukcesu
    Service->>DB: Zapis utworzonej domeny w tabeli domains
    Service-->>Route: HTTP 200 Ok(JSON)
    Route-->>Client: JSON Response
```

---

[⬅️ Poprzedni: Procesy Domenowe](../01_biznes_i_domena/02_procesy_domenowe.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Model Aktorowy i EPP ➡️](02_model_aktorowy_i_epp.md)

