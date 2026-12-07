package net.franzka.sgilt.core.keycloak;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KeycloakProvisioningTransactionTest {

    @Mock
    private KeycloakAdminService keycloakAdminService;

    @Mock
    private PlatformTransactionManager transactionManager;

    private KeycloakProvisioningTransaction keycloakProvisioningTransaction;

    @BeforeEach
    void setUp() {
        keycloakProvisioningTransaction = new KeycloakProvisioningTransaction(keycloakAdminService, transactionManager);
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    }

    @Nested
    class CreateEntities {

        @Test
        void givenCreationSucceeds_whenCreateEntities_thenReturnsItsResultWithoutCompensation() {
            String result = keycloakProvisioningTransaction.createEntities("kc-user-id", () -> "créé");

            assertThat(result).isEqualTo("créé");
            verify(keycloakAdminService, never()).deleteUser(any());
        }

        @Test
        void givenCreationFailsAfterAccountCreation_whenCreateEntities_thenDeletesTheKeycloakUserAndRethrows() {
            assertThatThrownBy(() -> keycloakProvisioningTransaction.createEntities("kc-user-id", () -> {
                throw new IllegalStateException("erreur DB");
            })).isInstanceOf(IllegalStateException.class);

            verify(keycloakAdminService).deleteUser("kc-user-id");
        }

        @Test
        void givenCreationFailsWithoutAccountCreated_whenCreateEntities_thenRethrowsWithoutCompensation() {
            assertThatThrownBy(() -> keycloakProvisioningTransaction.createEntities(null, () -> {
                throw new IllegalStateException("erreur DB");
            })).isInstanceOf(IllegalStateException.class);

            verify(keycloakAdminService, never()).deleteUser(any());
        }
    }
}
