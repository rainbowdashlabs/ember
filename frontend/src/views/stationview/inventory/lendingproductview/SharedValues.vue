/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import type {RemoteFieldValue} from '@/api/generated/schema'

/**
 * The field values a lending station shows of a kind or a piece, label and values per field, as the
 * station wrote them. A kind lists the distinct values of its pieces and marks where there are more.
 * A station that sends none shows nothing here.
 */
defineProps<{
  fields?: RemoteFieldValue[] | null
}>()

const {t} = useI18n()

/** The values of one field as one line, with the mark that its pieces hold further ones. */
function written(field: RemoteFieldValue): string {
  const values = field.values.join(', ')
  return field.more ? `${values} ${t('lendingProduct.moreValues')}` : values
}
</script>

<template>
  <dl v-if="fields && fields.length > 0" class="space-y-0.5 text-sm" data-testid="lending-shared-values">
    <div v-for="(field, index) in fields" :key="index" class="flex flex-wrap gap-x-1">
      <dt class="text-(--text-muted)">{{ field.label }}:</dt>
      <dd>{{ written(field) }}</dd>
    </div>
  </dl>
</template>
