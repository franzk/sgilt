package net.franzka.sgilt.sgilt_mailer.template;

/**
 * Types de mails gérés par le registre de gabarits.
 * Les constantes doivent rester synchronisées avec l'enum équivalente
 * côté sgilt-core (même noms, sérialisés en JSON).
 */
public enum MailType {

    /**
     * Mail de confirmation d'adresse email envoyé quand un visiteur commence l'organisation
     * d'un événement (création de son compte au passage).
     */
    VERIFICATION_EMAIL,

    /**
     * Mail d'alerte de sécurité envoyé lorsque l'organisation d'un événement est commencée
     * avec une adresse email déjà associée à un compte existant.
     */
    SECURITY_ALERT_EMAIL,

    /**
     * Mail de bienvenue envoyé après la confirmation de compte réussie.
     */
    WELCOME_EMAIL,

    /**
     * Mail d'activation envoyé à un prestataire nouvellement provisionné par un admin,
     * l'invitant à définir son mot de passe.
     */
    PRESTATAIRE_ONBOARDING_EMAIL,

    /**
     * Mail envoyé à un prestataire dont la fiche vient d'être publiée, quand son compte est déjà
     * activé (flow autonome). Sans lien d'activation, contrairement à
     * {@link #PRESTATAIRE_ONBOARDING_EMAIL}.
     */
    PRESTATAIRE_PUBLISHED_EMAIL,

    /**
     * Mail envoyé à un prestataire dont la fiche clé-en-main vient d'être publiée sans jamais
     * avoir reçu de mail auparavant — met en avant la page déjà construite, avec le lien
     * d'activation pour accéder à son espace.
     */
    PRESTATAIRE_PAGE_READY_EMAIL,

    /**
     * Mail déjà entièrement rendu par l'appelant (sujet + HTML fournis tels quels dans le
     * contexte), sans passer par un gabarit métier. Utilisé exclusivement par
     * {@code sgilt-smtp-bridge} pour relayer les mails envoyés nativement par Keycloak
     * (reset password, verify email), dont le contenu est déjà généré par le thème Keycloak.
     */
    RAW_EMAIL,

    /**
     * Mail envoyé au prestataire quand un client lui envoie une nouvelle demande de réservation.
     * Producteur : {@code sgilt-notifications}.
     */
    RESERVATION_NEW_REQUEST_EMAIL,

    /**
     * Mail envoyé au prestataire quand Sgilt lui ajoute une réservation confirmée, pour un client
     * invité depuis le BO (deal conclu hors Sgilt). Producteur : {@code sgilt-notifications}.
     */
    RESERVATION_ADDED_BY_SGILT_EMAIL,

    /**
     * Mail envoyé au prestataire déjà activé quand un organisateur l'ajoute à son événement (un
     * prestataire pas encore activé reçoit à la place {@link #PRESTATAIRE_INVITATION_EMAIL}).
     * Producteur : {@code sgilt-notifications}.
     */
    RESERVATION_ADDED_BY_ORGANIZER_EMAIL,

    /** Mail envoyé au prestataire quand le client déclare avoir été contacté (NEW → IN_DISCUSSION). */
    RESERVATION_STATUS_IN_DISCUSSION_EMAIL,

    /** Mail envoyé au prestataire quand le client confirme la réservation. */
    RESERVATION_STATUS_CONFIRMED_EMAIL,

    /** Mail envoyé au client quand le prestataire refuse sa demande, avant prise de contact. */
    RESERVATION_STATUS_REFUSED_PRE_CONTACT_EMAIL,

    /** Mail envoyé au client quand le prestataire refuse sa demande, après discussion. */
    RESERVATION_STATUS_REFUSED_POST_CONTACT_EMAIL,

    /** Mail envoyé au client quand le prestataire annule une réservation déjà confirmée. */
    RESERVATION_STATUS_CANCELED_BY_PRO_POST_CONFIRMATION_EMAIL,

    /** Mail envoyé au prestataire quand le client retire sa demande, avant prise de contact. */
    RESERVATION_STATUS_CANCELED_BY_CLIENT_PRE_CONTACT_EMAIL,

    /** Mail envoyé au prestataire quand le client annule sa réservation, après discussion. */
    RESERVATION_STATUS_CANCELED_BY_CLIENT_POST_CONTACT_EMAIL,

    /** Mail envoyé au prestataire quand le client annule une réservation déjà confirmée. */
    RESERVATION_STATUS_CANCELED_BY_CLIENT_POST_CONFIRMATION_EMAIL,

    /** Mail envoyé à l'autre partie quand une note (non personnelle) est ajoutée au feed. */
    RESERVATION_NOTE_ADDED_EMAIL,

    /** Mail envoyé à l'autre partie quand un document (non personnel) est ajouté au feed. */
    RESERVATION_DOCUMENT_ADDED_EMAIL,

    /** Mail envoyé à l'autre partie quand plusieurs documents (non personnels) sont ajoutés au feed en un envoi. */
    RESERVATION_DOCUMENTS_ADDED_EMAIL,

    /** Mail envoyé au client quand sa réservation est restée en attente de contact depuis 7 jours. */
    RESERVATION_CONTACT_REMINDER_EMAIL,

    /**
     * Alerte envoyée à l'équipe Sgilt quand un paiement fait dépasser la jauge d'une billetterie
     * (paiement arrivé après l'expiration du blocage de ses places, reprises entre-temps).
     */
    ADMIN_OVERSOLD_ALERT_EMAIL,

    /**
     * Mail envoyé à l'acheteur quand sa commande de places vient d'être payée : le lien vers son
     * e-billet (un seul QR, valable pour toutes ses places).
     */
    COMMANDE_E_BILLET_EMAIL,

    /**
     * Mail d'invitation envoyé depuis le BO à un client dont le deal s'est conclu hors Sgilt : sa
     * réservation confirmée l'attend, avec le lien d'activation de son compte.
     */
    CLIENT_INVITATION_EMAIL,

    /**
     * Invitation d'un prestataire ajouté par un organisateur à son événement (prestataire trouvé
     * hors Sgilt), qui n'a jamais été invité : présente Sgilt, avec le lien d'activation qui mène à
     * la réservation.
     */
    PRESTATAIRE_INVITATION_EMAIL,

    /**
     * Invitation d'un prestataire ajouté par un organisateur à son événement, quand il a déjà été
     * invité sans avoir activé son compte (lien d'activation en attente) : rappelle l'invitation,
     * avec le même lien renouvelé, qui mène à cette nouvelle réservation.
     */
    PRESTATAIRE_INVITATION_REMINDER_EMAIL
}
