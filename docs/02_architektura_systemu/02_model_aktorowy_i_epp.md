# Model Aktorowy Akka i Asynchroniczność

System **ElasticNameEngine** wykorzystuje model aktorowy biblioteki **Akka (2.5.11)** do zapewnienia wysokiej skalowalności, separacji odpowiedzialności oraz asynchronicznej, nieblokującej komunikacji z zewnętrznymi rejestrami domen.

---

## 1. Topologia i Rejestr Aktorów

W strukturze systemu aktorzy są rejestrowani w drzewie hierarchii Akka za pośrednictwem modułów wstrzykiwania zależności **Play Guice** ([Module.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/Module.scala) oraz [DialectPL Module.scala](file:///Users/explorer/adcelero/projekty/ElasticName/DialectPL/src/main/scala/pl/elasticname/dialect/pl/Module.scala)).

```mermaid
graph TD
    subgraph ActorSystem: /user/
        RC["registry.config<br/>(RegistryConfigFactory)"]
        PP["PollProcessing<br/>(PollProcessing)"]
        DNS_A["dns<br/>(DNS - BIND9)"]
        R_PL["registry.pl<br/>(Registry - NASK)"]
        V_PL["validator.pl<br/>(Validator - NASK)"]
    end

    RF[RegistryFactory] -.->|actorSelection| R_PL
    VF[ValidatorFactory] -.->|actorSelection| V_PL
    D_SERV[DomainService / Client] -.->|actorSelection| DNS_A
    PROD[Production Transport] -.->|actorSelection| RC
    REACT[ReactTo] -.->|actorSelection| PP
```

### Wykaz Aktorów Systemowych:

| Ścieżka Aktora | Klasa Implementacji | Moduł | Rola i Odpowiedzialność |
| :--- | :--- | :--- | :--- |
| `user/registry.pl` | `pl.elasticname.dialect.pl.Registry` | DialectPL | Punkt wejścia do operacji w rejestrze NASK; deleguje zadanie do warstwy transportowej `Production`. |
| `user/validator.pl` | `pl.elasticname.dialect.pl.Validator` | DialectPL | Weryfikuje składnię i reguły biznesowe domen, kontaktów, hostów i raportów dla TLD `.pl`. |
| `user/registry.config` | `pl.elasticname.core.RegistryConfigFactory` | Engine | Magazyn konfiguracji parametrów rejestrów (`RegistryParams`); pobiera dane z tabeli `registry_params` i aktualizuje zmienione hasła. |
| `user/PollProcessing` | `pl.elasticname.core.poll.PollProcessing` | Engine | Odbiera i asynchronicznie przetwarza komunikaty z kolejki rejestru NASK (np. zdarzenia `pollDomainAutoRenewed`). |
| `user/dns` | `pl.elasticname.core.dns.DNS` | Engine | Zarządza lokalną bazą plików stref BIND9 (`/etc/bind/{domain}.db`); dodaje i aktualizuje rekordy A, MX, NS. |

---

## 2. Wzorce Komunikacji i Asynchroniczność

### A. Wzorzec Ask (`?`) i Integracja z `Future`
Komunikacja z aktorami odbywa się w sposób nieblokujący z użyciem mechanizmu `ask (?)` zwracającego obiekty `scala.concurrent.Future`.

Przykład z [RegistryFactory.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/RegistryFactory.scala#L23-L39):
```scala
private implicit val registryLookup: Timeout = 5 seconds

def run(cmd: Command): Future[JsValue] = {
  by(cmd.domain.domainTld).flatMap { registry =>
    (registry ? cmd).map {
      case rsp: JsValue => rsp
      case _ => Json.obj("success" -> false, "msg" -> "Execution error - response not recognized")
    }
  }
}
```

### B. Rozwiązywanie Referencji Aktorów (`ActorSelection` -> `resolveOne`)
System nie przechowuje na stałe referencji `ActorRef`, lecz dynamicznie rozwiązuje je na podstawie końcówki TLD:
```scala
private def by(tld: String): Future[ActorRef] = {
  system.actorSelection(system / s"registry.$tld").resolveOne()
}
```
Dzięki temu system jest **wielorejestrowy** – dodanie obsługi kolejnego rejestru (np. `registry.eu`, `registry.com`) wymaga jedynie powołania nowego aktora bez modyfikacji rdzenia aplikacji!

---

## 3. Strategie Odporności na Błędy (Fault Tolerance & Timeouts)

| Typ Błędu | Scenariusz | Reakcja Systemu |
| :--- | :--- | :--- |
| **`ActorNotFound`** | Brak aktora dla danego TLD (np. nieobsługiwana końcówka lub awaria modułu) | Komenda jest bezpiecznie zapisywana do bufora `CommandBuffer.save(cmd)`, a klient otrzymuje komunikat błędu z informacją o zbuforowaniu. |
| **`AskTimeoutException`** | Brak odpowiedzi od aktora rejestru w zdefiniowanym czasie (np. 5s / 30s) | Zapis komendy do `CommandBuffer.save(cmd)` w celu późniejszej weryfikacji lub powtórzenia; wycofanie blokady środków. |
| **Błąd Sesji NASK (Kod 2002)** | Wygaśnięcie sesji HTTP w rejestrze NASK | Transport `Production.scala` unieważnia ciasteczko (`sessionCookie = null`) i automatycznie ponawia procedurę logowania (`relogin`). |
| **Wymóg Zmiany Hasła (Kod 2200 / 6004)** | Rejestr NASK wymusza okresową zmianę hasła | Wygenerowanie nowego hasła przez `RegistryParams.newPassword()`, wykonanie komendy `Login.passwd` oraz aktualizacja w bazie przez `registry.config`. |

---

[⬅️ Poprzedni: Przegląd Komponentów](01_przeglad_komponentow.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Bezpieczeństwo i Certyfikaty ➡️](03_bezpieczenstwo_i_certyfikaty.md)

