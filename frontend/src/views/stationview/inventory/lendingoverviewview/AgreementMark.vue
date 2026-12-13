/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import type {AgreementMarkView} from '@/api/generated/schema'
import {loanPaperworkFileUrl} from '@/api/lending'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {downloadAuthed} from '@/util/downloadAuthed'
import {showToast} from '@/util/toast'

/**
 * The rental agreement of a guest loan on its row: a contract sign, green once the guest signed it and amber while it
 * waits for the signature. A click opens the agreement as a PDF; a refusal shows as a toast, as the row has no room for
 * more.
 */
const props = defineProps<{
  requestId: number
  agreement: AgreementMarkView
}>()

const {t} = useI18n()

const label = computed(() => t(props.agreement.signed ? 'lendingOverview.agreementSigned' : 'lendingOverview.agreementUnsigned'))

const {run: open, running, failure} = useAsyncAction(async () => {
  await downloadAuthed(loanPaperworkFileUrl(props.requestId, props.agreement.documentId))
})

watch(failure, refused => {
  if (refused) showToast(refused.message, 'error')
})
</script>

<template>
  <IconButton :icon="['fas', 'file-signature']" :label="label" :title="label" :disabled="running"
              :class="agreement.signed ? 'text-success' : 'text-info'"
              :data-testid="agreement.signed ? 'agreement-mark-signed' : 'agreement-mark-unsigned'" @click.stop.prevent="open()"/>
</template>
