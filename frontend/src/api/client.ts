import axios, { type AxiosInstance } from 'axios'

export const API_BASE_URL = '/api/v1'

export const API_TIMEOUT_MS = 30_000

export function createApiClient(): AxiosInstance {
  return axios.create({
    baseURL: API_BASE_URL,

    timeout: API_TIMEOUT_MS,

    headers: {
      common: {
        Accept: 'application/json',
      },
    },

    withCredentials: false,

    allowAbsoluteUrls: false,
  })
}

export const apiClient = createApiClient()
