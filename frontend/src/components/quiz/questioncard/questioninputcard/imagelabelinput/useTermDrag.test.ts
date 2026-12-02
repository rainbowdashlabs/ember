/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {defineComponent, ref, type Ref} from 'vue'
import {mount, type VueWrapper} from '@vue/test-utils'
import {useTermDrag, type TermDrag} from './useTermDrag'

type Drag = ReturnType<typeof useTermDrag>

function press(clientX: number, clientY: number, pointerType = 'mouse'): PointerEvent {
    return {clientX, clientY, pointerType, button: 0} as PointerEvent
}

function pointer(type: string, clientX: number, clientY: number) {
    window.dispatchEvent(new PointerEvent(type, {clientX, clientY}))
}

describe('useTermDrag', () => {
    let wrapper: VueWrapper | null = null
    let drag: Drag
    let enabled: Ref<boolean>
    const drops: TermDrag[] = []

    beforeEach(() => {
        vi.useFakeTimers()
        drops.length = 0
        enabled = ref(true)
        wrapper = mount(defineComponent({
            setup() {
                drag = useTermDrag(enabled, dropped => drops.push(dropped))
                return () => null
            },
        }))
    })

    afterEach(() => {
        wrapper?.unmount()
        wrapper = null
        vi.useRealTimers()
    })

    it('stays a click until the pointer travels the threshold', () => {
        drag.start(press(10, 10), 't1')
        pointer('pointermove', 12, 11)
        expect(drag.drag.value).toBeNull()
        pointer('pointermove', 13, 14)
        expect(drag.drag.value).toEqual({termId: 't1', clientX: 13, clientY: 14})
    })

    it('drops where the pointer is let go', () => {
        drag.start(press(0, 0), 't1')
        pointer('pointermove', 40, 0)
        pointer('pointerup', 50, 5)
        expect(drops).toEqual([{termId: 't1', clientX: 50, clientY: 5}])
        expect(drag.drag.value).toBeNull()
    })

    it('ignores a touch pointer and a disabled drag', () => {
        drag.start(press(0, 0, 'touch'), 't1')
        pointer('pointermove', 40, 0)
        expect(drag.drag.value).toBeNull()
        enabled.value = false
        drag.start(press(0, 0), 't1')
        pointer('pointermove', 40, 0)
        expect(drag.drag.value).toBeNull()
    })

    it('drops nothing for a plain click and swallows no click after it', () => {
        drag.start(press(0, 0), 't1')
        pointer('pointerup', 1, 1)
        expect(drops).toEqual([])
        expect(drag.consumeClick()).toBe(false)
    })

    it('swallows the click right after a drop and releases it in the next task', () => {
        drag.start(press(0, 0), 't1')
        pointer('pointermove', 40, 0)
        pointer('pointerup', 40, 0)
        expect(drag.consumeClick()).toBe(true)
        expect(drag.consumeClick()).toBe(false)

        drag.start(press(0, 0), 't1')
        pointer('pointermove', 40, 0)
        pointer('pointerup', 40, 0)
        vi.runAllTimers()
        expect(drag.consumeClick()).toBe(false)
    })

    it('stops on pointercancel without dropping', () => {
        drag.start(press(0, 0), 't1')
        pointer('pointermove', 40, 0)
        pointer('pointercancel', 40, 0)
        expect(drag.drag.value).toBeNull()
        pointer('pointermove', 80, 0)
        pointer('pointerup', 80, 0)
        expect(drag.drag.value).toBeNull()
        expect(drops).toEqual([])
    })

    it('stops listening once the component is gone', () => {
        const removed = vi.spyOn(window, 'removeEventListener')
        drag.start(press(0, 0), 't1')
        pointer('pointermove', 40, 0)
        wrapper?.unmount()
        wrapper = null
        expect(removed).toHaveBeenCalledWith('pointermove', expect.any(Function))
        expect(removed).toHaveBeenCalledWith('pointerup', expect.any(Function))
        pointer('pointerup', 40, 0)
        expect(drops).toEqual([])
        removed.mockRestore()
    })
})
