/**
 * Statut d'une fiche prestataire. GUEST : prestataire externe, ajouté par un organisateur, sans
 * fiche publique (pas d'édition de page, « Mon profil » à la place de « Ma page »).
 */
export type PrestataireStatus =
  | 'DRAFT'
  | 'IN_REVIEW'
  | 'WAITING_FOR_CREATION_SERVICE'
  | 'PUBLISHED'
  | 'GUEST'
