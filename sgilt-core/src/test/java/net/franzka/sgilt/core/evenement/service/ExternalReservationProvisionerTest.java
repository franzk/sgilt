package net.franzka.sgilt.core.evenement.service;

import net.franzka.sgilt.core.evenement.dto.AddExternalReservationRequest;
import net.franzka.sgilt.core.evenement.dto.ExternalReservationStartStatus;
import net.franzka.sgilt.core.evenement.exception.RubriqueNotInEventException;
import net.franzka.sgilt.core.keycloak.KeycloakAdminService;
import net.franzka.sgilt.core.keycloak.KeycloakException;
import net.franzka.sgilt.core.keycloak.KeycloakProvisioningTransaction;
import net.franzka.sgilt.core.keycloak.KeycloakUserAlreadyExistsException;
import net.franzka.sgilt.core.prestataire.exception.GuestEmailUnavailableException;
import net.franzka.sgilt.core.prestataire.service.PrestataireService;
import net.franzka.sgilt.core.reservation.domain.ExternalInvitationFailure;
import net.franzka.sgilt.core.reservation.domain.Reservation;
import net.franzka.sgilt.core.utilisateur.domain.Utilisateur;
import net.franzka.sgilt.core.utilisateur.service.UtilisateurService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExternalReservationProvisionerTest {

    private static final String EMAIL = "dj.max@exemple.fr";
    private static final String ORGANIZER_EMAIL = "lina@exemple.fr";

    @Mock private EvenementService evenementService;
    @Mock private PrestataireService prestataireService;
    @Mock private UtilisateurService utilisateurService;
    @Mock private KeycloakAdminService keycloakAdminService;
    @Mock private KeycloakProvisioningTransaction keycloakProvisioningTransaction;

    @InjectMocks
    private ExternalReservationProvisioner provisioner;

    private final UUID eventId = UUID.randomUUID();
    private final Utilisateur organizer = Utilisateur.builder().id(UUID.randomUUID()).build();
    private final PrestataireService.ExternalInvitationEmail invitationEmail =
            mock(PrestataireService.ExternalInvitationEmail.class);

    private static AddExternalReservationRequest request(String email) {
        return new AddExternalReservationRequest("musique-animation", "DJ Max", email, ExternalReservationStartStatus.CONFIRMEE);
    }

    // la création en base s'exécute (transaction et compensation : voir KeycloakProvisioningTransactionTest)
    private void givenTransactionsRun() {
        when(keycloakProvisioningTransaction.createEntities(any(), any()))
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(1).get());
    }

    private Reservation givenReservationCreatedFor(AddExternalReservationRequest body) {
        givenTransactionsRun();
        Reservation reservation = Reservation.builder().id(UUID.randomUUID()).build();
        when(evenementService.addExternalReservation(eventId, organizer, body))
                .thenReturn(new EvenementService.ExternalReservationResult(reservation, invitationEmail));
        return reservation;
    }

    // -------------------------------------------------------------------------
    // add (organisateur connecté)
    // -------------------------------------------------------------------------

    @Nested
    class Add {

        @Test
        void givenReservationCreated_whenAdd_thenSendsTheInvitationAfterTheTransaction() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            Reservation created = givenReservationCreatedFor(body);

            Reservation reservation = provisioner.add(eventId, () -> organizer, body);

            assertThat(reservation).isSameAs(created);
            InOrder inOrder = inOrder(keycloakProvisioningTransaction, prestataireService);
            inOrder.verify(keycloakProvisioningTransaction).createEntities(any(), any());
            inOrder.verify(prestataireService).sendExternalInvitation(invitationEmail);
        }

        @Test
        void givenDbCreationFails_whenAdd_thenSendsNoInvitation() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            when(keycloakProvisioningTransaction.createEntities(any(), any())).thenThrow(new RuntimeException("commit"));

            assertThatThrownBy(() -> provisioner.add(eventId, () -> organizer, body)).isInstanceOf(RuntimeException.class);
            verify(prestataireService, never()).sendExternalInvitation(any());
        }

        @Test
        void givenNoEmail_whenAdd_thenCreatesTheReservationWithoutKeycloakAccount() {
            AddExternalReservationRequest body = request(" ");
            givenReservationCreatedFor(body);

            provisioner.add(eventId, () -> organizer, body);

            verify(prestataireService, never()).requiresExternalOnboarding(any());
            verify(keycloakAdminService, never()).createProUserWithoutPassword(any(), any(), any());
            verify(keycloakProvisioningTransaction).createEntities(isNull(), any());
        }

        @Test
        void givenEmailOfAPrestataire_whenAdd_thenCreatesTheReservationWithoutKeycloakAccount() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            givenReservationCreatedFor(body);

            provisioner.add(eventId, () -> organizer, body);

            verify(keycloakAdminService, never()).createProUserWithoutPassword(any(), any(), any());
            verify(keycloakProvisioningTransaction).createEntities(isNull(), any());
        }

        @Test
        void givenUnknownEmail_whenAdd_thenCreatesAProAccountWithoutNameUnderCompensation() {
            AddExternalReservationRequest body = request("  DJ.Max@Exemple.fr ");
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(true);
            when(keycloakAdminService.createProUserWithoutPassword(EMAIL, null, null)).thenReturn("kc-user-id");
            givenReservationCreatedFor(body);

            provisioner.add(eventId, () -> organizer, body);

            verify(keycloakProvisioningTransaction).createEntities(eq("kc-user-id"), any());
        }

        @Test
        void givenEmailOfANonProAccount_whenAdd_thenPropagatesTheConflict() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL))
                    .thenThrow(new GuestEmailUnavailableException(EMAIL, "compte client"));

            assertThatThrownBy(() -> provisioner.add(eventId, () -> organizer, body))
                    .isInstanceOf(GuestEmailUnavailableException.class);
            verify(keycloakProvisioningTransaction, never()).createEntities(any(), any());
        }

        @Test
        void givenEmailOnlyInKeycloak_whenAdd_thenThrowsTechnicalErrorWithoutCreatingAnything() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(true);
            when(keycloakAdminService.createProUserWithoutPassword(EMAIL, null, null))
                    .thenThrow(new KeycloakUserAlreadyExistsException(EMAIL, new RuntimeException("409")));

            assertThatThrownBy(() -> provisioner.add(eventId, () -> organizer, body))
                    .isExactlyInstanceOf(KeycloakException.class)
                    // sans cause chaînée : Spring la résoudrait vers le handler 400 de KeycloakUserAlreadyExistsException
                    .hasNoCause();
            verify(keycloakProvisioningTransaction, never()).createEntities(any(), any());
        }

        @Test
        void givenRubriqueNotInTheEvent_whenAdd_thenThrowsBeforeCreatingAnyKeycloakAccount() {
            AddExternalReservationRequest body = request(EMAIL);
            doThrow(new RubriqueNotInEventException("musique-animation"))
                    .when(evenementService).checkExternalReservationTarget(eventId, organizer, "musique-animation");

            assertThatThrownBy(() -> provisioner.add(eventId, () -> organizer, body))
                    .isInstanceOf(RubriqueNotInEventException.class);
            verify(prestataireService, never()).requiresExternalOnboarding(any());
            verify(keycloakAdminService, never()).createProUserWithoutPassword(any(), any(), any());
            verify(keycloakProvisioningTransaction, never()).createEntities(any(), any());
        }
    }

    // -------------------------------------------------------------------------
    // addAtOnboarding (après la confirmation du compte du visiteur)
    // -------------------------------------------------------------------------

    @Nested
    class AddAtOnboarding {

        @Test
        void givenPrestataireCreated_whenAddAtOnboarding_thenAddsItForTheNewOrganizerAndInvitesIt() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(true);
            when(keycloakAdminService.createProUserWithoutPassword(EMAIL, null, null)).thenReturn("kc-user-id");
            when(utilisateurService.getByEmail(ORGANIZER_EMAIL)).thenReturn(organizer);
            givenReservationCreatedFor(body);

            provisioner.addAtOnboarding(eventId, ORGANIZER_EMAIL, body);

            InOrder inOrder = inOrder(keycloakProvisioningTransaction, prestataireService);
            inOrder.verify(keycloakProvisioningTransaction).createEntities(eq("kc-user-id"), any());
            inOrder.verify(prestataireService).sendExternalInvitation(invitationEmail);
            verify(evenementService, never()).addExternalReservationWithoutEmail(any(), any(), any(), any());
        }

        @Test
        void givenInvitationFails_whenAddAtOnboarding_thenDoesNotAddThePrestataireASecondTime() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(false);
            when(utilisateurService.getByEmail(ORGANIZER_EMAIL)).thenReturn(organizer);
            givenReservationCreatedFor(body);
            doThrow(new IllegalStateException("invitation")).when(prestataireService).sendExternalInvitation(invitationEmail);

            assertThatThrownBy(() -> provisioner.addAtOnboarding(eventId, ORGANIZER_EMAIL, body))
                    .isInstanceOf(IllegalStateException.class);
            verify(evenementService, never()).addExternalReservationWithoutEmail(any(), any(), any(), any());
            verify(keycloakProvisioningTransaction).createEntities(any(), any());
        }

        @Test
        void givenEmailOfANonProAccount_whenAddAtOnboarding_thenAddsItWithoutEmailAndExplainsWhy() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL))
                    .thenThrow(new GuestEmailUnavailableException(EMAIL, "compte client"));
            when(utilisateurService.getByEmail(ORGANIZER_EMAIL)).thenReturn(organizer);
            givenTransactionsRun();

            provisioner.addAtOnboarding(eventId, ORGANIZER_EMAIL, body);

            verify(keycloakProvisioningTransaction).createEntities(isNull(), any());
            verify(evenementService).addExternalReservationWithoutEmail(
                    eventId, organizer, body, ExternalInvitationFailure.EMAIL_UNAVAILABLE);
            verify(prestataireService, never()).sendExternalInvitation(any());
        }

        @Test
        void givenTechnicalFailure_whenAddAtOnboarding_thenAddsItWithoutEmailAndExplainsWhy() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL)).thenReturn(true);
            when(keycloakAdminService.createProUserWithoutPassword(EMAIL, null, null))
                    .thenThrow(new KeycloakException("Keycloak injoignable"));
            when(utilisateurService.getByEmail(ORGANIZER_EMAIL)).thenReturn(organizer);
            givenTransactionsRun();

            provisioner.addAtOnboarding(eventId, ORGANIZER_EMAIL, body);

            verify(evenementService).addExternalReservationWithoutEmail(
                    eventId, organizer, body, ExternalInvitationFailure.TECHNICAL_ERROR);
            verify(prestataireService, never()).sendExternalInvitation(any());
        }

        @Test
        void givenEvenTheFallbackFails_whenAddAtOnboarding_thenDoesNotThrow() {
            AddExternalReservationRequest body = request(EMAIL);
            when(prestataireService.requiresExternalOnboarding(EMAIL))
                    .thenThrow(new GuestEmailUnavailableException(EMAIL, "compte client"));
            when(keycloakProvisioningTransaction.createEntities(any(), any())).thenThrow(new RuntimeException("base"));

            assertThatCode(() -> provisioner.addAtOnboarding(eventId, ORGANIZER_EMAIL, body)).doesNotThrowAnyException();
            verify(prestataireService, never()).sendExternalInvitation(any());
        }
    }
}
