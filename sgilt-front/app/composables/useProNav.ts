/**
 * Composable — entrées de la navigation de l'espace prestataire, partagées par la barre du bas
 * (mobile, ProBottomNav) et la sidebar (desktop, ProSidebar) : Accueil (/pro), Réservations
 * (/pro/reservations et ses fiches), Calendrier (/pro/calendrier) et Ma page (/pro/ma-page) —
 * « Mon profil » pour un prestataire externe (GUEST), sans fiche publique, même URL.
 * L'entrée active est déduite de l'URL.
 */
import type { Component, ComputedRef } from 'vue'
import { Home2Icon, FileList3Icon, CalendarCheckIcon, Store2Icon, UserIcon } from '@remixicons/vue/line'
import { useMaFiche } from '~/data/prestataire/useMaFiche'

export interface ProNavItem {
  to: string
  /** Clé i18n du libellé. */
  labelKey: string
  icon: Component
  active: boolean
}

export function useProNav(): ComputedRef<ProNavItem[]> {
  const route = useRoute()
  // fiche partagée (déjà chargée en général) : un seul appel au back pour tout l'espace pro
  const { isGuest, loadMaFiche } = useMaFiche()
  onMounted(() => {
    loadMaFiche()
  })

  return computed<ProNavItem[]>(() => [
    { to: '/pro', labelKey: 'nav.home', icon: Home2Icon, active: route.path === '/pro' },
    {
      to: '/pro/reservations',
      labelKey: 'nav.reservations',
      icon: FileList3Icon,
      active: route.path.startsWith('/pro/reservations'),
    },
    {
      to: '/pro/calendrier',
      labelKey: 'nav.calendar',
      icon: CalendarCheckIcon,
      active: route.path === '/pro/calendrier',
    },
    {
      to: '/pro/ma-page',
      labelKey: isGuest.value ? 'nav.my-profile' : 'nav.my-page',
      icon: isGuest.value ? UserIcon : Store2Icon,
      active: route.path === '/pro/ma-page',
    },
  ])
}
