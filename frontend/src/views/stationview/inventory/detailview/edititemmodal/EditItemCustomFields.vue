/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import CustomFieldsSection from '../CustomFieldsSection.vue'
import type {InventoryFieldDefinition} from '@/api/generated/schema'

/**
 * The custom fields of a piece's form, with the state of reading them: a spinner while they load,
 * and where they could not be read a hint with a way to try again, since the form cannot be saved
 * without them.
 */
withDefaults(
    defineProps<{
      defs: InventoryFieldDefinition[]
      /** Whether the fields are being read. */
      loading?: boolean
      /** Whether reading the fields failed. */
      failed?: boolean
    }>(),
    {loading: false, failed: false},
)

const emit = defineEmits<{
  retry: []
}>()

const values = defineModel<Record<string, unknown>>({default: () => ({})})

const {t} = useI18n()
</script>

<template>
  <div v-if="loading" class="flex justify-center pt-2" data-testid="item-fields-loading">
    <Spinner size="sm"/>
  </div>
  <Alert v-else-if="failed" variant="error" data-testid="item-fields-failed">
    <div class="space-y-2">
      <p>{{ t('inventory.fields.loadFailed') }}</p>
      <SecondaryButton type="button" data-testid="item-fields-retry" @click="emit('retry')">
        {{ t('inventory.fields.retry') }}
      </SecondaryButton>
    </div>
  </Alert>
  <div v-else-if="defs.length > 0" class="space-y-2 pt-2">
    <SubHeader>{{ t('inventory.fields.title') }}</SubHeader>
    <CustomFieldsSection v-model="values" :defs="defs"/>
  </div>
</template>
