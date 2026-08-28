# Schemat Bazy Danych MySQL i Mapowanie Slick 3.2

W niniejszym dokumencie przedstawiono kompletną strukturę bazy danych MySQL `domaincloud` oraz sposób jej mapowania w asynchronicznej warstwie ORM **Slick 3.2** w systemie **ElasticNameEngine**.

---

## 1. Diagram Relacji Bazy Danych (ERD)

```mermaid
erDiagram
    users ||--o{ contacts : "posiada (user_id)"
    users ||--o{ transactions : "posiada (user_id)"
    users ||--o{ payments : "otrzymuje doładowania (user_id)"
    users ||--o{ payment_transaction : "inicjuje transakcje (user_id)"
    pricelist ||--o{ pricelist_map : "definiuje stawki (pricelist_id)"
    users ||--|| pricelist : "przypisany cennik (pricelist_id)"
    contacts ||--o{ domains : "jest abonentem (id_registry = registrant)"
    domains ||--o{ dns_records : "strefa DNS (domainname = name)"

    domains {
        int id PK
        varchar name UK
        varchar registrant FK
        varchar contact_admin
        varchar contact_tech
        varchar ns1
        varchar ns2
        datetime date_created
        datetime date_expire
        datetime date_updated
        datetime date_transfered
        varchar client_id
        varchar update_client_id
        varchar authinfo
        tinyint book
        varchar status
    }

    contacts {
        int id PK
        int user_id FK
        varchar id_registry UK
        varchar name
        varchar organization
        varchar street
        varchar postal_info
        varchar city
        varchar country_code
        varchar telephone
        varchar fax
        varchar email
        varchar client_id
        varchar update_client_id
        varchar auth_info
        datetime date_created
        datetime date_updated
        datetime date_transfered
        varchar status
    }

    users {
        int id PK
        varchar user UK
        varchar password
        varchar access_type
        int pricelist_id FK
        float balance
        text default_dns
        text default_dns_ip
        varchar nonce
    }

    transactions {
        int id PK
        int user_id FK
        varchar domain
        varchar action_type
        datetime transation_time
        float price_net
        float price_gross
        float balance_aftertrans
    }

    payments {
        int id PK
        int user_id FK
        datetime payment_date
        float amount
        float balance_afterpayment
        varchar payment_transaction_id
    }

    payment_transaction {
        varchar id PK
        varchar status
        date date_began
        date date_completed
        int user_id FK
        varchar contact_id
        int price_id
        double price_amount
        varchar currency
        varchar description
        varchar language
        varchar product_name
        int product_quantity
        double product_price
        varchar purchase_url
        int provider_transaction_id
        int provider_payment_method_id
        varchar provider_transaction_title
    }

    pricelist_map {
        int id PK
        int pricelist_id FK
        varchar domain
        varchar operation_type
        float price_net
        float price_gross
    }

    registry_params {
        int id PK
        varchar registry UK
        varchar client_id
        varchar password
        tinyint change_password_at_login
        varchar url
        varchar contact_prefix
        varchar name_servers
        varchar name_servers_ip
    }

    command_buffer {
        int id PK
        datetime saved
        varchar registry
        text command
    }

    dns_records {
        int id PK
        varchar domainname
        varchar domain
        int ttl
        varchar class
        varchar type
        varchar content
    }
```

---

## 2. Opis Głównych Tabel i Pól

### A. Tabela `domains` i `domains_history`
Przechowuje stan domen zarządzanych przez system.
- `name` (VARCHAR(128), UNIQUE): Pełna nazwa FQDN domeny (np. `twojadomena.pl`).
- `registrant` (VARCHAR(32)): Identyfikator abonenta z tabeli `contacts.id_registry` (np. `ADC0001`).
- `ns1`, `ns2` (VARCHAR(128)): Aktualne serwery nazw delegowane w rejestrze.
- `date_created`, `date_expire`, `date_updated`, `date_transfered`: Znaczniki czasu cyklu życia domeny.
- `authinfo` (VARCHAR(64)): Kod autoryzacyjny do transferu wychodzącego.
- `book` (TINYINT(1)): Flaga `0` dla domeny zarejestrowanej, `1` dla rezerwacji (14-dniowej).
- `status` (VARCHAR(64)): Aktualny status EPP (np. `clientRenewProhibited`).

### B. Tabela `contacts`
Obiekty abonentów i kontaktów technicznych/administracyjnych.
- `id_registry` (VARCHAR(32), UNIQUE): Unikalny identyfikator rejestru nadawany zgodnie z prefiksem (np. `sware0012` lub `ADC0001`).
- `user_id` (INT): Relacja do konta użytkownika w tabeli `users`.
- `name`, `organization`, `street`, `postal_info`, `city`, `country_code`, `telephone`, `fax`, `email`: Dane teleadresowe abonenta.
- `client_id` (VARCHAR(32)): Identyfikator rejestratora/klienta tworzącego kontakt w NASK (np. `software`).
- `update_client_id` (VARCHAR(32)): Identyfikator podmiotu/rejestratora, który jako ostatni dokonał modyfikacji kontaktu (zgodnie z zapytaniem SQL w [Contacts.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/model/Contacts.scala#L43)).
- `auth_info` (VARCHAR(64)): Hasło/kod autoryzacyjny kontaktu.
- `date_created`, `date_updated`, `date_transfered`: Znaczniki czasu utworzenia, modyfikacji i transferu kontaktu w rejestrze.
- `status` (VARCHAR(64)): Aktualny status EPP obiektu kontaktu.

### C. Tabela `users`
Konta użytkowników i partnerów bilingowych.
- `user` (VARCHAR(128), UNIQUE): Login użytkownika (adres e-mail).
- `password` (VARCHAR(64)): Hasz hasła (MD5).
- `access_type` (VARCHAR(32)): Rola uprawnień (`root`, `DomainCloudAPI`, `web`).
- `pricelist_id` (INT): Przypisany identyfikator cennika.
- `balance` (FLOAT): Bieżące saldo przedpłacone (Prepaid) w PLN.
- `default_dns`, `default_dns_ip`: Domyślne serwery DNS użytkownika oddzielane średnikami.
- `nonce` (VARCHAR(64)): Jednorazowy token resetu hasła.

### D. Tabele Finansowe (`transactions`, `payments`, `payment_transaction`)
- `transactions`: Księga obciążeń i zwrotów za operacje domenowe (`action_type`: `domainRegister`, `domainRenew`, `refund`).
- `payments`: Historia uznań konta użytkownika po zrealizowaniu płatności.
- `payment_transaction`: Szczegóły sesji płatności elektronicznych (PayPal).

### E. Tabela `registry_params`
Konfiguracja parametrów połączenia z rejestrami zewnętrznymi.
- `registry`: Kod TLD (np. `pl`).
- `client_id`, `password`: Dane uwierzytelniające do EPP.
- `url`: Endpoint HTTP/HTTPS EPP (np. `https://registry.dns.pl/registry/epp`).
- `contact_prefix`: Prefiks do automatycznego generowania identyfikatorów kontaktów (np. `ADC`).

### F. Tabela `command_buffer`
Bufor zadań offline dla zapytań niedoręczonych z powodu awarii lub przekroczenia czasu oczekiwania na rejestr.

---

## 3. Asynchroniczne Mapowanie Slick 3.2 (Slick Interpolation & Mappers)

W odróżnieniu od klasycznych obiektowych definicji tabel `TableQuery`, system wykorzystuje wysokowydajną interpolację zapytań SQL w Slick (**Plain SQL Queries**) z automatycznymi konwerterami `GetResult`:

```scala
// Przykład konwertera GetResult dla modelu Domain
private implicit val domainMapper = GetResult(domain => {
  new Domain(
    ns1 = domain.nextStringOption,
    ns2 = domain.nextStringOption,
    registrant = domain.nextString,
    contactAdmin = domain.nextStringOption,
    contactTech = domain.nextStringOption,
    name = domain.nextString,
    clientID = domain.nextStringOption,
    dateCreated = domain.nextTimestampOption(),
    dateExpire = domain.nextTimestampOption(),
    updateClientID = domain.nextStringOption,
    dateUpdated = domain.nextTimestampOption(),
    dateTransfered = domain.nextTimestampOption(),
    authinfo = domain.nextStringOption,
    book = domain.nextBooleanOption()
  )
})

// Asynchroniczne zapytanie SQL zwracające Future[Option[Domain]]
def byName(name: String, userID: Int): Future[Option[Domain]] = {
  DB.db.run(
    sql"""
       SELECT ns1, ns2, registrant, contact_admin, contact_tech,
       domains.name, domains.client_id, domains.date_created, date_expire,
       domains.update_client_id, domains.date_updated,
       domains.date_transfered, authinfo, book
       FROM domains, contacts WHERE contacts.id_registry=domains.registrant
       AND domains.name=$name
       AND contacts.user_id=$userID
       """.stripMargin.as[Domain].headOption
  )
}
```
Metoda `DB.db.run(...)` wykonuje operację w dedykowanej puli wątków bazy danych bez blokowania wątków Akka / Netty frameworka Play.

---

[⬅️ Poprzedni: Bezpieczeństwo i Certyfikaty](../02_architektura_systemu/03_bezpieczenstwo_i_certyfikaty.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Kolejkowanie i Finanse ➡️](02_kolejkowanie_i_finanse.md)

