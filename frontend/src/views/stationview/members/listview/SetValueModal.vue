/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {MemberListConfig} from './useMemberListConfig'
import ProfileValueInput from './ProfileValueInput.vue'

/**
 * Writes one value into a field of every ticked member it is asked of. It only fills the list: nothing is stored
 * before the list is saved, and an empty box empties the answers.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  config: MemberListConfig
}>()

const {t} = useI18n()

const editing = props.config.editing
const fieldId = ref('')
const value = ref('')

const fields = computed(() => props.config.writableTabFields.value)
const field = computed(() => fields.value.find(candidate => String(candidate.id) === fieldId.value))
const reached = computed(() => field.value ? editing.tickedWriting(field.value).length : 0)

watch(open, (isOpen) => {
  if (!isOpen) return
  const reaching = fields.value.find(candidate => editing.tickedWriting(candidate).length > 0)
  fieldId.value = String((reaching ?? fields.value[0])?.id ?? '')
  value.value = ''
})
watch(fieldId, () => { value.value = '' })

/** Fills the ticked rows and brings the column into view, so what was filled in can be checked before it is saved. */
function apply() {
  if (field.value) {
    editing.setForTicked(field.value, value.value)
    props.config.table.setColumnsVisible([String(field.value.id)], true)
  }
  open.value = false
}
</script>

<template>
  <FormDialog
      v-model="open"
      :disabled="!field || reached === 0"
      :submit-label="t('membersList.edit.setSubmit')"
      :title="t('membersList.edit.setTitle')"
      size="sm"
      submit-testid="value-set-submit"
      @submit="apply"
  >
    <LabelledField :label="t('membersList.edit.setField')">
      <SelectInput v-model="fieldId" data-testid="value-set-field">
        <option v-for="candidate in fields" :key="candidate.id" :value="String(candidate.id)">{{ candidate.name }}</option>
      </SelectInput>
    </LabelledField>
    <LabelledField v-if="field" :label="field.name">
      <ProfileValueInput :key="field.id" v-model="value" :field="field" data-testid="value-set-value"/>
    </LabelledField>
    <MutedText data-testid="value-set-reach" size="sm" tag="p">
      {{ t('membersList.edit.setHint', {reached, ticked: editing.ticked.value.size}) }}
    </MutedText>
  </FormDialog>
</template>
