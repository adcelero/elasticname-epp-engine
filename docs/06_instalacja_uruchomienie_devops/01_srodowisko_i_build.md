# Środowisko Uruchomieniowe, Konfiguracja i Proces Budowania

W niniejszym dokumencie opisano wymagania sprzętowo-programowe, konfigurację środowiska, strukturę pliku `application.conf` oraz pełny wielomodułowy cykl budowania i publikacji artefaktów systemu **ElasticNameEngine**.

---

## 1. Wymagania Środowiskowe

| Komponent | Wymagana Wersja | Uwagi i Kompatybilność |
| :--- | :--- | :--- |
| **System Operacyjny** | Linux (Debian 10/11, Ubuntu 20.04/22.04) lub macOS | Środowisko produkcyjne uruchomione na instancji Google Cloud Platform (GCP). |
| **Java Development Kit** | **OpenJDK 8** lub **OpenJDK 11** | Kompatybilność ze Scala 2.12.10 i Play Framework 2.6. Nie należy używać JDK 17+ ze względu na specyfikę kompilacji Play sbt-plugin. |
| **Scala** | **2.12.10** | Wspólna wersja dla wszystkich 3 modułów (`Protocol`, `DialectPL`, `ElasticNameEngine`). |
| **Simple Build Tool (SBT)** | **1.3.13** (uruchamiany przez `sbt-launch.jar`) | Niezbędny do kompilacji, resolucji zależności Ivy/Maven i budowania paczki `stage`. |
| **Baza Danych** | **MySQL 5.7** lub **MySQL 8.0** | Zestaw znaków `utf8mb4` / `utf8`, silnik transakcyjny InnoDB. |
| **DNS Server (opcjonalnie)** | **BIND9** | Wymagany w przypadku korzystania z lokalnego zarządzania plikami stref (`/etc/bind/`). |

---

## 2. Wielomodułowy Cykl Budowania (`build_all.sh`)

Ponieważ projekty są powiązane zależnościami bibliotecznymi, wdrożenie wymaga ścisłej kolejności kompilacji i lokalnej publikacji w repozytorium `~/.ivy2/local`.

```mermaid
graph TD
    A[Start: build_all.sh] --> B[1. Weryfikacja Java JDK 8/11]
    B --> C[2. Pobranie sbt-launch.jar jeśli brak]
    C --> D[3. Moduł Protocol: clean compile publishLocal]
    D --> E[4. Moduł DialectPL: clean compile publishLocal]
    E --> F[5. Moduł ElasticNameEngine: clean compile stage]
    F --> G[Paczka Gotowa w target/universal/stage/]
```

### Treść Skryptu Budowania `build_all.sh`:
```bash
#!/bin/bash
set -e

BASE_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
SBT_JAR="$BASE_DIR/sbt-launch.jar"
SBT_URL="https://repo.scala-sbt.org/scalasbt/maven-releases/org/scala-sbt/sbt-launch/1.3.13/sbt-launch.jar"

run_sbt() {
    java -Xms512M -Xmx1536M -Xss2M -jar "$SBT_JAR" "$@"
}

# Krok 1/3: Moduł Protocol
cd "$BASE_DIR/Protocol"
run_sbt clean compile publishLocal

# Krok 2/3: Moduł DialectPL
cd "$BASE_DIR/DialectPL"
run_sbt clean compile publishLocal

# Krok 3/3: Moduł ElasticNameEngine
cd "$BASE_DIR/elasticnameengine"
run_sbt clean compile stage
```

---

## 3. Kluczowe Sekcje Pliku Konfiguracyjnego `application.conf`

Plik konfiguracyjny [application.conf](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/conf/application.conf) steruje zachowaniem frameworka Play:

### A. Połączenie z Bazą Danych (Slick / MySQL)
```hocon
db = {
  url = "jdbc:mysql://127.0.0.1/domaincloud?zeroDateTimeBehavior=convertToNull&useLegacyDatetimeCode=false&serverTimezone=Europe/Berlin&useUnicode=yes&characterEncoding=utf8&useSSL=false"
  url = ${?DB_URL}
  driver = com.mysql.cj.jdbc.Driver
  user = "domaincloud"
  user = ${?DB_USER}
  password = "your_mysql_password_here"
  password = ${?DB_PASSWORD}
  connectionPool = disabled
}
```

### B. Magazyny Kluczy i Certyfikaty SSL (NASK TLS)
```hocon
play.ws {
  ssl {
    trustManager = {
      stores = [
        {
          type = "JKS"
          path = "conf/nask_truststore.jks"
          password = "changeit"
          password = ${?NASK_TRUSTSTORE_PASSWORD}
        }
      ]
    },
    keyManager = {
      stores = [
        {
          type = "JKS"
          path = "conf/nask_keystore.jks"
          password = "changeit"
          password = ${?NASK_KEYSTORE_PASSWORD}
        }
      ]
    }
  }
}
```

> [!TIP]
> **Lokalizacja plików magazynów kluczy JKS:**
> W konfiguracji ścieżki do magazynów kluczy podane są jako `conf/nask_truststore.jks` oraz `conf/nask_keystore.jks` (lub mogą być nadpisywane zmiennymi środowiskowymi). Pliki te muszą znajdować się w podkatalogu `conf/` modułu `elasticnameengine/` (lub w katalogu głównym paczki produkcyjnej `target/universal/stage/conf/`).

### C. Włączenie Modułów Wstrzykiwania Zależności (Guice)
```hocon
play.modules {
  enabled += pl.elasticname.core.Module
  enabled += pl.elasticname.dialect.pl.Module
}
```

### D. Konfiguracja Płatności PayPal SDK
```hocon
payment {
  paypal {
    client_id = "your_paypal_client_id_here"
    client_id = ${?PAYPAL_CLIENT_ID}
    secret = "your_paypal_secret_here"
    secret = ${?PAYPAL_SECRET}
    currency = "PLN"
  }
}
```

---

## 4. Uruchamianie Aplikacji

### Tryb Deweloperski (Development):
```bash
cd /Users/explorer/adcelero/projekty/ElasticName/elasticnameengine
java -jar ../sbt-launch.jar run
# Aplikacja dostępna pod adresem: http://localhost:9000
```

### Tryb Produkcyjny (Production Stage):
Po wykonaniu `build_all.sh` wygenerowany katalog `target/universal/stage` zawiera kompletny skrypt startowy oraz wszystkie spakowane pliki `.jar`:
```bash
cd /Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/target/universal/stage
./bin/elasticnameengine -Dconfig.file=conf/application.conf -Dhttp.port=80
```

---

[⬅️ Poprzedni: Protokół EPP i Dialekty](../05_integracja_nask_i_epp/01_protokol_epp_i_dialekty.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Skrypty Narzędziowe ➡️](02_skrypty_narzedziowe.md)

