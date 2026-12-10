/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import type {EventEditor} from '../eventeditview/useEventEditor'
import FederationCard from '../eventeditview/FederationCard.vue'

/** Whom the appointment is shared with, with the editor's own partner card. */
const props = defineProps<{
  editor: EventEditor
  canFederate: boolean
  /** What of an applied template's share could not be taken over as it was. */
  note?: string
}>()

const share = props.editor.federationShare.state
const partners = props.editor.federationShare.partners
</script>

<template>
  <FederationCard
      v-model:partner-ids="share.federationPartnerIds"
      v-model:group-uids="share.federationGroupUids"
      v-model:places="share.federationPlaces"
      v-model:scope="share.federationScope"
      v-model:shared="share.federationShared"
      :can-federate="canFederate"
      compact
      :note="note"
      :partners="partners"
  />
</template>
