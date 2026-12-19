import { createSlice } from '@reduxjs/toolkit'
import type { PayloadAction } from '@reduxjs/toolkit'

export type TaskView = 'list' | 'board' | 'calendar'

export interface PreferencesState {
  sidebarCollapsed: boolean
  taskView: TaskView
}

const initialState: PreferencesState = {
  sidebarCollapsed: false,
  taskView: 'list',
}

const preferencesSlice = createSlice({
  name: 'preferences',
  initialState,
  reducers: {
    toggleSidebar(state) {
      state.sidebarCollapsed = !state.sidebarCollapsed
    },

    setSidebarCollapsed(state, action: PayloadAction<boolean>) {
      state.sidebarCollapsed = action.payload
    },

    setTaskView(state, action: PayloadAction<TaskView>) {
      state.taskView = action.payload
    },

    resetPreferences() {
      return { ...initialState }
    },
  },
})

export const { toggleSidebar, setSidebarCollapsed, setTaskView, resetPreferences } =
  preferencesSlice.actions

export default preferencesSlice.reducer
