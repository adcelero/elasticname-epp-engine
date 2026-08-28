# Kolejkowanie Offline, Buforowanie i Mechanizmy Finansowe

W niniejszym dokumencie opisano architekturę rozliczeń finansowych, gwarancję integralności transakcji domenowych w warunkach zawodności sieci oraz mechanizm buforowania zadań offline (`CommandBuffer`) w systemie **ElasticNameEngine**.

---

## 1. Dwuetapowy Model Transakcyjności Finansowej (Financial Safety Net)

Rejestracja i odnawianie domen wiążą się z bezpośrednim kosztem w rejestrze zewnętrznym (NASK). Ponieważ operacje sieciowe mogą zakończyć się niepowodzeniem (np. błąd walidacji, zajęcie domeny przez innego rejestratora w tej samej milisekundzie, awaria łącza), system stosuje **dwuetapowy wzorzec rezerwacji i automatycznego wycofywania środków (Compensating Transaction)**.

```mermaid
sequenceDiagram
    autonumber
    participant S as DomainService
    participant E as Executor
    participant PT as PaidTransaction
    participant U as Users & Transactions (DB)
    participant RF as RegistryFactory & NASK

    S->>E: apply(cmd)
    E->>PT: payment(cmd)
    PT->>U: Sprawdzenie salda (price.nett <= balance)
    alt Brak środków
        U-->>PT: InsufficientFunds
        PT-->>E: InsufficientFunds
        E-->>S: Błąd braku środków
    else Środki wystarczające
        PT->>U: Blokada kwoty: Users.pay (balance = balance - price.nett)
        U-->>PT: Paid (zapis w tabeli transactions)
        PT-->>E: Paid
        E->>RF: registry.run(cmd)
        alt Rejestr zwrócił SUKCES (success = true)
            RF-->>E: JSON { success: true }
            E-->>S: Sukces (środki pozostają pobrane)
        else Rejestr zwrócił BŁĄD (success = false / timeout)
            RF-->>E: JSON { success: false, msg: ... }
            E->>PT: payment.withdraw(cmd)
            PT->>U: Zwrot środków: Users.refund (balance = balance + price.nett)
            U-->>PT: Refund zalogowany w transactions (action_type='refund')
            PT-->>E: Withdrawn
            E-->>S: Zwrócenie błędu do klienta z bezpiecznym stanem konta
        end
    end
```

### Implementacja w `Executor.scala`:
```scala
payment(cmd) flatMap {
  case Paid => registry.run(cmd).flatMap {
    case response: JsValue if response is "success" => Future.successful(response)
    case response: JsValue => payment.withdraw(cmd).map { withdrawn => response }
  }
  case TransactionError => Future.successful(Json.obj("success" -> false, "msg" -> "Execution error - error processing transaction"))
  case PriceNotSet => Future.successful(Json.obj("success" -> false, "msg" -> s"Execution error - Price for command ${cmd.name} is not set"))
  case InsufficientFunds => Future.successful(Json.obj("success" -> false, "msg" -> "Execution error - insufficient funds"))
}
```

---

## 2. Model Salda Przedpłaconego (Prepaid Balance) i Płatności

1. **Doładowanie Konta (`topUpBalance`):**
   - Klient dokonuje płatności przez zintegrowaną bramkę **PayPal** ([Payment.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/web/client/Payment.scala)).
   - Po potwierdzeniu statusu `COMPLETED` następuje automatyczne przeliczenie kwoty brutto na saldo netto ([Payments.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/model/Payments.scala#L35-L60)):
     $$\text{balance\_afterpayment} = \text{user.balance} + \frac{\text{transaction.price}}{1.23}$$
   - Tworzony jest rekord w tabeli `payments` oraz aktualizowane jest saldo `users.balance`.

2. **Księgowanie Transakcji (`transactions`):**
   - Każda udana operacja rejestruje wpis z polami `domain`, `action_type`, `price_net`, `price_gross` oraz `balance_aftertrans`.
   - W przypadku operacji wycofanej (`refund`) zapisywany jest wpis kompensacyjny z wartościami ujemnymi cen (`price_net * -1`).

---

## 3. Buforowanie Zadań Offline (`CommandBuffer`)

W przypadku, gdy rejestr zewnętrzny jest niedostępny lub wystąpi przekroczenie limitu czasu odpowiedzi aktora (`AskTimeoutException` lub `ActorNotFound`), system nie odrzuca bezpowrotnie polecenia, lecz zapisuje je w tabeli `command_buffer`:

```scala
// Implementacja w RegistryFactory.scala
case ex: ActorNotFound =>
  CommandBuffer.save(cmd)
  Json.obj("success" -> false, "msg" -> s"Execution error - registry ${cmd.domain.domainTld} not found - command saved for future execution")

case ex: AskTimeoutException =>
  CommandBuffer.save(cmd)
  Json.obj("success" -> false, "msg" -> s"Execution error - got timeout waiting for response from registry ${cmd.domain.domainTld}")
```

### Struktura Bufora w MySQL:
```sql
CREATE TABLE `command_buffer` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `saved` DATETIME NOT NULL,
  `registry` VARCHAR(16) NOT NULL,
  `command` TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

Zapisany surowy obiekt JSON komendy (`Json.stringify(cmd.raw)`) umożliwia późniejsze ponowienie wykonania przez skrypty asynchroniczne lub operatora systemu po przywróceniu łączności z rejestrem.

---

[⬅️ Poprzedni: Schemat Bazy Slick](01_schemat_bazy_slick.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Referencja REST API ➡️](../04_interfejsy_i_api/01_rest_api_referencja.md)

