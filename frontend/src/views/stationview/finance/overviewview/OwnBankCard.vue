/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import type {MemberBankDetails} from '@/api/generated/schema'
import {getOwnBank, removeOwnBank, saveOwnBank} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import BankDetailsForm from '@/components/finance/BankDetailsForm.vue'
import {bankDraft, bankRequest, type BankDraft} from '@/components/finance/bankDetails'
import OwnBankDetails from './OwnBankDetails.vue'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * The reader's bank details for being paid back: shown once stored, with buttons to change and to
 * remove them, or a form while there are none. Only the people who keep the books of an account at
 * this station see them, and only to pay the reader, which the card points out.
 */
const props = defineProps<{
  /** The reader's name, which a new form takes as the account holder. */
  name: string
  /** The station's time zone, which the day of the last change is shown in; the reader's own where left out. */
  timezone?: string | null
}>()

const {t} = useI18n()
const stored = ref<MemberBankDetails | null>(null)
const editing = ref(false)
const draft = ref<BankDraft>(bankDraft(null, props.name))

const {loading, failure: loadFailure, reload} = useAsyncLoader(async () => {
  stored.value = await getOwnBank()
  editing.value = stored.value === null
  draft.value = bankDraft(stored.value, props.name)
})

function edit() {
  draft.value = bankDraft(stored.value, props.name)
  editing.value = true
}

const {running: saving, failure, run: save} = useAsyncAction(async () => {
  stored.value = await saveOwnBank(bankRequest(draft.value))
  editing.value = false
})

const {show: removeOpen, requestDelete, confirm: confirmRemove, failure: removeFailure} = useConfirmDelete<MemberBankDetails>({
  onDelete: () => removeOwnBank(),
  onSuccess: () => reload(),
})
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="finance-own-bank">
    <div class="flex items-center gap-1">
      <SubHeader>{{ t('finance.ownBank.title') }}</SubHeader>
      <HintIcon :text="t('finance.ownBank.hint')"/>
    </div>
    <AsyncSection :loading="loading" :failure="loadFailure" spinner-size="md">
      <div v-if="stored && !editing" class="space-y-3">
        <OwnBankDetails :details="stored" :timezone="timezone"/>
        <FailureAlert :failure="removeFailure"/>
        <ButtonRow>
          <SecondaryButton :icon="['fas', 'pen']" data-testid="finance-own-bank-edit" @click="edit">{{ t('common.edit') }}</SecondaryButton>
          <SecondaryButton :icon="['fas', 'trash']" data-testid="finance-own-bank-remove" @click="requestDelete(stored)">{{ t('finance.ownBank.remove') }}</SecondaryButton>
        </ButtonRow>
      </div>
      <BankDetailsForm v-else v-model="draft" :saving="saving" :failure="failure" :cancellable="stored !== null"
                       test-id="finance-own-bank" @save="save" @cancel="editing = false"/>
    </AsyncSection>
    <ConfirmDeleteModal v-model="removeOpen" :message="t('finance.ownBank.removeConfirm')" confirm-test-id="finance-own-bank-remove-confirm"
                        @confirm="confirmRemove"/>
  </NeutralContainer>
</template>
