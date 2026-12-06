/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {MemberGroup} from '@/api/generated/schema'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {DuesRateDraft} from '@/components/finance/dues'

/** The lower amounts of a dues plan, one group and amount per row, added and removed in place. */
const rates = defineModel<DuesRateDraft[]>({required: true})

defineProps<{
  groups: readonly MemberGroup[]
}>()

const {t} = useI18n()

function setGroup(index: number, value: string | number | null | undefined) {
  const rate = rates.value.at(index)
  if (rate) rate.groupId = value === null || value === undefined || value === '' ? null : Number(value)
}
</script>

<template>
  <LabelledField help-as-hint :label="t('finance.dues.rates')" :help="t('finance.dues.ratesHelp')" hint>
    <div class="space-y-2">
      <div v-for="(rate, index) in rates" :key="index" class="flex items-center gap-2" :data-testid="`finance-dues-rate-${index}`">
        <SelectInput :model-value="rate.groupId" class="min-w-0 flex-1" @update:model-value="value => setGroup(index, value)">
          <option :value="null" disabled>{{ t('finance.dues.pickGroup') }}</option>
          <option v-for="group in groups" :key="group.id" :value="group.id">{{ group.name }}</option>
        </SelectInput>
        <TextInput v-model="rate.amount" inputmode="decimal" autocomplete="off" class="w-28"/>
        <IconButton :icon="['fas', 'trash']" :label="t('finance.dues.removeRate')" @click="rates.splice(index, 1)"/>
      </div>
      <SecondaryButton :icon="['fas', 'plus']" data-testid="finance-dues-rate-add" @click="rates.push({groupId: null, amount: ''})">
        {{ t('finance.dues.addRate') }}
      </SecondaryButton>
    </div>
  </LabelledField>
</template>
