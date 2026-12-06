/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import {FinanceReceiptBlocker} from '@/api/generated/schema'

/**
 * Why no donation receipt can be drawn for one holder and year. A missing address shows the profile fields to
 * fill and links to the own profile. A receipt setup the station has not finished, an exemption notice more than
 * five years old, and a holder that no longer confirms donations each get one short line. Everything confirmed shows nothing here, because the year's badge
 * already shows it.
 */
const props = defineProps<{
  blocker: FinanceReceiptBlocker
  /** The names of the profile fields the donor's address is read from and that are empty. */
  missingFields: readonly string[]
}>()

const {t} = useI18n()

const SETUP_BLOCKERS: readonly FinanceReceiptBlocker[] = [
  FinanceReceiptBlocker.TEMPLATE_MISSING, FinanceReceiptBlocker.ADDRESS_FIELDS_NOT_SET, FinanceReceiptBlocker.VALUES_MISSING,
  FinanceReceiptBlocker.EXEMPTION_EXPIRED,
]

const notSetUp = computed(() => SETUP_BLOCKERS.includes(props.blocker))
</script>

<template>
  <p v-if="blocker === FinanceReceiptBlocker.ADDRESS_MISSING" class="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-warning"
     data-testid="finance-donation-address-missing">
    <AppIcon :icon="['fas', 'location-dot']" aria-hidden="true"/>
    <span>{{ t('finance.donations.addressMissing', {fields: missingFields.join(', ')}) }}</span>
    <AppLink href="/station/profile" :icon="['fas', 'user']" data-testid="finance-donation-to-profile">{{ t('finance.donations.toProfile') }}</AppLink>
  </p>
  <MutedText v-else-if="notSetUp" tag="p" size="sm" data-testid="finance-donation-not-set-up">{{ t('finance.donations.notSetUp') }}</MutedText>
  <MutedText v-else-if="blocker === FinanceReceiptBlocker.RECEIPTS_NOT_ALLOWED" tag="p" size="sm" data-testid="finance-donation-not-allowed">
    {{ t('finance.donations.notAllowed') }}
  </MutedText>
</template>
