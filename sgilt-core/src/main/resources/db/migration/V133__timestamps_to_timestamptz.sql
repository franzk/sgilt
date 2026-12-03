-- Les horodatages (création, suppression, expiration, envoi, scan…) deviennent des instants : TIMESTAMPTZ
-- en base, Instant côté Java, sérialisés en UTC (« …Z ») et convertis à l'heure de l'utilisateur par
-- le navigateur. Avant, un TIMESTAMP sans fuseau écrit par une JVM en UTC (conteneur) s'affichait
-- tel quel : une heure de moins qu'à Paris en hiver, deux en été.
--
-- Pas de AT TIME ZONE : la conversion relit chaque valeur dans le fuseau de la session, que le driver
-- JDBC règle sur celui de la JVM. Flyway tournant dans sgilt-core, c'est le fuseau dans lequel ces
-- valeurs ont été écrites : UTC sur staging et prod, celui de la machine en local.
--
-- Les heures de l'événement (date + heure de début / fin) ne sont pas concernées : ce sont des heures
-- locales, pas des instants.
ALTER TABLE utilisateurs
    ALTER COLUMN created_at      TYPE TIMESTAMPTZ,
    ALTER COLUMN deleted_at      TYPE TIMESTAMPTZ,
    ALTER COLUMN cgu_accepted_at TYPE TIMESTAMPTZ;

ALTER TABLE prestataires
    ALTER COLUMN created_at TYPE TIMESTAMPTZ,
    ALTER COLUMN deleted_at TYPE TIMESTAMPTZ;

ALTER TABLE evenements
    ALTER COLUMN created_at TYPE TIMESTAMPTZ;

ALTER TABLE journal_evenements
    ALTER COLUMN created_at TYPE TIMESTAMPTZ;

ALTER TABLE reservations
    ALTER COLUMN created_at TYPE TIMESTAMPTZ,
    ALTER COLUMN updated_at TYPE TIMESTAMPTZ;

ALTER TABLE reservation_feed
    ALTER COLUMN created_at TYPE TIMESTAMPTZ,
    ALTER COLUMN deleted_at TYPE TIMESTAMPTZ;

ALTER TABLE reservation_reminders
    ALTER COLUMN sent_at TYPE TIMESTAMPTZ;

ALTER TABLE onboarding
    ALTER COLUMN expires_at                     TYPE TIMESTAMPTZ,
    ALTER COLUMN confirmation_period_expires_at TYPE TIMESTAMPTZ,
    ALTER COLUMN created_at                     TYPE TIMESTAMPTZ;

ALTER TABLE action_tokens
    ALTER COLUMN expires_at TYPE TIMESTAMPTZ,
    ALTER COLUMN created_at TYPE TIMESTAMPTZ;

ALTER TABLE generations_ia
    ALTER COLUMN last_generation_date_time TYPE TIMESTAMPTZ;

ALTER TABLE pages_evenement
    ALTER COLUMN created_at         TYPE TIMESTAMPTZ,
    ALTER COLUMN published_at       TYPE TIMESTAMPTZ,
    ALTER COLUMN first_published_at TYPE TIMESTAMPTZ;

ALTER TABLE billetteries
    ALTER COLUMN created_at TYPE TIMESTAMPTZ;

ALTER TABLE commandes
    ALTER COLUMN created_at TYPE TIMESTAMPTZ,
    ALTER COLUMN expires_at TYPE TIMESTAMPTZ,
    ALTER COLUMN scanned_at TYPE TIMESTAMPTZ;
