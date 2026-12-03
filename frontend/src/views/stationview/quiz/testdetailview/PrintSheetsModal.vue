/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {fromMember, type MemberLike} from '@/components/input/select/memberOption'
import {presentFile} from '@/util/documentFile'
import {describeFailure, type Failure} from '@/util/failure'
import {quiz} from '@/api'

/**
 * Prints paper sheets of a test: a number of blank sheets to hand out and assign later, or one sheet
 * with a name on it for each person chosen. Every sheet carries a code that leads to its entry page.
 * Once printed, `printed` is emitted, so the sheet list can read the new sheets.
 */
const props = defineProps<{
  testId: number
  members: MemberLike[]
}>()

const open = defineModel<boolean>({required: true})

const emit = defineEmits<{
  printed: []
}>()

const MAX_SHEETS = 100

const {t} = useI18n()
const mode = ref<'blank' | 'people'>('blank')
const count = ref(10)
const selected = ref<string[]>([])
const printing = ref(false)
const failure = ref<Failure | null>(null)

const options = computed(() => props.members.map(fromMember))
const canPrint = computed(() => mode.value === 'blank' ? count.value > 0 : selected.value.length > 0)

function reset() {
  mode.value = 'blank'
  count.value = 10
  selected.value = []
  failure.value = null
}

async function print() {
  printing.value = true
  failure.value = null
  try {
    const request = mode.value === 'blank'
        ? {count: count.value}
        : {memberIds: selected.value.map(Number)}
    await presentFile(await quiz.printPaperSheets(props.testId, request))
    emit('printed')
    open.value = false
    reset()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    printing.value = false
  }
}
</script>

<template>
  <Modal v-model="open" @update:model-value="v => { if (!v) reset() }">
    <SubHeader class="mb-3">{{ t('quiz.paper.printTitle') }}</SubHeader>
    <form class="space-y-4" data-testid="print-sheets" @submit.prevent="print">
      <MutedText>{{ t('quiz.paper.printHint') }}</MutedText>
      <ToggleSwitch v-model="mode" option-a="blank" option-b="people"
                    :label-a="t('quiz.paper.modeBlank')" :label-b="t('quiz.paper.modePeople')"/>
      <div v-if="mode === 'blank'" class="space-y-1">
        <FieldLabel for="print-sheets-count">{{ t('quiz.paper.count') }}</FieldLabel>
        <QuantityStepper id="print-sheets-count" v-model="count" :label="t('quiz.paper.count')" :min="1" :max="MAX_SHEETS"/>
        <MutedText>{{ t('quiz.paper.blankHint') }}</MutedText>
      </div>
      <div v-else class="space-y-1">
        <FieldLabel>{{ t('quiz.paper.people') }}</FieldLabel>
        <MemberSelectInput v-model:selected="selected" multiple :members="options"
                           :placeholder="t('quiz.tests.searchMember')"/>
      </div>
      <FailureAlert v-if="failure" :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton type="button" @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit" :icon="['fas', 'print']" :disabled="!canPrint || printing">
          {{ t('quiz.paper.print') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
