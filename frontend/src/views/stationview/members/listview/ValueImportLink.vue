/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import { valueImportFields } from '../importshared/memberImport'

/**
 * The way into an import of values for existing members, beside the list they are in: shown to whoever edits
 * members and to a caretaker whose groups look after a field of other members with writing.
 */
const { t } = useI18n()
const router = useRouter()

const writesFields = ref(false)

onMounted(async () => {
  try {
    const writable = await valueImportFields()
    writesFields.value = writable.editsMembers || writable.fieldIds.length > 0
  } catch {
    writesFields.value = false
  }
})
</script>

<template>
  <div v-if="writesFields" class="flex justify-end mb-4">
    <SecondaryButton :icon="['fas', 'file-import']" data-testid="value-import-link" @click="router.push({ name: 'members-import-update' })">
      {{ t('valueImport.listLink') }}
    </SecondaryButton>
  </div>
</template>
