/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RemoteSet} from '@/api/generated/schema'

/** What one partner set holds in words, such as "4× Bierbank, Lampe": a kind with its number, a piece by its name. */
export function setContents(set: Pick<RemoteSet, 'parts'>): string {
    return set.parts
        .map(part => part.artId != null ? `${part.quantity}× ${part.name}` : part.name)
        .join(', ')
}
