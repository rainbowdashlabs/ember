/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {emptyRestriction} from '@/components/input/restriction'
import {protocol} from '@/api'
import type {RestrictionSelection} from '@/api/types'
import {describeFailure, type Failure} from '@/util/failure'
import RunAudienceFields from '../runaudience/RunAudienceFields.vue'
import {namesAnybody, runAudienceOf} from '../runaudience/runAudience'

/**
 * Adds members to an open run, chosen the same way as when the run was started.
 *
 * <p>`onAdded` is a prop rather than an event, because the page reloads the run after the dialog has
 * closed and an event raised by a closed dialog would be dropped.
 */
const show = defineModel<boolean>({required: true})

const props = defineProps<{
  runId: number
  onAdded: () => void
}>()

const {t} = useI18n()
const selection = ref<RestrictionSelection>(emptyRestriction())
const saving = ref(false)
const failure = ref<Failure | null>(null)

watch(show, open => {
  if (!open) return
  selection.value = emptyRestriction()
  failure.value = null
})

async function add() {
  saving.value = true
  failure.value = null
  try {
    await protocol.addRunMembers(props.runId, runAudienceOf(selection.value))
    show.value = false
    props.onAdded()
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Modal v-model="show">
    <SubHeader class="mb-3">{{ t('protocol.addMembers') }}</SubHeader>
    <form class="space-y-3" @submit.prevent="add">
      <MutedText tag="p" size="sm">{{ t('protocol.addMembersHint') }}</MutedText>
      <RunAudienceFields v-model="selection"/>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton type="button" @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit" :disabled="saving || !namesAnybody(selection)">{{ t('protocol.addMembers') }}</PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
