Feature: Parcours prestataire externe — un organisateur ajoute à son événement un prestataire trouvé hors Sgilt

  L'organisateur ajoute un prestataire avec son nom, un email facultatif, la rubrique et le statut de
  départ de la réservation. Selon l'email : sans email, un prestataire « libre » sans compte ; email
  inconnu, un prestataire externe invité (compte, lien d'activation, mail d'invitation) ; email
  d'un prestataire activé, la réservation va directement chez lui (notification et mail « X vous a
  ajouté à son événement ») ; pas encore activé, il reçoit
  un rappel d'invitation (même lien) ; clé-en-main pas encore publié, rien ; le lien des
  invitations mène à la réservation ; email d'un compte qui
  n'est pas un prestataire (client, admin), refus (409) ; compte Keycloak sans pendant en base,
  erreur technique (500).
  Une fois activé, le prestataire externe peut corriger son nom (celui des autres prestataires est
  géré par Sgilt).
  On vérifie à chaque fois les vraies conséquences : réservation rangée, mails, liens d'activation,
  accès du prestataire une fois activé.

  Background:
    * url baseUrl
    * configure retry = { count: 10, interval: 500 }

    # L'organisateur (tokenUser) a un événement de mariage, sans réservation
    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser
    And request { eventType: 'mariage', date: '2027-06-12', ville: 'Lyon', nbInvites: '100' }
    When method POST
    Then status 201
    * def eventId = response.eventId

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def rubriqueKey = response.rubriques[0].key
    * def externeUrl = '/api/v1/user/events/' + eventId + '/reservations/externe'

  Scenario: Prestataire libre (sans email) — réservation pilotée par l'organisateur seul

    # ── 1. Ajout sans email, au statut « C'est réservé », dans une rubrique de l'événement ───────
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Tonton Jo', prestataireEmail: null, status: 'confirmee' }
    When method POST
    Then status 201
    * def libreId = response.reservationId

    # Conséquence : la réservation est rangée dans la rubrique choisie, au statut choisi
    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def rubrique = response.rubriques.find(r => r.key == rubriqueKey)
    And match rubrique.reservations == '#[1]'
    And match rubrique.reservations[0] contains { id: '#(libreId)', prestataireName: 'Tonton Jo', status: 'confirmee' }

    # L'organisateur ouvre la réservation
    Given path '/api/v1/user/reservations/' + libreId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.prestataireName == 'Tonton Jo'
    # Pas de fiche publique : son slug technique n'est pas exposé
    And match response.prestataireSlug == null

    # Aucun pro n'a accès à la réservation d'un prestataire libre
    Given path '/api/v1/pro/reservations/' + libreId
    And header Authorization = 'Bearer ' + tokenPro
    When method GET
    Then status 403

    # ── 2. Ajout dans « Autre », absente de l'événement : elle y est ajoutée, en dernier ─────────
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Cousin photographe', status: 'nouvelle' }
    When method POST
    Then status 201
    * def autreId = response.reservationId

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def lastRubrique = response.rubriques[response.rubriques.length - 1]
    And match lastRubrique.key == 'autre'
    And match lastRubrique.reservations[0] contains { id: '#(autreId)', status: 'nouvelle' }

    # ── 3. L'organisateur fait avancer le statut : rien n'est notifié à un prestataire sans compte ─
    Given path '/api/v1/user/reservations/' + autreId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenUser
    When method POST
    Then status 204

    Given path '/api/v1/user/reservations/' + autreId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'en_discussion'

    # ── 4. Un email vide vaut « sans email » ──────────────────────────────────────────────────────
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Voisin DJ', prestataireEmail: '', status: 'en_discussion' }
    When method POST
    Then status 201

  Scenario: Requêtes invalides et accès refusés

    # Rubrique ni dans l'événement, ni « autre »
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'rubrique-inexistante', prestataireName: 'Traiteur Dupont', status: 'nouvelle' }
    When method POST
    Then status 400

    # Statut de départ hors des trois proposés
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Dupont', status: 'realisee' }
    When method POST
    Then status 400

    # Nom vide
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: '  ', status: 'nouvelle' }
    When method POST
    Then status 400

    # Email malformé
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Dupont', prestataireEmail: 'pas-un-email', status: 'nouvelle' }
    When method POST
    Then status 400

    # Email non nettoyé (le front l'envoie sans espaces autour)
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Dupont', prestataireEmail: ' traiteur@exemple.fr ', status: 'nouvelle' }
    When method POST
    Then status 400

    # L'événement d'un autre organisateur
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser2
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Dupont', status: 'nouvelle' }
    When method POST
    Then status 403

    # Événement inconnu
    Given path '/api/v1/user/events/00000000-0000-0000-0000-000000000000/reservations/externe'
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Dupont', status: 'nouvelle' }
    When method POST
    Then status 404

    # Sans authentification
    Given path externeUrl
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Dupont', status: 'nouvelle' }
    When method POST
    Then status 401

    # Conséquence : rien n'a été ajouté à l'événement
    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def allReservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    And match allReservations == '#[0]'

  Scenario: Email d'un compte qui n'est pas un prestataire — refus (409), rien n'est créé

    # File des mails vidée : on ne cherchera que ce que ce scénario produit
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # Un autre client
    Given url baseUrl
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Faux pro', prestataireEmail: 'user2-test@sgilt.test', status: 'nouvelle' }
    When method POST
    Then status 409

    # L'organisateur lui-même, sans tenir compte de la casse
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Moi-même', prestataireEmail: 'User-Test@SGILT.test', status: 'nouvelle' }
    When method POST
    Then status 409

    # Un admin
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Admin', prestataireEmail: 'admin-test@sgilt.test', status: 'nouvelle' }
    When method POST
    Then status 409

    # Conséquence : aucune réservation, aucun lien d'activation
    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def allReservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    And match allReservations == '#[0]'

    # Aucun lien d'activation, pour aucune des trois adresses
    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingEmails = karate.map(response, p => p.email.toLowerCase())
    And match pendingEmails !contains 'user2-test@sgilt.test'
    And match pendingEmails !contains 'user-test@sgilt.test'
    And match pendingEmails !contains 'admin-test@sgilt.test'

    # Aucun mail (ni invitation, ni rappel) à aucune des trois adresses
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def refusedEmails = ['user2-test@sgilt.test', 'user-test@sgilt.test', 'admin-test@sgilt.test']
    * def unexpectedMail = response.find(m => refusedEmails.some(e => m.payload.toLowerCase().includes(e)))
    And match unexpectedMail == null
    Given url baseUrl

  Scenario: Email d'un compte Keycloak sans utilisateur en base — erreur technique (500), rien n'est créé ni supprimé

    # Incohérence de notre côté (compte Keycloak sans pendant en base), pas une erreur de saisie de
    # l'organisateur : erreur technique, pas un refus métier.
    * def orphanEmail = 'orphan-test@sgilt.test'

    # File des mails vidée : on ne cherchera que ce que ce scénario produit
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Orphelin', prestataireEmail: '#(orphanEmail)', status: 'nouvelle' }
    When method POST
    Then status 500

    # Conséquence : aucune réservation
    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def allReservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    And match allReservations == '#[0]'

    # Aucun lien d'activation
    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains orphanEmail

    # Aucun mail d'invitation
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def unexpectedMail = response.find(m => m.payload.includes(orphanEmail))
    And match unexpectedMail == null

    # Le compte Keycloak existant n'a pas été supprimé (pas de compensation : ce n'est pas l'appel qui
    # l'a créé), et il n'a toujours pas d'utilisateur en base
    * def orphanToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').fetchTokenForUser(orphanEmail, 'Test1234!')
    Given url baseUrl
    And path '/api/v1/users/me'
    And header Authorization = 'Bearer ' + orphanToken
    When method GET
    Then status 404

  Scenario: Email inconnu — onboarding du prestataire externe, ajout par un 2e organisateur, activation

    * def guestEmail = 'mathis.guest@sgilt.test'

    # File des mails vidée : on ne cherchera que ce que ce scénario produit
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # ── 1. L'organisateur ajoute le prestataire avec son email (casse normalisée) ───────────────
    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Mathis Traiteur', prestataireEmail: 'Mathis.Guest@SGILT.test', status: 'en_discussion' }
    When method POST
    Then status 201
    * def firstReservationId = response.reservationId

    # Conséquence : l'invitation part vers le prestataire, datée, son lien mène à la réservation
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def guestMails = karate.filter(response, m => m.payload.includes(guestEmail))
    * def invitationMail = guestMails.find(m => m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"'))
    And match invitationMail != null
    And match invitationMail.payload contains '&reservation=' + firstReservationId
    And match invitationMail.payload contains 'du 12 juin 2027'
    * def onboardingMail = guestMails.find(m => m.payload.includes('PRESTATAIRE_ONBOARDING_EMAIL'))
    And match onboardingMail == null

    # Conséquence : un lien d'activation est en attente pour lui, marqué comme prestataire externe
    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == guestEmail)
    And match pendingLinks == '#[1]'
    And match pendingLinks[0].guest == true
    * def guestPrestataireId = pendingLinks[0].prestataireId

    # Sa relance revient à l'organisateur : le back-office ne peut pas la faire
    Given path '/api/v1/admin/prestataires/' + guestPrestataireId + '/resend-onboarding-email'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request {}
    When method POST
    Then status 409

    # La réservation est chez l'organisateur, au statut choisi, au nom saisi
    Given path '/api/v1/user/reservations/' + firstReservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response contains { prestataireName: 'Mathis Traiteur', status: 'en_discussion' }
    # Pas de fiche publique : son slug technique n'est pas exposé
    And match response.prestataireSlug == null

    # Son compte n'est pas encore activé : ce n'est pas une invitation client du BO
    Given path '/api/v1/admin/invitations'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains guestEmail

    # L'organisateur écrit sur la réservation avant que le prestataire n'ait activé son compte :
    # rien ne doit lui parvenir (vérifié une fois activé, section 4)
    Given path '/api/v1/reservations/' + firstReservationId + '/feed/notes'
    And header Authorization = 'Bearer ' + tokenUser
    And request { title: 'Menu', content: 'Je vous envoie le menu ce soir.', isPersonal: false }
    When method POST
    Then status 201

    # ── 2. Un 2e organisateur ajoute le même prestataire : même prestataire, rappel d'invitation ──
    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser2
    And request { eventType: 'anniversaire', date: '2027-09-20', ville: 'Nantes', nbInvites: '30' }
    When method POST
    Then status 201
    * def eventId2 = response.eventId

    Given path '/api/v1/user/events/' + eventId2 + '/reservations/externe'
    And header Authorization = 'Bearer ' + tokenUser2
    And request { rubriqueKey: 'autre', prestataireName: 'Traiteur Mathis', prestataireEmail: '#(guestEmail)', status: 'confirmee' }
    When method POST
    Then status 201
    * def secondReservationId = response.reservationId

    # Conséquence : il reçoit un rappel d'invitation, dont le lien mène à cette nouvelle réservation…
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def guestMails = karate.filter(response, m => m.payload.includes(guestEmail))
    * def reminderMail = guestMails.find(m => m.payload.includes('"PRESTATAIRE_INVITATION_REMINDER_EMAIL"'))
    And match reminderMail != null
    And match reminderMail.payload contains '&reservation=' + secondReservationId
    And match reminderMail.payload contains 'du 20 septembre 2027'
    * def onboardingMail = guestMails.find(m => m.payload.includes('PRESTATAIRE_ONBOARDING_EMAIL'))
    And match onboardingMail == null

    # … avec le même lien : toujours un seul lien d'activation en attente
    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == guestEmail)
    And match pendingLinks == '#[1]'

    # ── 3. Le prestataire active son compte ──────────────────────────────────────────────────────
    * def actionToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').buildActionTokenForEmail(guestEmail)
    Given path '/api/v1/onboarding/verify'
    And param token = actionToken
    When method GET
    Then status 200
    And match response.email == guestEmail
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true }
    When method POST
    Then status 200

    # Conséquence : il se connecte en pro et retrouve les réservations des deux organisateurs
    * def guestToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').fetchTokenForUser(guestEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response[*].id contains firstReservationId
    And match response[*].id contains secondReservationId

    Given path '/api/v1/pro/reservations/' + firstReservationId
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200

    # Sa fiche n'est pas publiée : invisible du public
    Given path '/api/v1/pro/me'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    * def guestSlug = response.slug
    And match guestSlug == '#regex guest-.+'

    Given path '/api/v1/prestataires/' + guestSlug
    When method GET
    Then status 404

    # ── 4. Une fois activé, un nouvel ajout lui arrive directement, sans invitation ───────────────
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Mathis (dessert)', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def thirdReservationId = response.reservationId

    # Conséquence côté sgilt-notifications : il est prévenu par une notification dédiée, qui mène
    # à la réservation (cherchée par sa clé et sa réservation, pas en tête de liste : elle peut
    # n'être pas encore arrivée)
    * def notifOf = items => items.find(n => n.messageKey == 'notification.reservation.added_by_organizer' && n.href == '/pro/reservations/' + thirdReservationId)
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + guestToken
    And retry until notifOf(response.items) != null
    When method GET
    Then status 200
    * def notif = notifOf(response.items)
    And match notif.href == '/pro/reservations/' + thirdReservationId
    And match notif.params.eventDateLabel == ' du 12 juin 2027'
    # La note écrite avant son activation (section 1), traitée bien avant, ne lui est jamais parvenue
    * def noteNotifications = karate.filter(response.items, n => n.messageKey == 'notification.reservation.note_added')
    And match noteNotifications == '#[0]'

    # … et par le mail « X vous a ajouté à son événement », sans invitation ni onboarding. Le mail
    # part de sgilt-notifications, après la réponse : la file est lue sans être vidée (requeue)
    # jusqu'à ce qu'il y arrive, puis vidée.
    * def addedMailOf = mails => mails.find(m => m.payload.includes(guestEmail) && m.payload.includes('"RESERVATION_ADDED_BY_ORGANIZER_EMAIL"'))
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_true', encoding: 'auto' }
    And retry until addedMailOf(response) != null
    When method POST
    Then status 200
    * def addedMail = addedMailOf(response)
    And match addedMail.payload contains '/pro/reservations/' + thirdReservationId
    And match addedMail.payload contains 'du 12 juin 2027'
    * def unexpectedMail = response.find(m => m.payload.includes(guestEmail) && (m.payload.includes('PRESTATAIRE_ONBOARDING_EMAIL') || m.payload.includes('PRESTATAIRE_INVITATION')))
    And match unexpectedMail == null

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    Given url baseUrl
    And path '/api/v1/pro/reservations'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response[*].id contains thirdReservationId

  Scenario: Prestataire provisionné mais pas encore activé — réservation rattachée et rappel d'invitation

    * def proEmail = 'lea.nonactivee@sgilt.test'

    Given path '/api/v1/admin/prestataires'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request
      """
      {
        email: '#(proEmail)', firstName: 'Léa', lastName: 'Nonactivée',
        slug: 'lea-nonactivee-fleurs', prestataireName: 'Léa Fleurs',
        category: 'services', subcat: 'photographe', cleEnMain: false
      }
      """
    When method POST
    Then status 201

    # File des mails vidée (dont son mail d'onboarding initial)
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Fleuriste Léa', prestataireEmail: '#(proEmail)', status: 'confirmee' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    # Conséquence : il reçoit un rappel d'invitation, dont le lien mène à la réservation…
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def proMails = karate.filter(response, m => m.payload.includes(proEmail))
    * def reminderMail = proMails.find(m => m.payload.includes('"PRESTATAIRE_INVITATION_REMINDER_EMAIL"'))
    And match reminderMail != null
    And match reminderMail.payload contains '&reservation=' + reservationId
    * def onboardingMail = proMails.find(m => m.payload.includes('PRESTATAIRE_ONBOARDING_EMAIL'))
    And match onboardingMail == null

    # … avec le même lien ; provisionné par le back-office, ce n'est pas un prestataire externe
    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == proEmail)
    And match pendingLinks == '#[1]'
    And match pendingLinks[0].guest == false

    # Compte pas encore activé (INVITED), mais pas un client : absent des invitations clients
    Given path '/api/v1/admin/invitations'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains proEmail

    # Conséquence : la réservation est chez lui (sa fiche, son nom)
    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.prestataireName == 'Léa Fleurs'

    # Son compte n'est pas encore activé : ce n'est pas une invitation client du BO
    Given path '/api/v1/admin/invitations'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains proEmail

    # L'organisateur écrit sur la réservation avant que le prestataire n'ait activé son compte
    Given path '/api/v1/reservations/' + reservationId + '/feed/notes'
    And header Authorization = 'Bearer ' + tokenUser
    And request { title: 'Avant', content: 'Note écrite avant son activation.', isPersonal: false }
    When method POST
    Then status 201

    # Il active son compte et la retrouve
    * def actionToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').buildActionTokenForEmail(proEmail)
    Given path '/api/v1/onboarding/verify'
    And param token = actionToken
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true }
    When method POST
    Then status 200

    * def proToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').fetchTokenForUser(proEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations'
    And header Authorization = 'Bearer ' + proToken
    When method GET
    Then status 200
    And match response[*].id contains reservationId

    # Une fois activé, une nouvelle note de l'organisateur lui parvient — et seulement celle-là :
    # la note écrite avant son activation ne lui a jamais été notifiée
    Given path '/api/v1/reservations/' + reservationId + '/feed/notes'
    And header Authorization = 'Bearer ' + tokenUser
    And request { title: 'Après', content: 'Note écrite après son activation.', isPersonal: false }
    When method POST
    Then status 201

    * def noteNotificationsOf = items => karate.filter(items, n => n.messageKey == 'notification.reservation.note_added')
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + proToken
    And retry until noteNotificationsOf(response.items).length > 0
    When method GET
    Then status 200
    And match noteNotificationsOf(response.items) == '#[1]'

  Scenario: Prestataire provisionné avec un email en casse mixte, saisi en minuscules — rappel d'invitation quand même

    Given path '/api/v1/admin/prestataires'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request
      """
      {
        email: 'Paul.Casse@sgilt.test', firstName: 'Paul', lastName: 'Casse',
        slug: 'paul-casse-photo', prestataireName: 'Paul Photo',
        category: 'services', subcat: 'photographe', cleEnMain: false
      }
      """
    When method POST
    Then status 201

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Paul', prestataireEmail: 'paul.casse@sgilt.test', status: 'nouvelle' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    # Conséquence : son lien en attente est retrouvé malgré la casse, le rappel part
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def reminderMail = response.find(m => m.payload.toLowerCase().includes('paul.casse@sgilt.test') && m.payload.includes('"PRESTATAIRE_INVITATION_REMINDER_EMAIL"'))
    And match reminderMail != null
    And match reminderMail.payload contains '&reservation=' + reservationId

  Scenario: Prestataire activé — la réservation lui arrive directement, sans invitation

    * def proEmail = 'remi.active@sgilt.test'

    Given path '/api/v1/admin/prestataires'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request
      """
      {
        email: '#(proEmail)', firstName: 'Rémi', lastName: 'Activé',
        slug: 'remi-active-dj', prestataireName: 'Rémi DJ',
        category: 'musique', subcat: 'dj', cleEnMain: false
      }
      """
    When method POST
    Then status 201
    * def proPrestataireId = response.prestataireId

    * def actionToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').buildActionTokenForEmail(proEmail)
    Given path '/api/v1/onboarding/verify'
    And param token = actionToken
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true }
    When method POST
    Then status 200

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # Email saisi avec une autre casse : c'est bien lui
    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Le DJ de Rémi', prestataireEmail: 'Remi.Active@sgilt.test', status: 'en_discussion' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    # Conséquence : ni mail d'onboarding ni invitation
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def unexpectedMail = response.find(m => m.payload.includes(proEmail) && (m.payload.includes('PRESTATAIRE_ONBOARDING_EMAIL') || m.payload.includes('PRESTATAIRE_INVITATION')))
    And match unexpectedMail == null

    # Conséquence : la réservation est chez lui, il la voit dans son espace
    Given url baseUrl
    And path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response contains { prestataireId: '#(proPrestataireId)', prestataireName: 'Rémi DJ', status: 'en_discussion' }

    * def proToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').fetchTokenForUser(proEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations/' + reservationId
    And header Authorization = 'Bearer ' + proToken
    When method GET
    Then status 200

  Scenario: Prestataire clé-en-main pas encore publié — réservation rattachée, aucun mail

    * def proEmail = 'hugo.cleenmain@sgilt.test'

    Given path '/api/v1/admin/prestataires'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request
      """
      {
        email: '#(proEmail)', firstName: 'Hugo', lastName: 'Cléenmain',
        slug: 'hugo-cle-en-main-traiteur', prestataireName: 'Hugo Traiteur',
        category: 'services', subcat: 'photographe', cleEnMain: true
      }
      """
    When method POST
    Then status 201

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    Given url baseUrl
    And path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Traiteur Hugo', prestataireEmail: '#(proEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    # Conséquence : aucun mail (son lien d'activation naîtra à la publication de sa fiche)
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def unexpectedMail = response.find(m => m.payload.includes(proEmail))
    And match unexpectedMail == null

    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains proEmail

    # Conséquence : la réservation est quand même chez lui
    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.prestataireName == 'Hugo Traiteur'

  Scenario: Prestataire externe activé sans son lien (« mot de passe oublié ») — activé à sa première connexion

    * def guestEmail = 'nina.oubli@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'Nina Photo', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    # Il choisit un mot de passe via Keycloak, sans le lien de son invitation, et se connecte
    * Java.type('net.franzka.sgilt.integration.IntegrationTestContext').setPasswordForUser(guestEmail, 'Oubli1234!')
    * def guestToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').fetchTokenForUser(guestEmail, 'Oubli1234!')

    # Première connexion : le front charge son profil pro, ce qui active son compte
    Given path '/api/v1/pro/me'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response.email == guestEmail

    # Désormais actif, il est notifié des notes de l'organisateur
    Given path '/api/v1/reservations/' + reservationId + '/feed/notes'
    And header Authorization = 'Bearer ' + tokenUser
    And request { title: 'Séance', content: 'On cale la séance photo ?', isPersonal: false }
    When method POST
    Then status 201

    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + guestToken
    # cherchée par sa clé et sa réservation, pas en tête de liste : une autre peut arriver en même temps
    * def noteNotifOf = items => items.find(n => n.messageKey == 'notification.reservation.note_added' && n.href == '/pro/reservations/' + reservationId)
    And retry until noteNotifOf(response.items) != null
    When method GET
    Then status 200
    And match noteNotifOf(response.items) != null

  Scenario: Prestataire externe activé — il corrige son nom, que voit l'organisateur ; refus pour les autres

    * def guestEmail = 'rita.renomme@sgilt.test'
    * def renameUrl = '/api/v1/prestataires/ma-fiche/name'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: '#(rubriqueKey)', prestataireName: 'rita fleurs', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    # Il active son compte (première connexion) et retrouve le nom saisi par l'organisateur
    * Java.type('net.franzka.sgilt.integration.IntegrationTestContext').setPasswordForUser(guestEmail, 'Rita1234!')
    * def guestToken = Java.type('net.franzka.sgilt.integration.IntegrationTestContext').fetchTokenForUser(guestEmail, 'Rita1234!')

    Given path '/api/v1/prestataires/ma-fiche'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response contains { name: 'rita fleurs', status: 'GUEST' }

    # ── Saisies invalides : 400, rien ne change ──────────────────────────────────────────────────
    Given path renameUrl
    And header Authorization = 'Bearer ' + guestToken
    And request { name: '   ' }
    When method PUT
    Then status 400

    * def tooLong = karate.repeat(121, function(){ return 'a' }).join('')
    Given path renameUrl
    And header Authorization = 'Bearer ' + guestToken
    And request { name: '#(tooLong)' }
    When method PUT
    Then status 400

    Given path renameUrl
    And header Authorization = 'Bearer ' + guestToken
    And request {}
    When method PUT
    Then status 400

    Given path '/api/v1/prestataires/ma-fiche'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response.name == 'rita fleurs'

    # ── Il corrige son nom (espaces retirés), 120 caractères au plus ─────────────────────────────
    Given path renameUrl
    And header Authorization = 'Bearer ' + guestToken
    And request { name: '  Les Fleurs de Rita  ' }
    When method PUT
    Then status 204

    Given path '/api/v1/prestataires/ma-fiche'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response contains { name: 'Les Fleurs de Rita', status: 'GUEST' }

    # Conséquence : l'organisateur le voit sous son nouveau nom, sur la réservation et dans la liste
    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.prestataireName == 'Les Fleurs de Rita'
    # toujours pas de fiche publique
    And match response.prestataireSlug == null

    * def maxName = karate.repeat(120, function(){ return 'b' }).join('')
    Given path renameUrl
    And header Authorization = 'Bearer ' + guestToken
    And request { name: '#(maxName)' }
    When method PUT
    Then status 204

    Given path renameUrl
    And header Authorization = 'Bearer ' + guestToken
    And request { name: 'Les Fleurs de Rita' }
    When method PUT
    Then status 204

    # ── Refus : sans connexion, client, prestataire géré par Sgilt (son nom ne bouge pas) ────────
    Given path renameUrl
    And request { name: 'Pirate' }
    When method PUT
    Then status 401

    Given path renameUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { name: 'Pirate' }
    When method PUT
    Then status 403

    Given path '/api/v1/prestataires/ma-fiche'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def proName = response.name
    And match response.status != 'GUEST'

    Given path renameUrl
    And header Authorization = 'Bearer ' + tokenPrestataire
    And request { name: 'Pirate' }
    When method PUT
    Then status 409

    Given path '/api/v1/prestataires/ma-fiche'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    And match response.name == proName
