export default defineNuxtConfig({
  routeRules: {
    '/': {ssr: true},
    '/public/**': {ssr: true},
    '/org/**': {ssr: false},
  },
})
