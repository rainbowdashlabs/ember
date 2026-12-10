/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'

/**
 * How a share picker offers federation groups before single partners, for every help page with such a picker. The
 * slot holds the page's own picker, shown with the sample groups.
 */
const {t} = useI18n()
</script>

<template>
  <HelpSection :title="t('helpCenter.federationGroupShare.pickerTitle')">
    <p>{{ t('helpCenter.federationGroupShare.pickerText') }}</p>
    <p>{{ t('helpCenter.federationGroupShare.pickerMembersText') }}</p>
    <p>{{ t('helpCenter.federationGroupShare.pickerWarningText') }}</p>
    <slot/>
  </HelpSection>
</template>
