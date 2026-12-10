/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import type {LendingRequestResponse} from '@/api/generated/schema'
import LendToMemberDialog from './LendToMemberDialog.vue'
import {useLendsToMembers} from './useLendsToMembers'

/**
 * Opens the dialog that lends the station's own gear to a member, for a lending manager of a station that lends.
 * Where it stands at a member or a product, the dialog starts from them.
 */
const props = defineProps<{
  memberId?: number
  inventoryId?: number
}>()

const emit = defineEmits<{
  lent: [loan: LendingRequestResponse]
}>()

const {t} = useI18n()
const shown = useLendsToMembers()
const open = ref(false)
</script>

<template>
  <template v-if="shown">
    <SecondaryButton :icon="['fas', 'handshake']" data-testid="lend-to-member-open" @click="open = true">
      {{ t('lendToMember.open') }}
    </SecondaryButton>
    <LendToMemberDialog v-if="open" v-model="open" :member-id="props.memberId" :inventory-id="props.inventoryId" @lent="emit('lent', $event)"/>
  </template>
</template>
