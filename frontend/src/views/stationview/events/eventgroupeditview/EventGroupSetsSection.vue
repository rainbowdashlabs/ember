/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HintedSubHeader from '@/components/typography/HintedSubHeader.vue'
import EventGroupSetsEditor from './EventGroupSetsEditor.vue'
import type {SetRow} from './eventGroupSetRow'

/** The blocks of an event group under their heading, as the event group editor and the creation wizard show them. */
const sets = defineModel<SetRow[]>({required: true})

defineProps<{
  /** How many parts each saved block holds, which bounds its minimum. */
  partCounts: Record<number, number>
  /** The minimum each saved block was stored with. */
  storedMinimums: Record<number, number>
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-3">
    <HintedSubHeader :hint="t('eventGroups.setsHint')">{{ t('eventGroups.sets') }}</HintedSubHeader>
    <EventGroupSetsEditor v-model="sets" :part-counts="partCounts" :stored-minimums="storedMinimums"/>
  </div>
</template>
