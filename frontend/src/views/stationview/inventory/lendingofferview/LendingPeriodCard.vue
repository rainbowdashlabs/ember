/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DecimalInput from '@/components/input/number/DecimalInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import * as termsApi from '@/api/lendingTerms'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {centsOf} from '@/util/price'

/**
 * The longest a loan of the station lasts, for members, guests and partner stations alike, where an offer sets no
 * period of its own, and the most deposit one loan to a member asks. The deposit of a guest's request is capped in the
 * rental settings.
 */
const {t} = useI18n()
const fieldId = useId()
const capId = useId()
const stored = ref<number | null>(null)
const days = ref<number | undefined>(undefined)
const storedCap = ref<number | null>(null)
const cap = ref<number | undefined>(undefined)

function eurosOf(cents: number | null): number | undefined {
  return cents == null ? undefined : cents / 100
}

const changed = computed(() => days.value !== stored.value || centsOf(cap.value) !== storedCap.value)

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await termsApi.getLendingSettings()
  if (!isCurrent()) return
  stored.value = read.longestDays
  days.value = read.longestDays
  storedCap.value = read.memberDepositCapCents ?? null
  cap.value = eurosOf(read.memberDepositCapCents ?? null)
})

const {run: save, running: saving, failure: saveFailure} = useAsyncAction(async () => {
  const saved = await termsApi.saveLendingSettings({longestDays: days.value ?? null, memberDepositCapCents: centsOf(cap.value)})
  stored.value = saved.longestDays
  days.value = saved.longestDays
  storedCap.value = saved.memberDepositCapCents ?? null
  cap.value = eurosOf(saved.memberDepositCapCents ?? null)
})
</script>

<template>
  <NeutralContainer class="space-y-2" data-testid="lending-period">
    <AsyncSection :loading="loading && stored === null" :failure="failure">
      <div class="flex flex-wrap items-end gap-3">
        <div class="space-y-1">
          <FieldLabel :for="fieldId">{{ t('lendingOffer.period.label') }}</FieldLabel>
          <NumberInput :id="fieldId" v-model="days" class="w-32" :disabled="saving" data-testid="lending-period-days"/>
        </div>
        <div class="space-y-1">
          <FieldLabel :for="capId">{{ t('lendingOffer.period.depositCap') }}</FieldLabel>
          <DecimalInput :id="capId" v-model="cap" class="w-40" :placeholder="t('lendingOffer.period.depositCapPlaceholder')" :disabled="saving"
                        data-testid="lending-member-deposit-cap"/>
        </div>
        <PrimaryButton :disabled="saving || days == null || !changed" data-testid="lending-period-save" @click="save()">
          {{ t('lendingOffer.terms.save') }}
        </PrimaryButton>
      </div>
      <MutedText tag="p">{{ t('lendingOffer.period.hint') }}</MutedText>
      <MutedText tag="p">{{ t('lendingOffer.period.depositCapHint') }}</MutedText>
      <FailureAlert :failure="saveFailure"/>
    </AsyncSection>
  </NeutralContainer>
</template>
