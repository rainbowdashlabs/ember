/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import {useEventRoutes} from '@/composables/useEventRoutes'
import {useSession} from '@/composables/useSession'
import {StationPermission} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'

/**
 * What a reader can do to the station's appointments as a whole, above the lists of them. The categories are
 * offered only to whoever keeps them.
 */
const emit = defineEmits<{
  addEvent: []
}>()

const {t} = useI18n()
const router = useRouter()
const eventRoutes = useEventRoutes()
const {hasPermission} = useSession()
</script>

<template>
  <div class="flex items-center justify-between flex-wrap gap-2">
    <SectionHeader>{{ t('events.allEvents') }}</SectionHeader>
    <ButtonRow align="end">
      <SecondaryButton v-if="hasPermission(StationPermission.EVENT_MANAGE_CATEGORY)" :icon="['fas', 'folder-plus']"
                       @click="router.push({name: eventRoutes.categories})">
        {{ t('events.manageCategories') }}
      </SecondaryButton>
      <SecondaryButton :icon="['fas', 'calendar-plus']" @click="router.push({name: eventRoutes.batch})">
        {{ t('sidebar.eventBatch') }}
      </SecondaryButton>
      <SecondaryButton
          v-if="eventRoutes.eventGroupCreate"
          :icon="['fas', 'layer-group']"
          data-testid="event-group-create"
          @click="router.push({name: eventRoutes.eventGroupCreate})"
      >
        {{ t('eventGroups.create') }}
      </SecondaryButton>
      <SecondaryButton
          v-if="eventRoutes.eventGroupWizard"
          :icon="['fas', 'wand-magic-sparkles']"
          data-testid="event-group-wizard-open"
          @click="router.push({name: eventRoutes.eventGroupWizard})"
      >
        {{ t('eventGroupWizard.open') }}
      </SecondaryButton>
      <SecondaryButton
          :icon="['fas', 'wand-magic-sparkles']"
          data-onboarding="events.wizard"
          data-testid="event-wizard-open"
          @click="router.push({name: eventRoutes.createWizard})"
      >
        {{ t('eventWizard.open') }}
      </SecondaryButton>
      <PrimaryButton data-onboarding="events.create" :icon="['fas', 'plus']" @click="emit('addEvent')">
        {{ t('events.addEvent') }}
      </PrimaryButton>
    </ButtonRow>
  </div>
</template>
