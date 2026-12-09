/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {StationModule, type EventGroupDetail} from '@/api/generated/schema'
import {usePermissions} from '@/composables/usePermissions'
import {useSession} from '@/composables/useSession'
import {stationDayOf} from '@/util/format'
import EventFeePanel from '../eventdetailview/EventFeePanel.vue'

/**
 * The fees of an event group, one panel per part as an appointment's page shows its fee: what the reader owes for
 * the part, how many paid, and for whoever edits appointments and keeps the books a way to ask one. Shown only while
 * the station runs its finances; a called-off part asks nothing.
 */
const props = defineProps<{
  detail: EventGroupDetail
  canEditEvent: boolean
}>()

const {t} = useI18n()
const {isModuleEnabled} = usePermissions()
const {stationTimezone} = useSession()

const parts = computed(() => isModuleEnabled(StationModule.FINANCE)
  ? props.detail.parts
      .filter(part => !part.calledOff)
      .map(part => ({...part, date: stationDayOf(new Date(part.startTime), stationTimezone.value)}))
  : [])
</script>

<template>
  <div v-if="parts.length > 0" class="space-y-4" data-testid="event-group-fees">
    <EventFeePanel v-for="part in parts" :key="`${part.eventId}-${part.date}`" :event-id="part.eventId" :date="part.date" :event-name="part.name"
                   :can-edit-event="canEditEvent" :heading="t('finance.dues.event.partTitle', {part: part.name})"/>
  </div>
</template>
