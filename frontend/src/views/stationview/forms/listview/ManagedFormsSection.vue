/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import EmptyState from '@/components/feedback/EmptyState.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ManagedFormTile from './ManagedFormTile.vue'
import type { RouteLocationRaw } from 'vue-router'
import type { Form } from '@/api/generated/schema'
import { byDate, byValue, useSortable } from '@/composables/useSortable'

const props = defineProps<{
  forms: Form[]
  canCreatePolls: boolean
  titleKey?: string
  /** Names whether a form is taking answers, which is not the same as its stored status. */
  statusLabel: (state: string) => string
  /**
   * Where a tile leads, which only the screen owning the routes can decide. Nothing where the tiles
   * are shown rather than offered, and then they are not links.
   */
  formPage: (form: Form) => RouteLocationRaw | null
}>()

type FormSortKey = 'activity' | 'created' | 'title'

const {sortKey, direction, sorted: sortedForms} = useSortable<Form, FormSortKey>({
  items: () => props.forms,
  initialKey: 'activity',
  initialDirection: 'desc',
  comparators: {
    activity: byDate(form => form.lastActivityAt ?? form.updatedAt),
    created: byDate(form => form.createdAt),
    title: byValue(form => form.title),
  },
})

const emit = defineEmits<{
  create: []
  createWithWizard: []
  publish: [form: Form]
  close: [form: Form]
  edit: [form: Form]
  analytics: [form: Form]
  share: [form: Form]
  clear: [form: Form]
  duplicate: [form: Form]
  delete: [form: Form]
}>()

const { t } = useI18n()
</script>

<template>
  <div class="space-y-4">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <SubHeader>{{ t(titleKey ?? 'forms.title') }}</SubHeader>
      <ButtonRow v-if="canCreatePolls" align="end">
        <SecondaryButton :icon="['fas', 'wand-magic-sparkles']" data-testid="form-wizard-open" @click="emit('createWithWizard')">
          {{ t('formWizard.open') }}
        </SecondaryButton>
        <PrimaryButton :icon="['fas', 'plus']" @click="emit('create')">
          {{ t('forms.create') }}
        </PrimaryButton>
      </ButtonRow>
    </div>

    <div v-if="forms.length > 0" class="flex flex-wrap items-end gap-3">
      <div>
        <FieldLabel>{{ t('forms.sortBy') }}</FieldLabel>
        <SelectInput v-model="sortKey">
          <option value="activity">{{ t('forms.sortActivity') }}</option>
          <option value="created">{{ t('forms.sortCreated') }}</option>
          <option value="title">{{ t('forms.sortTitle') }}</option>
        </SelectInput>
      </div>
      <div>
        <FieldLabel>{{ t('forms.sortOrder') }}</FieldLabel>
        <SelectInput v-model="direction">
          <option value="desc">{{ t('forms.sortDesc') }}</option>
          <option value="asc">{{ t('forms.sortAsc') }}</option>
        </SelectInput>
      </div>
    </div>

    <EmptyState v-if="forms.length === 0" compact>{{ t('forms.noForms') }}</EmptyState>

    <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
      <ManagedFormTile
        v-for="form in sortedForms"
        :key="form.id"
        :form="form"
        :can-create-polls="canCreatePolls"
        :status-label="statusLabel"
        :to="props.formPage(form)"
        @publish="emit('publish', $event)"
        @close="emit('close', $event)"
        @edit="emit('edit', $event)"
        @analytics="emit('analytics', $event)"
        @share="emit('share', $event)"
        @clear="emit('clear', $event)"
        @duplicate="emit('duplicate', $event)"
        @delete="emit('delete', $event)"
      />
    </div>
  </div>
</template>
