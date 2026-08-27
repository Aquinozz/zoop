import axios from 'axios'

export const API_URL = import.meta.env.VITE_API_URL ?? ''

let isRedirectingToLogin = false

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 30000, // 30s timeout
})

api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('petlink_token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

api.interceptors.response.use(
  (res) => res,
  (error) => {
    if (!error.response) {
      // Network error / timeout
      const networkError = new Error('Erro de conexão. Verifique sua internet e tente novamente.')
      networkError.name = 'NetworkError'
      ;(networkError as any).status = 0
      return Promise.reject(networkError)
    }

    const { status, config } = error.response

    switch (status) {
      case 400:
        // Validation errors - will be handled by components
        break
      case 401:
        localStorage.removeItem('petlink_token')
        localStorage.removeItem('petlink_tutor_id')
        localStorage.removeItem('petlink_prestador_id')
        localStorage.removeItem('petlink_foto_url')
        if (!isRedirectingToLogin && !config?.url?.includes('/auth/me')) {
          isRedirectingToLogin = true
          window.location.href = '/login'
        }
        break
      case 403:
        // Permission denied - will be handled by components
        break
      case 404:
        // Not found - will be handled by components
        break
      case 429:
        // Rate limited
        const rateLimitError = new Error('Muitas tentativas. Aguarde um momento e tente novamente.')
        rateLimitError.name = 'RateLimitError'
        ;(rateLimitError as any).status = 429
        ;(rateLimitError as any).retryAfter = error.response.headers['retry-after']
        return Promise.reject(rateLimitError)
      case 500:
      case 502:
      case 503:
        const serverError = new Error('Erro no servidor. Tente novamente em alguns minutos.')
        serverError.name = 'ServerError'
        ;(serverError as any).status = status
        return Promise.reject(serverError)
      default:
        break
    }

    return Promise.reject(error)
  }
)

export default api
