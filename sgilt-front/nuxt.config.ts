// https://nuxt.com/docs/api/configuration/nuxt-config
export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',

  devtools: { enabled: false },

  imports: {
    dirs: ['data/**'],
  },

  runtimeConfig: {
    public: {
      apiUrl: '',
      imageBaseUrl: '',
      kcUrl: '',
      kcRealm: '',
      kcClientId: '',
      maxUploadSizeMb: '10',
      stripePublishableKey: '',
    },
  },

  modules: [
    '@pinia/nuxt',
    '@nuxtjs/i18n',
    '@nuxtjs/seo',
    '@nuxtjs/robots',
    'reka-ui/nuxt',
    '@nuxtjs/google-fonts',
    '@vueuse/nuxt',
  ],

  /**
   * ======================
   * Rendering / Routing
   * ======================
   */
  routeRules: {
    // App = SPA, pas de SEO
    '/app': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },
    '/app/**': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },
    // Ancienne liste mobile des événements, fondue dans l'accueil /app
    '/app/events': { redirect: '/app' },

    // Pro = SPA, pas de SEO
    '/pro': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },
    '/pro/**': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },

    // Admin = SPA, pas de SEO
    '/admin': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },
    '/admin/**': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },

    // Account = SPA, pas de SEO
    '/account/**': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },

    // Onboarding = SPA (nécessite KC côté client)
    '/onboarding/**': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },

    // Auth = SPA (KC est client-only)
    '/auth/**': {
      ssr: false,
      headers: { 'X-Robots-Tag': 'noindex, nofollow' },
    },

    // Recherche = utilitaire, pas indexée
    '/search': {
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },

    // Tunnel de réservation (fête -> date -> commencer -> recherche) = utilitaire, pas indexé
    // /fete : SPA, la page choisit onglets (mobile) ou sections (desktop) à la résolution, inconnue
    // côté serveur (sinon Hydration node mismatch)
    '/fete': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },
    '/date': {
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },
    '/commencer': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },

    // Vue d'ensemble de l'événement (flow public) = SPA, état en localStorage, pas de SEO
    '/evenement': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },
    // ... et ses sous-pages (rubrique, paramètres, ajout de son prestataire)
    '/evenement/**': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },

    // Parcours d'achat de billets = SPA (commande gardée en sessionStorage, données personnelles),
    // pas de SEO. La fiche /e/:slug reste en SSR + SEO. Confirmation et e-billet portent l'id de
    // la commande dans l'URL, qui donne accès à l'e-billet : jamais transmise en Referer (images,
    // liens sortants), jamais indexée ni archivée.
    // Demande à un prestataire (/:slug/demande) = SPA, l'événement vient du localStorage
    // (useLocalEvent), inconnu côté serveur (sinon Hydration node mismatch), pas de SEO
    '/*/demande': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },

    '/e/*/commande': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },
    '/e/*/paiement': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
      },
    },
    '/e/*/confirmation': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow',
        'Referrer-Policy': 'no-referrer',
      },
    },
    '/e/*/e-billet': {
      ssr: false,
      headers: {
        'X-Robots-Tag': 'noindex, nofollow, noarchive',
        'Referrer-Policy': 'no-referrer',
      },
    },

    // /m seul = route parente technique, pas de contenu propre
    '/m': {
      redirect: { to: '/', statusCode: 301 },
    },

    // Pages légales = pas d'intérêt SEO, pas indexées
    // (clé `robots` plutôt que `headers` : @nuxtjs/robots aligne alors
    // le header X-Robots-Tag ET la balise <meta name="robots"> rendue en SSR,
    // en évitant tout conflit entre les deux signaux)
    '/m/mentions-legales': {
      robots: 'noindex, nofollow',
    },
    '/m/cgu': {
      robots: 'noindex, nofollow',
    },
    '/m/confidentialite': {
      robots: 'noindex, nofollow',
    },

    // /            -> SSR + SEO (default)
    // /m/**        -> SSR + SEO (default) sauf pages légales ci-dessus
    // /:slug       -> SSR + SEO (default)
  },

  // Source de vérité SEO (utilisée notamment pour les canonicals)
  site: {
    url: 'https://sgilt.alsace',
    name: 'Sgilt',
    trailingSlash: false, // => canonicals en /path (sans / final)
  },

  schemaOrg: {
    identity: {
      type: 'Organization',
      name: 'Sgilt',
      logo: '/sgilt-logo.svg',
    },
  },

  // Modules activés d'office depuis @nuxtjs/seo 6, coupés pour garder le site à l'identique :
  // AI Ready (/llms.txt, version Markdown de chaque page) et Skew Protection (anciens assets
  // conservés après un déploiement, stockés dans node_modules/.cache, perdu à chaque image Docker).
  aiReady: false,
  skewProtection: false,

  // OG Image (génération d'images de partage) : inutilisé, les og:image sont posées à la main
  // (useSeoMeta). Coupé : sinon il ajoute en prod les routes /_og/** et force
  // experimental.componentIslands (surface des îlots, visée par les CVE de la montée Nuxt 4.7).
  ogImage: { enabled: false },

  /**
   * ======================
   * i18n
   * ======================
   */
  i18n: {
    defaultLocale: 'fr',
    strategy: 'no_prefix',

    // lazy: true,
    // langDir: 'lang/',

    locales: [{ code: 'fr', language: 'fr-FR', name: 'Français', file: 'fr.json' }],

    detectBrowserLanguage: {
      useCookie: true,
      cookieKey: 'sgilt_lang',
      redirectOn: 'root',
    },
  },

  /**
   * ======================
   * Google Fonts
   * ======================
   */
  googleFonts: {
    families: {
      'Cormorant Garamond': {
        wght: [300, 400, 500, 700],
        ital: [400],
      },
      Inter: [400, 500, 600, 900],
    },
  },

  css: ['@/assets/styles/base.scss'],

  app: {
    head: {
      titleTemplate: '%s · Sgilt',
      meta: [
        { name: 'theme-color', content: '#ffffff' },
        { name: 'color-scheme', content: 'light' },
        { name: 'apple-mobile-web-app-title', content: 'Sgilt' },
        { name: 'application-name', content: 'Sgilt' },
      ],
    },
  },

  vite: {
    css: {
      preprocessorOptions: {
        scss: {
          additionalData:
            '@use "@/assets/styles/colors" as *;\n' +
            '@use "@/assets/styles/spacing" as *;\n' +
            '@use "@/assets/styles/typography" as *;\n' +
            '@use "@/assets/styles/borders" as *;\n',
        },
      },
    },
  },
})
