/**
 * Composable — demande en cours du tunnel public : à un prestataire Sgilt (/{slug}/demande) ou ajout
 * de son propre prestataire externe (/evenement/ajouter-prestataire), par les mêmes écrans.
 */
import type {
  DemandeConfirmation,
  DemandeRequest,
  OnboardingDemandeRequest,
  OnboardingExterneRequest,
  DemandeState,
} from '~/types/demande'
import type { ExternalPrestataireDraft } from '~/data/evenement/domain/ExternalPrestataireDraft'
import { submitOnboarding, submitOnboardingExterne } from '~/data/onboarding/api/onboardingApi'

// Demande envoyée à un prestataire : le prestataire visé (ou le prestataire externe saisi), les
// coordonnées de la personne et son message. L'événement n'est pas ici : il vit dans
// useLocalEvent (source de vérité), et n'est lu qu'au moment de l'envoi.
//
// État purement en mémoire, volontairement non persisté : les coordonnées ne sont jamais
// écrites dans un storage. Un rafraîchissement du tunnel les efface.

// ── Default state factory ─────────────────────────────────────────────────────

function defaultDemandeState(): DemandeState {
  return {
    prestataireId: null,
    prestataireName: '',
    prestataireImage: '',
    prestataireSlug: '',
    prenom: '',
    nom: '',
    email: '',
    telephone: '',
    prestataireMessage: '',
    externe: null,
  }
}

// ── Singleton state (module-level, shared across all useDemande calls) ─────────

const submitted = ref(false)
const submitting = ref(false)
const submitError = ref<string | null>(null)
const state = reactive<DemandeState>(defaultDemandeState())
// Confirmation de la dernière demande envoyée (écran /demande-envoyee). Hors de reset() : la
// demande est vidée à l'envoi, la confirmation doit lui survivre. Perdue au rafraîchissement.
const confirmation = ref<DemandeConfirmation | null>(null)

// ── Composable ────────────────────────────────────────────────────────────────

export function useDemande() {
  function reset() {
    Object.assign(state, defaultDemandeState())
    submitted.value = false
    submitError.value = null
  }

  function initDemande(id: string, name: string, image: string, slug: string) {
    state.prestataireId = id
    state.prestataireName = name
    state.prestataireImage = image
    state.prestataireSlug = slug
    // Un ajout de prestataire externe abandonné ne doit pas détourner cette demande.
    state.externe = null
    // L'échec d'envoi d'une demande abandonnée ne s'affiche pas sur celle-ci.
    submitError.value = null
  }

  // Prestataire externe saisi dans le formulaire d'ajout : la demande porte sur lui. Le reste de
  // l'état (coordonnées déjà saisies) est gardé : on peut revenir au formulaire et repartir.
  function initExterne(draft: ExternalPrestataireDraft) {
    state.prestataireId = null
    state.prestataireName = draft.name
    state.prestataireImage = ''
    state.prestataireSlug = ''
    state.externe = { ...draft }
    submitError.value = null
  }

  // Coordonnées envoyées au serveur, sans les espaces autour (copier-coller, suggestion du clavier
  // mobile) : le formulaire les valide ainsi, le serveur refuserait un email entouré d'espaces.
  function contact() {
    return {
      firstName: state.prenom.trim(),
      lastName: state.nom.trim(),
      email: state.email.trim(),
      telephone: state.telephone.trim() || null,
    }
  }

  async function submit() {
    submitting.value = true
    submitError.value = null
    try {
      const { toEvenementRequest, create } = useLocalEvent()

      // Prestataire externe (visiteur seulement) : rien n'est créé avant la confirmation du compte.
      if (state.externe) {
        const externeBody: OnboardingExterneRequest = {
          ...toEvenementRequest(),
          ...contact(),
          rubriqueKey: state.externe.rubriqueKey,
          prestataireName: state.externe.name,
          prestataireEmail: state.externe.email,
          status: state.externe.status,
        }
        await submitOnboardingExterne(externeBody)
        submitted.value = true
        return
      }

      if (!state.prestataireId) {
        submitError.value = 'Prestataire manquant'
        return
      }

      // Connecté (flow « Nouvel événement ») : le back crée l'événement avec cette première
      // demande ; les coordonnées transmises au prestataire sont celles du compte.
      if (useFlow().currentFlow.value === 'new-event') {
        const demande = {
          prestataireId: state.prestataireId,
          message: state.prestataireMessage || null,
        }
        useFlow().flowPayload.value = { id: await create(demande) }
        submitted.value = true
        return
      }

      const demandeBody: DemandeRequest = {
        ...toEvenementRequest(),
        prestataireId: state.prestataireId,
        prestataireMessage: state.prestataireMessage || null,
      }

      const onboardingBody: OnboardingDemandeRequest = {
        ...demandeBody,
        ...contact(),
      }
      // Transmis au serveur : l'événement local est à effacer, par la page, une fois l'écran
      // quitté (sinon ses champs se vident sous les yeux de l'utilisateur).
      await submitOnboarding(onboardingBody)
      submitted.value = true
    } catch (err) {
      console.error('submit error:', err)
      submitError.value = 'Une erreur est survenue. Veuillez réessayer.'
    } finally {
      submitting.value = false
    }
  }

  return {
    submitted,
    submitting,
    submitError,
    state,
    confirmation,
    initDemande,
    initExterne,
    reset,
    submit,
  }
}
