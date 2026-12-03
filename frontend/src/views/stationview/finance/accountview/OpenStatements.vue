/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import type {FinanceStatement} from '@/api/generated/schema'
import {listOpenStatements} from '@/api/finance'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDateTime} from '@/util/format'

/**
 * The statements of an account still waiting for review, each a link to its review. Shown only while there are
 * any; failing to load them leaves the account page as it is.
 */
const props = defineProps<{
  accountId: number
}>()

const {t} = useI18n()
const statements = ref<FinanceStatement[]>([])

useAsyncLoader(async () => {
  statements.value = await listOpenStatements(props.accountId).catch(() => [])
})
</script>

<template>
  <NeutralContainer v-if="statements.length > 0" class="space-y-2" data-testid="finance-account-open-statements">
    <SubHeader>{{ t('finance.statements.openOnAccount') }}</SubHeader>
    <ul class="space-y-1">
      <li v-for="statement in statements" :key="statement.id" class="flex flex-wrap items-center justify-between gap-2">
        <AppLink :href="`/station/finance/statements/${statement.id}`" :data-testid="`finance-open-statement-${statement.id}`">
          {{ statement.fileName || t('finance.statements.unnamed') }}
        </AppLink>
        <MutedText tag="span" size="sm">{{ formatDateTime(statement.createdAt) }}</MutedText>
      </li>
    </ul>
  </NeutralContainer>
</template>
