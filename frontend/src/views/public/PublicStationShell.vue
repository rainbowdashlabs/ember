/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, onUnmounted, provide} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import SidebarLayout from '@/components/layout/SidebarLayout.vue'
import SidebarGroup from '@/components/navigation/SidebarGroup.vue'
import SidebarLink from '@/components/navigation/SidebarLink.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {usePublicFailure} from '@/composables/usePublicFailure'
import {apiUrl} from '@/util/apiUrl'
import {socialMeta, stationLogoImage, useAbsoluteUrl} from '@/util/socialMeta'
import type {PublicPageSummary, PublicStationInfo} from '@/api/generated/schema'
import {useCanonical} from '~/composables/useCanonical'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {usePageHeader} from '@/composables/usePageHeader'
import {useTheme} from '@/composables/useTheme'

const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {title: pageTitle, subtitle: pageSubtitle} = usePageHeader()

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

const stationUid = computed(() => route.params.stationUid as string)

const logoUrl = computed(() =>
    station.value?.hasLogo ? `/api/v1/public/stations/${station.value.stationUid}/logo?size=256` : null)

const landingPage = computed(() => {
  if (!station.value?.landingPageSlug) return null
  return publicPages.value.find(p => p.slug === station.value!.landingPageSlug) ?? null
})

const topLevelPages = computed(() => {
  const landingSlug = station.value?.landingPageSlug
  return publicPages.value.filter(p => p.parentId == null && p.slug !== landingSlug)
})

function childrenOf(parentId: number) {
  return publicPages.value.filter(p => p.parentId === parentId)
}

/**
 * Resolved here rather than inside the loader: the address comes from the runtime configuration,
 * and reading that needs the Nuxt instance, which a loader running on its own no longer has.
 */
const apiBase = apiUrl('')

/**
 * Fetched during the server render rather than after mount. Every public page of a station hangs
 * inside this shell, so loading it in the browser left a crawler, a link preview and a reader
 * without JavaScript with an empty frame where the station's blog, wiki and calendar should be.
 */
const {data: shell, error: loadError, status} = await useAsyncData(
    `public-station-${route.params.stationUid}`,
    async () => {
      const info = await $fetch<PublicStationInfo>(`${apiBase}/public/station/${stationUid.value}/info`)
      const pages = info.hasPublicPages
          ? await $fetch<PublicPageSummary[]>(`${apiBase}/public/pages/${info.stationUid}`)
          : []
      return {info, pages}
    },
    {watch: [stationUid]},
)

const station = computed(() => shell.value?.info ?? null)
const publicPages = computed(() => shell.value?.pages ?? [])
const loading = computed(() => status.value === 'pending')
const failure = usePublicFailure(loadError, {
  message: 'publicStation.stationGone',
  guidance: 'publicStation.stationGoneGuidance',
})

const {basePath, canonicalPath} = usePublicStationAddress(station)

onMounted(() => {
  if (!station.value) return

  const {applyStationOverride} = useTheme()
  applyStationOverride(station.value.defaultTheme, station.value.defaultFeel, station.value.customThemeColors)

  const reachedByIdentifier = UUID_REGEX.test(stationUid.value)
  if (station.value.publicSlug && reachedByIdentifier) {
    router.replace(canonicalPath.value)
  }
})

onUnmounted(() => {
  useTheme().clearStationOverride()
})

provide('publicStation', station)

const absoluteUrl = useAbsoluteUrl()

useCanonical(() => canonicalPath.value)

useHead(computed(() => {
  if (!station.value) return {}
  const s = station.value
  const desc = s.description || t('publicStation.meta.station', {station: s.name})
  const stationLogo = absoluteUrl(stationLogoImage(s))
  return {
    title: s.name,
    meta: socialMeta({title: s.name, description: desc, imageUrl: stationLogo}),
    script: [
      {
        type: 'application/ld+json',
        innerHTML: JSON.stringify({
          '@context': 'https://schema.org',
          '@type': 'Organization',
          name: s.name,
          ...(s.description ? {description: s.description} : {}),
          ...(stationLogo ? {logo: stationLogo} : {}),
        }),
      },
    ],
  }
}))
</script>

<template>
  <Spinner v-if="loading" size="lg" class="mt-16"/>
  <FailureAlert v-else-if="failure" :failure="failure" class="m-8"/>

  <SidebarLayout
      v-else-if="station"
      :station-name="station.name"
      :station-logo-url="logoUrl"
      :title="pageTitle"
      :subtitle="pageSubtitle"
  >
    <template #sidebar="{ close }">
      <SidebarLink v-if="landingPage"
                   :icon="['fas', 'house']"
                   :name="'public-page-' + landingPage.slug"
                   :to="basePath + '/page/' + landingPage.path"
                   @navigate="close">
        {{ landingPage.title }}
      </SidebarLink>
      <SidebarLink v-if="station.hasPublicBlog" :icon="['fas', 'newspaper']" name="public-blog" :to="basePath + '/blog'" @navigate="close">
        {{ t('publicStation.blog') }}
      </SidebarLink>
      <SidebarLink v-if="station.hasPublicCalendar" :icon="['fas', 'calendar-days']" name="public-station-calendar" :to="basePath + '/calendar'" @navigate="close">
        {{ t('publicStation.calendar') }}
      </SidebarLink>
      <SidebarLink v-if="station.hasPublicKb" :icon="['fas', 'book-open']" name="public-kb" :to="basePath + '/knowledge'" @navigate="close">
        {{ t('publicStation.knowledgeBase') }}
      </SidebarLink>
      <SidebarLink v-if="station.hasPublicRental" :icon="['fas', 'store']" name="public-station-rental" :to="basePath + '/rental'" @navigate="close">
        {{ t('publicStation.rental') }}
      </SidebarLink>
      <SidebarLink v-if="station.sealAuthorities.length > 0" :icon="['fas', 'shield-halved']" name="public-station-seal" :to="basePath + '/seal'" @navigate="close">
        {{ t('publicStation.seal.nav') }}
      </SidebarLink>
      <SidebarLink v-if="station.hasPublicWaitlist" :icon="['fas', 'clipboard-list']" name="public-waitlist" :to="basePath + '/waitlist'" @navigate="close">
        {{ t('publicStation.waitlist') }}
      </SidebarLink>
      <template v-if="station.hasPublicPages">
        <template v-for="page in topLevelPages" :key="page.id">
          <SidebarGroup v-if="childrenOf(page.id).length > 0"
                        :icon="['fas', 'file-lines']"
                        :label="page.title"
                        :prefix="basePath + '/page/' + page.path"
                        :to="basePath + '/page/' + page.path"
                        :name="'public-page-' + page.slug"
                        @navigate="close">
            <SidebarLink v-for="child in childrenOf(page.id)" :key="child.id"
                         :icon="['fas', 'file-lines']"
                         :name="'public-page-' + child.slug"
                         :to="basePath + '/page/' + child.path"
                         @navigate="close">
              {{ child.title }}
            </SidebarLink>
          </SidebarGroup>
          <SidebarLink v-else
                       :icon="['fas', 'file-lines']"
                       :name="'public-page-' + page.slug"
                       :to="basePath + '/page/' + page.path"
                       @navigate="close">
            {{ page.title }}
          </SidebarLink>
        </template>
      </template>
    </template>

    <template #header>
      <router-link to="/discovery">
        <SecondaryButton>
          <font-awesome-icon :icon="['fas', 'compass']" class="h-4 w-4"/>
          <span class="hidden sm:inline ml-1">{{ t('publicStation.backToDiscovery') }}</span>
        </SecondaryButton>
      </router-link>
    </template>

    <slot><RouterView/></slot>
  </SidebarLayout>
</template>
