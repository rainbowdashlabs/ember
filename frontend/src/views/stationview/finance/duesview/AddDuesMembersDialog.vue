/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesPlan} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {addDuesMembers} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {emptyRestriction} from '@/components/input/restriction'
import {useAsyncAction} from '@/composables/useAsyncAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Adds members to a plan: everybody the choice takes in who owes nothing under the plan yet, at the plan's
 * amount or their group's lower one. Nobody chosen adds every current member still missing.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  plan: FinanceDuesPlan
  choices: AudienceChoices
  onAdded: () => Promise<void> | void
}>()

const {t} = useI18n()
const members = ref<RestrictionSelection>(emptyRestriction())

const {running, failure, run: add, clearError} = useAsyncAction(async () => {
  await addDuesMembers(props.plan.id, members.value)
  open.value = false
  await props.onAdded()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  members.value = emptyRestriction()
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.dues.addMembers') }}</SubHeader>
        <HintIcon :text="t('finance.dues.addMembersHint')"/>
      </div>
      <RestrictionPicker v-model="members" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.dues.everybody')" data-testid="finance-dues-add-members"/>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'user-plus']" :disabled="running" data-testid="finance-dues-add-members-submit" @click="add">
          {{ t('finance.dues.add') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
