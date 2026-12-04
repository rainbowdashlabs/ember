/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {inventory} from '@/api'
import type {InventoryFieldDefinition, PieceBatchResult} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {describeFailure, type Failure} from '@/util/failure'
import EditItemCustomFields from '../edititemmodal/EditItemCustomFields.vue'
import {fieldValueOf} from '../itemMetadata'

/**
 * Sets one field value on every ticked piece, or empties it.
 *
 * <p>Only the fields every ticked piece has are offered, each with its own input. Values of the pieces'
 * other fields stay as they are, and an empty input empties the field where it may be empty.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  inventoryId: number
  itemIds: number[]
}>()

const emit = defineEmits<{
  done: [result: PieceBatchResult]
}>()

const {t} = useI18n()

const fields = ref<InventoryFieldDefinition[]>([])
const loading = ref(false)
const loadFailure = ref<Failure | null>(null)
const key = ref('')
const values = ref<Record<string, unknown>>({})

const chosen = computed(() => fields.value.find(field => field.key === key.value) ?? null)

watch(open, async isOpen => {
  if (!isOpen) return
  key.value = ''
  values.value = {}
  loadFailure.value = null
  loading.value = true
  try {
    fields.value = await inventory.commonFields(props.inventoryId, props.itemIds)
    key.value = fields.value[0]?.key ?? ''
  } catch (e) {
    fields.value = []
    loadFailure.value = describeFailure(e, t)
  } finally {
    loading.value = false
  }
})

const apply = useAsyncAction(async () => {
  const field = chosen.value
  if (!field) return
  const value = fieldValueOf(field.fieldType, values.value[field.key])
  const result = await inventory.setFieldBatch(props.inventoryId, props.itemIds, field.key, value)
  open.value = false
  emit('done', result)
})
</script>

<template>
  <Modal v-model="open" size="sm">
    <div class="space-y-3" data-testid="batch-field-modal">
      <SubHeader>{{ t('inventory.batch.setFieldTitle', {count: itemIds.length}) }}</SubHeader>
      <Spinner v-if="loading" size="sm"/>
      <FailureAlert :failure="loadFailure"/>
      <MutedText v-if="!loading && !loadFailure && fields.length === 0" size="sm" tag="p" data-testid="batch-field-none">
        {{ t('inventory.batch.setFieldNone') }}
      </MutedText>
      <template v-if="fields.length > 0">
        <div class="space-y-1">
          <FieldLabel>{{ t('inventory.batch.setFieldWhich') }}</FieldLabel>
          <SelectInput v-model="key" data-testid="batch-field-select">
            <option v-for="field in fields" :key="field.key" :value="field.key">{{ field.label }}</option>
          </SelectInput>
        </div>
        <EditItemCustomFields v-if="chosen" v-model="values" :defs="[chosen]"/>
        <MutedText size="sm" tag="p">{{ t('inventory.batch.setFieldHint') }}</MutedText>
      </template>
      <FailureAlert :failure="apply.failure.value"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <SaveButton :action="apply.runOrReject" :disabled="!chosen" data-testid="batch-field-apply"/>
      </ButtonRow>
    </div>
  </Modal>
</template>
