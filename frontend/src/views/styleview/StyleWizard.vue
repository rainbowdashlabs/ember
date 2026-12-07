/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import SectionHeader from '@/components/typography/SectionHeader.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import CreationWizardFrame from '@/components/wizard/CreationWizardFrame.vue'
import WizardSummary from '@/components/wizard/WizardSummary.vue'
import {useWizard} from '@/components/wizard/useWizard'

interface Answers {
  name: string
  note: string
}

const wizard = useWizard<Answers>({
  initial: () => ({name: '', note: ''}),
  steps: [
    {id: 'name', label: 'Name', title: 'What is it called?', explanation: 'The name appears wherever the thing is listed.', valid: a => a.name.trim() !== ''},
    {id: 'note', label: 'Note', optional: true},
    {id: 'summary', label: 'Summary'},
  ],
})
</script>

<template>
  <section class="space-y-4">
    <SectionHeader>Creation wizard</SectionHeader>
    <NeutralContainer>
      <CreationWizardFrame :wizard="wizard" @cancel="wizard.goTo('name')" @finish="wizard.goTo('name')">
        <template #name>
          <FieldLabel>Name</FieldLabel>
          <TextInput v-model="wizard.answers.value.name"/>
        </template>
        <template #note>
          <FieldLabel>Note</FieldLabel>
          <TextInput v-model="wizard.answers.value.note"/>
        </template>
        <template #summary>
          <WizardSummary
              :rows="[{stepId: 'name', label: 'Name', value: wizard.answers.value.name}, {stepId: 'note', label: 'Note', value: wizard.answers.value.note || null}]"
              @edit="wizard.goTo"
          />
        </template>
      </CreationWizardFrame>
    </NeutralContainer>
  </section>
</template>
