-- V137 : Un prestataire dont le compte n'est pas encore activé passe en statut INVITED, comme le
-- client invité depuis le BO : il passera ACTIVE à l'activation (lien de son onboarding, ou
-- connexion après « mot de passe oublié »). D'ici là, aucune notification ne lui est envoyée.
-- Concerne les prestataires provisionnés depuis le BO ou ajoutés par un organisateur dont le lien
-- d'onboarding est encore ouvert, et les clés-en-main pas encore publiés (lien pas encore créé).
-- Un prestataire déjà activé via « mot de passe oublié » mais dont le lien est resté ouvert passe
-- aussi INVITED : il redevient ACTIVE à sa prochaine connexion.

UPDATE utilisateurs u
SET status = 'INVITED'
WHERE u.status = 'ACTIVE'
  AND EXISTS (
      SELECT 1 FROM prestataires p
      WHERE p.utilisateur_id = u.id
        AND p.deleted_at IS NULL
        AND (
            p.status = 'WAITING_FOR_CREATION_SERVICE'
            OR EXISTS (
                SELECT 1 FROM action_tokens t
                WHERE t.type = 'PRESTATAIRE_ONBOARDING'
                  AND t.state = 'OPEN'
                  AND lower(t.payload ->> 'email') = lower(u.email)
            )
        )
  );
