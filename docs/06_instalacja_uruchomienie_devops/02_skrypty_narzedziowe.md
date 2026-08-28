# Skrypty Narzędziowe, Automatyzacja DevOps i Konserwacja

W niniejszym dokumencie opisano skrypty operacyjne, narzędzia diagnostyczne oraz procedury utrzymaniowe systemu **ElasticNameEngine**.

---

## 1. Szablon Wdrożeniowy na Serwer Zdalny (`deploy.sh.example`)

Szablon [deploy.sh.example](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/deploy.sh.example) realizuje pełen automatyczny proces od weryfikacji kodu po synchronizację plików na serwerze docelowym:

```mermaid
graph TD
    A[Uruchomienie deploy.sh] --> B[1. Wywołanie build_all.sh]
    B --> C{Kompilacja i Stage OK?}
    C -->|Błąd| D[Przerwanie wdrożenia]
    C -->|Sukces| E[2. Sprawdzenie katalogu target/universal/stage]
    E --> F[3. Synchronizacja rsync over SSH na serwer]
    F --> G[Pomyślne wdrożenie na serwerze]
```

### Treść Szablonu:
```bash
#!/bin/bash
set -e

# Konfiguracja środowiska wdrożeniowego
SSH_KEY="${SSH_KEY:-~/.ssh/id_rsa}"
REMOTE_USER="${REMOTE_USER:-deploy}"
REMOTE_HOST="${REMOTE_HOST:-example.com}"
REMOTE_PATH="${REMOTE_PATH:-/opt/elasticnameengine}"

ENGINE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BASE_DIR="$(cd "${ENGINE_DIR}/.." && pwd)"

# Krok 1: Kompilacja wielomodułowa
"${BASE_DIR}/build_all.sh"

# Krok 2: Weryfikacja stage
if [ ! -d "${ENGINE_DIR}/target/universal/stage" ]; then
    echo "[Deploy Error] Brak katalogu stage!"; exit 1
fi

# Krok 3: Synchronizacja rsync
rsync -az -e "ssh -i ${SSH_KEY} -o StrictHostKeyChecking=no" \
    --rsync-path "sudo rsync" \
    "${ENGINE_DIR}/target/universal/stage/" \
    "${REMOTE_USER}@${REMOTE_HOST}:${REMOTE_PATH}/"
```

---

## 2. Tunele SSH do Środowisk NASK i Bazy Danych

Ponieważ komunikacja z rejestrem NASK oraz zdalną bazą MySQL jest ograniczona regułami firewalla i białymi listami adresów IP, lokalne środowisko deweloperskie wykorzystuje tunele SSH:

| Skrypt | Cel i Przeznaczenie | Polecenie SSH |
| :--- | :--- | :--- |
| **`ssh_nask.sh`** | Tunelowanie ruchu EPP do środowiska produkcyjnego NASK (`registry.dns.pl:443`). | `ssh adcelero -L 443:registry.dns.pl:443 -N` |
| **`ssh_nask_test.sh`** | Tunelowanie ruchu do środowiska testowego OT&E NASK (`qregistry.nask.waw.pl:80`). | `ssh adcelero -L 80:qregistry.nask.waw.pl:80 -N` |
| **`ssh_mysql.sh`** | Tunelowanie portu MySQL (3306) z serwera produkcyjnego na `127.0.0.1:3306`. | `ssh adcelero -L 3306:127.0.0.1:3306 -N` |

---

## 3. Narzędzia Konserwacji i Diagnostyki w PHP

### A. Sprawdzenie Salda w NASK (`balance.php`)
Szybki skrypt testujący endpoint `/api/registrar/balance` i wyświetlający bieżący depozyt finansowy w NASK:
```bash
php balance.php
```

### B. Automatyczna Korekta Statusów (`korekta_statusu.php`)
Skrypt wsadowy (batch job), który przeszukuje bazę domen pod kątem rekordów bez flagi blokady odnowień i asynchronicznie wywołuje `/api/domain/auto-renew-disable`:
```php
$st = $db->query(
  "SELECT id, name FROM domains 
   WHERE (status IS NULL OR status <> 'clientRenewProhibited')
   AND date_expire > NOW() AND book = 0
   ORDER BY date_expire ASC LIMIT 50"
);
// Wywołanie curl do /api/domain/auto-renew-disable i aktualizacja w bazie
```

### C. Synchronizacja Portfolio Domen z Rejestrem (`uzupelnienie.php`)
Narzędzie migracyjno-naprawcze:
1. Odczytuje listę nazw z pliku `listadomen.txt`.
2. W przypadku braku wpisu w lokalnej bazie danych, odpytuje rejestr NASK przez `/domain/info`.
3. Wyciąga parametry: `ns1`, `ns2`, `registrant`, `contact_tech`, `authinfo`, `date_created`, `date_expire`, `date_updated`.
4. Tworzy kompletny wpis w tabeli `domains`.

---

## 4. Skrypty Python i SQL

- **`setup_registry_params.sql`:** Skrypt inicjalizujący tabelę `registry_params` z adresami endpointów produkcyjnych i testowych NASK, danymi uwierzytelniającymi oraz domyślnymi serwerami DNS (`ns1.adcelero.pl;ns2.adcelero.pl`).
- **`update_prices.py`:** Skrypt Pythona (wykorzystujący bibliotekę `pymysql`) do masowej aktualizacji stawek rejestracji i odnowień domen w tabeli `pricelist_map`.
- **`check_db.py` / `select_prices.py`:** Narzędzia pomocnicze do weryfikacji spójności połączenia z bazą i odczytu aktywnych cenników.

---

[⬅️ Poprzedni: Środowisko i Build](01_srodowisko_i_build.md) | [🏠 Powrót do Spisu Treści](../README.md)

