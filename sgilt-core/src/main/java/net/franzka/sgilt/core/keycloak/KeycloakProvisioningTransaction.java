package net.franzka.sgilt.core.keycloak;

import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * Création en base qui suit la création d'un compte Keycloak (provisionnement prestataire,
 * invitation client, ajout d'un prestataire externe) : Keycloak est appelé hors transaction, puis
 * les entités sont créées dans une transaction courte ; si elle échoue, le compte Keycloak est
 * supprimé (compensation), pour qu'aucun compte ne reste sans son pendant en base.
 * {@link TransactionTemplate} plutôt que {@code @Transactional} : la frontière transactionnelle doit
 * démarrer précisément après l'appel Keycloak. Toujours une nouvelle transaction
 * ({@code REQUIRES_NEW}) : appelée après le commit d'une autre (ajout d'un prestataire externe à la
 * confirmation d'un compte), elle s'y rattacherait sinon, et rien ne serait enregistré.
 */
@Component
@Slf4j
public class KeycloakProvisioningTransaction {

    private final KeycloakAdminService keycloakAdminService;
    private final TransactionTemplate transactionTemplate;

    /**
     * Construit le composant avec ses dépendances.
     *
     * @param keycloakAdminService le service des interactions Keycloak (compensation)
     * @param transactionManager   le gestionnaire de transaction Spring, utilisé pour construire le {@link TransactionTemplate}
     */
    public KeycloakProvisioningTransaction(KeycloakAdminService keycloakAdminService,
                                           PlatformTransactionManager transactionManager) {
        this.keycloakAdminService = keycloakAdminService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Crée les entités dans une transaction courte, après la création du compte Keycloak ; si la
     * transaction échoue, supprime ce compte puis relance l'exception. Si la suppression échoue
     * aussi, c'est toujours l'erreur de la création qui est relancée (le statut HTTP reste le sien),
     * avec l'échec de la suppression attaché ({@code addSuppressed}) ; le compte resté orphelin est
     * journalisé.
     *
     * @param kcUserId       l'UUID Keycloak du compte qui vient d'être créé, ou {@code null} si aucun
     *                       compte n'a été créé (rien à compenser)
     * @param createEntities la création en base, exécutée dans la transaction
     * @param <T>            le type du résultat
     * @return le résultat de la création
     */
    public <T> T createEntities(@Nullable String kcUserId, Supplier<T> createEntities) {
        try {
            return transactionTemplate.execute(_ -> createEntities.get());
        } catch (RuntimeException e) {
            if (kcUserId != null) {
                log.error("Échec de la création DB après création du compte KC {} — compensation (deleteUser)", kcUserId, e);
                try {
                    keycloakAdminService.deleteUser(kcUserId);
                } catch (RuntimeException deletion) {
                    log.error("Compensation impossible : compte KC {} orphelin, à supprimer à la main", kcUserId, deletion);
                    e.addSuppressed(deletion);
                }
            }
            throw e;
        }
    }
}
