/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import LoanDaysFields from '../lendtomember/LoanDaysFields.vue'

/** Who a guest is that the station lends to, how to reach them, on which days and what for. */
const name = defineModel<string>('name', {required: true})
const mail = defineModel<string>('mail', {required: true})
const phone = defineModel<string>('phone', {required: true})
const dateFrom = defineModel<string>('dateFrom', {required: true})
const dateTo = defineModel<string>('dateTo', {required: true})
const occasion = defineModel<string>('occasion', {required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-4">
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
      <LabelledField :label="`${t('lendingGuest.name')} *`">
        <TextInput v-model="name" required aria-required="true" data-testid="lend-to-guest-name"/>
      </LabelledField>
      <LabelledField :label="`${t('lendingGuest.mail')} *`" :help="t('lendToGuest.mailHelp')">
        <TextInput v-model="mail" type="email" required aria-required="true" data-testid="lend-to-guest-mail"/>
      </LabelledField>
      <LabelledField :label="t('lendingGuest.phone')" hint>
        <TextInput v-model="phone" type="tel" data-testid="lend-to-guest-phone"/>
      </LabelledField>
    </div>
    <LoanDaysFields v-model:date-from="dateFrom" v-model:date-to="dateTo" v-model:occasion="occasion"/>
  </div>
</template>
