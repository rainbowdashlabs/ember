/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import * as termsApi from '@/api/lendingTerms'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * The longest a loan of the station lasts, for members, guests and partner stations alike, where an offer sets no
 * period of its own.
 */
const {t} = useI18n()
const fieldId = useId()
const stored = ref<number | null>(null)
const days = ref<number | undefined>(undefined)

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await termsApi.getLendingSettings()
  if (!isCurrent()) return
  stored.value = read.longestDays
  days.value = read.longestDays
})

const {run: save, running: saving, failure: saveFailure} = useAsyncAction(async () => {
  const saved = await termsApi.saveLendingSettings({longestDays: days.value ?? null})
  stored.value = saved.longestDays
  days.value = saved.longestDays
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
        <PrimaryButton :disabled="saving || days == null || days === stored" data-testid="lending-period-save" @click="save()">
          {{ t('lendingOffer.terms.save') }}
        </PrimaryButton>
      </div>
      <MutedText tag="p">{{ t('lendingOffer.period.hint') }}</MutedText>
      <FailureAlert :failure="saveFailure"/>
    </AsyncSection>
  </NeutralContainer>
</template>
