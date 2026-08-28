# Protokół EPP NASK, Dialekty i Obsługa Komunikatów Asynchronicznych

W niniejszym dokumencie szczegółowo opisano warstwę integracyjną **DialectPL**, specyfikę protokołu **EPP (Extensible Provisioning Protocol)** w dialekcie Rejestru Domen Krajowych **NASK (Schema 2.1)**, zarządzanie sesją HTTP/TLS, strukturę generowanych ramek XML oraz asynchroniczną obsługę kolejki wiadomości rejestru (`PollProcessing`).

---

## 1. Model Transportowy i Zarządzanie Sesją (`Production.scala`)

W odróżnieniu od standardowego modelu EPP opartego o surowe gniazda TCP ze stałym strumieniem danych (Direct TCP over TLS), rejestr NASK oferuje interfejs **EPP over HTTPS**, w którym ramki XML przesyłane są jako treść żądań `POST` na endpoint `https://registry.dns.pl/registry/epp`.

```mermaid
sequenceDiagram
    autonumber
    participant App as DialectPL (Production.scala)
    participant NASK as Rejestr NASK EPP (HTTPS)

    Note over App,NASK: 1. Faza Ustanowienia Sesji (Relogin)
    App->>NASK: POST <epp><command><greet/></command></epp>
    NASK-->>App: <greeting> (wersje schematów EPP)
    App->>NASK: POST <epp><command><logout/></command></epp>
    NASK-->>App: 1500 Command completed successfully
    App->>NASK: POST <epp><command><login><clID>...<pw>...</login></command></epp>
    NASK-->>App: Set-Cookie: SESSIONID=abc123xyz (lub JSESSIONID)
    Note over App: Zapisanie sessionCookie w pamięci

    Note over App,NASK: 2. Wykonywanie Operacji Domenowej
    App->>NASK: POST z nagłówkiem Cookie: SESSIONID=abc123xyz + Ramka <domain:create>
    NASK-->>App: EPP Response (kod 1000) + <msgQ count="1" id="98765"/>

    Note over App,NASK: 3. Asynchroniczny Odbiór Wiadomości z Kolejki (Poll)
    App->>NASK: POST <poll op="req"/>
    NASK-->>App: Treść zdarzenia (np. <pollDomainAutoRenewed>)
    App->>NASK: POST <poll op="ack" msgID="98765"/>
    NASK-->>App: 1000 Acknowledged
```

### Ekstrakcja Ciasteczek Sesyjnych:
Klasa [Production.scala](file:///Users/explorer/adcelero/projekty/ElasticName/DialectPL/src/main/scala/pl/elasticname/dialect/pl/transport/Production.scala#L168-L175) parsuje nagłówki `Set-Cookie` / `set-cookie`:
```scala
def extractCookie(r: play.api.libs.ws.WSResponse): Option[play.api.libs.ws.WSCookie] = {
  val cookies = r.headers.getOrElse("Set-Cookie", r.headers.getOrElse("set-cookie", Seq.empty))
  cookies.flatMap(c => 
    "(?i)(JSESSIONID|SESSIONID)=([^;]+)".r.findFirstMatchIn(c)
      .map(m => play.api.libs.ws.DefaultWSCookie(m.group(1), m.group(2)))
  ).headOption
}
```

---

## 2. Przestrzenie Nazw XML i Schematy NASK EPP 2.1

Wszystkie ramki XML generowane przez dialekt NASK używają oficjalnych schematów XSD:

| Prefiks XML | Przestrzeń Nazw (Namespace URI) | Zastosowanie |
| :--- | :--- | :--- |
| `epp` | `http://www.dns.pl/nask-epp-schema/epp-2.1` | Główna koperta protokołu EPP |
| `domain` | `http://www.dns.pl/nask-epp-schema/domain-2.1` | Operacje na domenach (create, check, info, renew, update) |
| `contact` | `http://www.dns.pl/nask-epp-schema/contact-2.1` | Operacje na abonentach (create, info, delete) |
| `host` | `http://www.dns.pl/nask-epp-schema/host-2.1` | Operacje na serwerach nazw (create, update, info) |
| `extdom` | `http://www.dns.pl/nask-epp-schema/extdom-2.1` | Rozszerzenia domen NASK (book, reactivate) |
| `extcon` | `http://www.dns.pl/nask-epp-schema/extcon-2.1` | Flagi kontaktu NASK (osoba fizyczna vs firma) |
| `extreport` | `http://www.dns.pl/nask-epp-schema/extreport-2.1` | Raporty bilingowe i lista zarejestrowanych domen |

---

## 3. Przykłady Ramek XML EPP

### A. Sprawdzenie Dostępności Domeny (`Check.scala`)
```xml
<epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
     xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
  <command>
    <check>
      <domain:check xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1" 
                    xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
        <domain:name>adcelero.pl</domain:name>
      </domain:check>
    </check>
    <clTRID>software</clTRID>
  </command>
</epp>
```

### B. Rejestracja Domeny z Delegacją DNS (`Create.scala`)
```xml
<epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
     xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
  <command>
    <create>
      <domain:create xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
                     xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
        <domain:name>twojadomena.pl</domain:name>
        <domain:period unit="y">1</domain:period>
        <domain:ns>ns1.adcelero.pl</domain:ns>
        <domain:ns>ns2.adcelero.pl</domain:ns>
        <domain:registrant>ADC0001</domain:registrant>
        <domain:contact type="admin">ADC0001</domain:contact>
        <domain:contact type="tech">ADC0001</domain:contact>
        <domain:authInfo>
          <domain:pw>7f9a1c4b2e8d3f0a</domain:pw>
        </domain:authInfo>
      </domain:create>
    </create>
    <clTRID>software</clTRID>
  </command>
</epp>
```

### C. Reaktywacja z Kwarantanny (`Renew.scala`)
```xml
<epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
  <command>
    <renew>
      <domain:renew xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
        <domain:name>twojadomena.pl</domain:name>
        <domain:curExpDate>2026-08-01</domain:curExpDate>
        <domain:period unit="y">1</domain:period>
      </domain:renew>
    </renew>
    <extension>
      <extdom:renew xmlns:extdom="http://www.dns.pl/nask-epp-schema/extdom-2.1">
        <extdom:reactivate/>
      </extdom:renew>
    </extension>
    <clTRID>software</clTRID>
  </command>
</epp>
```

---

## 4. Asynchroniczna Kolejka Zdarzeń (`Poll` & `ReactTo`)

Podczas wykonywania dowolnej komendy, jeśli odpowiedź zawiera element `<msgQ count="X" id="Y"/>` o wartości `count > 0`:
1. `Production.scala` natychmiast wysyła zapytanie `<poll op="req"/>`.
2. Zwrócona treść przekazywana jest do klasy [ReactTo.scala](file:///Users/explorer/adcelero/projekty/ElasticName/DialectPL/src/main/scala/pl/elasticname/dialect/pl/action/ReactTo.scala).
3. `ReactTo` rozpoznaje typ zdarzenia:
   - **`pollDomainAutoRenewed`:** Przesyła węzeł XML do aktora [PollProcessing](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/poll/PollProcessing.scala), który aktualizuje datę wygaśnięcia w bazie `domains.date_expire` (+1 rok).
   - **`extreportData` (Status `SUCCESS`):** Automatycznie wywołuje pobranie wygenerowanego raportu asynchronicznego (`GetReport`).
4. `Production.scala` wysyła potwierdzenie odebrania `<poll op="ack" msgID="Y"/>`.

---

## 5. Tabela Kodów Wyników EPP w `Read.scala`

| Kod EPP | Klasyfikacja | Akcja Systemu |
| :--- | :--- | :--- |
| **`1000`** | Command completed successfully | Zwrócenie odpowiedzi sukcesu (`success: true`) z sparsowanymi danymi. |
| **`1001`** | Action pending | Komenda oczekuje na przetworzenie w rejestrze (np. generowanie raportu). |
| **`1300`** | Command completed successfully; no messages | Pusta kolejka poll. |
| **`1301`** | Command completed successfully; ack to dequeue | Wiadomość poll potwierdzona i usunięta z kolejki. |
| **`1500`** | Command completed successfully; ending session | Wylogowanie z sesji NASK. |
| **`2002`** | Command use error (Session expired) | Zwrócenie `{ relogin: true }`, unieważnienie ciasteczka i automatyczny relogin. |
| **`2200`** (kod `6004`) | Authentication error (Password expired) | Zwrócenie `{ changePassword: true }`, wygenerowanie i wysłanie nowego hasła do NASK. |
| **`2302`** | Object exists | Błąd próby zarejestrowania zajętego obiektu (domena/kontakt/host). |
| **`2306`** | Parameter policy error | Niezgodność danych z regułami NASK (np. niepoprawny PESEL/NIP/kod pocztowy). |
| `> 2000` | Błędy ogólne rejestru | Zwrócenie `{ success: false, msg: "Registry.pl: " + extValue.reason }` i wycofanie opłaty. |

---

[⬅️ Poprzedni: Portal Webowy](../04_interfejsy_i_api/02_portal_webowy.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Środowisko i Build ➡️](../06_instalacja_uruchomienie_devops/01_srodowisko_i_build.md)
