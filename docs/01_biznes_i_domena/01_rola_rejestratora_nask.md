# Rola Rejestratora NASK i Cykl Życia Domeny .pl

Niniejszy dokument opisuje ramy formalne, biznesowe oraz protokołowe funkcjonowania systemu **ElasticNameEngine** w roli bezpośredniego Partnera/Rejestratora w Rejestrze Domen Krajowych prowadzonym przez **NASK (Naukowa i Akademicka Sieć Komputerowa – Państwowy Instytut Badawczy)**.

---

## 1. Model Partnerski i Akredytacja NASK

Jako bezpośredni rejestrator w programie Partnerskim NASK dla domen `.pl`, firma **adcelero** komunikuje się bezpośrednio z systemem centralnym rejestru za pośrednictwem protokołu **EPP (Extensible Provisioning Protocol)** w dialekcie polskim (wersja schematu NASK 2.1).

### Obowiązki i Uprawnienia Rejestratora:
1. **Zarządzanie Obiektami:** Tworzenie i aktualizacja obiektów `contact` (abonent), `host` (serwery nazw DNS) oraz `domain` (domeny).
2. **Utrzymanie Depozytu Finansowego (Prepaid):** Wszystkie operacje rejestru (rejestracje, odnowienia, reaktywacje) są rozliczane w czasie rzeczywistym z konta przedpłaconego Partnera w NASK (sprawdzane komendą `RegistrarBalance`).
3. **Certyfikacja i Bezpieczeństwo:** Komunikacja odbywa się z uwierzytelnieniem dwustronnym TLS (certyfikaty klienckie i klucze w magazynach JKS) oraz dedykowanym identyfikatorem klienta (`clID`) i hasłem (`pw`).

---

## 2. Cykl Życia Domeny w Rejestrze NASK

Domena z rozszerzeniem `.pl` (oraz domenami funkcjonalnymi i regionalnymi) przechodzi przez ściśle określone stany w NASK:

```mermaid
stateDiagram-v2
    [*] --> Dostępna: Domena wolna w rejestrze
    Dostępna --> Zarezerwowana: Rezerwacja (Book - 14 dni)
    Dostępna --> Zarejestrowana: Rejestracja natychmiastowa (Create / 1 rok)
    Zarezerwowana --> Zarejestrowana: Opłacenie rezerwacji
    Zarezerwowana --> Dostępna: Wygaśnięcie rezerwacji (14 dni)
    
    Zarejestrowana --> Zarejestrowana: Przedłużenie (Renew / +1 rok)
    Zarejestrowana --> Kwarantanna: Brak odnowienia przed date_expire
    
    Kwarantanna --> Zarejestrowana: Reaktywacja (Reactivate / do 30 dni)
    Kwarantanna --> Dostępna: Usunięcie po 30 dniach kwarantanny
```

### Szczegółowy Opis Faz:

| Faza | Czas Trwania | Opis Operacyjny | Dostępne Operacje EPP |
| :--- | :--- | :--- | :--- |
| **Dostępna (Available)** | Bezterminowo | Domena nie istnieje w bazie NASK lub wygasła kwarantanna poprzedniego abonenta. | `domainCheck`, `domainRegister`, `domainBook` |
| **Rezerwacja (Booked)** | 14 dni | Blokada nazwy dla konkretnego rejestratora/abonenta. Brak wpisu w strefie DNS (domena nie działa). | `domainRegister` (zamiana na rejestrację), zwolnienie rezerwacji |
| **Aktywna (Registered / Active)** | Zazwyczaj 1 rok (lub wielokrotność) | Domena w pełni delegowana w DNS, działa poczta i WWW. | `domainInfo`, `domainRenew`, `domainDelegate`, `changeRegistrant`, `autoRenewDisable` |
| **Kwarantanna (Expired / Pending Delete)** | 30 dni po dacie `date_expire` | Domena przestaje działać w DNS (ruch zablokowany). Wyłączność na odzyskanie posiada dotychczasowy abonent. | `domainReactivate` (przedłużenie z odzyskaniem) |
| **Usunięcie (Purged)** | Natychmiast po 30 dniach | Domena wraca do puli nazw wolnych i może zostać zarejestrowana przez kogokolwiek. | `domainCheck`, `domainRegister` |

---

## 3. Statusy EPP i Specyfika Automatycznych Odnowień (Auto-Renew)

Standard EPP NASK definiuje zestaw statusów kontrolujących zachowanie domeny. W systemie **ElasticNameEngine** kluczową rolę odgrywa status **`clientRenewProhibited`**.

### Problem Domyślnego Auto-Renew w NASK
- W architekturze NASK, jeśli w momencie wygasania domeny rejestrator nie zgłosi usunięcia ani nie ustawi statusu blokady, NASK może automatycznie **przedłużyć domenę na kolejny rok (Auto-Renew)** i obciążyć depozyt finansowy Partnera.
- Jeśli abonent końcowy nie opłacił domeny w portalu Adcelero, dochodzi do niepożądanego kosztu po stronie rejestratora.

### Strategia ElasticNameEngine:
1. **Automatyczne Nakładanie `clientRenewProhibited`:**
   Po każdej udanej rejestracji (`domainRegister`) w portalu klienta ([Domains.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/web/client/Domains.scala#L253-L265)), system natychmiast asynchronicznie wysyła komendę `autoRenewDisable`:
   ```scala
   autoRenewDisabled <- if ((registered is "success") && domain.isDefined) domains.run(
     new Command(
       name = "autoRenewDisable",
       login = Login(user.get.user, ""),
       domain.get,
       raw = Json.obj(),
       user.get,
       Paging(0, 0),
       new Contact(idRegistry = "", name = ""),
       new Host(name = "")
     )
   )
   ```
2. **Korekta Masowa Statusów (`korekta_statusu.php`):**
   Skrypt cron cyklicznie sprawdza domeny aktywne w lokalnej bazie MySQL, które nie mają nadanego statusu `clientRenewProhibited`, i wysyła komendy aktualizacji do NASK.
3. **Nasłuch Zdarzeń Rejestru (`PollDomainAutoRenewed`):**
   Jeśli mimo to rejestr dokona automatycznego odnowienia (np. przed nałożeniem flagi), wiadomość z kolejki EPP NASK (`<pollDomainAutoRenewed>`) jest przechwytywana przez [ReactTo.scala](file:///Users/explorer/adcelero/projekty/ElasticName/DialectPL/src/main/scala/pl/elasticname/dialect/pl/action/ReactTo.scala#L29-L33) i przekazywana do aktora [PollProcessing](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/poll/PollProcessing.scala), który automatycznie przesuwa lokalną datę wygaśnięcia domeny o 1 rok do przodu ([DomainAutoRenewed.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/poll/DomainAutoRenewed.scala)).

---

## 4. Zestawienie Statusów EPP w Dialekcie NASK

| Status EPP | Znaczenie w NASK | Wpływ na ElasticNameEngine |
| :--- | :--- | :--- |
| `ok` | Domena aktywna bez blokad. | Standardowy stan domeny po autoryzacji operacji. |
| `clientRenewProhibited` | Blokada automatycznego odnowienia przez Partnera. | Standardowy stan po rejestracji w Adcelero w celu ochrony środków finansowych. |
| `clientHold` | Wstrzymanie publikacji w strefie DNS przez Partnera. | Stosowane przy nadużyciach lub braku płatności. |
| `serverHold` | Wstrzymanie publikacji przez NASK. | Blokada administracyjna lub prawna na poziomie rejestru głównego. |
| `pendingDelete` | Domena w fazie kwarantanny / usuwania. | Wymaga użycia `domainReactivate` zamiast standardowego `domainRenew`. |
| `clientTransferProhibited` | Blokada transferu domeny do innego rejestratora. | Ochrona przed nieautoryzowanym przejęciem domeny. |

---

[⬅️ Powrót do Spisu Treści](../README.md) | [Następny: Główne Procesy Domenowe ➡️](02_procesy_domenowe.md)

