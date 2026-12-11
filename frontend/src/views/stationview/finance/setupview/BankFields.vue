/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import IbanInput from '@/components/finance/IbanInput.vue'

/** The IBAN, BIC and bank of a bank account. The IBAN is grouped as it is typed out and checked by the server when it is saved. */
const iban = defineModel<string>('iban', {required: true})
const bic = defineModel<string>('bic', {required: true})
const bankName = defineModel<string>('bankName', {required: true})

const {t} = useI18n()
</script>

<template>
  <div class="space-y-4">
    <LabelledField :label="t('finance.account.iban')" hint>
      <IbanInput v-model="iban" test-id="finance-account-iban"/>
    </LabelledField>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.account.bic')" hint>
        <TextInput v-model="bic" class="font-mono" maxlength="14" autocomplete="off" data-testid="finance-account-bic"/>
      </LabelledField>
      <LabelledField :label="t('finance.account.bankName')" hint>
        <TextInput v-model="bankName" data-testid="finance-account-bank"/>
      </LabelledField>
    </div>
  </div>
</template>
