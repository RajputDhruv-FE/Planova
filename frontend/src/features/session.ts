import { createSlice, type PayloadAction } from '@reduxjs/toolkit'

export type SessionStatus = 'anonymous' | 'restoring' | 'active' | 'expired'

const session = createSlice({
  name: 'session',
  initialState: 'anonymous' as SessionStatus,
  reducers: {
    sessionChanged: (_, action: PayloadAction<SessionStatus>) => action.payload,
  },
})

export const { sessionChanged } = session.actions
export default session.reducer
