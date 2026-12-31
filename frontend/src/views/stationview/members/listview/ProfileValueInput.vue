/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {FieldType, type ProfileField} from '@/api/generated/schema'
import {parseFieldConfig} from '@/api/profileFields'
import FieldAnswerInput from '@/components/input/FieldAnswerInput.vue'
import {isYes} from '@/util/questions'

/**
 * The box a profile field is answered in while many members are edited. A yes or no is a choice here rather than a
 * switch, since a switch shows a question nobody answered as a no.
 */
const value = defineModel<string>({required: true})

const props = defineProps<{
  field: ProfileField
}>()

const {t} = useI18n()

const isYesNo = computed(() => props.field.fieldType === FieldType.BOOLEAN)
const options = computed(() => isYesNo.value
    ? [{value: 'true', label: t('common.yes')}, {value: 'false', label: t('common.no')}]
    : parseFieldConfig(props.field.config).options ?? [])

/** The answer as the box holds it: every way a yes was ever stored is the one yes the choice offers. */
const boxValue = computed({
  get: () => isYesNo.value && value.value !== '' ? String(isYes(value.value)) : value.value,
  set: (entered) => { value.value = entered },
})
</script>

<template>
  <FieldAnswerInput v-model="boxValue" :field-type="isYesNo ? FieldType.CHOICE : field.fieldType" :options="options"/>
</template>
