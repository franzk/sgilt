Feature: Parcours réservation — le prestataire fait avancer le statut

  Le client crée un événement (donc une réservation NEW). Le prestataire ciblé déclare le premier
  contact (NEW -> IN_DISCUSSION) puis la confirmation (IN_DISCUSSION -> CONFIRMED), depuis son
  espace pro. Pendant ce temps, ses listes (à traiter, confirmées, toutes) affichent la réservation
  avec le nom du client. Vérifie le statut réel, les notes système du feed, la notification et le
  mail envoyés au client (l'autre partie), et les transitions bloquées ensuite. Couvre aussi le
  parcours mixte : le prestataire déclare le contact, le client confirme ; et les déclarations
  croisées quasi simultanées : les deux parties voient le même statut, la première déclaration
  gagne, la seconde est rejetée (409, « statut déjà mis à jour » côté front). Deux déclarations
  strictement simultanées passeraient toutes les deux (pas de verrou, voir ReservationService) :
  non testé ici, ce serait non déterministe.

  Background:
    * url baseUrl
    * configure retry = { count: 10, interval: 500 }
    # le client de ce parcours : user-test@sgilt.test (Alice User, voir keycloak/realm-test.json)
    * def clientEmail = 'user-test@sgilt.test'
    # le prestataire ciblé : prestataire-test@sgilt.test (propriétaire de la fiche prestataireId)
    * def prestataireEmail = 'prestataire-test@sgilt.test'
    # un lot de messages lus dans la queue mail.send contient-il le mail de ce type pour ce destinataire ?
    * def hasMail = function(messages, mailType, recipient){ return messages.some(function(m){ return m.payload.includes(mailType) && m.payload.includes(recipient) }) }

  Scenario: Le prestataire déclare le contact puis confirme — NEW -> IN_DISCUSSION -> CONFIRMED

    # ── 1. Le client crée un événement avec une demande au prestataire ───────────────────────────
    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser
    And request { eventType: 'anniversaire', date: '2027-10-16', ville: 'Lille', demande: { prestataireId: '#(prestataireId)' } }
    When method POST
    Then status 201
    * def eventId = response.eventId

    # Les réservations de l'événement sont lues dans ses rubriques
    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def reservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    * def reservationId = reservations[0].id
    And match reservations[0].status == 'nouvelle'

    # La demande apparaît dans les réservations à traiter du prestataire, avec le nom du client
    Given path '/api/v1/pro/reservations/to-handle'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def toHandle = karate.filter(response, r => r.id == reservationId)
    And match toHandle == '#[1]'
    And match toHandle[0] contains { statut: 'nouvelle', clientFirstName: 'Alice', clientLastName: 'User' }

    # ── 2. Le prestataire déclare le premier contact : NEW -> IN_DISCUSSION ─────────────────────
    Given path '/api/v1/pro/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 204

    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'en_discussion'

    # Conséquence : une note système "contacted" apparaît dans le feed, signée par le prestataire
    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def contacted = karate.filter(response, n => n.generatedKey == 'feed.system.contacted')
    And match contacted == '#[1]'
    And match contacted[0].authorRole == 'prestataire'

    # Conséquence côté sgilt-notifications : le client (pas le prestataire, auteur de l'action)
    # est notifié du changement de statut
    # Compte de test partagé avec d'autres parcours : on cherche la notification de cette réservation
    * def notifOf = items => items.find(n => n.messageKey == 'notification.reservation.status.in_discussion' && n.href.includes(reservationId))
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + tokenUser
    And retry until notifOf(response.items) != null
    When method GET
    Then status 200
    * def notif = notifOf(response.items)
    And match notif.type == 'state_change'

    # Conséquence : le mail « premier contact » au client a été mis en file pour sgilt-mailer.
    # La queue est partagée : on vide un lot et on cherche le message attendu, sans supposer sa position
    # (retry : le mail part de sgilt-notifications, en asynchrone).
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And retry until hasMail(response, 'RESERVATION_STATUS_IN_DISCUSSION_EMAIL', clientEmail)
    And request { count: 20, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # La réservation est toujours à traiter, désormais en discussion
    Given url baseUrl
    And path '/api/v1/pro/reservations/to-handle'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def toHandle = karate.filter(response, r => r.id == reservationId)
    And match toHandle[0].statut == 'en_discussion'

    # Transition invalide : déclarer à nouveau le contact échoue (409)
    Given path '/api/v1/pro/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 409

    # ── 3. Le prestataire confirme : IN_DISCUSSION -> CONFIRMED ─────────────────────────────────
    Given path '/api/v1/pro/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 204

    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'confirmee'

    # Conséquence : une note système "confirmed" apparaît dans le feed, signée par le prestataire
    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def confirmed = karate.filter(response, n => n.generatedKey == 'feed.system.confirmed')
    And match confirmed == '#[1]'
    And match confirmed[0].authorRole == 'prestataire'

    # Conséquence côté sgilt-notifications : le client est notifié de la confirmation
    # Compte de test partagé avec d'autres parcours : on cherche la notification de cette réservation
    * def notifOf = items => items.find(n => n.messageKey == 'notification.reservation.status.confirmed' && n.href.includes(reservationId))
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + tokenUser
    And retry until notifOf(response.items) != null
    When method GET
    Then status 200

    # Conséquence : le mail « réservation confirmée » au client a été mis en file
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And retry until hasMail(response, 'RESERVATION_STATUS_CONFIRMED_EMAIL', clientEmail)
    And request { count: 20, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # La réservation quitte les réservations à traiter et rejoint les confirmées, avec le nom du client
    Given url baseUrl
    And path '/api/v1/pro/reservations/to-handle'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def stillToHandle = karate.filter(response, r => r.id == reservationId)
    And match stillToHandle == '#[0]'

    Given path '/api/v1/pro/reservations/confirmed'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def confirmedList = karate.filter(response, r => r.id == reservationId)
    And match confirmedList == '#[1]'
    And match confirmedList[0] contains { statut: 'confirmee', clientFirstName: 'Alice', clientLastName: 'User', datePrestation: '2027-10-16' }

    # Elle figure aussi dans toutes ses réservations, avec le nom du client
    Given path '/api/v1/pro/reservations'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def all = karate.filter(response, r => r.id == reservationId)
    And match all[0] contains { statut: 'confirmee', clientFirstName: 'Alice', clientLastName: 'User' }

    # Transition invalide : confirmer à nouveau échoue (409)
    Given path '/api/v1/pro/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 409

  Scenario: Un prestataire ne peut ni confirmer une demande pas encore contactée, ni agir sur celle d'un autre

    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser
    And request { eventType: 'anniversaire', date: '2027-10-17', ville: 'Lille', demande: { prestataireId: '#(prestataireId)' } }
    When method POST
    Then status 201
    * def eventId = response.eventId

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def reservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    * def reservationId = reservations[0].id

    # Confirmer sans être passé par le contact : NEW -> CONFIRMED est refusé (409)
    Given path '/api/v1/pro/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 409

    # Un pro tiers (pas propriétaire de la fiche ciblée) ne peut ni déclarer le contact ni confirmer
    Given path '/api/v1/pro/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenPro
    When method POST
    Then status 403

    Given path '/api/v1/pro/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenPro
    When method POST
    Then status 403

    # La demande est toujours nouvelle
    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'nouvelle'

  Scenario: Parcours mixte — le prestataire déclare le contact, le client confirme

    # ── 1. Le client crée un événement avec une demande au prestataire ───────────────────────────
    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser
    And request { eventType: 'anniversaire', date: '2027-10-18', ville: 'Lille', demande: { prestataireId: '#(prestataireId)' } }
    When method POST
    Then status 201
    * def eventId = response.eventId

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def reservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    * def reservationId = reservations[0].id
    And match reservations[0].status == 'nouvelle'

    # ── 2. Le prestataire déclare le premier contact : NEW -> IN_DISCUSSION ─────────────────────
    Given path '/api/v1/pro/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 204

    # Le client est notifié (le prestataire est l'auteur de l'action)
    # Compte de test partagé avec d'autres parcours : on cherche la notification de cette réservation
    * def notifOf = items => items.find(n => n.messageKey == 'notification.reservation.status.in_discussion' && n.href.includes(reservationId))
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + tokenUser
    And retry until notifOf(response.items) != null
    When method GET
    Then status 200

    # Le client ne peut plus déclarer le contact lui-même : déjà fait par le prestataire (409)
    Given url baseUrl
    And path '/api/v1/user/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenUser
    When method POST
    Then status 409

    # ── 3. Le client confirme : IN_DISCUSSION -> CONFIRMED ───────────────────────────────────────
    Given path '/api/v1/user/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenUser
    When method POST
    Then status 204

    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'confirmee'

    # Le feed garde les deux auteurs : contact signé par le prestataire, confirmation par le client
    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def contacted = karate.filter(response, n => n.generatedKey == 'feed.system.contacted')
    * def confirmed = karate.filter(response, n => n.generatedKey == 'feed.system.confirmed')
    And match contacted[0].authorRole == 'prestataire'
    And match confirmed[0].authorRole == 'client'

    # Conséquence côté sgilt-notifications : cette fois, c'est le prestataire qui est notifié
    # Compte de test partagé avec d'autres parcours : on cherche la notification de cette réservation
    * def notifOf = items => items.find(n => n.messageKey == 'notification.reservation.status.confirmed' && n.href.includes(reservationId))
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + tokenPrestataire
    And retry until notifOf(response.items) != null
    When method GET
    Then status 200

    # Conséquence : le mail « réservation confirmée » part vers le prestataire, pas vers le client
    # (retry : le mail part de sgilt-notifications, en asynchrone)
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And retry until hasMail(response, 'RESERVATION_STATUS_CONFIRMED_EMAIL', prestataireEmail)
    And request { count: 20, ackmode: 'ack_requeue_false', encoding: 'auto' }
    When method POST
    Then status 200

    # Côté espace pro, la réservation a rejoint les confirmées
    Given url baseUrl
    And path '/api/v1/pro/reservations/confirmed'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    * def confirmedList = karate.filter(response, r => r.id == reservationId)
    And match confirmedList[0] contains { statut: 'confirmee', clientFirstName: 'Alice', clientLastName: 'User' }

    # Le prestataire ne peut plus confirmer : déjà fait par le client (409)
    Given path '/api/v1/pro/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 409

  Scenario: Déclarations croisées quasi simultanées — la première gagne, la seconde est rejetée

    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser
    And request { eventType: 'anniversaire', date: '2027-10-19', ville: 'Lille', demande: { prestataireId: '#(prestataireId)' } }
    When method POST
    Then status 201
    * def eventId = response.eventId

    Given path '/api/v1/user/events/' + eventId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def reservations = karate.jsonPath(response, '$.rubriques[*].reservations[*]')
    * def reservationId = reservations[0].id

    # ── 1. Premier contact : les deux voient « nouvelle », le client déclare, puis le prestataire ─
    Given path '/api/v1/pro/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method GET
    Then status 200
    And match response.statut == 'nouvelle'

    Given path '/api/v1/user/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenUser
    When method POST
    Then status 204

    # Le prestataire, qui voyait encore « nouvelle », déclare à son tour : rejeté (409)
    Given path '/api/v1/pro/reservations/' + reservationId + '/mark-contacted'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 409

    # ── 2. Confirmation : les deux voient « en discussion », le prestataire confirme, puis le client ─
    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'en_discussion'

    Given path '/api/v1/pro/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenPrestataire
    When method POST
    Then status 204

    # Le client, qui voyait encore « en discussion », confirme à son tour : rejeté (409)
    Given path '/api/v1/user/reservations/' + reservationId + '/confirm'
    And header Authorization = 'Bearer ' + tokenUser
    When method POST
    Then status 409

    # Conséquence : la réservation est confirmée, et le feed ne garde qu'une note par étape,
    # signée par celui qui a gagné (contact : le client ; confirmation : le prestataire)
    Given path '/api/v1/user/reservations/' + reservationId
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    And match response.status == 'confirmee'

    Given path '/api/v1/reservations/' + reservationId + '/feed'
    And header Authorization = 'Bearer ' + tokenUser
    When method GET
    Then status 200
    * def contacted = karate.filter(response, n => n.generatedKey == 'feed.system.contacted')
    * def confirmed = karate.filter(response, n => n.generatedKey == 'feed.system.confirmed')
    And match contacted == '#[1]'
    And match contacted[0].authorRole == 'client'
    And match confirmed == '#[1]'
    And match confirmed[0].authorRole == 'prestataire'
