/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'

/** The rental terms every guest agrees to, and where the privacy notice they also agree to is found. */
const termsText = defineModel<string>('termsText', {required: true})
const privacyLink = defineModel<string>('privacyLink', {required: true})

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SubHeader>{{ t('lendingRental.termsTitle') }}</SubHeader>
    <LabelledField :label="t('lendingRental.terms')" :help="t('lendingRental.termsHelp')">
      <TextAreaInput v-model="termsText" :rows="8" data-testid="rental-terms"/>
    </LabelledField>
    <LabelledField :label="t('lendingRental.privacyLink')" :help="t('lendingRental.privacyLinkHelp')" hint>
      <TextInput v-model="privacyLink" :placeholder="t('lendingRental.privacyLinkPlaceholder')" data-testid="rental-privacy"/>
    </LabelledField>
  </NeutralContainer>
</template>
