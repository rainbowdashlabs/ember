/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {onBeforeUnmount, shallowRef, type Ref} from 'vue'
import {travelledBeyondThreshold} from '@/components/quiz/labelGeometry'

/** A term being carried by the pointer, and where the pointer is in the viewport. */
export interface TermDrag {
    termId: string
    clientX: number
    clientY: number
}

/**
 * Lets a term be carried to its place with a mouse or a pen.
 *
 * <p>It works on pointer events rather than the drag and drop of the browser, which a finger does not
 * get, and it ignores touch pointers outright: on a device with both a mouse and a touch screen the
 * mouse drags and the finger taps, so a tap never turns into a drag by a wobble. A press only becomes a
 * drag once the pointer has travelled a few pixels, so a plain click still picks the term. The click the
 * browser fires right after a drag is swallowed through {@code consumeClick}; the mark is cleared in the
 * next task, because a drop between two elements fires its click on neither and must not swallow the
 * next real one.
 *
 * @param enabled whether dragging is offered at all, which is where a fine pointer is reported
 * @param onDrop  receives the term and the point in the viewport where it was let go
 */
export function useTermDrag(enabled: Ref<boolean>, onDrop: (drag: TermDrag) => void) {
    const drag = shallowRef<TermDrag | null>(null)
    const press = {termId: '', startX: 0, startY: 0, active: false, dragged: false}

    function onMove(event: PointerEvent) {
        if (!press.active) return
        if (!drag.value && !travelledBeyondThreshold(press.startX, press.startY, event.clientX, event.clientY)) return
        drag.value = {termId: press.termId, clientX: event.clientX, clientY: event.clientY}
    }

    function onUp(event: PointerEvent) {
        const carried = drag.value
        stop()
        if (!carried) return
        press.dragged = true
        setTimeout(() => { press.dragged = false })
        onDrop({termId: carried.termId, clientX: event.clientX, clientY: event.clientY})
    }

    function stop() {
        press.active = false
        drag.value = null
        window.removeEventListener('pointermove', onMove)
        window.removeEventListener('pointerup', onUp)
        window.removeEventListener('pointercancel', stop)
    }

    /** Starts watching a press on a term; it becomes a drag once the pointer travels. */
    function start(event: PointerEvent, termId: string) {
        if (!enabled.value || event.pointerType === 'touch' || event.button !== 0) return
        Object.assign(press, {termId, startX: event.clientX, startY: event.clientY, active: true, dragged: false})
        window.addEventListener('pointermove', onMove)
        window.addEventListener('pointerup', onUp)
        window.addEventListener('pointercancel', stop)
    }

    /** Whether the click now arriving ends a drag and has to be ignored; reading it clears it. */
    function consumeClick(): boolean {
        const dragged = press.dragged
        press.dragged = false
        return dragged
    }

    onBeforeUnmount(stop)

    return {drag, start, consumeClick}
}
