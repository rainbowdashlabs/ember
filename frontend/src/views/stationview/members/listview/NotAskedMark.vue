/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'

/** Fills the cell of a field this member is not asked, so it differs from an answer left open. */
const {t} = useI18n()
</script>

<template>
  <span class="blocked-hatch block h-4 min-w-8 rounded-sm" :title="t('membersList.notAsked')" data-testid="answer-not-asked">
    <span class="sr-only">{{ t('membersList.notAsked') }}</span>
  </span>
</template>
