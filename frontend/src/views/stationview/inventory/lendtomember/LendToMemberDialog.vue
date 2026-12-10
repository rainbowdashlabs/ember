/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import {fromCompletion, type MemberOption} from '@/components/input/select/memberOption'
import SubHeader from '@/components/typography/SubHeader.vue'
import {memberLoanLines, memberLoanSource} from '@/components/lending/memberLoanSource'
import * as stationMembers from '@/api/stationMembers'
import {lendToMember} from '@/api/lendingOwn'
import type {LendingRequestResponse} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useSession} from '@/composables/useSession'
import LoanDraftLines from './LoanDraftLines.vue'
import MemberLoanFields from './MemberLoanFields.vue'
import MemberLoanGear from './MemberLoanGear.vue'
import {useLoanDraft} from './useLoanDraft'

/**
 * Lends the station's own gear to one of its members, approved at once: the member, the days and the occasion, and
 * the gear picked from what the station lends its members, collected in a list that lives only as long as the
 * dialog. The members' maximum per request does not hold here; the manager decides.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The member the loan is for, where the dialog opens from that member. */
  memberId?: number
  /** The product to start from, where the dialog opens from it. */
  inventoryId?: number
}>()

const emit = defineEmits<{
  lent: [loan: LendingRequestResponse]
}>()

const {t} = useI18n()
const {sessionInfo} = useSession()
const member = ref(props.memberId != null ? String(props.memberId) : '')
const members = ref<MemberOption[]>([])

async function loadMembers() {
  if (members.value.length > 0) return
  members.value = (await stationMembers.listCompletions()).map(fromCompletion)
}

const draft = useLoanDraft(memberLoanSource(sessionInfo.value?.stationId ?? ''), props.inventoryId, loadMembers)
const {cart, product, dateFrom, dateTo, occasion, products, window, loading, failure} = draft

const ready = computed(() => !!member.value && draft.hasDaysAndLines.value)

const {run: lend, running: lending, failure: lendFailure} = useAsyncAction(async () => {
  const loan = await lendToMember({
    memberId: Number(member.value),
    dateFrom: dateFrom.value,
    dateTo: dateTo.value || dateFrom.value,
    occasion: occasion.value,
    lines: memberLoanLines(cart.lines.value),
  })
  emit('lent', loan)
  open.value = false
})
</script>

<template>
  <Modal v-model="open" size="xl" mobile-full>
    <div class="space-y-4 overflow-y-auto" data-testid="lend-to-member">
      <SubHeader>{{ t('lendToMember.title') }}</SubHeader>
      <AsyncSection :loading="loading && members.length === 0" :failure="failure">
        <div class="space-y-4">
          <MemberLoanFields v-model:member="member" v-model:date-from="dateFrom" v-model:date-to="dateTo" v-model:occasion="occasion"
                            :members="members"/>
          <MemberLoanGear v-model="product" :products="products" :window="window"/>
          <LoanDraftLines :lines="cart.lines.value" @quantity="(lineId, quantity) => cart.setQuantity(lineId, quantity)"
                          @remove="lineId => cart.remove(lineId)"/>
        </div>
      </AsyncSection>
      <FailureAlert :failure="lendFailure"/>
      <ButtonRow align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'handshake']" :disabled="!ready || lending" data-testid="lend-to-member-submit" @click="lend()">
          {{ t('lendToMember.submit') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
