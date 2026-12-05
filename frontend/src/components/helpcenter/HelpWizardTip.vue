/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpTip from './HelpTip.vue'

/**
 * The note in an editor's help article that the same thing can also be created with a wizard, linking to the
 * wizard's own article.
 */
defineProps<{
  /** The help page of the wizard. */
  wizardHelp: string
}>()

const {t} = useI18n()
</script>

<template>
  <HelpTip data-testid="help-wizard-tip">
    {{ t('helpCenter.wizardTip.text') }}
    <RouterLink :to="{name: wizardHelp}" class="font-medium text-primary underline">{{ t('helpCenter.wizardTip.link') }}</RouterLink>
  </HelpTip>
</template>
