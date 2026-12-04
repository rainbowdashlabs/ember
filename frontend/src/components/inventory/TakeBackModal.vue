/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import LastBoxChoice from '@/components/inventory/LastBoxChoice.vue'
import {useLastBox} from '@/composables/useLastBox'
import type {TakeBackPiece} from '@/composables/useTakeBack'

/**
 * The question before a piece that remembers a box is taken back from its member: "back into that box",
 * preselected, or untick it to leave the piece without a place and forget the box. Opened through `useTakeBack`.
 */
const props = defineProps<{
  /** The piece being taken back, or `null` while nothing is asked. */
  piece: TakeBackPiece | null
}>()

const show = defineModel<boolean>({required: true})

const emit = defineEmits<{
  confirm: [backToLastBox: boolean | null]
}>()

const {t} = useI18n()

const {path, backToLastBox, answer} = useLastBox(() => props.piece?.lastContainerId)
</script>

<template>
  <ConfirmDeleteModal
      v-model="show"
      neutral
      :title="t('inventory.lastBox.returnTitle')"
      :message="t('inventory.lastBox.returnMessage', {name: piece?.name ?? ''})"
      :confirm-label="t('inventory.edit.unassign')"
      @confirm="emit('confirm', answer)"
  >
    <LastBoxChoice v-model="backToLastBox" :path="path"/>
  </ConfirmDeleteModal>
</template>
