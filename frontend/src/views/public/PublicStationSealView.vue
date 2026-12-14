/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {usePublicSectionTitle} from '@/composables/usePublicSectionTitle'
import {PublicSection} from '@/api/generated/schema'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PublicStationSealNotice from './publicstationsealview/PublicStationSealNotice.vue'
import {socialMeta, stationLogoImage, titleWithStation, useAbsoluteUrl} from '@/util/socialMeta'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'

/**
 * The organisation's own page for the seal on its documents: the fingerprint of each signing authority
 * they are sealed under, published apart from the documents themselves, and the way to the page that
 * checks one.
 */
const {t} = useI18n()
const ownTitle = usePublicSectionTitle(PublicSection.SEAL)
const {station} = usePublicStationAddress()

const authorities = computed(() => station.value?.sealAuthorities ?? [])

const absoluteUrl = useAbsoluteUrl()
const headTitle = computed(() => titleWithStation(ownTitle.value ?? t('publicStation.seal.nav'), station.value?.name))

useHead(computed(() => {
  const info = station.value
  return {
    title: headTitle.value,
    meta: info
        ? socialMeta({
          title: headTitle.value,
          description: t('publicStation.meta.seal', {station: info.name}),
          imageUrl: absoluteUrl(stationLogoImage(info)),
        })
        : [],
  }
}))
</script>

<template>
  <ViewContent :title="ownTitle ?? t('pages.public-station-seal.title')" :subtitle="t('pages.public-station-seal.subtitle')">
    <PublicStationSealNotice v-if="authorities.length > 0" :authorities="authorities"/>
    <MutedText v-else tag="p" data-testid="public-station-seal-none">{{ t('publicStation.seal.none') }}</MutedText>
  </ViewContent>
</template>
