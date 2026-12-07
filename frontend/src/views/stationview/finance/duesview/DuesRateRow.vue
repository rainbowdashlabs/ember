/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {MemberGroup, UserTag} from '@/api/generated/schema'
import IconButton from '@/components/button/IconButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {DuesRateDraft} from '@/components/finance/dues'

/**
 * One different amount: the group or tag it is for, picked from both under their headings at the width of the
 * longest name, then what its members pay instead in euros, then the button that removes it.
 */
const rate = defineModel<DuesRateDraft>('rate', {required: true})
defineProps<{
  groups: readonly MemberGroup[]
  tags: readonly UserTag[]
}>()

const emit = defineEmits<{remove: []}>()

const {t} = useI18n()

const GROUP = 'group-'
const TAG = 'tag-'

const target = computed({
  get: () => rate.value.groupId !== null ? `${GROUP}${rate.value.groupId}` : rate.value.tagId !== null ? `${TAG}${rate.value.tagId}` : null,
  set: value => {
    const text = String(value ?? '')
    rate.value = {
      ...rate.value,
      groupId: text.startsWith(GROUP) ? Number(text.slice(GROUP.length)) : null,
      tagId: text.startsWith(TAG) ? Number(text.slice(TAG.length)) : null,
    }
  },
})
</script>

<template>
  <div class="flex flex-wrap items-center gap-2">
    <SelectInput v-model="target" class="w-auto max-w-full" data-testid="finance-dues-rate-target">
      <option :value="null" disabled>{{ t('finance.dues.pickGroupOrTag') }}</option>
      <optgroup v-if="groups.length > 0" :label="t('finance.dues.rateGroups')">
        <option v-for="group in groups" :key="`g${group.id}`" :value="`${GROUP}${group.id}`">{{ group.name }}</option>
      </optgroup>
      <optgroup v-if="tags.length > 0" :label="t('finance.dues.rateTags')">
        <option v-for="tag in tags" :key="`t${tag.id}`" :value="`${TAG}${tag.id}`">{{ tag.name }}</option>
      </optgroup>
    </SelectInput>
    <MutedText size="sm">{{ t('finance.dues.paysInstead') }}</MutedText>
    <div class="flex items-center gap-1">
      <TextInput :model-value="rate.amount" inputmode="decimal" autocomplete="off" class="w-24" :aria-label="t('finance.dues.paysInstead')"
                 data-testid="finance-dues-rate-amount" @update:model-value="amount => rate = {...rate, amount: String(amount ?? '')}"/>
      <MutedText size="sm">€</MutedText>
    </div>
    <IconButton :icon="['fas', 'trash']" :label="t('finance.dues.removeRate')" @click="emit('remove')"/>
  </div>
</template>
