/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import DateInput from '@/components/input/datetime/DateInput.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import type {MemberOption} from '@/components/input/select/memberOption'
import FieldLabel from '@/components/typography/FieldLabel.vue'

/** Who a loan for a member is for, on which days, and what for. */
defineProps<{
  members: MemberOption[]
}>()

const member = defineModel<string>('member', {required: true})
const dateFrom = defineModel<string>('dateFrom', {required: true})
const dateTo = defineModel<string>('dateTo', {required: true})
const occasion = defineModel<string>('occasion', {required: true})

const {t} = useI18n()
const ids = {from: useId(), to: useId(), occasion: useId()}
</script>

<template>
  <div class="space-y-4">
    <LabelledField :label="t('lendToMember.member')">
      <MemberSelectInput v-model="member" :members="members" data-testid="lend-to-member-member"/>
    </LabelledField>
    <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
      <div class="space-y-1">
        <FieldLabel :for="ids.from">{{ t('lending.dateFrom') }}</FieldLabel>
        <DateInput :id="ids.from" v-model="dateFrom" data-testid="lend-to-member-from"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="ids.to">{{ t('lending.dateTo') }}</FieldLabel>
        <DateInput :id="ids.to" v-model="dateTo" :min="dateFrom || undefined" data-testid="lend-to-member-to"/>
      </div>
    </div>
    <div class="space-y-1">
      <FieldLabel :for="ids.occasion">{{ t('lendingCartPage.occasion') }}</FieldLabel>
      <TextInput :id="ids.occasion" v-model="occasion" :placeholder="t('lendingCartPage.occasionPlaceholder')" data-testid="lend-to-member-occasion"/>
    </div>
  </div>
</template>
