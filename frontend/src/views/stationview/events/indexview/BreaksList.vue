/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import CalendarFileModal from './CalendarFileModal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import EditButton from '@/components/button/EditButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import {StationPermission, type EventBreak} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import MutedText from '@/components/typography/MutedText.vue'
import {formatDate} from '@/util/format'

const {t} = useI18n()
const {hasPermission} = useSession()

/** Breaks are the station's own and are kept by whoever edits every appointment, not by the managers of a category. */
const editsBreaks = computed(() => hasPermission(StationPermission.EVENT_EDIT))

defineProps<{
  breaks: EventBreak[]
}>()

const emit = defineEmits<{
  add: []
  edit: [eventBreak: EventBreak]
  delete: [eventBreak: EventBreak]
  importHolidays: []
  /** Breaks were written here, so the page has to read them again. */
  changed: []
}>()

const showCalendarFile = ref(false)
</script>

<template>
  <NeutralContainer class="space-y-4">
    <div class="flex items-center justify-between flex-wrap gap-2">
      <SectionHeader>{{ t('events.breaks') }}</SectionHeader>
      <ButtonRow v-if="editsBreaks" align="end">
        <SecondaryButton :icon="['fas', 'download']" @click="emit('importHolidays')">
          {{ t('events.importHolidays') }}
        </SecondaryButton>
        <SecondaryButton :icon="['fas', 'upload']" data-testid="calendar-file-open" @click="showCalendarFile = true">
          {{ t('events.calendarFile.open') }}
        </SecondaryButton>
        <PrimaryButton :icon="['fas', 'plus']" @click="emit('add')">
          {{ t('events.addBreak') }}
        </PrimaryButton>
      </ButtonRow>
    </div>

    <EmptyState v-if="breaks.length === 0" compact>{{ t('events.noBreaks') }}</EmptyState>

    <div class="space-y-2">
      <NeutralContainer v-for="br in breaks" :key="br.id" class="flex items-center justify-between flex-wrap gap-2">
        <div>
          <span class="font-medium">{{ br.name }}</span>
          <MutedText size="sm" class="ml-2">{{ formatDate(br.startDate) }} – {{ formatDate(br.endDate) }}</MutedText>
        </div>
        <div class="flex items-center gap-2">
          <template v-if="editsBreaks">
            <EditButton @click="emit('edit', br)"/>
            <DeleteButton @click="emit('delete', br)"/>
          </template>
        </div>
      </NeutralContainer>
    </div>

    <CalendarFileModal v-model="showCalendarFile" :breaks="breaks" @imported="emit('changed')"/>
  </NeutralContainer>
</template>
