/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {MemberGroup, UserTag} from '@/api/generated/schema'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import {newDuesRateDraft, type DuesRateDraft} from '@/components/finance/dues'
import DuesRateRow from './DuesRateRow.vue'

/**
 * The different amounts of a plan or fee, one row for each group or tag, and the button that adds a row. A member
 * matching several rows pays the lowest of them.
 */
const rates = defineModel<DuesRateDraft[]>({required: true})
defineProps<{
  groups: readonly MemberGroup[]
  tags: readonly UserTag[]
}>()

const {t} = useI18n()
</script>

<template>
  <LabelledField help-as-hint :label="t('finance.dues.rates')" :help="t('finance.dues.ratesHelp')" hint>
    <div class="space-y-2">
      <DuesRateRow v-for="(rate, index) in rates" :key="rate.key" :rate="rate" :groups="groups" :tags="tags" :data-testid="`finance-dues-rate-${index}`"
                   @update:rate="changed => rates.splice(index, 1, changed)" @remove="rates.splice(index, 1)"/>
      <SecondaryButton :icon="['fas', 'plus']" data-testid="finance-dues-rate-add" @click="rates.push(newDuesRateDraft(rates))">
        {{ t('finance.dues.addRate') }}
      </SecondaryButton>
    </div>
  </LabelledField>
</template>
