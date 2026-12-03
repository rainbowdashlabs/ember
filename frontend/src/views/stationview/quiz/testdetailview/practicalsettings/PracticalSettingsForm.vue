/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {PracticalRequest, PracticalRun, PracticalSettings} from '@/api/generated/schema'
import LabelledField from '@/components/input/LabelledField.vue'
import BaseInput from '@/components/input/BaseInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import PracticalRunSelect from './PracticalRunSelect.vue'
import {parseThreshold, runChoices} from './practicalSettings'

/**
 * The run and the pass threshold of a test's practical part, as entered. Saving hands the request up;
 * whether it needs a question first is the card's to decide.
 */
const props = defineProps<{
  settings: PracticalSettings
  runs: PracticalRun[]
  busy: boolean
}>()

const emit = defineEmits<{
  save: [request: PracticalRequest]
}>()

const {t} = useI18n()
const runFieldId = useId()

const runId = ref<number | null>(props.settings.runId)
const threshold = ref<string | number>(props.settings.passThreshold ?? '')

watch(() => props.settings, settings => {
  runId.value = settings.runId
  threshold.value = settings.passThreshold ?? ''
})

const choices = computed(() => runChoices(props.runs, props.settings.run))
const parsed = computed(() => parseThreshold(threshold.value))

function save() {
  if (!parsed.value.valid) return
  emit('save', {runId: runId.value, passThreshold: parsed.value.value})
}
</script>

<template>
  <form class="space-y-3" data-testid="practical-settings-form" @submit.prevent="save">
    <div class="space-y-1">
      <label :for="runFieldId" class="text-sm font-medium">{{ t('quiz.practical.run') }}</label>
      <PracticalRunSelect :id="runFieldId" v-model="runId" :runs="choices"/>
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
