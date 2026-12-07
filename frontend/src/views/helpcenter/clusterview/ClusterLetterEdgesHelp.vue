/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LetterEdgesHelp from '@/views/helpcenter/stationview/documents/LetterEdgesHelp.vue'

/** The association's shared headers and footers explained: the station's article, worded for the association. */
const {t} = useI18n()

const words = computed(() => ({
  title: t('helpCenter.clusterLetterEdges.title'),
  subtitle: t('helpCenter.clusterLetterEdges.subtitle'),
  whatIsText: t('helpCenter.clusterLetterEdges.whatIsText'),
  reachText: t('helpCenter.clusterLetterEdges.reachText'),
}))
</script>

<template>
  <LetterEdgesHelp :words="words"/>
</template>
