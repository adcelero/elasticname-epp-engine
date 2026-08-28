# Kompletna Referencja REST API

Wszystkie endpointy API w systemie **ElasticNameEngine** przyjmują żądania typu `POST` z ciałem w formacie `application/json` i wymagają uwierzytelnienia polami `user` i `password`.

---

## 1. Uwierzytelnianie i Kody Odpowiedzi HTTP

### Parametry Uwierzytelniania w Ciele JSON:
```json
{
  "user": "twoj_login_lub_email",
  "password": "twoje_haslo",
  "...": "pozostale parametry komendy"
}
```

### Zwracane Kody HTTP:
- `200 OK`: Żądanie przetworzone (wynik logiczny w polu `success: true/false`).
- `401 Unauthorized`: Błędne dane logowania lub brak uprawnień roli.
- `400 Bad Request`: Brakujące lub błędne parametry w zapytaniu.
- `500 Internal Server Error`: Krytyczny błąd wewnętrzny lub błąd komunikacji.

---

## 2. Endpointy Domenowe (`/api/domain/*`)

### A. Sprawdzenie Dostępności (`POST /api/domain/check`)
Sprawdza dostępność nazwy w rejestrze oraz możliwość rezerwacji.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "superprojekt.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "domain": "superprojekt.pl",
  "available": true,
  "available_reserve": true
}
```

---

### B. Informacje o Domenie (`POST /api/domain/info`)
Pobiera szczegółowe metadane domeny z rejestru NASK.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "adcelero.pl",
    "authinfo": "opcjonalny_kod_authinfo"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "domain": [
    { "name": "adcelero.pl" },
    { "roid": "D_100234-NASK" },
    { "status": "clientRenewProhibited" },
    { "registrant": "sware0001" },
    { "contact": "sware0001" },
    { "ns": "ns1.adcelero.pl" },
    { "ns": "ns2.adcelero.pl" },
    { "clID": "software" },
    { "crDate": "2020-05-10T12:00:00.0Z" },
    { "exDate": "2027-05-10T12:00:00.0Z" }
  ]
}
```

---

### C. Rejestracja Domeny (`POST /api/domain/register`)
Rejestruje domenę z automatyczną weryfikacją dostępności oraz pobraniem środków z salda.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "mojanowafirma.pl",
    "registrant": "ADC0001",
    "ns1": "ns1.adcelero.pl",
    "ns2": "ns2.adcelero.pl",
    "contactAdmin": "ADC0001",
    "contactTech": "ADC0001"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "createDate": "2026-08-16 21:00:00",
  "expireDate": "2027-08-16 21:00:00"
}
```

---

### D. Bezpośrednia Rejestracja bez Pre-Checku (`POST /api/domain/register-no-check`)
Rejestruje domenę w rejestrze NASK bezpośrednio (komenda `domainRegisterNoCheck` z kontrolera [Domain.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/api/Domain.scala#L39)), z pominięciem wewnętrznego synchronicznego zapytania `domainCheck` (pre-check).

> [!NOTE]
> **Różnica względem standardowej rejestracji (`POST /api/domain/register`):**
> - Standardowy endpoint `POST /api/domain/register` najpierw wykonuje synchroniczny pre-check (`domainCheck`) do rejestru i dopiero po potwierdzeniu dostępności wysyła ramkę `create`.
> - Endpoint `POST /api/domain/register-no-check` pomija fazę pre-checku i natychmiast wysyła komendę rejestracji EPP `create`. Jest on dedykowany dla scenariuszy o wysokiej wydajności (np. zamówienia z koszyka w portalu webowym, gdzie dostępność została już sprawdzona w poprzednim kroku, lub operacje hurtowe), co pozwala zredukować liczbę zapytań do rejestru i skrócić czas odpowiedzi (RTT).

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "mojanowafirma.pl",
    "registrant": "ADC0001",
    "ns1": "ns1.adcelero.pl",
    "ns2": "ns2.adcelero.pl",
    "contactAdmin": "ADC0001",
    "contactTech": "ADC0001"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "createDate": "2026-08-16 21:00:00",
  "expireDate": "2027-08-16 21:00:00"
}
```

**Odpowiedź Błędu (np. domena zajęta lub błąd walidacji):**
```json
{
  "success": false,
  "msg": "Object exists"
}
```

---

### E. Przedłużenie Ważności (`POST /api/domain/renew`)
Przedłuża okres ważności domeny o 1 rok.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "mojanowafirma.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "name": "mojanowafirma.pl",
  "expireDate": "2028-08-16 21:00:00"
}
```

---

### F. Reaktywacja z Kwarantanny (`POST /api/domain/reactivate`)
Odzyskuje domenę znajdującą się w 30-dniowym okresie kwarantanny.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "wygasladomena.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "name": "wygasladomena.pl",
  "expireDate": "2027-08-16 21:00:00"
}
```

---

### G. Blokada Auto-Renew (`POST /api/domain/auto-renew-disable`)
Nakłada status `clientRenewProhibited` w rejestrze NASK.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "adcelero.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "msg": "Command completed successfully"
}
```

---

### H. Delegacja Serwerów DNS (`POST /api/domain/delegate`)
Zmienia serwery nazw dla zarejestrowanej domeny.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "twojadomena.pl",
    "ns1": "ns1.cloudflare.com",
    "ns2": "ns2.cloudflare.com",
    "oldns1": "ns1.adcelero.pl",
    "oldns2": "ns2.adcelero.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "msg": "Command completed successfully"
}
```

---

### I. Zmiana Abonenta / Cesja (`POST /api/domain/change-registrant`)
Modyfikuje identyfikator podmiotu będącego abonentem domeny.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "twojadomena.pl",
    "registrant": "ADC0002"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "msg": "Command completed successfully"
}
```

---

## 3. Endpointy Kontaktów / Abonentów (`/api/contact/*`)

### A. Utworzenie Kontaktu (`POST /api/contact/create`)
Tworzy obiekt kontaktu w NASK i lokalnej bazie danych.

> [!NOTE]
> **Rola obiektu `domain` w żądaniu:**
> Przekazywany obiekt `"domain": { "name": "domena.pl" }` służy w architekturze systemu do wyznaczenia aktora konfiguracji rejestru dla danego TLD (`registry.pl`), dzięki czemu system kieruje komendę utworzenia kontaktu do właściwego rejestru domen.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": { "name": "domena.pl" },
  "contact": {
    "name": "Jan Kowalski",
    "organization": "Adcelero Sp. z o.o.",
    "street": "Chlebna 79a",
    "pc": "38-460",
    "city": "Jedlicze",
    "cc": "PL",
    "phone": "+48.134380000",
    "email": "kontakt@adcelero.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "registrant": "ADC0001",
  "createDate": "2026-08-16 21:00:00"
}
```

---

### B. Informacje o Kontakcie (`POST /api/contact/info`)
**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "contact": {
    "id": "ADC0001"
  }
}
```

---

### C. Usunięcie Kontaktu (`POST /api/contact/delete`)
**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "contact": {
    "id": "ADC0001"
  }
}
```

---

## 4. Endpointy Serwerów Nazw (`/api/host/*`)

### A. Rejestracja Własnego Serwera Nazw (Glue Record) (`POST /api/host/create`)
**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "host": {
    "name": "ns1.twojadomena.pl",
    "ip": "192.0.2.44"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "host": "ns1.twojadomena.pl",
  "createDate": "2026-08-16 21:00:00"
}
```

---

### B. Aktualizacja Adresu IP Hostu (`POST /api/host/update`)
**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "host": {
    "name": "ns1.twojadomena.pl",
    "ip": "192.0.2.50",
    "oldip": "192.0.2.44"
  }
}
```

---

## 5. Endpointy Rejestratora i Raportów (`/api/registrar/*`)

### A. Sprawdzenie Salda Depozytu w NASK (`POST /api/registrar/balance`)
Zwraca aktualny stan środków przedpłaconych na koncie Partnera w NASK.

> [!NOTE]
> **Rola obiektu `domain` w żądaniu:**
> Obiekt `"domain": { "name": "domaincloud.pl" }` (lub dowolna inna nazwa z danej końcówki) służy w architekturze systemu do wyznaczenia aktora konfiguracji rejestru dla danego TLD (`registry.pl`), z którego pobierane są parametry sesji oraz saldo depozytu u Partnera.

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": {
    "name": "domaincloud.pl"
  }
}
```

**Odpowiedź Sukcesu:**
```json
{
  "success": true,
  "balance": 15420.50
}
```

---

### B. Raport Listy Domen (`POST /api/registrar/list-domains`)
Generuje raport domen zarejestrowanych na profilu Partnera w NASK ze stronicowaniem (`Paging`).

**Żądanie:**
```json
{
  "user": "abuczek",
  "password": "twoje_haslo",
  "domain": { "name": "domaincloud.pl" },
  "paging": {
    "offset": 0,
    "limit": 100
  }
}
```

---

[⬅️ Poprzedni: Kolejkowanie i Finanse](../03_model_danych_i_baza/02_kolejkowanie_i_finanse.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Portal Webowy ➡️](02_portal_webowy.md)

