/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {ReimbursementEvent} from '@/api/generated/schema'
import {searchReimbursementEvents} from '@/api/finance'
import EntitySearchPicker from '@/components/input/search/EntitySearchPicker.vue'
import {formatDate} from '@/util/format'

/**
 * Picks the appointment money was laid out for among the appointments the member sees, searched by name, the latest
 * first. Clearing it names none.
 */
const eventId = defineModel<number | null>('eventId', {required: true})
const eventName = defineModel<string | null>('eventName', {required: true})

const {t} = useI18n()

const picked = computed({
  get: () => eventId.value === null ? null : String(eventId.value),
  set: (value: string | null | undefined) => {
    if (value) return
    eventId.value = null
    eventName.value = null
  },
})

function pick(event: ReimbursementEvent) {
  eventId.value = event.id
  eventName.value = event.name
}
</script>

<template>
  <EntitySearchPicker v-model="picked" :search-fn="searchReimbursementEvents" :display-fn="(event: ReimbursementEvent) => event.name"
                      :subtitle-fn="(event: ReimbursementEvent) => formatDate(event.startTime)" :key-fn="(event: ReimbursementEvent) => event.id"
                      :icon-fn="() => ['fas', 'calendar-days']" :selected-display="eventName" :placeholder="t('finance.reimbursements.eventSearch')"
                      data-testid="finance-reimbursement-event" @pick="pick"/>
</template>
