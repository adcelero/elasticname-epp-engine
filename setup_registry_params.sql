-- ==============================================================================
-- ADCELERO 2.0 - SKRYPT KONFIGURACYJNY REGISTRY_PARAMS (NASK EPP)
-- Uruchom na bazie MySQL (domaincloud) na serwerze GCP
-- ==============================================================================

USE domaincloud;

-- Utworzenie tabeli registry_params (jeśli nie istnieje)
CREATE TABLE IF NOT EXISTS `registry_params` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `registry` VARCHAR(16) NOT NULL,
  `client_id` VARCHAR(64) NOT NULL,
  `password` VARCHAR(128) NOT NULL,
  `change_password_at_login` TINYINT(1) DEFAULT 0,
  `url` VARCHAR(255) NOT NULL,
  `contact_prefix` VARCHAR(32) DEFAULT 'ADC',
  `name_servers` VARCHAR(255) DEFAULT 'ns1.adcelero.pl;ns2.adcelero.pl',
  `name_servers_ip` VARCHAR(255) DEFAULT '',
  UNIQUE KEY `idx_registry` (`registry`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ==============================================================================
-- OPCJA A: PRODUKCJA NASK EPP (HTTP/S Endpoint NASK)
-- Dokładny adres używany przez Play WSClient w Production.scala
-- ==============================================================================

INSERT INTO `registry_params` 
  (`registry`, `client_id`, `password`, `change_password_at_login`, `url`, `contact_prefix`, `name_servers`)
VALUES 
  ('pl', 'TWOJ_PROD_CLIENT_ID', 'TWOJE_PROD_HASLO', 0, 'https://registry.dns.pl/registry/epp', 'ADC', 'ns1.adcelero.pl;ns2.adcelero.pl')
ON DUPLICATE KEY UPDATE 
  `client_id` = VALUES(`client_id`),
  `password` = VALUES(`password`),
  `url` = VALUES(`url`),
  `name_servers` = VALUES(`name_servers`);


-- ==============================================================================
-- OPCJA B: TESTY OT&E NASK (registry = 'pl_test')
-- ==============================================================================

INSERT INTO `registry_params` 
  (`registry`, `client_id`, `password`, `change_password_at_login`, `url`, `contact_prefix`, `name_servers`)
VALUES 
  ('pl_test', 'software_test', 'ote_test_password_123', 0, 'https://ote-epp.dns.pl/registry/epp', 'ADC', 'ns1.adcelero.pl;ns2.adcelero.pl')
ON DUPLICATE KEY UPDATE 
  `client_id` = VALUES(`client_id`),
  `password` = VALUES(`password`),
  `url` = VALUES(`url`),
  `name_servers` = VALUES(`name_servers`);

-- Zgłoszenie potwierdzające aktualny stan w bazie
SELECT * FROM `registry_params`;
