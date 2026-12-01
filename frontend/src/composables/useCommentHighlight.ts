/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {useQueryHighlight} from './useQueryHighlight'

/**
 * The comment the address names, and the jump to it.
 *
 * A notification about a comment opens the page the comment hangs under and carries `?comment=<id>`
 * along, so the reader lands on the comment instead of searching a long thread for it. Call
 * `revealComment` once the comments have arrived; when the address names none, or names one the
 * reader cannot see, nothing moves and the page reads as it always does.
 */
export function useCommentHighlight() {
  const {highlightId, reveal} = useQueryHighlight('comment')
  return {highlightId, revealComment: reveal}
}
