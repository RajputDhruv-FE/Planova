import { describe, expect, it } from 'vitest'

import { createAppStore } from '@/app/store'
import preferencesReducer, {
  toggleSidebar,
  setSidebarCollapsed,
  setTaskView,
  resetPreferences,
} from './preferencesSlice'

describe('preferences slice', () => {
  it('initializes with the expected defaults', () => {
    const state = preferencesReducer(undefined, {
      type: 'test/init',
    })

    expect(state).toEqual({
      sidebarCollapsed: false,
      taskView: 'list',
    })
  })

  it('collapses the sidebar', () => {
    const state = preferencesReducer(undefined, toggleSidebar())

    expect(state.sidebarCollapsed).toBe(true)
  })

  it('expands the sidebar after toggling twice', () => {
    const first = preferencesReducer(undefined, toggleSidebar())
    const second = preferencesReducer(first, toggleSidebar())

    expect(second.sidebarCollapsed).toBe(false)
  })

  it('sets the sidebar collapsed state explicitly', () => {
    const state = preferencesReducer(undefined, setSidebarCollapsed(true))

    expect(state.sidebarCollapsed).toBe(true)
  })

  it('sets the sidebar expanded state explicitly', () => {
    const first = preferencesReducer(undefined, setSidebarCollapsed(true))

    const second = preferencesReducer(first, setSidebarCollapsed(false))

    expect(second.sidebarCollapsed).toBe(false)
  })

  it.each(['list', 'board', 'calendar'] as const)('supports the %s task view', (view) => {
    const state = preferencesReducer(undefined, setTaskView(view))

    expect(state.taskView).toBe(view)
  })

  it('resets all preferences', () => {
    const changed = {
      sidebarCollapsed: true,
      taskView: 'calendar' as const,
    }

    expect(preferencesReducer(changed, resetPreferences())).toEqual({
      sidebarCollapsed: false,
      taskView: 'list',
    })
  })

  it('preserves unrelated preferences', () => {
    const state = preferencesReducer(
      {
        sidebarCollapsed: true,
        taskView: 'list',
      },
      setTaskView('board'),
    )

    expect(state.sidebarCollapsed).toBe(true)
    expect(state.taskView).toBe('board')
  })

  it('does not mutate the previous state', () => {
    const previous = {
      sidebarCollapsed: false,
      taskView: 'list' as const,
    }

    const next = preferencesReducer(previous, toggleSidebar())

    expect(previous.sidebarCollapsed).toBe(false)
    expect(next.sidebarCollapsed).toBe(true)
    expect(next).not.toBe(previous)
  })
})

describe('application store', () => {
  it('registers the preferences reducer', () => {
    const store = createAppStore()

    expect(store.getState().preferences).toEqual({
      sidebarCollapsed: false,
      taskView: 'list',
    })
  })

  it('updates state through dispatched actions', () => {
    const store = createAppStore()

    store.dispatch(toggleSidebar())
    store.dispatch(setTaskView('board'))

    expect(store.getState().preferences).toEqual({
      sidebarCollapsed: true,
      taskView: 'board',
    })
  })

  it('keeps independent store instances isolated', () => {
    const first = createAppStore()
    const second = createAppStore()

    first.dispatch(toggleSidebar())
    first.dispatch(setTaskView('calendar'))

    expect(second.getState().preferences).toEqual({
      sidebarCollapsed: false,
      taskView: 'list',
    })
  })

  it('resets preferences through the store', () => {
    const store = createAppStore()

    store.dispatch(toggleSidebar())
    store.dispatch(setTaskView('calendar'))
    store.dispatch(resetPreferences())

    expect(store.getState().preferences).toEqual({
      sidebarCollapsed: false,
      taskView: 'list',
    })
  })

  it('notifies subscribers after state updates', () => {
    const store = createAppStore()
    let notifications = 0

    const unsubscribe = store.subscribe(() => {
      notifications += 1
    })

    store.dispatch(toggleSidebar())
    expect(notifications).toBe(1)

    unsubscribe()
    store.dispatch(toggleSidebar())

    expect(notifications).toBe(1)
  })
})
