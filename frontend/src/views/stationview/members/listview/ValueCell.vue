/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {ProfileField} from '@/api/generated/schema'
import {parseFieldConfig} from '@/api/profileFields'
import FieldAnswerInput from '@/components/input/FieldAnswerInput.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** One answer of one member in the edit mode of the list: its box, whether it changed and why it was turned away. */
const value = defineModel<string>({required: true})

const props = defineProps<{
  field: ProfileField
  /** Whose answer it is, which together with the field names the box for a screen reader. */
  memberName: string
  changed: boolean
  problem?: string
}>()

const {t} = useI18n()

const mark = computed(() => {
  if (props.problem) return 'ring-2 ring-error'
  return props.changed ? 'ring-2 ring-primary' : ''
})
</script>

<template>
  <div class="min-w-36" data-testid="value-cell" :data-changed="changed" @click.stop>
    <div :class="mark" class="rounded-lg">
      <FieldAnswerInput
          v-model="value"
          :aria-label="t('membersList.edit.cell', {field: field.name, member: memberName})"
          :field-type="field.fieldType"
          :options="parseFieldConfig(field.config).options ?? []"
      />
    </div>
    <MutedText v-if="problem" class="text-error" data-testid="value-problem" size="xs" tag="p">{{ problem }}</MutedText>
  </div>
</template>
