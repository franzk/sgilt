package net.franzka.sgilt.integration;

import dasniko.testcontainers.keycloak.KeycloakContainer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import java.nio.charset.StandardCharsets;

/**
 * Base des tests d'intégration boîte noire : démarre Postgres, RabbitMQ et Keycloak (Testcontainers),
 * puis construit et démarre le vrai conteneur Docker de {@code sgilt-core} (celui buildé pour la prod,
 * via son propre {@code Dockerfile}) sur le même réseau Docker. Les users de test sont pré-déclarés
 * dans le realm import ({@code keycloak/realm-test.json}) ; cette classe crée seulement leur ligne
 * {@code Utilisateur} en base et publie {@code baseUrl}/des JWT réels en System properties pour
 * {@code karate-config.js}.
 */
@Tag("integration")
public abstract class IntegrationTestContext {

    protected static final String TEST_PASSWORD = "Test1234!";
    private static final String DB_NAME = "sgilt";
    private static final String DB_USER = "sgilt";
    private static final String DB_PASSWORD = "sgilt";
    private static final String REALM = "sgilt";
    private static final String SGILT_CORE_IMAGE = "sgilt-core:integration-test";
    private static final String SGILT_NOTIFICATIONS_IMAGE = "sgilt-notifications:integration-test";
    private static final String SGILT_R2_MOCK_IMAGE = "sgilt-r2-mock:integration-test";
    private static final String SGILT_KEYCLOAK_IMAGE = "sgilt-keycloak:integration-test";
    // secret HMAC des magic links, partagé entre sgilt-core (qui les signe) et le SPI Keycloak (qui les valide)
    private static final String MAGIC_LINK_SECRET = "integration-test-magic-link-secret";
    protected static final String CONFIRMATION_SECRET = "integration-test-confirmation-secret";
    // secret du compte de service sgilt-admin déclaré dans keycloak/realm-test.json
    private static final String KC_ADMIN_CLIENT_SECRET = "dev-admin-secret";
    private static final AtomicBoolean PROVISIONED = new AtomicBoolean(false);

    static final Network network = Network.newNetwork();

    static final PostgreSQLContainer<?> postgres;
    static final RabbitMQContainer rabbitmq;
    static final KeycloakContainer keycloak;
    static final GenericContainer<?> r2Mock;
    static final GenericContainer<?> sgiltCore;
    static final GenericContainer<?> sgiltNotifications;
    protected static final Fixtures fixtures;

    static {
        postgres = new PostgreSQLContainer<>("postgres:17")
                .withNetwork(network)
                .withNetworkAliases("db")
                .withDatabaseName(DB_NAME)
                .withUsername(DB_USER)
                .withPassword(DB_PASSWORD);
        postgres.start();
        fixtures = new Fixtures(postgres.getJdbcUrl(), DB_USER, DB_PASSWORD);

        rabbitmq = new RabbitMQContainer("rabbitmq:4-management-alpine")
                .withNetwork(network)
                .withNetworkAliases("rabbitmq");
        rabbitmq.start();

        // KC_HOSTNAME force Keycloak à toujours annoncer ce hostname dans les tokens/discovery,
        // quel que soit le Host header réellement utilisé pour l'atteindre. Indispensable ici : le
        // client de provisioning (sur l'host) et sgilt-core (dans son conteneur) atteignent Keycloak
        // par deux chemins différents (port mappé vs alias réseau interne) — sans hostname fixe, les
        // deux verraient un `iss` différent selon le chemin emprunté, et sgilt-core rejetterait tous
        // les JWT (issuer mismatch). "host.docker.internal" est résolu par les deux (Docker Desktop
        // l'injecte dans tous les conteneurs, et il route vers le port publié sur l'host).
        //
        // L'image est celle de la prod (sgilt-keycloak/Dockerfile : même version de Keycloak, SPI
        // magic-link, thème), seul le realm diffère (realm-test.json : users et clients de test, mêmes
        // flows que la prod). Seule entorse : base embarquée (dev-file) plutôt que Postgres.
        buildKeycloakImage();
        keycloak = new KeycloakContainer(SGILT_KEYCLOAK_IMAGE)
                .withRealmImportFile("keycloak/realm-test.json")
                .withEnv("KC_HOSTNAME", "host.docker.internal")
                .withEnv("KC_DB", "dev-file")
                .withEnv("MAGIC_LINK_SECRET", MAGIC_LINK_SECRET)
                // même mitigation Java4Shell qu'en prod (deploy-bundle/docker-compose.keycloak.yml)
                .withEnv("JAVA_OPTS_APPEND", "-XX:-UseBASE64Intrinsics")
                .withNetwork(network)
                .withNetworkAliases("keycloak");
        keycloak.start();

        String keycloakExternalUrl = "http://host.docker.internal:" + keycloak.getMappedPort(8080);

        // Stockage des fichiers (documents du feed d'une réservation) : le mock R2 S3-compatible du
        // dev, joint par sgilt-core sur le réseau Docker (alias "r2").
        buildImage(SGILT_R2_MOCK_IMAGE, "../sgilt-r2-mock");

        r2Mock = new GenericContainer<>(SGILT_R2_MOCK_IMAGE)
                .withLogConsumer(frame -> System.out.print("[sgilt-r2-mock] " + frame.getUtf8String()))
                .withNetwork(network)
                .withNetworkAliases("r2")
                .withExposedPorts(5029)
                .withEnv("PORT", "5029")
                .waitingFor(Wait.forLogMessage(".*sgilt-r2-mock listening.*\\n", 1))
                .withStartupTimeout(Duration.ofMinutes(1));
        r2Mock.start();

        buildImage(SGILT_CORE_IMAGE, "../sgilt-core");

        sgiltCore = new GenericContainer<>(SGILT_CORE_IMAGE)
                .withLogConsumer(frame -> System.out.print("[sgilt-core] " + frame.getUtf8String()))
                .withNetwork(network)
                .withExposedPorts(5027)
                .withEnv("DB_URL", "jdbc:postgresql://db:5432/" + DB_NAME)
                .withEnv("DB_USERNAME", DB_USER)
                .withEnv("DB_PASSWORD", DB_PASSWORD)
                .withEnv("RABBITMQ_HOST", "rabbitmq")
                .withEnv("RABBITMQ_PORT", "5672")
                .withEnv("RABBITMQ_USERNAME", rabbitmq.getAdminUsername())
                .withEnv("RABBITMQ_PASSWORD", rabbitmq.getAdminPassword())
                .withEnv("KEYCLOAK_ISSUER", keycloakExternalUrl + "/realms/" + REALM)
                .withEnv("KC_ADMIN_URL", keycloakExternalUrl)
                .withEnv("KC_ADMIN_CLIENT_SECRET", KC_ADMIN_CLIENT_SECRET)
                .withEnv("MAGIC_LINK_SECRET", MAGIC_LINK_SECRET)
                .withEnv("CONFIRMATION_TOKEN_SECRET", CONFIRMATION_SECRET)
                .withEnv("OPENAI_API_KEY", "unused-in-integration-tests")
                .withEnv("ADMIN_EMAIL", "admin@integration.test")
                .withEnv("R2_ENDPOINT", "http://r2:5029")
                // Wait.forHttp() sur un endpoint réel s'est révélé peu fiable ici : la toute première
                // requête HTTP initialise le DispatcherServlet à la volée, et ce délai suffit parfois à
                // faire échouer/reset la connexion de probe. La ligne de log de démarrage de Spring Boot
                // est un signal de disponibilité plus fiable.
                .waitingFor(Wait.forLogMessage(".*Started SgiltCoreApplication.*\\n", 1))
                .withStartupTimeout(Duration.ofMinutes(3));
        sgiltCore.start();

        // sgilt-notifications consomme les évènements de domaine publiés par sgilt-core sur l'exchange
        // topic partagé "domain-events" (RabbitMQ) et partage la même base Postgres (son propre schéma
        // Flyway "sgilt-notifications") — aucun nouveau conteneur DB nécessaire, juste ce 2e conteneur
        // applicatif sur le même réseau.
        buildImage(SGILT_NOTIFICATIONS_IMAGE, "../sgilt-notifications");

        sgiltNotifications = new GenericContainer<>(SGILT_NOTIFICATIONS_IMAGE)
                .withLogConsumer(frame -> System.out.print("[sgilt-notifications] " + frame.getUtf8String()))
                .withNetwork(network)
                .withExposedPorts(5031)
                .withEnv("DB_URL", "jdbc:postgresql://db:5432/" + DB_NAME)
                .withEnv("DB_USERNAME", DB_USER)
                .withEnv("DB_PASSWORD", DB_PASSWORD)
                .withEnv("RABBITMQ_HOST", "rabbitmq")
                .withEnv("RABBITMQ_PORT", "5672")
                .withEnv("RABBITMQ_USERNAME", rabbitmq.getAdminUsername())
                .withEnv("RABBITMQ_PASSWORD", rabbitmq.getAdminPassword())
                .withEnv("KEYCLOAK_ISSUER", keycloakExternalUrl + "/realms/" + REALM)
                .waitingFor(Wait.forLogMessage(".*Started SgiltNotificationsApplication.*\\n", 1))
                .withStartupTimeout(Duration.ofMinutes(3));
        sgiltNotifications.start();
    }

    /**
     * Build l'image Keycloak de la prod depuis {@code sgilt-keycloak/Dockerfile}. Son contexte attend
     * un realm {@code realm/realm-import.json} généré au déploiement (absent du dépôt) : le build se
     * fait sur une copie temporaire du contexte, avec le realm de test à cette place — le répertoire
     * {@code sgilt-keycloak} n'est jamais modifié.
     */
    private static void buildKeycloakImage() {
        Path source = Path.of("../sgilt-keycloak");
        Path context = null;
        try {
            context = Files.createTempDirectory("sgilt-keycloak-it");
            for (String entry : List.of("Dockerfile", "VERSION", "spi/pom.xml", "spi/src", "theme")) {
                copyRecursively(source.resolve(entry), context.resolve(entry));
            }
            Path realm = context.resolve("realm/realm-import.json");
            Files.createDirectories(realm.getParent());
            Files.copy(Path.of("src/test/resources/keycloak/realm-test.json"), realm);
            buildImage(SGILT_KEYCLOAK_IMAGE, context.toString());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to prepare the Keycloak build context", e);
        } finally {
            deleteRecursively(context);
        }
    }

    // Copie un fichier ou un répertoire (récursivement) vers la destination
    private static void copyRecursively(Path from, Path to) throws IOException {
        try (Stream<Path> paths = Files.walk(from)) {
            for (Path path : paths.toList()) {
                Path target = to.resolve(from.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(path, target);
                }
            }
        }
    }

    // Supprime un répertoire temporaire et son contenu, sans échouer s'il reste quelque chose
    private static void deleteRecursively(Path dir) {
        if (dir == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // répertoire temporaire : nettoyé par le système à défaut
        }
    }

    /**
     * Build une image via le CLI {@code docker build} (BuildKit) plutôt que
     * {@link org.testcontainers.images.builder.ImageFromDockerfile}, qui passe par l'ancienne API de
     * build du démon Docker : celle-ci rejette la ligne {@code COPY --from=build /app/build/libs/*.jar
     * ./app.jar} des Dockerfiles Spring Boot dès que le plugin Gradle produit aussi le jar "plain" en
     * plus du jar exécutable (2 fichiers matchés par le glob vers une destination non-répertoire).
     * Vérifié : {@code docker build} (BuildKit, celui utilisé par {@code deploy.yml}) construit ces
     * mêmes images sans erreur — c'est une limite de l'ancienne API, pas un bug des Dockerfiles de prod.
     */
    private static void buildImage(String tag, String contextPath) {
        try {
            Process process = new ProcessBuilder("docker", "build", "-t", tag, contextPath)
                    .inheritIO()
                    .start();
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalStateException("docker build " + tag + " failed with exit code " + exitCode);
            }
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException("Failed to build Docker image " + tag, e);
        }
    }

    /**
     * Les 4 users de test (USER/PRO/ADMIN + un "orphelin") sont pré-déclarés dans le realm import
     * ({@code keycloak/realm-test.json}) — ce sont des fixtures fixes, pas un flow à exercer, donc
     * pas besoin de les créer via l'API Admin à chaque run. Cette méthode se contente de leur créer
     * la ligne {@code Utilisateur} correspondante en base (sauf l'orphelin, volontairement absent —
     * JWT valide sans ligne DB, cas 404) et de publier {@code baseUrl}/leurs JWT réels en System
     * properties. Idempotent (une seule fois par JVM, même si plusieurs classes de test héritent de
     * cette base).
     */
    @BeforeAll
    static void provisionOnce() {
        if (!PROVISIONED.compareAndSet(false, true)) {
            return;
        }
        System.setProperty("karate.baseUrl", "http://" + sgiltCore.getHost() + ":" + sgiltCore.getMappedPort(5027));
        System.setProperty("karate.notificationsBaseUrl",
                "http://" + sgiltNotifications.getHost() + ":" + sgiltNotifications.getMappedPort(5031));

        KeycloakTestClient keycloakClient = new KeycloakTestClient(keycloak.getAuthServerUrl(), REALM);

        provisionUser(keycloakClient, "user-test@sgilt.test", "karate.token.user");
        provisionUser(keycloakClient, "user2-test@sgilt.test", "karate.token.user2");
        UUID prestataireUtilisateurId = provisionUser(keycloakClient, "prestataire-test@sgilt.test", "karate.token.prestataire");
        provisionUser(keycloakClient, "pro-test@sgilt.test", "karate.token.pro");
        provisionUser(keycloakClient, "admin-test@sgilt.test", "karate.token.admin");

        System.setProperty("karate.token.orphan", keycloakClient.fetchUserToken("orphan-test@sgilt.test", TEST_PASSWORD));

        // Prestataire publié partagé entre les parcours qui ont besoin de cibler une fiche existante
        // (onboarding client, recherche publique, édition de fiche...).
        UUID prestataireId = fixtures.insertPrestataire(prestataireUtilisateurId, "Studio Test", "studio-test", "services", "photographe");
        System.setProperty("karate.fixture.prestataireId", prestataireId.toString());

        // 2e prestataire publié — pour les parcours qui ont besoin de cibler deux prestataires
        // distincts (ex. un événement avec plusieurs réservations). Lié à un utilisateur DB
        // sans compte Keycloak : personne ne se connecte en tant que ce prestataire dans ces parcours.
        UUID secondProUtilisateurId = fixtures.insertUtilisateur("Dan", "DJ", "dj-fixture@sgilt.test");
        UUID prestataireId2 = fixtures.insertPrestataire(secondProUtilisateurId, "DJ Test", "dj-test", "musique", "dj");
        System.setProperty("karate.fixture.prestataireId2", prestataireId2.toString());

        // URL complète (vhost déjà encodé en %2F) : évite que le `path()` de Karate ré-encode le
        // "/" du vhost par défaut en %252F.
        String mailSendQueueUrl = "http://" + rabbitmq.getHost() + ":" + rabbitmq.getMappedPort(15672)
                + "/api/queues/%2F/mail.send/get";
        System.setProperty("karate.mailSendQueueUrl", mailSendQueueUrl);
        String basicAuth = Base64.getEncoder().encodeToString(
                (rabbitmq.getAdminUsername() + ":" + rabbitmq.getAdminPassword()).getBytes(StandardCharsets.UTF_8));
        System.setProperty("karate.mailQueueAuth", "Basic " + basicAuth);
    }

    /**
     * Prénom/nom ne sont pas re-déclarés ici : ils sont extraits du JWT lui-même (claims {@code
     * given_name}/{@code family_name}), Keycloak les ayant déjà lus depuis le realm import — évite de
     * dupliquer la même identité à deux endroits (JSON réaliste + code Java).
     *
     * @return l'UUID {@code Utilisateur} créé, pour lier d'autres fixtures (ex. un Prestataire)
     */
    private static UUID provisionUser(KeycloakTestClient keycloakClient, String email, String tokenSystemProperty) {
        String token = keycloakClient.fetchUserToken(email, TEST_PASSWORD);
        KeycloakTestClient.TokenIdentity identity = KeycloakTestClient.decodeIdentity(token);
        UUID utilisateurId = fixtures.insertUtilisateur(identity.firstName(), identity.lastName(), identity.email());
        System.setProperty(tokenSystemProperty, token);
        return utilisateurId;
    }

    /**
     * Reconstruit le token de confirmation {@code payload-signature} envoyé par email lors d'un
     * onboarding — voir {@link ConfirmationToken}. Appelé depuis les {@code .feature} via l'interop
     * Java de Karate (pas de MailHog dans ce module : le payload est lu en base, la signature HMAC
     * est déterministe avec le secret partagé configuré sur {@code sgiltCore}).
     */
    public static String buildConfirmationTokenForEmail(String email) {
        String payload = fixtures.getOnboardingHmacPayloadByEmail(email);
        return ConfirmationToken.build(payload, CONFIRMATION_SECRET);
    }

    /**
     * Reconstruit le token d'action envoyé par email lors de l'onboarding prestataire (admin →
     * activation) — {@code ActionToken} partage le même mécanisme HMAC que {@code Onboarding}
     * (voir {@link Fixtures#getActionTokenHmacPayloadByEmail}), juste une table différente.
     */
    public static String buildActionTokenForEmail(String email) {
        String payload = fixtures.getActionTokenHmacPayloadByEmail(email);
        return ConfirmationToken.build(payload, CONFIRMATION_SECRET);
    }

    /**
     * Construit un token valide (signature correcte) pour un payload arbitraire — utile pour tester
     * le cas "token bien formé mais session introuvable" (404), distinct d'un token à la signature
     * invalide (400).
     */
    public static String buildConfirmationTokenForPayload(String payload) {
        return ConfirmationToken.build(payload, CONFIRMATION_SECRET);
    }

    /** Fait expirer le lien d'action en attente d'un email (ex. invitation client), pour tester le 410. */
    public static void expireActionTokenForEmail(String email) {
        fixtures.expireActionTokenByEmail(email);
    }

    /**
     * Pose un mot de passe sur le compte Keycloak d'un user créé en cours de scénario, sans passer par
     * le lien Sgilt — simule un « mot de passe oublié » mené à son terme.
     */
    public static void setPasswordForUser(String email, String password) {
        new KeycloakTestClient(keycloak.getAuthServerUrl(), REALM).setPassword(email, password, KC_ADMIN_CLIENT_SECRET);
    }

    /** Récupère un JWT réel pour un user créé en cours de scénario (ex. via le flow onboarding). */
    public static String fetchTokenForUser(String email, String password) {
        return new KeycloakTestClient(keycloak.getAuthServerUrl(), REALM).fetchUserToken(email, password);
    }
}
