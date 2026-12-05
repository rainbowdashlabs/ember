/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import type {FinanceDocumentKind, FinanceTemplateChoice} from '@/api/generated/schema'
import {listFinanceTemplates} from '@/api/finance'

/**
 * Picks the template a finance document is drawn from, among the station's templates of its kind. The only one
 * is picked right away; without one, a hint shows that whoever sets up the finances makes one among the
 * document templates.
 */
const templateId = defineModel<number | null>({required: true})

const props = defineProps<{
  kind: FinanceDocumentKind
}>()

const {t} = useI18n()
const choices = ref<FinanceTemplateChoice[]>([])
const loaded = ref(false)

const value = computed({
  get: () => templateId.value,
  set: (picked: string | number | null | undefined) => {
    templateId.value = picked === null || picked === undefined || picked === '' ? null : Number(picked)
  },
})

watch(() => props.kind, async kind => {
  loaded.value = false
  choices.value = await listFinanceTemplates(kind).catch(() => [])
  loaded.value = true
  const [only] = choices.value
  if (only && choices.value.length === 1) templateId.value = only.id
}, {immediate: true})
</script>

<template>
  <LabelledField :label="t('finance.documents.template')"
                 :error="loaded && choices.length === 0 ? t('finance.documents.noTemplate') : undefined">
    <SelectInput v-model="value" :disabled="choices.length === 0" data-testid="finance-document-template">
      <option :value="null" disabled>{{ t('finance.documents.pickTemplate') }}</option>
      <option v-for="choice in choices" :key="choice.id" :value="choice.id">{{ choice.name }}</option>
    </SelectInput>
  </LabelledField>
</template>
