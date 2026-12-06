/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {fundLabel} from '@/components/finance/accounts'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import IconButton from '@/components/button/IconButton.vue'
import {FinanceShareLevel, type FinanceAccount, type FinanceAccountShare, type FinanceFund, type FinanceSharePartner} from '@/api/generated/schema'
import {listAccountShares, listFundShares, listSharePartners, shareAccount, shareFund, unshareAccount, unshareFund} from '@/api/financeFederation'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Who an account, or one fund of an account, is shared with among the partner stations, and how far: to read it
 * or to keep its books. A partner a fund is shared with reaches that fund only. Only partners with the finances
 * switched on are offered. Sharing to keep the books takes the address book, the
 * members' names and their bank details along, which the dialog points out before anything is shared.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  account: FinanceAccount
  fund?: FinanceFund | null
}>(), {fund: null})

function sharesOfFund(fund: FinanceFund) {
  return {
    name: fundLabel(props.account.name, fund.name),
    list: () => listFundShares(fund.id),
    share: (partnerId: number, level: FinanceShareLevel) => shareFund(fund.id, partnerId, level),
    unshare: (partnerId: number) => unshareFund(fund.id, partnerId),
  }
}

const target = computed(() => props.fund === null
  ? {
      name: props.account.name,
      list: () => listAccountShares(props.account.id),
      share: (partnerId: number, level: FinanceShareLevel) => shareAccount(props.account.id, partnerId, level),
      unshare: (partnerId: number) => unshareAccount(props.account.id, partnerId),
    }
  : sharesOfFund(props.fund))

const {t} = useI18n()
const LEVELS = [FinanceShareLevel.VIEWER, FinanceShareLevel.MANAGER]
const shares = ref<FinanceAccountShare[]>([])
const partners = ref<FinanceSharePartner[]>([])
const partnerId = ref<number | null>(null)
const level = ref<FinanceShareLevel>(FinanceShareLevel.VIEWER)

const offered = computed(() => partners.value.filter(partner => !shares.value.some(share => share.partnerId === partner.partnerId)))
const partnerValue = computed({
  get: () => partnerId.value ?? '',
  set: (value: string | number | null | undefined) => { partnerId.value = value === '' || value === null || value === undefined ? null : Number(value) },
})
const levelValue = computed({
  get: () => level.value,
  set: (value: string | number | null | undefined) => { level.value = LEVELS.find(each => each === value) ?? FinanceShareLevel.VIEWER },
})

const loading = useAsyncAction(async () => {
  const [loadedShares, loadedPartners] = await Promise.all([target.value.list(), listSharePartners()])
  shares.value = loadedShares
  partners.value = loadedPartners
})

const sharing = useAsyncAction(async () => {
  if (partnerId.value === null) return
  shares.value = await target.value.share(partnerId.value, level.value)
  partnerId.value = null
  level.value = FinanceShareLevel.VIEWER
})

const changing = useAsyncAction(async (share: FinanceAccountShare, next: FinanceShareLevel | null) => {
  shares.value = next === null
    ? await target.value.unshare(share.partnerId)
    : await target.value.share(share.partnerId, next)
})

watch(open, isOpen => { if (isOpen) void loading.run() }, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4" data-testid="finance-account-shares">
      <SubHeader>{{ t('finance.federation.sharesTitle') }}: {{ target.name }}</SubHeader>
      <MutedText tag="p" size="sm">{{ fund === null ? t('finance.federation.sharesHint') : t('finance.federation.fundSharesHint') }}</MutedText>
      <FailureAlert :failure="loading.failure.value ?? sharing.failure.value ?? changing.failure.value"/>
      <MutedText v-if="shares.length === 0" tag="p" size="sm" data-testid="finance-account-shares-none">{{ t('finance.federation.noShares') }}</MutedText>
      <ul v-else class="divide-y divide-(--border)">
        <li v-for="share in shares" :key="share.partnerId" class="flex flex-wrap items-center justify-between gap-2 py-2"
            :data-testid="`finance-account-share-${share.partnerId}`">
          <span class="font-medium">{{ share.partnerName || share.partnerStationUid }}</span>
          <span class="flex items-center gap-2">
            <SelectInput :model-value="share.level" :disabled="changing.running.value" :data-testid="`finance-account-share-level-${share.partnerId}`"
                         @update:model-value="value => changing.run(share, LEVELS.find(each => each === value) ?? share.level)">
              <option v-for="option in LEVELS" :key="option" :value="option">{{ t(`finance.federation.levelName.${option}`) }}</option>
            </SelectInput>
            <IconButton :icon="['fas', 'link-slash']" :label="t('finance.federation.unshare')" :disabled="changing.running.value"
                        :data-testid="`finance-account-unshare-${share.partnerId}`" @click="changing.run(share, null)"/>
          </span>
        </li>
      </ul>
      <Alert v-if="partners.length === 0 && !loading.running.value" variant="info" data-testid="finance-account-shares-no-partners">
        {{ t('finance.federation.noPartners') }}
      </Alert>
      <div v-else-if="offered.length > 0" class="grid gap-3 sm:grid-cols-2">
        <LabelledField :label="t('finance.federation.partner')">
          <SelectInput v-model="partnerValue" data-testid="finance-account-share-partner">
            <option value="">{{ t('finance.federation.pickPartner') }}</option>
            <option v-for="partner in offered" :key="partner.partnerId" :value="partner.partnerId">{{ partner.name }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField :label="t('finance.federation.level')">
          <SelectInput v-model="levelValue" data-testid="finance-account-share-level">
            <option v-for="option in LEVELS" :key="option" :value="option">{{ t(`finance.federation.levelName.${option}`) }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <Alert v-if="level === FinanceShareLevel.MANAGER || shares.some(share => share.level === FinanceShareLevel.MANAGER)" variant="info"
             data-testid="finance-account-share-manager-notice">
        {{ t('finance.federation.managerNotice') }}
      </Alert>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.close') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'share-nodes']" :disabled="partnerId === null || sharing.running.value" data-testid="finance-account-share-submit"
                       @click="sharing.run">
          {{ t('finance.federation.share') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
