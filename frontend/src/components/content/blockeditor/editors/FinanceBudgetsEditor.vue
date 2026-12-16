/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {useConfigPatch} from '@/composables/useConfigPatch'
import type {CellEditorEmits, CellEditorProps} from '../cellTypes'

/**
 * The settings of the budget block: an optional heading. The budgets themselves come from the
 * finances, and only while the station shows its budgets in public, which the hint points out.
 */
const props = defineProps<CellEditorProps>()
const emit = defineEmits<CellEditorEmits>()

const {t} = useI18n()
const TS = (k: string) => t(`stationPages.editor.${k}`)

const patch = useConfigPatch(() => props.config, emit)
</script>

<template>
    <MutedText tag="p" size="sm" class="mb-2" data-testid="finance-budgets-editor-hint">{{ TS('financeBudgetsHint') }}</MutedText>
    <FieldLabel hint class="mb-1">{{ TS('financeBudgetsTitle') }}</FieldLabel>
    <TextInput :model-value="(config.title as string) ?? ''" data-testid="finance-budgets-editor-title"
               @update:model-value="patch({title: $event || null})"/>
</template>
