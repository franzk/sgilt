/**
 * Composable — résolution courante (mobile / desktop), pour les choix de rendu faits en script ou
 * en v-if. Le seuil desktop est le même que $breakpoint-desktop (850px, assets/styles/base.scss) :
 * un composant piloté par isDesktop et un autre par la media query SCSS basculent ensemble.
 * isMobile est le complément exact de isDesktop (`not all and …`) et pas un `max-width` au pixel
 * inférieur : avec un zoom d'affichage (ex. 150 %), la largeur peut être fractionnaire (849,33px)
 * et ne tomber ni dans l'un ni dans l'autre.
 */
import { useMediaQuery } from '@vueuse/core'

export function useDevice() {
  const isDesktop = useMediaQuery('(min-width: 850px)')
  // const isTablet = useMediaQuery('(min-width: 768px)')
  const isMobile = useMediaQuery('not all and (min-width: 850px)')

  return {
    isDesktop,
    // isTablet,
    isMobile,
  }
}
