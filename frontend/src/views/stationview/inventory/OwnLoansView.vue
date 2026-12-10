/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {OWN_LENDING_ROUTES} from '@/composables/useInventoryRoutes'
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import {listOwnLoans} from '@/api/lendingOwn'
import type {OwnLoanView} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import OwnLoanRow from './ownloansview/OwnLoanRow.vue'

/** The member's own loans from the station and those of the people in their care, newest first. */
const {t} = useI18n()
const loans = ref<OwnLoanView[]>([])

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await listOwnLoans()
  if (isCurrent()) loans.value = read
})
</script>

<template>
  <ViewContent :title="t('pages.inventory-lending-own-loans.title')" :subtitle="t('pages.inventory-lending-own-loans.subtitle')">
    <ButtonRow align="end" class="mb-4">
      <SecondaryButton :icon="['fas', 'store']" :to="{name: OWN_LENDING_ROUTES.lendingOwn}" data-testid="own-loans-catalog">
        {{ t('lendingOwn.toCatalog') }}
      </SecondaryButton>
    </ButtonRow>
    <AsyncSection :loading="loading" :failure="failure" :empty="loans.length === 0" :empty-message="t('lendingOwn.loansEmpty')">
      <ul class="space-y-2" data-testid="own-loans">
        <li v-for="loan in loans" :key="loan.id">
          <OwnLoanRow :loan="loan"/>
        </li>
      </ul>
    </AsyncSection>
  </ViewContent>
</template>
