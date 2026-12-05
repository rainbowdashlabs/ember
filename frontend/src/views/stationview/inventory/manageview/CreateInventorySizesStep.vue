/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SizeListEditor from './SizeListEditor.vue'

const sizes = defineModel<string[]>('sizes', {required: true})

const props = defineProps<{
  saving: boolean
}>()

const emit = defineEmits<{
  back: []
  submit: []
}>()

const {t} = useI18n()
</script>

<template>
  <p class="text-sm text-(--text-muted)">{{ t('inventory.manage.sizesHint') }}</p>

  <SizeListEditor v-model="sizes"/>

  <ButtonRow pair align="between">
    <SecondaryButton @click="emit('back')">{{ t('inventory.manage.back') }}</SecondaryButton>
    <PrimaryButton :disabled="props.saving || sizes.length === 0" @click="emit('submit')">
      {{ props.saving ? t('common.loading') : t('common.save') }}
    </PrimaryButton>
  </ButtonRow>
</template>
