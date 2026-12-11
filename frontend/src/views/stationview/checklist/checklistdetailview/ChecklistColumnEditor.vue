/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, watchEffect} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {checklists} from '@/api'
import type {ColumnResponse as ChecklistColumn, SourceOccurrenceResponse} from '@/api/generated/schema'
import ChecklistColumnFeeField from './ChecklistColumnFeeField.vue'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Adds a column to a checklist or changes one. On a checklist that follows an appointment, an existing column can
 * be tied to a payment request of that date, whose payments then tick it.
 */
const props = defineProps<{
  checklistId: number
  column?: ChecklistColumn
  /** The appointment date the checklist follows, whose payment requests a column can be tied to. */
  source?: SourceOccurrenceResponse | null
  totalColumns: number
}>()

const emit = defineEmits<{
  close: []
  changed: []
}>()

const {t} = useI18n()

const label = ref('')
const description = ref('')
const position = ref(0)
const checkedCount = ref(0)
const duesPlanId = ref<number | null>(null)

watchEffect(() => {
  if (props.column) {
    label.value = props.column.label
    description.value = props.column.description
    position.value = props.column.position
    duesPlanId.value = props.column.duesPlanId ?? null
  } else {
    label.value = ''
    description.value = ''
    position.value = props.totalColumns
  }
})

const {running: saving, failure: saveFailure, run: runSave} = useAsyncAction(
    async () => {
      const payload = {
        label: label.value.trim(),
        description: description.value.trim(),
        position: position.value,
      }
      if (props.column) {
        await checklists.updateColumn(props.checklistId, props.column.id, payload)
        if ((props.column.duesPlanId ?? null) !== duesPlanId.value || props.column.feeTieCleared) {
          await checklists.tieColumn(props.checklistId, props.column.id, duesPlanId.value)
        }
      } else {
        await checklists.addColumn(props.checklistId, payload)
      }
      emit('changed')
    },
)

function save() {
  if (!label.value.trim()) return
  return runSave()
}

/**
 * Asks before the column goes, showing how many ticks go with it. While shift is held the column goes
 * at once, and nobody is left waiting for a count to read.
 */
async function askDelete() {
  if (!props.column) return
  checkedCount.value = 0
  countFailure.value = null
  requestDelete(props.column.id)
  if (!showDeleteConfirm.value) return
  try {
    const detail = await checklists.getChecklist(props.checklistId)
    const cells = detail.cells.filter(c => c.columnId === props.column?.id && c.checked)
    checkedCount.value = cells.length
  } catch (e) {
    countFailure.value = {...describeFailure(e, t), message: t('checklist.checkedCountUnknown')}
  }
}

/**
 * Why the "this many ticks will be lost" count is missing.
 *
 * <p>It used to fall back to nought, which reads as a column nobody has ticked and makes deleting it
 * look harmless. Showing that the count could not be read lets the reader decide with what they actually
 * know.
 */
const countFailure = ref<Failure | null>(null)

const deleting = ref(false)
const deleteFailure = ref<Failure | null>(null)

const {show: showDeleteConfirm, requestDelete, confirm: applyDelete} = useConfirmDelete<number>({
  onDelete: async columnId => {
    deleting.value = true
    try {
      await checklists.deleteColumn(props.checklistId, columnId)
    } finally {
      deleting.value = false
    }
  },
  onSuccess: () => emit('changed'),
  failure: deleteFailure,
})
</script>

<template>
  <Modal :model-value="true" size="md" @update:model-value="emit('close')">
    <div class="space-y-3">
      <div class="font-semibold">{{ column ? t('checklist.editColumn') : t('checklist.addColumn') }}</div>
      <FailureAlert :failure="saveFailure ?? deleteFailure ?? countFailure"/>
      <div>
        <FieldLabel>{{ t('checklist.columnLabel') }}</FieldLabel>
        <TextInput v-model="label" :placeholder="t('checklist.columnLabelPlaceholder')"/>
      </div>
      <div>
        <FieldLabel>{{ t('checklist.columnDescription') }}</FieldLabel>
        <TextAreaInput v-model="description" :placeholder="t('checklist.columnDescriptionPlaceholder')" :rows="2"/>
      </div>
      <ChecklistColumnFeeField v-if="column && source" v-model="duesPlanId" :source="source" :cleared="column.feeTieCleared"/>
      <div>
        <FieldLabel>{{ t('checklist.columnPosition') }}</FieldLabel>
        <NumberInput
            v-model="position"
            :min="0"
            :max="column ? totalColumns - 1 : totalColumns"
        />
      </div>
      <div class="flex flex-col gap-2 pt-2 sm:flex-row sm:justify-between">
        <ButtonRow>
          <DeleteButton v-if="column" @click="askDelete">
            <font-awesome-icon :icon="['fas', 'trash']" class="mr-1"/>
            {{ t('checklist.deleteColumnTitle') }}
          </DeleteButton>
        </ButtonRow>
        <ButtonRow pair align="end" class="sm:ml-auto">
          <SecondaryButton @click="emit('close')">{{ t('checklist.cancel') }}</SecondaryButton>
          <PrimaryButton :disabled="saving || !label.trim()" @click="save">{{ t('checklist.save') }}</PrimaryButton>
        </ButtonRow>
      </div>
    </div>
  </Modal>

  <ConfirmDeleteModal
      v-if="column"
      v-model="showDeleteConfirm"
      :title="t('checklist.deleteColumnTitle')"
      :message="t('checklist.deleteColumnMessage', {name: column.label, count: checkedCount})"
      :confirm-label="t('checklist.deleteColumnTitle')"
      :busy="deleting"
      @confirm="applyDelete"
  />
</template>
