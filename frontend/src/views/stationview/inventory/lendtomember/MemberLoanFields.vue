/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import type {MemberOption} from '@/components/input/select/memberOption'
import LoanDaysFields from './LoanDaysFields.vue'

/** Who a loan for a member is for, on which days, and what for. */
defineProps<{
  members: MemberOption[]
}>()

const member = defineModel<string>('member', {required: true})
const dateFrom = defineModel<string>('dateFrom', {required: true})
const dateTo = defineModel<string>('dateTo', {required: true})
const occasion = defineModel<string>('occasion', {required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-4">
    <LabelledField :label="t('lendToMember.member')">
      <MemberSelectInput v-model="member" :members="members" data-testid="lend-to-member-member"/>
    </LabelledField>
    <LoanDaysFields v-model:date-from="dateFrom" v-model:date-to="dateTo" v-model:occasion="occasion"/>
  </div>
</template>
