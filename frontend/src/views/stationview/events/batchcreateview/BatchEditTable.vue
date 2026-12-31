/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import BatchBreakRow from './BatchBreakRow.vue'
import BatchTableRow from './BatchTableRow.vue'
import RowSwapControls from './RowSwapControls.vue'
import EventFieldValueInput from '../eventshared/EventFieldValueInput.vue'
import {useAnswerMembers} from '../eventshared/useAnswerMembers'
import {FieldType, type BatchRow, type EventBreak, type EventFieldEntry} from '@/api/generated/schema'
import {breaksBetween, isInBreak} from '@/util/eventBreaks'
import {toIsoDate} from '@/util/format'

const {t} = useI18n()

const rows = defineModel<BatchRow[]>('rows', {required: true})

const props = defineProps<{
  fieldDefs: EventFieldEntry[]
  /** The breaks of the organisation, shown between the dates they fall among. */
  breaks: EventBreak[]
}>()

const days = computed(() => rows.value.map(row => toIsoDate(new Date(row.startTime))))
const breaksBefore = computed(() => breaksBetween(props.breaks, days.value))

/** The questions that have a name, which is what each row's answer is keyed by. */
const activeFields = computed(() => props.fieldDefs.flatMap(f => (f.name?.trim() ? [{...f, name: f.name}] : [])))

const {allMembers, groupMembers, tagMembers, loadMembers} = useAnswerMembers(activeFields)
onMounted(loadMembers)

/**
 * What was last set for all rows, by field name. The boxes above the table show it, so a list of
 * members grows with every pick instead of starting over.
 */
const columnValues = ref<Record<string, string>>({})

function removeRow(index: number) {
  const updated = [...rows.value]
  updated.splice(index, 1)
  rows.value = updated
}

function updateRow(index: number, row: BatchRow) {
  const updated = [...rows.value]
  updated[index] = row
  rows.value = updated
}

/** The row being dragged and the row it is held over, by their position in the list. */
const draggedRow = ref<number | null>(null)
const targetRow = ref<number | null>(null)

/** Trades the name and the answers of two rows, while both keep their date and times. */
function swapContent(from: number, to: number) {
  const source = rows.value[from]
  const target = rows.value[to]
  if (!source || !target || from === to) return
  const updated = [...rows.value]
  updated[from] = {...target, startTime: source.startTime, endTime: source.endTime}
  updated[to] = {...source, startTime: target.startTime, endTime: target.endTime}
  rows.value = updated
}

function onDragOver(event: DragEvent, index: number) {
  if (draggedRow.value === null) return
  event.preventDefault()
  targetRow.value = index
}

function onDrop(event: DragEvent, index: number) {
  if (draggedRow.value === null) return
  event.preventDefault()
  swapContent(draggedRow.value, index)
  endDrag()
}

function endDrag() {
  draggedRow.value = null
  targetRow.value = null
}

function setAllColumn(fieldName: string, value: string) {
  columnValues.value = {...columnValues.value, [fieldName]: value}
  rows.value = rows.value.map(row => ({
    ...row,
    fieldValues: {...(row.fieldValues ?? {}), [fieldName]: value},
  }))
}

function setAllName(value: string) {
  rows.value = rows.value.map(row => ({...row, name: value}))
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SubHeader>{{ t('batchCreate.stepTable') }}</SubHeader>

    <MutedText v-if="rows.length === 0" tag="div" size="sm">
      {{ t('batchCreate.noRows') }}
    </MutedText>

    <template v-else>
      <div class="flex gap-2 mb-2 items-end flex-wrap">
        <div class="space-y-1 min-w-32">
          <FieldLabel>{{ t('batchCreate.eventName') }} - {{ t('batchCreate.setAll') }}</FieldLabel>
          <TextInput model-value="" @update:model-value="setAllName($event ?? '')"/>
        </div>
        <div v-for="fd in activeFields" :key="'setall-' + fd.name" class="space-y-1 min-w-32">
          <FieldLabel>{{ fd.name }} - {{ t('batchCreate.setAll') }}</FieldLabel>
          <EventFieldValueInput
              :field-type="fd.fieldType ?? FieldType.TEXT"
              :config="fd.config"
              :all-members="allMembers"
              :group-members="groupMembers"
              :tag-members="tagMembers"
              :model-value="columnValues[fd.name] ?? ''"
              @update:model-value="setAllColumn(fd.name, $event)"
          />
        </div>
      </div>

      <div class="overflow-x-auto">
        <table class="w-full text-sm border-collapse">
          <thead>
          <tr class="border-b border-(--border)">
            <th class="p-2 text-left">{{ t('batchCreate.date') }}</th>
            <th class="p-2"/>
            <th class="p-2 text-left">{{ t('batchCreate.eventName') }}</th>
            <th v-for="fd in activeFields" :key="fd.name" class="p-2 text-left">{{ fd.name }}</th>
            <th class="p-2"/>
          </tr>
          </thead>
          <tbody>
          <template v-for="(row, index) in rows" :key="index">
            <BatchBreakRow
                v-for="entry in breaksBefore[index]"
                :key="`break-${entry.id}`"
                :event-break="entry"
                :columns="activeFields.length + 4"
            />
            <BatchTableRow
                :row="row"
                :fields="activeFields"
                :all-members="allMembers"
                :group-members="groupMembers"
                :tag-members="tagMembers"
                :class="{
                  'blocked-hatch': isInBreak(breaks, days[index]!),
                  'opacity-40': draggedRow === index,
                  'outline-2 -outline-offset-2 outline-primary': targetRow === index && draggedRow !== index,
                }"
                @dragover="onDragOver($event, index)"
                @drop="onDrop($event, index)"
                @update:row="updateRow(index, $event)"
                @remove="removeRow(index)"
            >
              <RowSwapControls
                  :first="index === 0"
                  :last="index === rows.length - 1"
                  @swap="swapContent(index, index + $event)"
                  @drag-start="draggedRow = index"
                  @drag-end="endDrag"
              />
            </BatchTableRow>
          </template>
          </tbody>
        </table>
      </div>
    </template>
  </NeutralContainer>
</template>
