/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
/**
 * The protocol version a partner presented, opening to one line per protocol part with the
 * partner's version next to this instance's, so a mismatch is visible at a glance. These are
 * protocol versions: the Ember release a protocol part first shipped in, not the release the
 * partner runs.
 */
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { FederationContract } from '@/api/generated/schema'
import Td from '@/components/table/Td.vue'
import Th from '@/components/table/Th.vue'
import MutedText from '@/components/typography/MutedText.vue'
import { capabilityLabels, protocolVersionRows, resolveFederationVersion } from '@/util/federationVersion'

const { t } = useI18n()

const props = defineProps<{
  local: FederationContract | null
  partner: FederationContract
}>()

const labels = computed(() => capabilityLabels(t))
const rows = computed(() => protocolVersionRows(props.local, props.partner))
const mismatches = computed(() => rows.value.filter(row => !row.matches).length)
</script>

<template>
  <details class="text-xs" data-testid="federation-protocol-versions">
    <summary class="cursor-pointer text-(--text-muted) hover:text-(--text) transition-colors">
      {{ t('federation.protocolVersion') }}: v{{ resolveFederationVersion(partner.core) }}
      <span v-if="mismatches > 0" class="text-(--color-error)">
        ({{ t('federation.protocolMismatches', { count: mismatches }) }})
      </span>
    </summary>
    <div class="mt-2 space-y-2">
      <MutedText tag="p">{{ t('federation.protocolVersionHint') }}</MutedText>
      <table class="w-full text-xs">
        <thead>
          <tr class="border-b border-(--border)">
            <Th class="font-medium">{{ t('federation.protocolPart') }}</Th>
            <Th class="font-medium">{{ t('federation.protocolPartner') }}</Th>
            <Th class="font-medium">{{ t('federation.protocolOwn') }}</Th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="row in rows"
            :key="row.key"
            :class="{ 'text-(--color-error)': !row.matches }"
            class="border-b border-(--border) last:border-b-0"
          >
            <Td>{{ row.capability ? labels[row.capability] : t('federation.protocolCore') }}</Td>
            <Td>{{ row.partner ? `v${row.partner}` : '-' }}</Td>
            <Td>
              {{ row.local ? `v${row.local}` : '-' }}
              <font-awesome-icon
                v-if="!row.matches"
                :icon="['fas', 'triangle-exclamation']"
                :title="t('federation.protocolMismatch')"
                class="ml-1"
              />
            </Td>
          </tr>
        </tbody>
      </table>
    </div>
  </details>
</template>
