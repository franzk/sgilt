/**
 * Lecture d'une fiche prestataire, sans état : fiche vide (fork d'onboarding) et image de
 * couverture. Partagé par usePrestataire (éditeur) et useMaFiche (espace pro) — module à part pour
 * éviter un import circulaire entre les deux.
 */
import type { PrestataireDetail } from './domain/PrestataireDetail'

/**
 * Une fiche est considérée vide quand aucun des 8 champs de contenu applicables par l'IA
 * (voir FicheIaSection) n'est renseigné — c'est la condition d'affichage du fork d'onboarding.
 */
export function isEmptyPrestataireFiche(fiche: PrestataireDetail): boolean {
  return (
    !fiche.baseline &&
    !fiche.shortDescription &&
    fiche.offerings.length === 0 &&
    !fiche.identity.quote &&
    !fiche.identity.bio &&
    !fiche.budget &&
    fiche.testimonials.length === 0 &&
    fiche.details.length === 0 &&
    fiche.faq.length === 0
  )
}

/**
 * Référence de l'image à utiliser comme visuel de la fiche hors du hero (récap « Ma page », fond de
 * l'accueil pro) : la première image des médias — une vidéo ne peut pas servir d'image de fond.
 */
export function ficheCoverImageRef(fiche: PrestataireDetail): string | undefined {
  return fiche.medias.find((m) => m.type === 'IMAGE')?.ref
}
