/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {CellEditorProps} from '../cellTypes'

/**
 * The settings of the positions block, which has none: what it prints comes from the invoice it is drawn for. The
 * hint shows what that is.
 */
defineProps<CellEditorProps>()

const {t} = useI18n()
</script>

<template>
  <MutedText tag="p" size="sm" data-testid="finance-positions-editor-hint">{{ t('stationPages.editor.financePositionsHint') }}</MutedText>
</template>
