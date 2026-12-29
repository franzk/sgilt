Feature: Parcours activation d'un prestataire par son lien d'invitation — atterrissage et conséquences

  Le lien d'invitation d'un prestataire ajouté par un organisateur porte la réservation
  (&reservation=<id>), hors de la signature du lien : simple indication. Le front la transmet au
  confirm-account, le back ne la retient que si elle est bien celle de ce prestataire ; sinon il
  atterrit sur son accueil pro (prestataire externe, sans fiche) ou sur sa fiche (prestataire du
  back-office). On part toujours du vrai lien reçu par mail, et on vérifie toute la chaîne : compte
  Keycloak (mot de passe, rejeu), lien consommé, accès réel à la réservation, notifications, et les
  cas limites (paramètre absent, d'un autre, inconnu, malformé, réservation annulée, lien expiré).
  La session SSO est suivie jusqu'au bout chez Keycloak (même image que la prod, SPI magic-link).

  Background:
    * url baseUrl
    * configure retry = { count: 10, interval: 500 }
    * def Ctx = Java.type('net.franzka.sgilt.integration.IntegrationTestContext')

    # Lien d'activation (jeton, réservation éventuelle) tel qu'il figure dans un mail
    * def linkOf =
      """
      function(mail) {
        var m = mail.payload.match(/onboarding\/verify\?token=([^&"\\]+)(&reservation=([0-9a-f-]{36}))?/);
        if (!m) return null;
        return { token: decodeURIComponent(m[1]), reservation: m[3] || null };
      }
      """
    # Cible de la session SSO ouverte par le confirm-account
    * def redirectOf = function(loginUrl) { return decodeURIComponent(loginUrl.split('redirect_uri=')[1].split('&')[0]) }
    # Le compte Keycloak accepte-t-il ce mot de passe ?
    * def canLogin =
      """
      function(email, password) {
        try { Ctx.fetchTokenForUser(email, password); return true; } catch (e) { return false; }
      }
      """
    * def mailQueueRequest = { count: 50, ackmode: 'ack_requeue_false', encoding: 'auto' }

    # File des mails vidée : on ne cherchera que ce que le scénario produit
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200

    # L'organisateur (tokenUser) a un événement de mariage
    Given url baseUrl
    And path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser
    And request { eventType: 'mariage', date: '2027-06-12', ville: 'Lyon', nbInvites: '100' }
    When method POST
    Then status 201
    * def eventId = response.eventId
    * def externeUrl = '/api/v1/user/events/' + eventId + '/reservations/externe'

  Scenario: Prestataire externe — son lien l'amène sur la réservation ; compte actif, lien consommé, rejeu refusé

    * def guestEmail = 'paul.atterrissage@sgilt.test'

    # ── 1. L'organisateur l'ajoute (email en casse mixte) ; il reçoit son invitation ──────────────
    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Paul Traiteur', prestataireEmail: 'Paul.Atterrissage@SGILT.test', status: 'en_discussion' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def invitationMail = response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"'))
    And match invitationMail != null
    * def link = linkOf(invitationMail)
    And match link.reservation == reservationId

    # Compte Keycloak créé sans mot de passe : aucune connexion possible avant l'activation
    * match canLogin(guestEmail, 'Test1234!') == false

    # L'organisateur écrit avant l'activation : rien ne doit lui parvenir
    Given url baseUrl
    And path '/api/v1/reservations/' + reservationId + '/feed/notes'
    And header Authorization = 'Bearer ' + tokenUser
    And request { title: 'Avant', content: 'Note écrite avant son activation.', isPersonal: false }
    When method POST
    Then status 201

    # ── 2. Il suit son lien : vérification puis choix du mot de passe ────────────────────────────
    Given path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 200
    And match response.email == guestEmail
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(link.reservation)' }
    When method POST
    Then status 200
    # La session SSO s'ouvre chez Keycloak et l'amène sur la réservation de son lien
    And match response.loginUrl contains '/protocol/openid-connect/auth'
    And match response.loginUrl contains 'magic_token='
    * def loginUrl = response.loginUrl
    * def redirectUri = redirectOf(loginUrl)
    * match redirectUri.endsWith('/pro/reservations/' + reservationId) == true

    # La session SSO s'ouvre vraiment : Keycloak (SPI magic-link de la prod) valide le jeton et
    # renvoie vers la page d'arrivée avec un code d'autorisation
    * configure followRedirects = false
    Given url loginUrl
    When method GET
    Then status 302
    * def location = karate.response.header('location')
    * match location.startsWith(redirectUri) == true
    * match location contains 'code='

    # Un jeton altéré est refusé : pas de session, pas de redirection vers la page d'arrivée (sans
    # le cookie de la session qui vient de s'ouvrir, que le flow accepterait avant tout jeton) ;
    # refus propre, pas une erreur : retour au formulaire de connexion de Keycloak
    * configure cookies = null
    Given url loginUrl.replace('magic_token=', 'magic_token=x')
    When method GET
    Then status 200
    And match response contains 'kc-form-login'
    * def location = karate.response.header('location')
    * def sessionOpened = location != null && location.includes('code=')
    * match sessionOpened == false
    * configure followRedirects = true

    # Aucun mail à l'activation
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    And match karate.filter(response, m => m.payload.includes(guestEmail)) == '#[0]'

    # ── 3. Conséquences : vrai compte, la page d'arrivée s'ouvre, plus de lien en attente ────────
    * match canLogin(guestEmail, 'Test1234!') == true
    * def guestToken = Ctx.fetchTokenForUser(guestEmail, 'Test1234!')

    Given url baseUrl
    And path '/api/v1/pro/reservations/' + reservationId
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200

    Given path '/api/v1/pro/me'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response.email == guestEmail

    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    And match response[*].email !contains guestEmail

    # ── 4. Rejeu : le lien est consommé, le mot de passe ne peut pas être redéfini par lui ───────
    Given path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 403

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Autre1234!', acceptedTerms: true, reservationId: '#(link.reservation)' }
    When method POST
    Then status 403
    * match canLogin(guestEmail, 'Autre1234!') == false
    * match canLogin(guestEmail, 'Test1234!') == true

    # ── 5. Actif : les notes de l'organisateur lui parviennent désormais (pas celle d'avant) ─────
    Given path '/api/v1/reservations/' + reservationId + '/feed/notes'
    And header Authorization = 'Bearer ' + tokenUser
    And request { title: 'Après', content: 'Note écrite après son activation.', isPersonal: false }
    When method POST
    Then status 201

    * def noteNotificationsOf = items => karate.filter(items, n => n.messageKey == 'notification.reservation.note_added')
    Given url notificationsBaseUrl
    And path '/api/v1/notifications'
    And header Authorization = 'Bearer ' + guestToken
    And retry until noteNotificationsOf(response.items).length > 0
    When method GET
    Then status 200
    And match noteNotificationsOf(response.items) == '#[1]'
    And match noteNotificationsOf(response.items)[0].href == '/pro/reservations/' + reservationId

  Scenario: Ajouté par deux organisateurs — chaque mail mène à sa réservation, un seul lien sert

    * def guestEmail = 'lou.deuxorgas@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Lou DJ', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def firstReservationId = response.reservationId

    Given path '/api/v1/user/events'
    And header Authorization = 'Bearer ' + tokenUser2
    And request { eventType: 'anniversaire', date: '2027-09-20', ville: 'Nantes', nbInvites: '30' }
    When method POST
    Then status 201

    Given path '/api/v1/user/events/' + response.eventId + '/reservations/externe'
    And header Authorization = 'Bearer ' + tokenUser2
    And request { rubriqueKey: 'autre', prestataireName: 'DJ Lou', prestataireEmail: '#(guestEmail)', status: 'confirmee' }
    When method POST
    Then status 201
    * def secondReservationId = response.reservationId

    # Invitation (1re réservation) puis rappel (2e réservation), avec le même jeton
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def firstLink = linkOf(response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"')))
    * def reminderLink = linkOf(response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_REMINDER_EMAIL"')))
    And match firstLink.reservation == firstReservationId
    And match reminderLink.reservation == secondReservationId
    And match reminderLink.token == firstLink.token

    # Il suit le lien du rappel : il atterrit sur la réservation du 2e organisateur
    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = reminderLink.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(reminderLink.reservation)' }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro/reservations/' + secondReservationId) == true

    # Le lien du premier mail est le même : déjà utilisé
    Given path '/api/v1/onboarding/verify'
    And param token = firstLink.token
    When method GET
    Then status 403

    # Il a bien accès aux deux réservations
    * def guestToken = Ctx.fetchTokenForUser(guestEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations/' + firstReservationId
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200

    Given path '/api/v1/pro/reservations/' + secondReservationId
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200

  Scenario: Réservation absente, d'un autre prestataire ou inconnue — accueil pro, rien de révélé

    * def noneEmail = 'ana.sansresa@sgilt.test'
    * def otherEmail = 'bob.resadautrui@sgilt.test'
    * def unknownEmail = 'cyd.resainconnue@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Ana Fleurs', prestataireEmail: '#(noneEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def anaReservationId = response.reservationId

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Bob Photo', prestataireEmail: '#(otherEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def bobReservationId = response.reservationId

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Cyd Déco', prestataireEmail: '#(unknownEmail)', status: 'nouvelle' }
    When method POST
    Then status 201

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def invitationLinkOf = email => linkOf(response.find(m => m.payload.includes(email) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"')))
    * def noneLink = invitationLinkOf(noneEmail)
    * def otherLink = invitationLinkOf(otherEmail)
    * def unknownLink = invitationLinkOf(unknownEmail)

    # Lien sans réservation (ex. paramètre perdu au copier-coller) : son accueil pro
    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = noneLink.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: null }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro') == true
    * match canLogin(noneEmail, 'Test1234!') == true

    # Lien trafiqué avec la réservation d'un autre prestataire : ignorée, son accueil pro…
    Given path '/api/v1/onboarding/verify'
    And param token = otherLink.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(anaReservationId)' }
    When method POST
    Then status 200
    * def redirectUri = redirectOf(response.loginUrl)
    * match redirectUri.endsWith('/pro') == true
    * match redirectUri !contains anaReservationId

    # … et la réservation de l'autre lui reste interdite ; la sienne, accessible
    * def bobToken = Ctx.fetchTokenForUser(otherEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations/' + anaReservationId
    And header Authorization = 'Bearer ' + bobToken
    When method GET
    Then status 403

    Given path '/api/v1/pro/reservations/' + bobReservationId
    And header Authorization = 'Bearer ' + bobToken
    When method GET
    Then status 200

    # Réservation inexistante : son accueil pro, comme si de rien n'était
    Given path '/api/v1/onboarding/verify'
    And param token = unknownLink.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '00000000-0000-4000-8000-000000000000' }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro') == true
    * match canLogin(unknownEmail, 'Test1234!') == true

  Scenario: Paramètre réservation malformé (requête forgée) — 400, rien n'est consommé ni activé

    * def guestEmail = 'eve.malforme@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Eve Traiteur', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def link = linkOf(response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"')))

    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: 'pas-un-uuid' }
    When method POST
    Then status 400

    # Rien n'a bougé : pas de mot de passe, lien toujours en attente et utilisable
    * match canLogin(guestEmail, 'Test1234!') == false

    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == guestEmail)
    And match pendingLinks == '#[1]'

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(link.reservation)' }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro/reservations/' + reservationId) == true
    * match canLogin(guestEmail, 'Test1234!') == true

  Scenario: Réservation annulée par l'organisateur avant l'activation — il y atterrit quand même, et la voit annulée

    * def guestEmail = 'max.annule@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Max Photo', prestataireEmail: '#(guestEmail)', status: 'en_discussion' }
    When method POST
    Then status 201
    * def reservationId = response.reservationId

    Given path '/api/v1/user/reservations/' + reservationId + '/cancel'
    And header Authorization = 'Bearer ' + tokenUser
    And request { reason: 'Finalement un autre photographe', isPersonal: true }
    When method POST
    Then status 204

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def link = linkOf(response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"')))

    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(link.reservation)' }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro/reservations/' + reservationId) == true

    * def guestToken = Ctx.fetchTokenForUser(guestEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations/' + reservationId
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response.statut == 'annulee'

  Scenario: Lien expiré — refusé (410, flow prestataire), rien n'est activé

    * def guestEmail = 'ines.expire@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Inès Déco', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def link = linkOf(response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"')))

    * Ctx.expireActionTokenForEmail(guestEmail)

    # Le front conseille alors « mot de passe oublié »
    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 410
    And match response.flow == 'PRESTATAIRE'

    * match canLogin(guestEmail, 'Test1234!') == false

    # Toujours en attente au back-office, en prestataire externe
    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == guestEmail)
    And match pendingLinks == '#[1]'
    And match pendingLinks[0].guest == true

  Scenario: Prestataire du back-office (email en casse mixte) ajouté par un organisateur — le lien du rappel l'amène sur la réservation, une autre est ignorée

    * def proEmail = 'Hugo.Fiche@SGILT.test'
    * def otherProEmail = 'jade.fiche@sgilt.test'

    Given path '/api/v1/admin/prestataires'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request
      """
      {
        email: '#(proEmail)', firstName: 'Hugo', lastName: 'Fiche',
        slug: 'hugo-fiche-photo', prestataireName: 'Hugo Photo',
        category: 'services', subcat: 'photographe', cleEnMain: false
      }
      """
    When method POST
    Then status 201

    Given path '/api/v1/admin/prestataires'
    And header Authorization = 'Bearer ' + tokenAdmin
    And request
      """
      {
        email: '#(otherProEmail)', firstName: 'Jade', lastName: 'Fiche',
        slug: 'jade-fiche-photo', prestataireName: 'Jade Photo',
        category: 'services', subcat: 'photographe', cleEnMain: false
      }
      """
    When method POST
    Then status 201

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Hugo', prestataireEmail: '#(proEmail)', status: 'confirmee' }
    When method POST
    Then status 201
    * def hugoReservationId = response.reservationId

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Jade', prestataireEmail: '#(otherProEmail)', status: 'confirmee' }
    When method POST
    Then status 201
    * def jadeReservationId = response.reservationId

    # Mail d'onboarding du back-office (sans réservation) puis rappel (avec), même jeton
    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def mailsOf = email => karate.filter(response, m => m.payload.toLowerCase().includes(email.toLowerCase()))
    * def onboardingLink = linkOf(mailsOf(proEmail).find(m => m.payload.includes('PRESTATAIRE_ONBOARDING_EMAIL')))
    * def hugoLink = linkOf(mailsOf(proEmail).find(m => m.payload.includes('"PRESTATAIRE_INVITATION_REMINDER_EMAIL"')))
    * def jadeLink = linkOf(mailsOf(otherProEmail).find(m => m.payload.includes('"PRESTATAIRE_INVITATION_REMINDER_EMAIL"')))
    And match onboardingLink.reservation == null
    And match hugoLink.reservation == hugoReservationId
    And match hugoLink.token == onboardingLink.token

    # Hugo suit le lien du rappel : la réservation, pas sa fiche
    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = hugoLink.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(hugoLink.reservation)' }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro/reservations/' + hugoReservationId) == true

    * def hugoToken = Ctx.fetchTokenForUser(proEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations/' + hugoReservationId
    And header Authorization = 'Bearer ' + hugoToken
    When method GET
    Then status 200

    # Jade, avec la réservation de Hugo : ignorée, elle arrive sur sa fiche comme tout pro du BO
    Given path '/api/v1/onboarding/verify'
    And param token = jadeLink.token
    When method GET
    Then status 200
    * def setPasswordToken = response.setPasswordToken

    Given path '/api/v1/onboarding/confirm-account'
    And request { setPasswordToken: '#(setPasswordToken)', password: 'Test1234!', acceptedTerms: true, reservationId: '#(hugoReservationId)' }
    When method POST
    Then status 200
    * match redirectOf(response.loginUrl).endsWith('/pro/page-edition') == true

    * def jadeToken = Ctx.fetchTokenForUser(otherProEmail, 'Test1234!')
    Given path '/api/v1/pro/reservations/' + hugoReservationId
    And header Authorization = 'Bearer ' + jadeToken
    When method GET
    Then status 403

    Given path '/api/v1/pro/reservations/' + jadeReservationId
    And header Authorization = 'Bearer ' + jadeToken
    When method GET
    Then status 200

  Scenario: Activé sans son lien (« mot de passe oublié ») — à sa connexion, son lien est clos et il sort des attentes du BO

    * def guestEmail = 'nina.sanslien@sgilt.test'

    Given path externeUrl
    And header Authorization = 'Bearer ' + tokenUser
    And request { rubriqueKey: 'autre', prestataireName: 'Nina Photo', prestataireEmail: '#(guestEmail)', status: 'nouvelle' }
    When method POST
    Then status 201

    Given url mailSendQueueUrl
    And header Authorization = mailQueueAuth
    And request mailQueueRequest
    When method POST
    Then status 200
    * def link = linkOf(response.find(m => m.payload.includes(guestEmail) && m.payload.includes('"PRESTATAIRE_INVITATION_EMAIL"')))

    # Il ne suit pas son lien : il choisit un mot de passe via Keycloak, puis se connecte
    * Ctx.setPasswordForUser(guestEmail, 'Oubli1234!')
    * def guestToken = Ctx.fetchTokenForUser(guestEmail, 'Oubli1234!')

    # Avant sa première connexion, son lien est encore ouvert
    Given url baseUrl
    And path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 200

    # Première connexion : le front charge son profil pro
    Given path '/api/v1/pro/me'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
    And match response.email == guestEmail

    # Son lien est désormais clos : rouvert, il est « déjà utilisé » (le front dit « compte déjà activé »)
    Given path '/api/v1/onboarding/verify'
    And param token = link.token
    When method GET
    Then status 403

    # Il n'est plus en attente au back-office
    Given path '/api/v1/admin/prestataires/onboarding-pending'
    And header Authorization = 'Bearer ' + tokenAdmin
    When method GET
    Then status 200
    * def pendingLinks = karate.filter(response, p => p.email == guestEmail)
    And match pendingLinks == '#[0]'

    # Une connexion suivante ne change rien
    Given path '/api/v1/pro/me'
    And header Authorization = 'Bearer ' + guestToken
    When method GET
    Then status 200
