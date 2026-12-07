-- V136 : Prestataire externe (guest), ajouté par un organisateur à son événement, jamais publié.
-- Sans catégorie ni sous-catégorie (la réservation est rangée par reservations.rubrique_key). Avec
-- un email, il a un compte dès l'ajout (onboarding comme un prestataire provisionné) ; sans email
-- (prestataire « libre »), il n'a pas d'utilisateur.
-- Les autres statuts gardent utilisateur, catégorie et sous-catégorie obligatoires.

ALTER TABLE prestataires ALTER COLUMN utilisateur_id DROP NOT NULL;
ALTER TABLE prestataires ALTER COLUMN category_key DROP NOT NULL;
ALTER TABLE prestataires ALTER COLUMN subcat_key DROP NOT NULL;

ALTER TABLE prestataires ADD CONSTRAINT chk_prestataires_guest_or_complete CHECK (
    status = 'GUEST'
    OR (utilisateur_id IS NOT NULL AND category_key IS NOT NULL AND subcat_key IS NOT NULL)
);
