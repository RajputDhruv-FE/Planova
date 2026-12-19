import { configureStore } from '@reduxjs/toolkit'
import preferencesReducer from '@/features/preferences/preferencesSlice'

export function createAppStore() {
  return configureStore({
    reducer: {
      preferences: preferencesReducer,
    },
    devTools: import.meta.env.DEV,
  })
}

export const store = createAppStore()

export type AppStore = ReturnType<typeof createAppStore>
export type RootState = ReturnType<AppStore['getState']>
export type AppDispatch = AppStore['dispatch']
