# Portal Webowy, Routing Play i Widoki Twirl

W niniejszym dokumencie opisano architekturę aplikacji internetowej **ElasticNameEngine**, strukturę tras w pliku `conf/routes`, logikę kontrolerów strefy publicznej oraz strefy klienta, a także strukturę szablonów widoków **Twirl**.

---

## 1. Architektura Routingu i Podział Stref (`conf/routes`)

Routing aplikacji został podzielony na dwie główne domeny funkcjonalne:
1. **Strefa Publiczna (`web.pub`):** Dostępna bez uwierzytelnienia (strona główna, cenniki, wyszukiwarka domen, logowanie i rejestracja konta).
2. **Strefa Klienta (`web.client`):** Zabezpieczona mechanizmem `whenLoggedIn` w klasie [SecuredController.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/security/SecuredController.scala) (zarządzanie domenami, koszyk, płatności, finanse).

```mermaid
graph TD
    subgraph conf/routes
        R_PUB[Strefa Publiczna /]
        R_CLI[Strefa Klienta /account, /domains, /basket]
        R_API[REST API /api/*]
    end

    R_PUB --> C_IDX[web.pub.Index]
    R_PUB --> C_DOM[web.pub.Domain]
    R_PUB --> C_ACC[web.pub.Account]

    R_CLI --> CC_ACC[web.client.Account]
    R_CLI --> CC_DOM[web.client.Domains]
    R_CLI --> CC_BSK[web.client.Basket]
    R_CLI --> CC_PAY[web.client.Payment]

    R_API --> A_DOM[api.Domain]
    R_API --> A_CON[api.Contact]
    R_API --> A_HST[api.Host]
    R_API --> A_REG[api.Registrar]
```

---

## 2. Kontrolery Strefy Publicznej (`pl.elasticname.web.pub`)

### A. Kontroler `Index.scala`
- `GET /`: Renderuje stronę główną (`views.html.pub.index`).
- `GET /prices`: Pobiera z bazy aktualne stawki rejestracji i odnowień dla głównych rozszerzeń (`.pl`, `.com.pl`, `.waw.pl`, `.biz.pl`, `.info.pl`) za pomocą metody `Pricelist.pricesPerTypes(2)` i renderuje stronę cennika.
- `GET /terms-of-use`: Wyświetla regulamin świadczenia usług.

### B. Wyszukiwarka i Sugestie Domen (`Domain.scala`)
- `GET/POST /web-domain/search`: Odbiera frazę kluczową (np. `mojafirma`) i wywołuje silnik [Suggestions.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/model/Suggestions.scala). Silnik ten:
  1. Wyodrębnia nazwę i rozszerzenie.
  2. Równolegle sprawdza dostępność domeny w NASK (`domainCheck`) dla wszystkich dostępnych TLD w cenniku.
  3. Zwraca listę wolnych nazw wraz z cenami brutto i netto.
- `POST /web-domain/check`: Szybki endpoint AJAX zwracający JSON `{ success: true, available: true/false }`.

### C. Zarządzanie Kontem i Autentykacja (`Account.scala`)
- `GET/POST /account/login`: Logowanie użytkownika; po sukcesie zapisuje tożsamość w sesji (`userName`, `priceList`, `accessType`).
- `GET /account/logout`: Niszczy bieżącą sesję (`Redirect("/").withNewSession`).
- `GET/POST /account/create`: Jednoczesna rejestracja użytkownika w systemie i utworzenie obiektu abonenta w rejestrze NASK (`Contacts.save`).
- `GET/POST /account/reset-password`: Dwuetapowa procedura resetowania hasła z wysyłką jednorazowego kodu nonce przez e-mail.

---

## 3. Kontrolery Strefy Klienta (`pl.elasticname.web.client`)

Wszystkie akcje w tej strefie wykorzystują wrapper `whenLoggedIn`, który w przypadku braku aktywnej sesji automatycznie przekierowuje do `/account/login`.

### A. Dashboard i Finanse (`Account.scala`)
- `GET /account/dashboard`: Podsumowanie liczby domen aktywnych, wygasających w ciągu 30 dni oraz wymagających reaktywacji z kwarantanny.
- `GET /account/payments`: Historia wpłat i doładowań salda.
- `GET /account/invoices`: Zestawienie płatności z możliwością pobrania danych bilingowych.
- `GET /account/transactions`: Pełna księga operacji obciążeniowych i zwrotów z salda.

### B. Zarządzanie Domenami (`Domains.scala`)
- `GET /domains/active`: Lista aktywnych domen abonenta ze stronicowaniem.
- `GET /domains/expiring`: Lista domen wymagających natychmiastowego przedłużenia.
- `GET /domains/reactivate`: Lista domen w kwarantannie (do 30 dni po wygaśnięciu).
- `GET /domains/manage`: Panel wyboru metody obsługi domeny (`views.html.client.domains.manage` z kontrolera [Domains.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/web/client/Domains.scala#L64), trasa [routes](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/conf/routes#L43)), prezentujący pulpit decyzji po rejestracji lub z listy domen i kierujący do:
  1. Zmiany serwerów DNS (`/domains/delegate`).
  2. Konfiguracji przekierowania na adres IP hostingu (`/domains/forward`).
- `GET/POST /domains/delegate`: Formularz zmiany serwerów DNS dla domeny.
- `GET/POST /domains/forward`: Konfiguracja przekierowania domeny na adres IP (rekordy A, MX, NS w strefie BIND).
- `GET /domains/register`: Bezpośrednie wywołanie rejestracji z automatyczną blokadą `autoRenewDisable`.
- `GET /domains/renew`: Przedłużenie ważności domeny lub jej reaktywacja w zależności od daty wygaśnięcia.

### C. Koszyk i Integracja Płatności (`Basket.scala` & `Payment.scala`)
- `GET/POST /basket/register-domain`, `/basket/renew-domain`, `/basket/reactivate-domain`, `/basket/transfer-domain`:
  Renderuje zunifikowany widok koszyka `views.html.client.basket.basket_view`. Widok ten prezentuje:
  1. Nazwę operacji i wyliczoną cenę z przypisanego cennika.
  2. Wybór abonenta/kontaktu.
  3. Przycisk opłaty bezpośredniej z salda (jeśli saldo $\ge$ kwota netto).
  4. Przycisk płatności online **PayPal Smart Payment Buttons**.
- `POST /payment/status`: Endpoint odbierający potwierdzenie transakcji z PayPal SDK:
  - Weryfikuje status zamówienia w PayPal (`order.status == "COMPLETED"`).
  - Zapisuje transakcję w `payment_transaction`.
  - Atomowo doładowuje saldo użytkownika w `payments` i `users.balance`.
  - Przekierowuje użytkownika do finalizacji zakupu domeny.

---

## 4. Szablony Widoków Twirl (`app/views/`)

Struktura szablonów HTML/Twirl:
```text
app/views/
├── pub/
│   ├── index.scala.html               # Strona główna z wyszukiwarką
│   ├── prices.scala.html              # Cennik publiczny
│   ├── termsofuse.scala.html          # Regulamin serwisu
│   ├── domain/
│   │   └── search.scala.html          # Wyniki wyszukiwania z koszykiem
│   ├── account/
│   │   ├── login.scala.html           # Formularz logowania
│   │   ├── create.scala.html          # Rejestracja nowego konta
│   │   ├── createlogin.scala.html     # Szybkie logowanie z poziomu koszyka
│   │   ├── resetpassword.scala.html   # Krok 1 resetu hasła (e-mail)
│   │   └── resetpassword_step2.scala.html # Krok 2 (kod nonce i nowe hasło)
│   └── page/layout.scala.html         # Główny layout strony publicznej
├── client/
│   ├── layout.scala.html              # Layout panelu klienta z nawigacją
│   ├── _sidebar/
│   │   ├── saldo.scala.html           # Widget bieżącego salda
│   │   ├── directpayment.scala.html   # Szybkie doładowanie
│   │   └── domains.scala.html         # Skróty operacji domenowych
│   ├── basket/
│   │   └── basket_view.scala.html     # Zintegrowany koszyk zakupowy
│   ├── account/
│   │   ├── dashboard.scala.html       # Panel główny klienta
│   │   ├── payments.scala.html        # Historia wpłat
│   │   ├── invoices.scala.html        # Zestawienie faktur
│   │   └── transactions.scala.html    # Historia transakcji
│   └── domains/
│       ├── active.scala.html          # Lista aktywnych domen
│       ├── expiring.scala.html        # Domeny wygasające
│       ├── reactivate.scala.html      # Domeny w kwarantannie
│       ├── manage.scala.html          # Pulpit wyboru metody konfiguracji domeny (DNS vs IP)
│       ├── delegate.scala.html        # Zmiana serwerów DNS
│       ├── forward.scala.html         # Konfiguracja przekierowania IP
│       └── search.scala.html          # Wyszukiwarka wewnątrz panelu
```

---

[⬅️ Poprzedni: Referencja REST API](01_rest_api_referencja.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Protokół EPP i Dialekty ➡️](../05_integracja_nask_i_epp/01_protokol_epp_i_dialekty.md)

