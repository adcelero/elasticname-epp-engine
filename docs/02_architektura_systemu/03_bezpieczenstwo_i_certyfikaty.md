# Bezpieczeństwo, Uwierzytelnianie i Certyfikaty TLS

W niniejszym dokumencie opisano architekturę bezpieczeństwa systemu **ElasticNameEngine**, w tym uwierzytelnienie dwustronne TLS w komunikacji z rejestrem NASK, zarządzanie magazynami kluczy JKS, mechanizm autoryzacji REST API (RBAC) oraz zabezpieczenia sesji webowej.

---

## 1. Komunikacja TLS z Rejestrem NASK (mTLS)

Rejestr domen krajowych NASK wymaga bezpiecznego połączenia **Mutual TLS (mTLS)**, w którym obie strony (klient Adcelero oraz serwer NASK) weryfikują swoje certyfikaty kryptograficzne.

```mermaid
graph LR
    subgraph ElasticNameEngine [Play WSClient]
        KS[nask_keystore.jks<br/>Certyfikat Kliencki Adcelero]
        TS[nask_truststore.jks<br/>Certyfikaty CA Rejestru NASK]
    end

    subgraph Rejestr NASK [EPP Server: registry.dns.pl]
        NASK_CERT[Certyfikat Serwera NASK]
        NASK_CA[Weryfikacja Certyfikatu Adcelero]
    end

    KS -->|1. Prezentacja tożsamości klienta| NASK_CA
    NASK_CERT -->|2. Weryfikacja tożsamości serwera| TS
```

### Konfiguracja w `application.conf`:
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

- **`nask_keystore.jks`:** Zawiera klucz prywatny oraz certyfikat klienta EPP wydany dla firmy Adcelero przez centrum certyfikacji akceptowane przez NASK.
- **`nask_truststore.jks`:** Zawiera certyfikaty główne urzędów certyfikacji (Root CA) NASK, umożliwiając bezpieczne zweryfikowanie autentyczności endpointu `https://registry.dns.pl/registry/epp`.

---

## 2. Uwierzytelnianie i Autoryzacja REST API (`SecuredController`)

Każde żądanie kierowane do endpointów API (`/api/domain/*`, `/api/contact/*`, `/api/host/*`, `/api/registrar/*`) podlega restrykcyjnej autoryzacji w klasie [SecuredController.scala](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/security/SecuredController.scala).

### Mechanizm Działania:
1. W żądaniu JSON przekazywane są pola `user` oraz `password`.
2. Hasło jest porównywane z haszem zapisanym w bazie danych za pomocą zapytania SQL:
   ```sql
   SELECT id, user, access_type, pricelist_id, balance, default_dns, default_dns_ip
   FROM users WHERE user = ? AND `password` = MD5(?)
   ```
3. Po poprawnym uwierzytelnieniu tworzony jest obiekt `Command` zawierający model `User` z polem `accessType` (rolą).

### Macierz Kontroli Dostępu Opartej na Rolach (RBAC):

| Operacja API | Rola `root` | Rola `DomainCloudAPI` | Rola `web` |
| :--- | :---: | :---: | :---: |
| `domainInfo` | ✅ Tak | ✅ Tak | ❌ Nie |
| `domainCheck` | ✅ Tak | ✅ Tak | ✅ Tak |
| `domainRegister` / `domainRegisterNoCheck` | ✅ Tak | ✅ Tak | ✅ Tak |
| `domainBook` | ✅ Tak | ✅ Tak | ❌ Nie |
| `domainRenew` / `domainReactivate` | ✅ Tak | ✅ Tak | ✅ Tak |
| `domainDelegate` | ✅ Tak | ✅ Tak | ✅ Tak |
| `autoRenewDisable` | ✅ Tak | ❌ Nie | ❌ Nie |
| `changeRegistrant` | ✅ Tak | ❌ Nie | ❌ Nie |
| `contactCreate` | ✅ Tak | ✅ Tak | ✅ Tak |
| `contactDelete` / `contactInfo` | ✅ Tak | ❌ Nie | ❌ Nie |
| `hostCreate` | ✅ Tak | ✅ Tak | ❌ Nie |
| `hostInfo` / `hostUpdate` | ✅ Tak | ❌ Nie | ❌ Nie |
| `RegistrarBalance` / `ListDomains` | ✅ Tak | ❌ Nie | ❌ Nie |

---

## 3. Bezpieczeństwo Sesji Webowej i Tokeny Jednorazowe (Nonce)

### A. Podpis Cyfrowy Ciasteczek Sesyjnych
Sesje użytkowników portalu webowego (`/account/*`, `/domains/*`, `/basket/*`) są podpisywane kluczem `play.crypto.secret`. W sesji przechowywane są:
- `userName` – identyfikator zalogowanego użytkownika (adres e-mail),
- `priceList` – identyfikator przypisanego cennika,
- `accessType` – poziom uprawnień (`web`, `DomainCloudAPI`, `root`),
- `domain_name` – kontekst przetwarzanej w koszyku domeny.

### B. Procedura Bezpiecznego Resetu Hasła (Nonce Token)
1. Użytkownik podaje adres e-mail w formularzu `/account/reset-password`.
2. Metoda [Users.getNonce](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/model/Users.scala#L138-L152) generuje unikalny token kryptograficzny:
   ```scala
   val fullCode = DigestUtils.sha256Hex(
     System.currentTimeMillis() + email + Base64.getEncoder.encodeToString(email.getBytes)
   )
   val nonce = fullCode.substring(0, 6) // 6-znakowy kod SMS/Email
   ```
3. Kod jest zapisywany w kolumnie `users.nonce` i wysyłany na adres e-mail użytkownika za pośrednictwem modułu `play-mailer`.
4. Po podaniu kodu i ustawieniu nowego hasła w [Users.byNameNonce](file:///Users/explorer/adcelero/projekty/ElasticName/elasticnameengine/app/pl/elasticname/core/model/Users.scala#L61-L72), token jest **natychmiastowo i bezpowrotnie usuwany** (`update users set nonce='' where nonce=?`), co uniemożliwia ataki typu replay.

---

[⬅️ Poprzedni: Model Aktorowy i EPP](02_model_aktorowy_i_epp.md) | [🏠 Powrót do Spisu Treści](../README.md) | [Następny: Schemat Bazy Slick ➡️](../03_model_danych_i_baza/01_schemat_bazy_slick.md)

