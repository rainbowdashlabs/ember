/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {AttendanceTemplateField, EventFieldEntry} from '@/api/generated/schema'
import EventFieldRow from '../EventFieldRow.vue'
import EventFieldAddButtons from '../EventFieldAddButtons.vue'
import {isPlaceField, withAttendanceField, withFieldReplaced, withQuickField, type QuickField} from '../eventQuestions'

/**
 * Where an appointment takes place and where people meet: the place fields of its field list, with the
 * rows the list draws with their values, so a filled place offers its pin on the map the same way. The other fields stay in
 * the list and are left alone here.
 *
 * <p>Where an attendance sheet is chosen, its place fields are offered as they are on the sheet and tied to it, so
 * what is entered here fills the sheet in; a quick field of the same name is not offered beside them.
 */
const fields = defineModel<EventFieldEntry[]>({required: true})

const props = withDefaults(defineProps<{
  /** The fields of the chosen attendance sheet, none where no sheet is chosen. */
  attendanceFields?: AttendanceTemplateField[]
}>(), {attendanceFields: () => []})

/** The sheet's place fields not taken over yet. */
const sheetPlaces = computed(() => {
  const taken = new Set(fields.value.map(field => field.attendanceFieldId).filter(id => id != null))
  return props.attendanceFields.filter(field => isPlaceField(field) && !taken.has(field.id))
})

const sheetNames = computed(() => new Set(props.attendanceFields
    .filter(field => isPlaceField(field))
    .map(field => field.name.trim().toLowerCase())))

function takeSheetPlace(field: AttendanceTemplateField) {
  fields.value = withAttendanceField(fields.value, field)
}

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
      <SecondaryButton
          v-for="field in sheetPlaces"
          :key="field.id"
          :icon="['fas', 'clipboard-user']"
          :title="t('eventWizard.fromSheet')"
          class="!py-1 !px-2 !text-xs"
          :data-testid="`event-place-from-sheet-${field.id}`"
          @click="takeSheetPlace(field)"
      >
        + {{ field.name }}
      </SecondaryButton>
      <EventFieldAddButtons :existing-names="existingNames" :sheet-names="sheetNames" places-only @add-quick="addQuick"/>
    </div>
  </div>
</template>
