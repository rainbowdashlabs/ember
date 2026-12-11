/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'

/**
 * The condition that ticks a check field or a check box, a formula over the template's placeholders such as
 * {@code profile.16 != "weiblich" && profile.16 != "männlich"}. Left empty, the check ticks where its text
 * means yes.
 *
 * <p>A condition keeps its blanks while it is typed; the server strips them and refuses one it cannot read.
 */
const condition = defineModel<string | null>({required: true})

const {t} = useI18n()

function type(next: string | undefined) {
  condition.value = next && next.trim().length > 0 ? next : null
}
</script>

<template>
  <LabelledField :label="t('documentTemplates.checkCondition')" :help="t('documentTemplates.checkConditionHelp')">
    <TextInput :model-value="condition ?? ''" data-testid="check-condition" @update:model-value="type"/>
  </LabelledField>
</template>
