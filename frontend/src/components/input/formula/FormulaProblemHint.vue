/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {formulaProblem, type FormulaSyntax} from '@/util/formula'

/**
 * Why a formula cannot be read, under its input while it is typed, with the place the mistake starts and the
 * few characters there, so it is found in a long formula. A formula of the right shape shows nothing; in a
 * template the server still refuses one that reads a placeholder it does not know.
 */
const props = defineProps<{
  formula: string
  syntax: FormulaSyntax
}>()

const {t} = useI18n()

const problem = computed(() => formulaProblem(props.formula, props.syntax))
const near = computed(() => problem.value ? props.formula.slice(problem.value.position, problem.value.position + 12) : '')
</script>

<template>
  <p v-if="problem" class="text-xs text-error" role="status" data-testid="formula-problem">
    {{ t(`formula.error.${problem.error}`) }}
    <span v-if="near" class="font-mono">{{ t('formula.near', {text: near}) }}</span>
    <span v-else>{{ t('formula.atEnd') }}</span>
  </p>
</template>
