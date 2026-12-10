/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import {federationGroups} from '@/api'
import type {FederationGroupJoinOutcome} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Enters a group code or an invite code. An invite code makes the station a member at once; a group code asks the
 * group's managers, with the message written here.
 */
const open = defineModel<boolean>({required: true})

const emit = defineEmits<{
  done: [outcome: FederationGroupJoinOutcome]
}>()

const {t} = useI18n()

const code = ref('')
const message = ref('')
const busy = ref(false)
const failure = ref<Failure | null>(null)

watch(open, value => {
  if (!value) return
  code.value = ''
  message.value = ''
  failure.value = null
})

async function join() {
  busy.value = true
  failure.value = null
  try {
    const outcome = await federationGroups.join(code.value.trim(), message.value)
    open.value = false
    emit('done', outcome)
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <Modal v-model="open">
    <form class="space-y-4" @submit.prevent="join">
      <SubHeader>{{ t('federationGroups.join') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('federationGroups.joinHint') }}</MutedText>
      <LabelledField :label="t('federationGroups.code')">
        <TextInput v-model="code" class="font-mono text-sm" data-testid="group-code"/>
      </LabelledField>
      <LabelledField :label="t('federationGroups.message')" :help="t('federationGroups.messageHint')" hint>
        <TextAreaInput v-model="message" :rows="3" :maxlength="1000"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit" :disabled="busy || !code.trim()" data-testid="group-join-submit">
          {{ t('federationGroups.join') }}
        </PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
