/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {PracticalRequest, PracticalSettings, PracticalTemplate} from '@/api/generated/schema'
import LabelledField from '@/components/input/LabelledField.vue'
import BaseInput from '@/components/input/BaseInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {parseThreshold} from './practicalSettings'

/**
 * The protocol and the pass threshold of a test's practical part, as entered. The test starts its own run of the
 * protocol chosen. Saving hands the request up; whether it needs a question first is the card's to decide.
 */
const props = defineProps<{
  settings: PracticalSettings
  templates: PracticalTemplate[]
  busy: boolean
}>()

const emit = defineEmits<{
  save: [request: PracticalRequest]
}>()

const {t} = useI18n()
const runFieldId = useId()

const protocolId = ref<number | null>(props.settings.run?.protocolId ?? null)
const threshold = ref<string | number>(props.settings.passThreshold ?? '')

watch(() => props.settings, settings => {
  protocolId.value = settings.run?.protocolId ?? null
  threshold.value = settings.passThreshold ?? ''
})

const choice = computed({
  get: () => protocolId.value,
  set: (value: string | number | null | undefined) => {
    protocolId.value = typeof value === 'number' ? value : value ? Number(value) : null
  },
})
const parsed = computed(() => parseThreshold(threshold.value))

function save() {
  if (!parsed.value.valid) return
  emit('save', {protocolId: protocolId.value, passThreshold: parsed.value.value})
}
</script>

<template>
  <form class="space-y-3" data-testid="practical-settings-form" @submit.prevent="save">
    <div class="space-y-1">
      <label :for="runFieldId" class="text-sm font-medium">{{ t('quiz.practical.run') }}</label>
      <SelectInput :id="runFieldId" v-model="choice" data-testid="practical-template">
        <option :value="null">{{ t('quiz.practical.noRun') }}</option>
        <option v-for="template in templates" :key="template.id" :value="template.id">{{ template.name }}</option>
      </SelectInput>
    </div>
    <LabelledField :label="t('quiz.practical.threshold')" hint :help="t('quiz.practical.thresholdHelp')"
                   :error="parsed.valid ? undefined : t('quiz.practical.thresholdInvalid')">
      <BaseInput v-model="threshold" type="number" step="1" class="sm:w-32" min="0" max="100" :placeholder="t('quiz.practical.thresholdNone')"/>
    </LabelledField>
    <div class="flex justify-end">
      <PrimaryButton type="submit" :icon="['fas', 'check']" :disabled="busy || !parsed.valid">{{ t('common.save') }}</PrimaryButton>
    </div>
  </form>
</template>
