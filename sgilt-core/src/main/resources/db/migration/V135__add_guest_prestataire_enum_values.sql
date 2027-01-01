-- V135 : Valeurs d'enum du prestataire externe (guest), ajouté par un organisateur à son événement.
-- À part de V136 : PostgreSQL refuse d'utiliser une valeur d'enum dans la transaction qui l'ajoute.

ALTER TYPE prestataire_status ADD VALUE 'GUEST';
ALTER TYPE prestataire_flow ADD VALUE 'AJOUT_ORGANISATEUR';
