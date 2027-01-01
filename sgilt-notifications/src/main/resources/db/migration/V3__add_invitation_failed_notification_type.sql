-- Type de notification « invitation impossible » : un prestataire externe, saisi à la création de
-- l'événement, a été ajouté sans son e-mail faute d'avoir pu l'inviter.
ALTER TYPE notification_type ADD VALUE 'INVITATION_FAILED';
