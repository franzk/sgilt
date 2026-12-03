-- V134 : État des jetons d'action (onboarding prestataire, invitation client). À la création du
-- compte, le jeton passe à USED au lieu d'être supprimé : un lien recliqué est alors reconnu comme
-- « déjà utilisé » (et non plus inconnu). Les jetons existants sont tous en attente.

CREATE TYPE action_token_state AS ENUM (
    'OPEN',
    'USED'
);

ALTER TABLE action_tokens
    ADD COLUMN state action_token_state NOT NULL DEFAULT 'OPEN';
