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
import EventFeePanel from '../eventdetailview/EventFeePanel.vue'
import {feeDatesOfParts} from '../eventshared/feeDates'
import {stationToday} from '@/util/format'

/**
 * The fees of an event group as an appointment's page shows its fee: first the group's own fee, which follows its
 * sign-ups, then one panel per part for the fees of single appointments, each with what the reader owes and how many
 * paid. Fees are set in the editors, so nothing is asked here. Shown only while the station runs its finances; a
 * called-off part asks nothing.
 */
const props = defineProps<{
  detail: EventGroupDetail
}>()

const {t} = useI18n()
const {isModuleEnabled} = usePermissions()
const {stationTimezone} = useSession()

const runsFinances = computed(() => isModuleEnabled(StationModule.FINANCE))
const parts = computed(() => runsFinances.value ? feeDatesOfParts(props.detail.parts, stationTimezone.value) : [])
/** The day the group starts, which the group's own panel shows its fee for; today while it has no appointment. */
const groupDay = computed(() => parts.value[0]?.date ?? stationToday(stationTimezone.value))
</script>

<template>
  <div v-if="runsFinances" class="space-y-4" data-testid="event-group-fees">
    <EventFeePanel :event-id="0" :date="groupDay" :event-name="detail.eventGroup.details.name" :event-group-id="detail.eventGroup.id"
                   :can-ask="false" :heading="t('finance.dues.event.groupTitle')"/>
    <EventFeePanel v-for="part in parts" :key="`${part.eventId}-${part.date}`" :event-id="part.eventId" :date="part.date" :event-name="part.name"
                   :can-ask="false" :heading="t('finance.dues.event.partTitle', {part: part.name})"/>
  </div>
</template>
