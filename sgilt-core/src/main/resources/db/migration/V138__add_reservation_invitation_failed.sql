-- V138 : Repère « invitation impossible » d'une réservation externe. Un prestataire externe saisi
-- à la création de l'événement depuis le parcours public est ajouté sans son e-mail quand on n'a
-- pas pu l'inviter (adresse d'un compte qui n'est pas un prestataire, erreur technique) : la note
-- du suivi l'explique, ce repère la signale sur la carte et dans la fiche de la réservation.

ALTER TABLE reservations
    ADD COLUMN invitation_failed BOOLEAN NOT NULL DEFAULT FALSE;
