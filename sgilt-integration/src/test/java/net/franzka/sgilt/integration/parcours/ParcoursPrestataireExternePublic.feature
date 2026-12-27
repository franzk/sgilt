Feature: Parcours public — un visiteur crée son événement en y ajoutant son propre prestataire

  Un visiteur sans compte ajoute à l'événement qu'il crée un prestataire trouvé hors Sgilt (nom, email
  facultatif, rubrique, statut de départ), puis donne ses coordonnées. Rien n'est créé, et le
  prestataire n'est pas contacté, avant la confirmation du compte du visiteur. À la confirmation,
  le prestataire est ajouté comme en connecté, une fois le compte et l'événement commités : email
  inconnu, prestataire externe invité (son lien mène à la réservation) ; sans email, prestataire
  libre. Email d'un compte qui n'est pas un prestataire : rien n'est révélé au visiteur anonyme, et
  la réservation est ajoutée sans email, avec une note qui l'explique à l'organisateur, un repère
  « invitation impossible » sur la réservation et une notification in-app (sans mail) qui y mène.

  Background:
    * url baseUrl
    # sgilt-notifications consomme les évènements de domaine de façon asynchrone (RabbitMQ) — les
    # vérifications de notification retentent jusqu'à 10 fois (5s max) avant d'échouer.
    * configure retry = { count: 10, interval: 500 }
    * def Ctx = Java.type('net.franzka.sgilt.integration.IntegrationTestContext')

    # Une rubrique du template « mariage » (celles que propose le formulaire public)
    Given path '/api/v1/templates/mariage/rubriques'
    When method GET
    Then status 200
    * def rubriqueKey = response[0].key

    # Inscription d'un visiteur jusqu'à sa connexion, à partir de sa session d'onboarding ouverte
    * def confirmAccount =
      """
      function(email) {
        var token = Ctx.buildConfirmationTokenForEmail(email);
        var verify = karate.http(baseUrl + '/api/v1/onboarding/verify').param('token', token).get();
        if (verify.status != 200) karate.fail('verify ' + verify.status);
        var confirm = karate.http(baseUrl + '/api/v1/onboarding/confirm-account')
            .header('Content-Type', 'application/json')
            .post({ setPasswordToken: verify.body.setPasswordToken, password: 'Test1234!', acceptedTerms: true });
        if (confirm.status != 200) karate.fail('confirm-account ' + confirm.status);
        return Ctx.fetchTokenForUser(email, 'Test1234!');
      }
      """

  Scenario: Email inconnu — rien avant la confirmation, puis réservation et invitation du prestataire

    * def visitorEmail = 'lina.public@sgilt.test'
    * def guestEmail = 'dj.public@sgilt.test'

    # File des mails vidée : on ne cherchera que ce que ce scénario produit
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # ── 1. Le visiteur crée son événement avec son prestataire ───────────────────────────────────
    Given url baseUrl
    And path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Lina', lastName: 'Public', email: '#(visitorEmail)', telephone: '0612345678',
        eventType: 'mariage', date: '2027-06-12', ville: 'Colmar',
        rubriqueKey: '#(rubriqueKey)', prestataireName: 'DJ Public', prestataireEmail: '#(guestEmail)',
        status: 'confirmee'
      }
      """
    When method POST
    Then status 202
    And match response.email == visitorEmail

    # Conséquence : le mail de vérification part au visiteur, rien au prestataire
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def verificationMail = response.find(m => m.payload.includes('VERIFICATION_EMAIL') && m.payload.includes(visitorEmail))
    And match verificationMail != null
    * def guestMails = karate.filter(response, m => m.payload.includes(guestEmail))
    And match guestMails == '#[0]'

    # Aucun prestataire n'est créé avant la confirmation
    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains guestEmail

    # ── 2. Le visiteur confirme son compte ───────────────────────────────────────────────────────
    * def visitorToken = confirmAccount(visitorEmail)

    # Conséquence : son événement porte la réservation du prestataire, dans la rubrique, au statut choisi
    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    And match response == '#[1]'
    * def eventId = response[0].id

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def rubrique = response.rubriques.find(r => r.key == rubriqueKey)
    And match rubrique.reservations == '#[1]'
    And match rubrique.reservations[0] contains { prestataireName: 'DJ Public', status: 'confirmee', invitationFailed: false }
    * def reservationId = rubrique.reservations[0].id

    # Le fil s'ouvre sur la note de création, sans note d'échec
    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    And match response[*].generatedKey contains 'feed.system.added.confirmee'
    * def failureNotes = karate.filter(response, i => i.generatedKey != null && i.generatedKey.startsWith('feed.system.invitation-failed'))
    And match failureNotes == '#[0]'

    # Conséquence : le prestataire est invité, son lien mène à la réservation
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def invitationMail = response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"'))
    And match invitationMail != null
    And match invitationMail.payload contains '&reservation=' + reservationId
    And match invitationMail.payload contains 'du 12 juin 2027'

    # Son lien d'activation est en attente, marqué comme prestataire externe
    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == guestEmail)
    And match pendingLinks == '#[1]'
    And match pendingLinks[0].guest == true

  Scenario: Email d'un compte qui n'est pas un prestataire — rien de révélé, réservation sans email et note d'explication

    * def visitorEmail = 'noe.public@sgilt.test'
    * def clientEmail = 'user2-test@sgilt.test'

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # ── 1. Même réponse qu'un email inconnu : le visiteur anonyme n'apprend rien ─────────────────
    Given url baseUrl
    And path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Noé', lastName: 'Public', email: '#(visitorEmail)',
        eventType: 'mariage', date: '2027-07-03', ville: 'Colmar',
        rubriqueKey: 'autre', prestataireName: 'Faux pro', prestataireEmail: '#(clientEmail)',
        status: 'nouvelle'
      }
      """
    When method POST
    Then status 202
    And match response.email == visitorEmail

    # ── 2. À la confirmation : réservation sans email, et la note qui l'explique ─────────────────
    * def visitorToken = confirmAccount(visitorEmail)

    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def eventId = response[0].id

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def autre = response.rubriques.find(r => r.key == 'autre')
    And match autre.reservations == '#[1]'
    # Le repère « invitation impossible », sur la carte (résumé de l'événement) et dans la fiche
    And match autre.reservations[0] contains { prestataireName: 'Faux pro', status: 'nouvelle', invitationFailed: true }
    * def reservationId = autre.reservations[0].id

    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    And match response.invitationFailed == true

    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def failureNote = response.find(i => i.generatedKey == 'feed.system.invitation-failed.email-unavailable')
    And match failureNote contains { title: 'Faux pro', content: '#(clientEmail)', isPersonal: true }

    # Conséquence côté sgilt-notifications : l'organisateur est averti, la notification mène à la
    # réservation
    * def notifOf = items => items.find(n => n.messageKey == 'notification.reservation.invitation_failed' && n.href.includes(reservationId))
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + visitorToken
    And retry until notifOf(response.items) != null
    When method GET
    Then status 200
    * def notif = notifOf(response.items)
    And match notif.type == 'invitation_failed'
    And match notif.href == '/app/events/' + eventId + '/reservations/' + reservationId
    And match notif.params contains { prestataireName: 'Faux pro' }

    # Rien n'est parti vers le compte client, aucun prestataire ne lui est rattaché ; et la
    # notification de l'organisateur reste in-app : aucun mail de réservation pour lui
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200
    * def clientInvitations = karate.filter(response, m => m.payload.includes(clientEmail) && m.payload.includes('PRESTATAIRE_INVITATION'))
    And match clientInvitations == '#[0]'
    * def organizerReservationMails = karate.filter(response, m => m.payload.includes(visitorEmail) && m.payload.includes('"RESERVATION_'))
    And match organizerReservationMails == '#[0]'

    Given url baseUrl
    And path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains clientEmail

  Scenario: Sans email — prestataire libre, sans note d'échec

    * def visitorEmail = 'iris.public@sgilt.test'

    Given path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Iris', lastName: 'Public', email: '#(visitorEmail)',
        eventType: 'mariage', date: '2027-08-21', ville: 'Colmar',
        rubriqueKey: '#(rubriqueKey)', prestataireName: 'Tonton Jo', prestataireEmail: null,
        status: 'en_discussion'
      }
      """
    When method POST
    Then status 202

    * def visitorToken = confirmAccount(visitorEmail)

    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def eventId = response[0].id

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def rubrique = response.rubriques.find(r => r.key == rubriqueKey)
    And match rubrique.reservations[0] contains { prestataireName: 'Tonton Jo', status: 'en_discussion', invitationFailed: false }
    * def reservationId = rubrique.reservations[0].id

    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + visitorToken
    When method GET
    Then status 200
    * def failureNotes = karate.filter(response, i => i.generatedKey != null && i.generatedKey.startsWith('feed.system.invitation-failed'))
    And match failureNotes == '#[0]'

  Scenario: Requêtes invalides, et visiteur déjà inscrit

    # Rubrique ni du template, ni « autre »
    Given path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Zoé', lastName: 'Public', email: 'zoe.public@sgilt.test', eventType: 'mariage',
        rubriqueKey: 'rubrique-inexistante', prestataireName: 'Traiteur Dupont', status: 'nouvelle'
      }
      """
    When method POST
    Then status 400

    # Statut de départ hors des trois proposés
    Given path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Zoé', lastName: 'Public', email: 'zoe.public@sgilt.test', eventType: 'mariage',
        rubriqueKey: 'autre', prestataireName: 'Traiteur Dupont', status: 'realisee'
      }
      """
    When method POST
    Then status 400

    # Nom du prestataire vide
    Given path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Zoé', lastName: 'Public', email: 'zoe.public@sgilt.test', eventType: 'mariage',
        rubriqueKey: 'autre', prestataireName: ' ', status: 'nouvelle'
      }
      """
    When method POST
    Then status 400

    # Visiteur déjà inscrit : même réponse, aucune session, et le prestataire n'est pas créé
    Given path '/api/v1/onboarding/externe'
    And request
      """
      {
        firstName: 'Déjà', lastName: 'Inscrit', email: 'user-test@sgilt.test', eventType: 'mariage',
        rubriqueKey: 'autre', prestataireName: 'DJ Fantôme', prestataireEmail: 'dj.fantome@sgilt.test',
        status: 'confirmee'
      }
      """
    When method POST
    Then status 202

    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains 'dj.fantome@sgilt.test'
