/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import IconButton from '@/components/button/IconButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'

/**
 * One category as the category list shows it, for the help centre: the arrows to sort it on the left, its name with
 * whatever the slot adds, and the buttons to change and delete it.
 */
defineProps<{
  name: string
  first?: boolean
  last?: boolean
}>()

const {t} = useI18n()
</script>

<template>
  <NeutralContainer class="flex items-center gap-3">
    <div class="flex shrink-0 items-center gap-1">
      <IconButton :icon="['fas', 'chevron-up']" :label="t('common.moveUp')" :disabled="first"/>
      <IconButton :icon="['fas', 'chevron-down']" :label="t('common.moveDown')" :disabled="last"/>
    </div>
    <div class="flex-1">
      <span class="font-medium">{{ name }}</span>
      <slot/>
    </div>
    <div class="flex items-center gap-1">
      <IconButton :icon="['fas', 'pen']" :label="t('common.edit')"/>
      <DeleteButton :label="t('common.delete')"/>
    </div>
  </NeutralContainer>
</template>
