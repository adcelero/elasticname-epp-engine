# Główne Procesy Domenowe i Model Rozliczeń

W niniejszym dokumencie szczegółowo opisano realizację procesów biznesowych i domenowych w systemie **ElasticNameEngine**, w tym rejestrację, odnawianie, reaktywację z kwarantanny, transfery, cesje, delegację serwerów nazw oraz strukturę cenników wielopoziomowych.

---

## 1. Proces Rejestracji Domeny (Domain Registration)

Rejestracja nowej nazwy w rejestrze NASK może przebiegać w trzech wariantach zależnie od kontekstu:

```mermaid
sequenceDiagram
    autonumber
    actor U as Użytkownik / API
    participant S as DomainService
    participant E as Executor & PaidTransaction
    participant V as Validator (validator.pl)
    participant N as NASK EPP (Production.scala)
    participant DB as Baza MySQL (domains/contacts)

    U->>S: Żądanie rejestracji (domainRegister)
    S->>V: Walidacja składni i parametrów
    V-->>S: OK (brak błędów)
    S->>N: Weryfikacja dostępności (domainCheck)
    N-->>S: available = true
    S->>E: Pobranie opłaty z salda użytkownika
    E-->>S: Paid (środki zablokowane)
    S->>N: Ramka EPP <domain:create>
    alt Rejestracja powiodła się w NASK
        N-->>S: 1000 Command completed successfully (crDate, exDate)
        S->>DB: Zapis domeny w tabeli domains
        S-->>U: JSON { success: true, createDate, expireDate }
    else Błąd w NASK (np. zajęta w ułamku sekundy)
        N-->>S: Kod błędu EPP (np. 2302)
        S->>E: payment.withdraw (automatyczny zwrot środków)
        E->>DB: Refund na konto usera (tabela transactions)
        S-->>U: JSON { success: false, msg: "Registry.pl..." }
    end
```

### Tryby Rejestracji:
1. **`domainRegister`** – Standardowa rejestracja poprzedzona natychmiastowym sprawdzeniem dostępności (`domainCheck`). Po sukcesie zapisywana w bazie z flagą `book=0`.
2. **`domainRegisterNoCheck`** – Tryb bezpośredni pomijający wewnętrzny pre-check (używany gdy dostępność została już sprawdzona w koszyku).
3. **`domainBook`** – 14-dniowa rezerwacja nazwy w NASK z rozszerzeniem `<extdom:book/>`. W bazie zapisywana z flagą `book=1`. Nie tworzy delegacji DNS.

---

## 2. Odnowienie i Reaktywacja (Renew & Reactivate)

W rejestrze NASK przedłużenie ważności domeny dzieli się na dwa stany:

### A. Standardowe Odnowienie (`domainRenew`)
- Dotyczy domen aktywnych (`date_expire > now()`).
- Zgłoszenie przesyła aktualną datę wygaśnięcia `<domain:curExpDate>` oraz okres `<domain:period unit="y">1</domain:period>`.
- Po sukcesie data ważności w bazie `domains.date_expire` jest przesuwana o 1 rok do przodu.

### B. Reaktywacja z Kwarantanny (`domainReactivate`)
- Dotyczy domen, które przekroczyły datę wygaśnięcia, ale nie minęło jeszcze 30 dni kwarantanny (`date_expire < now() AND date_expire + 30 days > now()`).
- W ramce EPP dodawane jest dedykowane rozszerzenie dialektu NASK:
  ```xml
  <extension>
    <extdom:renew xmlns:extdom="http://www.dns.pl/nask-epp-schema/extdom-2.1">
      <extdom:reactivate/>
    </extdom:renew>
  </extension>
  ```
- Operacja przywraca domenę do stanu pełnej aktywności w strefie DNS.

---

## 3. Transfer Domeny i Cesja (Change Registrant)

### A. Transfer z innego rejestratora (`domainTransfer`)
- Wymaga podania kodu autoryzacyjnego `AuthInfo` wygenerowanego przez dotychczasowego rejestratora.
- Przenosi obsługę bilingową i administracyjną domeny do Adcelero.

### B. Cesja / Zmiana Abonenta (`changeRegistrant`)
- Modyfikuje powiązanie domeny z obiektem kontaktu (`contact.id_registry`).
- W dialekcie NASK realizowane przez komendę `<domain:update>`:
  ```xml
  <domain:update xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
    <domain:name>twojadomena.pl</domain:name>
    <domain:chg>
      <domain:registrant>sware0045</domain:registrant>
    </domain:chg>
  </domain:update>
  ```
- Po sukcesie następuje aktualizacja pola `domains.registrant` w bazie danych.

---

## 4. Zarządzanie DNS i Przekierowania

System umożliwia dwa modele obsługi DNS dla zarejestrowanych domen:

1. **Delegacja Zewnętrzna (`domainDelegate`):**
   - Abonent wskazuje własne serwery nazw (np. Cloudflare, OVH, Cyberfolks).
   - Wysyłana jest komenda EPP `<domain:update>` z sekcjami `<domain:add>` i `<domain:rem>` dla obiektów serwerów nazw:
     ```xml
     <domain:update>
       <domain:name>twojadomena.pl</domain:name>
       <domain:add><domain:ns>ns1.twojadomena.pl</domain:ns><domain:ns>ns2.twojadomena.pl</domain:ns></domain:add>
       <domain:rem><domain:ns>ns1.adcelero.pl</domain:ns><domain:ns>ns2.adcelero.pl</domain:ns></domain:rem>
     </domain:update>
     ```
2. **Domyślne Serwery Nazw Adcelero i Przekierowania (`forward`):**
   - Domena delegowana jest na domyślne serwery DNS rejestratora (np. `ns1.adcelero.pl`, `ns2.adcelero.pl`).
   - Aktor [DNS](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/dns/DNS.scala) generuje lokalny plik strefy BIND w `/etc/bind/{domain}.db` z rekordami `A` (dla domeny i subdomeny `mail`), `MX` oraz `NS`.
   - Konfiguracja jest synchronizowana z tabelą `dns_records`.

---

## 5. Model Cenników Wielopoziomowych

Ceny operacji domenowych są w pełni dynamiczne i definiowane w relacyjnych tabelach bazy danych `pricelist` i `pricelist_map`.

### Struktura Mapowania Cen:

| Kolumna | Typ | Opis |
| :--- | :--- | :--- |
| `pricelist_id` | INT | Identyfikator cennika przypisanego do użytkownika (`users.pricelist_id`). |
| `domain` | VARCHAR(64) | Końcówka domeny (np. `.pl`, `.com.pl`, `.waw.pl`, `.info.pl`). |
| `operation_type` | VARCHAR(32) | Typ operacji: `domainRegister`, `domainRegisterNoCheck`, `domainRenew`, `domainReactivate`, itp. |
| `price_net` | FLOAT | Cena netto w PLN pobierana z salda użytkownika. |
| `price_gross` | FLOAT | Cena brutto w PLN uwzględniająca stawkę VAT 23%. |

### Zasada Działania:
Każdy użytkownik w systemie posiada przypisany identyfikator cennika (np. `1` = Partner Hurtowy, `2` = Cennik Standardowy Web). Przed wykonaniem dowolnej operacji płatnej [Pricelist.forTransaction](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/model/Pricelist.scala#L26-L41) wyznacza kwotę do pobrania na podstawie typu komendy oraz końcówki nazwy domeny.

---

[⬅️ Poprzedni: Rola Rejestratora NASK](01_rola_rejestratora_nask.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Przegląd Komponentów ➡️](../02_architektura_systemu/01_przeglad_komponentow.md)

