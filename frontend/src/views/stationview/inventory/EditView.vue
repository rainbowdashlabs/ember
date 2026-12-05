/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import Alert from '@/components/feedback/Alert.vue'
import type {InventoryDetail, InventoryItem, MemberWithName} from '@/api/generated/schema'
import {inventory, stationMembers} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure, type Failure} from '@/util/failure'
import {withoutKey} from '@/util/record'
import SettingsSection from './editview/SettingsSection.vue'
import SizesSection from './editview/SizesSection.vue'
import ItemListSection from './editview/ItemListSection.vue'
import FieldDefinitionsSection from './editview/FieldDefinitionsSection.vue'
import ArtSection from './editview/ArtSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import InventoryDocumentsCard from '@/components/inventory/InventoryDocumentsCard.vue'
import {inventoryDocumentsAt} from '@/api/inventoryDocuments'

const routes = useInventoryRoutes()

const {t} = useI18n()
const route = useRoute()
const router = useRouter()

const inventoryId = computed(() => Number(route.params.id))

/**
 * Whether the inventory was just made with the wizard, which then offers taking stock as the next step.
 * The mark is taken off the address at once, so a reload or a later save does not show the notice again.
 */
const justCreated = ref(route.query.created === '1')
if (justCreated.value) void router.replace({query: withoutKey(route.query, 'created')})

const detail = ref<InventoryDetail | null>(null)
const items = ref<InventoryItem[]>([])
const loosePieces = computed(() => items.value.filter(item => item.artId == null).map(item => ({id: item.id, name: item.name})))
const members = ref<MemberWithName[]>([])
const success = ref('')

const {loading, failure} = useAsyncLoader(async () => {
  const [inv, allItems, allMembers] = await Promise.all([
    inventory.getInventory(inventoryId.value),
    inventory.listItems(inventoryId.value),
    stationMembers.listMembers(),
  ])
  detail.value = inv
  items.value = allItems
  members.value = allMembers
})

/** What a section below reported, kept apart from the failure that stopped the page loading at all. */
const sectionFailure = ref<Failure | null>(null)

const shownFailure = computed(() => failure.value ?? sectionFailure.value)

/**
 * Which inventory is being changed, at the head of the page. Three open settings screens otherwise
 * read the same word, in the tab, in the history and in a bookmark alike. The plain wording stands
 * until the inventory has arrived, and where it could not be fetched at all.
 */
const pageTitle = computed(() => (detail.value?.name
    ? t('pages.inventory-edit.titleNamed', {name: detail.value.name})
    : t('pages.inventory-edit.title')))

/**
 * Fetches the inventory again after a section changed it.
 *
 * <p>Caught on its own, because the section has already reported its own piece as succeeded. A reader shown
 * that saving failed when only the refresh did would save a second time, so this reports what it is: the
 * change is in, the screen is behind.
 */
async function reloadDetail() {
  try {
    detail.value = await inventory.getInventory(inventoryId.value)
  } catch (e) {
    sectionFailure.value = {...describeFailure(e, t), message: t('inventory.edit.reloadFailed')}
  }
}

async function onSettingsSaved() {
  success.value = t('inventory.edit.settingsSaved')
  await reloadDetail()
}

async function onSizesUpdated() {
  await reloadDetail()
}

async function onItemsChanged() {
  try {
    items.value = await inventory.listItems(inventoryId.value)
  } catch (e) {
    sectionFailure.value = {...describeFailure(e, t), message: t('inventory.edit.reloadFailed')}
  }
}

/** Counts writes to the kinds, so the item list reads its kinds again and regroups. */
const listReloadKey = ref(0)

async function onArtsChanged() {
  listReloadKey.value++
  await onItemsChanged()
}

function onError(reported: Failure) {
  sectionFailure.value = reported
}
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.inventory-edit.subtitle')"
  >
    <div class="space-y-6">
      <ButtonRow>
        <SecondaryButton :icon="['fas', 'chevron-left']" data-testid="inventory-edit-back"
                         @click="router.push({ name: routes.detail, params: { id: inventoryId } })">
          {{ t('inventory.edit.backToStock') }}
        </SecondaryButton>
        <SecondaryButton :icon="['fas', 'boxes-stacked']" @click="router.push({ name: routes.manage })">
          {{ t('inventory.edit.back') }}
        </SecondaryButton>
        <SecondaryButton v-if="routes.move" :icon="['fas', 'right-left']" data-testid="inventory-move"
                         @click="router.push({ name: routes.move, params: { id: inventoryId } })">
          {{ t('inventory.edit.moveItems') }}
        </SecondaryButton>
      </ButtonRow>

      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="shownFailure"/>
      <Alert v-if="success" variant="success">{{ success }}</Alert>
      <Alert v-if="justCreated" variant="success" data-testid="inventory-created-notice">
        <div class="space-y-3">
          <p>{{ t('inventory.createWizard.created') }}</p>
          <PrimaryButton
              v-if="routes.intake"
              :icon="['fas', 'table-columns']"
              data-testid="inventory-created-intake"
              @click="router.push({name: routes.intake, params: {id: inventoryId}})"
          >
            {{ t('inventory.intake.open') }}
          </PrimaryButton>
        </div>
      </Alert>

      <template v-if="!loading && detail">
        <SettingsSection :detail="detail" @saved="onSettingsSaved" @error="onError"/>

        <SizesSection v-if="detail.hasSizes" :inventory-id="inventoryId" :sizes="detail.sizes ?? []"
                      @updated="onSizesUpdated" @error="onError"/>

        <ArtSection v-if="detail.homogeneous === false" :inventory-id="inventoryId"
                    :inventory-type="detail.inventoryType" :loose-pieces="loosePieces"
                    @changed="onArtsChanged"/>

        <FieldDefinitionsSection :inventory-id="inventoryId"/>

        <NeutralContainer>
          <InventoryDocumentsCard :at="inventoryDocumentsAt(inventoryId)" bare :hint="t('inventory.documents.inventoryHint')"/>
        </NeutralContainer>

        <ItemListSection :detail="detail" :items="items" :members="members" :reload-key="listReloadKey"
                         @items-changed="onItemsChanged" @error="onError"/>
      </template>
    </div>
  </ViewContent>
</template>
