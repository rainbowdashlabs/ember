/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {EventFieldEntry} from '@/api/generated/schema'
import EventFieldRow from '../EventFieldRow.vue'
import EventFieldAddButtons from '../EventFieldAddButtons.vue'
import {isPlaceField, withFieldReplaced, withQuickField, type QuickField} from '../eventQuestions'

/**
 * Where an appointment takes place and where people meet: the place fields of its field list, with the
 * rows the list draws with their values, so a filled place offers its pin on the map the same way. The other fields stay in
 * the list and are left alone here.
 */
const fields = defineModel<EventFieldEntry[]>({required: true})

const {t} = useI18n()

/** The place fields with where they stand in the whole list. */
const places = computed(() => fields.value
    .map((field, index) => ({field, index}))
    .filter(entry => isPlaceField(entry.field)))

const existingNames = computed(() => new Set(fields.value.map(field => (field.name ?? '').toLowerCase())))

function addQuick(quick: QuickField) {
  fields.value = withQuickField(fields.value, quick)
}

function update(index: number, field: EventFieldEntry) {
  fields.value = withFieldReplaced(fields.value, index, field)
}

function remove(index: number) {
  fields.value = fields.value.filter((_, i) => i !== index)
}
</script>

<template>
  <div class="space-y-3" data-testid="event-place-fields">
    <MutedText v-if="places.length === 0" tag="p" size="sm">{{ t('eventWizard.noPlaces') }}</MutedText>
    <EventFieldRow
        v-for="place in places"
        :key="place.index"
        :model-value="place.field"
        show-value
        @remove="remove(place.index)"
        @update:model-value="update(place.index, $event)"
    />
    <div class="flex flex-wrap items-center gap-2">
      <EventFieldAddButtons :existing-names="existingNames" places-only @add-quick="addQuick"/>
    </div>
  </div>
</template>
