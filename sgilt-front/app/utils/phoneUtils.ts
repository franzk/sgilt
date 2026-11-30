/**
 * Utilitaires sur les numéros de téléphone du client (contact côté prestataire) : détection d'un
 * portable et lien WhatsApp. Utilisés par BookingContactActions, ProQuickActions et
 * ReservationClientCard.
 */

/**
 * Indique si un numéro français est un portable (06 / 07, ou +336 / +337), espaces ignorés.
 */
export function isMobilePhoneNumber(phone: string): boolean {
  return /^(06|07|\+336|\+337)/.test(phone.replace(/\s/g, ''))
}

/**
 * Lien WhatsApp d'un numéro : wa.me attend le numéro international sans « + » (0X… → 33X…).
 */
export function buildWhatsappHref(phone: string): string {
  const compact = phone.replace(/\s/g, '')
  const international = compact.startsWith('0') ? `33${compact.slice(1)}` : compact.replace('+', '')
  return `https://wa.me/${international}`
}
