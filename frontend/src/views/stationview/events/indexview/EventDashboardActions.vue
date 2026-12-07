/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import {useEventRoutes} from '@/composables/useEventRoutes'
import {useSession} from '@/composables/useSession'
import {StationPermission} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import CreateChoiceModal from '@/components/navigation/CreateChoiceModal.vue'
import type {CreateOption} from '@/components/navigation/createChoice'

/**
 * What a reader can do to the station's appointments as a whole, above the lists of them: the categories, and one
 * button that asks what to create (an appointment, an event group, many appointments at once) and, where a
 * wizard exists for it, whether to fill in the form or be walked through it. An event group is only offered where
 * the dashboard has them, which an association's has not. The categories are offered only to whoever keeps them.
 */
const emit = defineEmits<{
  addEvent: []
}>()

const {t} = useI18n()
const router = useRouter()
const eventRoutes = useEventRoutes()
const {hasPermission} = useSession()

const choosing = ref(false)

const options = computed<CreateOption[]>(() => {
  const list: CreateOption[] = [{
    key: 'event',
    icon: ['fas', 'calendar-plus'],
    label: t('events.createEvent'),
    description: t('events.createEventHint'),
    manual: () => emit('addEvent'),
    wizard: () => void router.push({name: eventRoutes.createWizard}),
    onboarding: 'events.create.event',
    wizardOnboarding: 'events.wizard',
  }]
  if (eventRoutes.eventGroupCreate) {
    const wizardRoute = eventRoutes.eventGroupWizard
    list.push({
      key: 'event-group',
      icon: ['fas', 'layer-group'],
      label: t('events.createEventGroup'),
      description: t('events.createEventGroupHint'),
      manual: () => void router.push({name: eventRoutes.eventGroupCreate}),
      wizard: wizardRoute ? () => void router.push({name: wizardRoute}) : undefined,
    })
  }
  list.push({
    key: 'batch',
    icon: ['fas', 'table-list'],
    label: t('events.createBatch'),
    description: t('events.createBatchHint'),
    manual: () => void router.push({name: eventRoutes.batch}),
  })
  return list
})
</script>

<template>
  <div class="flex items-center justify-between flex-wrap gap-2">
    <SectionHeader>{{ t('events.allEvents') }}</SectionHeader>
    <ButtonRow pair align="end">
      <SecondaryButton v-if="hasPermission(StationPermission.EVENT_MANAGE_CATEGORY)" :icon="['fas', 'folder-plus']"
                       @click="router.push({name: eventRoutes.categories})">
        {{ t('events.manageCategories') }}
      </SecondaryButton>
      <PrimaryButton data-onboarding="events.create" data-testid="events-create" :icon="['fas', 'plus']"
                     @click="choosing = true">
        {{ t('events.create') }}
      </PrimaryButton>
    </ButtonRow>
    <CreateChoiceModal v-model:open="choosing" :options="options"/>
  </div>
</template>
