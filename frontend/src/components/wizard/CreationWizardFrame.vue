/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup generic="A extends object">
import {computed, nextTick, useTemplateRef, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import StepProgressBar from '@/components/display/StepProgressBar.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import WizardFooter from './WizardFooter.vue'
import type {Wizard} from './useWizard'
import type {Failure} from '@/util/failure'
import {formatDateTime} from '@/util/format'

/**
 * The frame every creation wizard is drawn in: the step bar, where the reader stands ("Schritt 2 von 5"),
 * the step's heading and what it asks, the step itself and the way on or back.
 *
 * <p>Each step is drawn by the slot named after its id. The heading takes the focus when the step changes,
 * so a keyboard or screen reader user starts reading at the top of the new step instead of on a button
 * that is gone. While the thing is being created the reader stays on the summary: going back and the step
 * bar wait with the finishing button. A draft found in this browser is offered before the first step, and the steps appear once
 * it is resumed or dropped.
 */
const props = defineProps<{
  wizard: Wizard<A>
  /** Whether the thing is being created, which holds the finishing button back. */
  busy?: boolean
  failure?: Failure | null
  /** What finishing does; "Erstellen" where none is given. */
  finishLabel?: string
}>()

const emit = defineEmits<{
  cancel: []
  finish: []
}>()

const {t} = useI18n()
const heading = useTemplateRef<InstanceType<typeof SubHeader>>('heading')

const barSteps = computed(() => props.wizard.steps.value.map(step => ({
  label: props.wizard.labelOf(step),
  disabled: props.busy || !props.wizard.visited(step.id),
})))
const barIndex = computed({
  get: () => props.wizard.position.value - 1,
  set: index => {
    const step = props.wizard.steps.value[index]
    if (step && !props.busy) props.wizard.goTo(step.id)
  },
})
const step = computed(() => props.wizard.current.value)
const explanation = computed(() => props.wizard.explanationOf(step.value))
const draftDate = computed(() => {
  const draft = props.wizard.pendingDraft.value
  return draft ? formatDateTime(new Date(draft.savedAt).toISOString()) : ''
})

watch(() => step.value.id, async () => {
  await nextTick()
  const element: HTMLElement | undefined = heading.value?.$el
  element?.focus()
})
</script>

<template>
  <section class="space-y-4" data-testid="creation-wizard">
    <Alert v-if="wizard.pendingDraft.value" variant="info" data-testid="wizard-draft">
      <div class="space-y-3">
        <p class="font-medium">{{ t('wizard.draft.title') }}</p>
        <p>{{ t('wizard.draft.text', {date: draftDate}) }}</p>
        <ButtonRow>
          <PrimaryButton data-testid="wizard-draft-resume" @click="wizard.resumeDraft()">{{ t('wizard.draft.resume') }}</PrimaryButton>
          <SecondaryButton data-testid="wizard-draft-restart" @click="wizard.dropDraft()">{{ t('wizard.draft.restart') }}</SecondaryButton>
        </ButtonRow>
      </div>
    </Alert>
    <template v-else>
      <nav :aria-label="t('wizard.steps')">
        <StepProgressBar v-model:current-step="barIndex" :steps="barSteps"/>
      </nav>
      <div class="space-y-1">
        <MutedText tag="p" size="sm" data-testid="wizard-progress">
          {{ t('wizard.progress', {position: wizard.position.value, total: wizard.total.value}) }}
        </MutedText>
        <SubHeader ref="heading" tabindex="-1" class="focus:outline-none" data-testid="wizard-step-title">
          {{ wizard.titleOf(step) }}
        </SubHeader>
        <MutedText v-if="explanation" tag="p" size="sm">{{ explanation }}</MutedText>
        <MutedText v-if="step.optional" tag="p" size="sm" data-testid="wizard-optional">{{ t('wizard.optional') }}</MutedText>
      </div>
      <div :data-testid="`wizard-step-${step.id}`">
        <slot :name="step.id" :answers="wizard.answers.value"/>
      </div>
      <FailureAlert :failure="failure"/>
      <WizardFooter
          :busy="busy ?? false"
          :can-go-on="wizard.canGoOn.value"
          :finish-disabled="!wizard.complete.value"
          :finish-label="finishLabel ?? t('wizard.create')"
          :last="wizard.isLast.value"
          :position="wizard.position.value"
          @back="wizard.back()"
          @cancel="emit('cancel')"
          @finish="emit('finish')"
          @next="wizard.next()"
      />
    </template>
  </section>
</template>
