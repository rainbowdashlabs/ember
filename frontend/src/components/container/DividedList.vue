/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
/** A framed list whose entries are parted by a line, for rows that belong together. */
</script>

<template>
  <ul class="divide-y divide-(--border) rounded-theme border border-(--border)">
    <slot/>
  </ul>
</template>
