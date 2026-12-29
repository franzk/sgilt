# Parcours e2e — à dérouler dans le navigateur (Claude in Chrome)

Catalogue des parcours implémentés et testés, rédigés pour être rejoués à la main ou par Claude in
Chrome sur l'environnement local, quand on veut vérifier qu'ils marchent toujours de bout en bout.
Chaque parcours dit ce qu'il faut avant (sessions, données), ce qu'on fait dans l'interface, et ce
qu'on doit constater à l'écran, dans les mails, dans la cloche, au back-office et dans l'autre
session.

Périmètre actuel : **chantier prestataires externes**. Les autres parcours de l'application seront
ajoutés au fil des chantiers.

## Règles du jeu

- **Environnement** : front `http://localhost:3000`, MailHog `http://localhost:5125`. sgilt-core,
  sgilt-notifications et sgilt-mailer **redémarrés après toute modification du back** (un back pas
  redémarré donne de faux bugs : cas vécu le 2026-12-17, atterrissage sur l'ancienne page).
- **Sessions** : la personne se connecte elle-même avec ses comptes existants (organisateur, admin,
  pro) ; Claude ne saisit jamais leurs mots de passe. Quand un parcours change de session
  (organisateur → prestataire → admin), Claude le demande avant de continuer.
- **Comptes jetables** (`…@sgilt.test`, environnement local uniquement) : Claude choisit lui-même
  leur mot de passe (activation, « mot de passe oublié ») avec le mot de passe de test commun
  ci-dessous, conforme à la politique du realm.
  - Mot de passe de test e2e : `E2e-Sgilt!2312`
  - Second mot de passe, pour vérifier un changement : `E2e-Autre!2312`
- **Données jetables** : adresses en `…@sgilt.test`, suffixées de la date du jour pour rester
  uniques (ex. `fleurs.durand.e2e1712@sgilt.test`), noms marqués « (test e2e JJ-MM) ». Un lien
  d'activation ne sert qu'une fois : pour rejouer un parcours d'activation, il faut un nouvel email.
- **Lire un mail** : les assertions sur les mails se font sans navigateur, par
  `python dev/mailhog.py <email>` (API de MailHog) : pour ce destinataire, du plus récent au plus
  ancien, la date, l'objet décodé et les liens vers `localhost` (lien d'activation avec son
  `&reservation=`, lien de réservation…) ; `--json` pour une sortie exploitable, `--limit N`. Le
  lien relevé s'ouvre ensuite dans l'onglet de test. L'interface web de MailHog reste utile pour
  voir le rendu du mail.
- **Couverture automatique** : chaque parcours cite le test Karate correspondant
  (`sgilt-integration/src/test/java/net/franzka/sgilt/integration/parcours/`). L'e2e vérifie en plus
  ce que Karate ne voit pas : écrans, libellés, navigation, liens des mails.

## Données de départ

| Rôle | Ce qu'il faut |
|---|---|
| Organisateur | un compte client avec au moins un événement daté (l'onglet de son event board) |
| Client | un autre compte client (pour le cas « e-mail d'un client ») |
| Prestataire activé | un compte pro actif, avec fiche (pour le cas « déjà sur Sgilt ») |
| Admin | un compte admin (vérifications BO) |

---

## PE-1 — Ajouter un prestataire externe : contrôles du formulaire

*Karate : `ParcoursPrestataireExterne` (« Requêtes invalides », « compte qui n'est pas un prestataire »).*

**Session** : organisateur.

1. Ouvrir l'event board `/app/events/{eventId}` → « Compléter mon organisation » → « Ajouter mon
   prestataire » (ou, depuis une rubrique, « Vous avez déjà votre prestataire ? » → « Ajouter mon
   prestataire », qui fixe la rubrique).
2. Page « Ajouter mon prestataire » : cliquer « Ajouter à mon événement » sans rien remplir.
   - Attendu : « Ce champ est obligatoire » sous le nom, « Choisissez une option » sous le statut
     et la rubrique (si non fixée), bouton toujours cliquable, aucune requête envoyée.
3. Saisir un nom, choisir un statut et une rubrique, et comme e-mail **sa propre adresse**, en
   changeant la casse (ex. `FK1810@ka.ka`).
   - Attendu : « C'est votre propre adresse : saisissez celle de votre prestataire. » sous le champ,
     aucune requête envoyée.
4. Remplacer par l'e-mail d'un **client** existant.
   - Attendu : refus (409), message « Cet e-mail est déjà utilisé sur Sgilt par un compte qui n'est
     pas un prestataire… », rien n'est créé.

## PE-2 — Prestataire libre (sans e-mail)

*Karate : `ParcoursPrestataireExterne` (« Prestataire libre »).*

**Session** : organisateur.

1. « Ajouter mon prestataire » : nom « Photographe libre (test e2e JJ-MM) », pas d'e-mail, un statut,
   une rubrique → « Ajouter à mon événement ».
   - Attendu : la réservation s'ouvre dans sa rubrique, au nom saisi et au statut choisi ; aucun
     mail dans MailHog.
2. L'organisateur fait avancer le statut et écrit une note.
   - Attendu : tout fonctionne côté organisateur ; aucun mail ni notification à qui que ce soit.

## PE-3 — E-mail inconnu : invitation du prestataire externe

*Karate : `ParcoursPrestataireExterne` (« Email inconnu… »), `ParcoursPrestataireActivation`.*

**Session** : organisateur.

1. « Ajouter mon prestataire » : nom « Fleurs Durand (test e2e JJ-MM) », e-mail inconnu
   `fleurs.durand.e2eJJMM@sgilt.test` (essayer une casse mixte), statut « On est en discussion »,
   une rubrique → « Ajouter à mon événement ».
   - Attendu : la réservation s'ouvre, au nom saisi, statut en discussion ; pas de lien vers une
     page publique du prestataire.
2. MailHog, destinataire en minuscules.
   - Attendu : un seul mail, objet « {Prénom de l'organisateur} vous invite à rejoindre son
     événement sur Sgilt », date de l'événement dans le texte ; lien
     `/onboarding/verify?token=…&reservation={id de la réservation}`. Aucun mail d'onboarding BO.
3. Écrire une note sur la réservation (elle ne doit **jamais** parvenir au prestataire, voir PE-4).

**Données créées** : le prestataire externe (compte invité) et sa réservation — le garder pour PE-4.

## PE-4 — Activation du prestataire externe : atterrissage sur la réservation

*Karate : `ParcoursPrestataireActivation` (7 scénarios, dont le magic link suivi chez Keycloak).*

**Session** : aucune — se déconnecter d'abord (ou navigation privée). Le lien ouvre la session du
prestataire, mais Keycloak donne la priorité à une session déjà ouverte : en restant connecté en
organisateur, on atterrirait en organisateur.

1. Ouvrir le lien du mail de PE-3.
   - Attendu : page « Votre espace est prêt » (« Créez votre accès ») avec l'e-mail du prestataire
     en minuscules ; règles du mot de passe affichées ; case CGU.
2. La personne choisit le mot de passe et valide.
   - Attendu : connexion automatique, **atterrissage sur `/pro/reservations/{id}`** (la réservation
     de PE-3), avec le nom de l'organisateur et l'événement.
3. Vérifier l'espace pro du prestataire externe :
   - l'onglet de navigation s'appelle **« Mon profil »** (icône personne) et mène à
     `/pro/mon-profil`, pas à « Ma page » ;
   - `/pro/ma-page` et `/pro/page-edition` (et ses onglets) tapées dans l'URL le renvoient sur
     `/pro` : il n'a pas de fiche ;
   - le menu compte (avatar) ne propose pas « Modifier ma page Sgilt » ;
   - le logo mène à `/pro` (pas à l'édition de fiche) ;
   - la cloche ne contient pas la note écrite en PE-3 avant l'activation.
4. Rouvrir le même lien du mail.
   - Attendu : écran « Votre compte est déjà activé ! » (panneau validé), avec « Se connecter ».
5. Retour en session organisateur : écrire une nouvelle note → en session prestataire, la cloche la
   reçoit et mène à la réservation.

Cas limites (Karate les couvre ; à rejouer à la main si on touche à verify.vue ou au confirm) :
- lien sans `&reservation=` (le retirer de l'URL avant d'ouvrir) → atterrissage sur `/pro` ;
- `&reservation=` remplacé par l'id d'une réservation d'un autre prestataire → `/pro`, et cette
  réservation reste inaccessible (403) ;
- `&reservation=` remplacé par n'importe quoi (pas un UUID) → ignoré par le front, `/pro` ;
- réservation annulée par l'organisateur avant l'activation → atterrissage dessus quand même, vue
  annulée.

## PE-5 — « Mon profil » du prestataire externe

*Karate : `ParcoursPrestataireExterne` (« il corrige son nom… »).*

**Session** : prestataire externe activé (PE-4).

1. Onglet « Mon profil » (`/pro/mon-profil`).
   - Attendu : titre « Mon profil » (onglet du navigateur : « Mon profil · Sgilt »), champ « Votre nom » prérempli avec le nom saisi par
     l'organisateur, mention « C'est le nom sous lequel les organisateurs vous voient. », encart
     « Devenir prestataire Sgilt ».
2. Vider le nom → « Enregistrer ».
   - Attendu : « Indiquez votre nom. », rien n'est envoyé.
3. Saisir « Les Fleurs Durand » (avec des espaces autour) → « Enregistrer ».
   - Attendu : spinner pendant l'envoi, puis « Nom enregistré » ; l'en-tête affiche le nouveau nom.
4. Session organisateur : la réservation affiche « Les Fleurs Durand ».
5. « Découvrir l'offre pour les professionnels » dans l'encart « Devenir prestataire Sgilt ».
   - Attendu : ouvre `/m/pour-les-professionnels` (aucun mail).
6. Le même encart en bas de l'accueil `/pro`, et l'entrée « Devenir prestataire Sgilt » du menu
   compte (à la place de « Modifier ma page Sgilt ») : même page. Liste des réservations vide :
   « Aucune réservation pour l'instant » et l'encart, jamais « enrichir votre page Sgilt ».
7. `/pro/mon-profil/` (barre oblique finale) tapée dans l'URL.
   - Attendu : la page « Mon profil », comme sans la barre.
8. Session prestataire Sgilt (compte pro actif avec fiche) : `/pro/mon-profil` puis
   `/pro/mon-profil/` tapées dans l'URL.
   - Attendu : renvoi sur `/pro` dans les deux cas, sans message.

## PE-6 — Deux organisateurs ajoutent le même prestataire externe

*Karate : `ParcoursPrestataireExterne` (« Email inconnu… »), `ParcoursPrestataireActivation`
(« Ajouté par deux organisateurs »).*

**Sessions** : organisateur 1, organisateur 2, puis aucune.

1. Organisateur 1 ajoute un nouvel e-mail inconnu (comme PE-3).
2. Organisateur 2, sur un autre événement, ajoute le **même e-mail** sous un autre nom.
   - Attendu : MailHog contient l'invitation (réservation 1) puis un rappel au même objet, dont le
     lien porte la réservation 2 et **le même jeton**. Au BO, un seul lien en attente pour lui.
3. Ouvrir le lien du rappel et activer.
   - Attendu : atterrissage sur la réservation 2 ; les deux réservations sont dans
     « Réservations » (filtre « Toutes » ; une réservation à date passée n'apparaît qu'avec
     « Voir l'historique ») ; le lien du premier mail donne « Votre compte est déjà activé ! ».

## PE-7 — Prestataire déjà actif sur Sgilt

*Karate : `ParcoursPrestataireExterne` (« Prestataire activé — la réservation lui arrive directement »).*

**Sessions** : organisateur, puis le prestataire activé.

1. Organisateur : « Ajouter mon prestataire » avec l'e-mail d'un pro actif, sous un nom
   quelconque.
   - Attendu : la réservation affiche **le vrai nom de sa fiche**, pas le nom saisi.
2. MailHog : objet « {Prénom} vous a ajouté à son événement sur Sgilt », lien
   `/pro/reservations/{id}` ; aucune invitation ni onboarding.
3. Session du pro : la cloche affiche « {Prénom} vous a ajouté à son événement » avec la date de
   l'événement ; le clic ouvre la réservation.

## PE-8 — Prestataire du back-office pas encore activé

*Karate : `ParcoursPrestataireExterne` (« provisionné mais pas encore activé », « casse mixte »),
`ParcoursPrestataireActivation` (« Prestataire du back-office… »).*

**Sessions** : admin, organisateur, puis aucune.

1. Admin : créer un prestataire (non clé-en-main) au BO ; il reçoit son mail d'onboarding.
2. Organisateur : l'ajouter comme prestataire externe avec son e-mail (en minuscules même s'il a été
   créé en casse mixte).
   - Attendu : réservation au nom de sa fiche ; MailHog : rappel d'invitation avec
     `&reservation=` et le même jeton que le mail d'onboarding.
3. Ouvrir le lien du **rappel** et activer → atterrissage sur la réservation (pas sur l'édition de
   fiche). Variante : par le lien du mail d'onboarding BO (sans réservation) → `/pro/page-edition`.
4. L'onglet s'appelle « Ma page » et mène à `/pro/ma-page` (c'est un prestataire Sgilt, pas un
   externe) ; `/pro/mon-profil` tapée dans l'URL le renvoie sur `/pro`.

Variante clé-en-main pas encore publié : la réservation lui est rattachée, **aucun mail**.

## PE-9 — Activation sans le lien (« mot de passe oublié »)

*Karate : `ParcoursPrestataireExterne` (« activé sans son lien »), `ParcoursPrestataireActivation`
(« Activé sans son lien »).*

**Session** : aucune, puis le prestataire externe.

1. Après PE-3 sur un nouvel e-mail, ne pas ouvrir le lien : aller sur la connexion Keycloak,
   « mot de passe oublié » avec son e-mail, suivre le mail Keycloak, choisir un mot de passe.
   Le lien Keycloak ne vit que 5 minutes : la personne doit saisir le mot de passe tout de suite,
   sinon refaire la demande.
2. Se connecter.
   - Attendu : arrivée sur `/pro` (pas sur l'édition de fiche), onglet « Mon profil », compte
     activé (les notes de l'organisateur lui parviennent désormais).
3. Rouvrir le lien de son invitation.
   - Attendu : « Votre compte est déjà activé ! » (sa connexion a clos le lien) ; au BO, il n'est
     plus dans les onboardings en attente.

## PE-10 — Lien d'invitation expiré

*Karate : `ParcoursPrestataireActivation` (« Lien expiré »).*

Pour le provoquer à la main, faire expirer le lien en base, puis ouvrir le lien :
`UPDATE action_tokens SET expires_at = now() - interval '1 hour' WHERE type = 'PRESTATAIRE_ONBOARDING' AND state = 'OPEN' AND lower(payload ->> 'email') = lower('<email>');`
- Attendu : écran « Ce lien a expiré » (sablier), texte qui conseille « Mot de passe oublié » ; au
  BO, le prestataire reste en attente avec l'étiquette « Invité par un organisateur » (la date
  d'expiration forcée en base y apparaît antérieure à l'envoi : normal).

## PE-11 — Back-office

*Karate : `ParcoursPrestataireExterne` (assertions BO de plusieurs scénarios).*

**Session** : admin.

1. `/admin/onboarding` (onboardings en attente).
   - Attendu : les prestataires externes non activés portent l'étiquette « Invité par un
     organisateur », **sans** bouton « Renvoyer le mail » (la relance revient à l'organisateur) ;
     les prestataires créés au BO gardent « Renvoyer le mail ».
2. `/admin/invitations` (invitations clients).
   - Attendu : aucun prestataire n'y figure (seulement des clients invités depuis le BO).
3. Après l'activation d'un externe (PE-4), il disparaît de `/admin/onboarding`.

## PE-12 — Parcours public : le visiteur ajoute son propre prestataire

*Karate : `ParcoursPrestataireExternePublic` (4 scénarios).*

**Session** : aucune (visiteur), puis le compte créé par le parcours (e-mail jetable `…@sgilt.test`,
mot de passe de test principal).

1. `/fete` → type → date → `/evenement`, puis « Ajouter mon prestataire ». Saisir un nom, un e-mail
   inconnu, un statut, une rubrique ; « Ajouter à mon événement ».
   - Attendu : récap de l'événement (`?etape=recap`), en-tête « Ajout de … » avec la vignette des
     prestataires externes, pas de conseil sur la réponse ; le lieu est obligatoire pour continuer.
   - Attendu : les pages `/evenement`, `/evenement/ajouter-prestataire`, `/evenement/parametres` et
     `/evenement/<rubrique>` sont servies en SPA et non indexables. À vérifier par un `fetch` de
     chaque URL depuis la page : en-tête `X-Robots-Tag: noindex, nofollow`, et HTML sans contenu
     rendu (aucun texte de la page dans la réponse, seulement la coquille de l'application).
2. « Retour » dans l'en-tête du récap.
   - Attendu : le formulaire rouvert avec la saisie conservée.
3. Continuer jusqu'aux coordonnées (`?etape=coordonnees`).
   - Attendu : « Créer votre événement », synthèse avec la rubrique, pas de section message,
     bouton « Créer mon événement » ; l'e-mail du prestataire saisi comme le sien est refusé sur
     le champ (casse comprise).
4. Envoyer avec un e-mail jetable, saisi avec un espace devant et derrière (prénom et nom aussi).
   - Attendu : `/demande-envoyee` (« Plus qu'une étape ! », « … y sera ajouté. », « Votre
     prestataire ») ; MailHog : vérification au visiteur, à l'adresse sans espaces, **rien** au
     prestataire. Après activation (étape 5), le compte porte le prénom et le nom sans espaces.
5. Suivre le lien du mail, choisir le mot de passe.
   - Attendu : arrivée sur l'événement, la réservation du prestataire dans sa rubrique au statut
     choisi ; MailHog : invitation au prestataire, lien vers la réservation.
6. Variante : e-mail du prestataire = celui d'un compte client existant.
   - Attendu : même parcours sans rien révéler ; à l'arrivée, réservation sans e-mail et, dans son
     fil, la note privée « Invitation impossible » (pastille rouge) qui l'explique ; aucun mail au
     compte client.
   - Attendu : repère rouge « Invitation impossible » sous le statut, sur la carte de la rubrique
     et dans l'en-tête de la fiche ; notification « Invitation impossible pour … » (icône rouge)
     qui mène à la réservation, **sans** mail à l'organisateur. Aucun repère ni notification dans
     le cas e-mail inconnu (étape 5).
7. Même contrôle des espaces sur la demande à un prestataire Sgilt (même tunnel, autre envoi) :
   depuis une fiche publique, « Faire une demande » → `/{slug}/demande`, jusqu'aux coordonnées ;
   e-mail jetable saisi avec un espace devant et derrière ; envoyer.
   - Attendu : `/demande-envoyee`, pas d'erreur d'envoi ; MailHog : vérification à l'adresse sans
     espaces.

