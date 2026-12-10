/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, provide, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import DividedList from '@/components/container/DividedList.vue'
import {fromCompletion, type MemberOption} from '@/components/input/select/memberOption'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {memberLoanLines, memberLoanSource} from '@/components/lending/memberLoanSource'
import * as stationMembers from '@/api/stationMembers'
import {lendToMember} from '@/api/lendingOwn'
import type {LendingRequestResponse, ProductSummary} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {CATALOG_SOURCE} from '@/composables/useCatalogSource'
import {useSession} from '@/composables/useSession'
import CartLineRow from '../lendingcartview/CartLineRow.vue'
import MemberLoanFields from './MemberLoanFields.vue'
import MemberLoanGear from './MemberLoanGear.vue'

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
const source = memberLoanSource(sessionInfo.value?.stationId ?? '')
provide(CATALOG_SOURCE, computed(() => source))
const cart = useCatalogCart(source)

const member = ref(props.memberId != null ? String(props.memberId) : '')
const product = ref(props.inventoryId != null ? String(props.inventoryId) : '')
const dateFrom = ref('')
const dateTo = ref('')
const occasion = ref('')
const members = ref<MemberOption[]>([])
const products = ref<ProductSummary[]>([])

const window = computed(() => dateFrom.value ? {from: dateFrom.value, to: dateTo.value || dateFrom.value} : {})

const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
  const [completions, list] = await Promise.all([
    members.value.length > 0 ? null : stationMembers.listCompletions(),
    source.listProducts(window.value),
    cart.load(),
  ])
  if (!isCurrent()) return
  if (completions) members.value = completions.map(fromCompletion)
  products.value = list.products
})

watch(window, () => { void reload() })

const ready = computed(() => !!member.value && !!dateFrom.value && cart.lines.value.length > 0)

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
          <section class="space-y-2">
            <SubHeader>{{ t('lendToMember.lines') }}</SubHeader>
            <MutedText v-if="cart.lines.value.length === 0" tag="p">{{ t('lendToMember.noLines') }}</MutedText>
            <DividedList v-else data-testid="lend-to-member-lines">
              <CartLineRow v-for="line in cart.lines.value" :key="line.id" :line="line"
                           @quantity="cart.setQuantity(line.id, $event)" @remove="cart.remove(line.id)"/>
            </DividedList>
          </section>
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
