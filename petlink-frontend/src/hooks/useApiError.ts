import { useCallback, useState } from 'react'

export interface ApiError {
  message: string
  status?: number
  name?: string
  retryAfter?: string
}

export function useApiError() {
  const [error, setError] = useState<ApiError | null>(null)
  const [isRetrying, setIsRetrying] = useState(false)

  const handleError = useCallback((err: any, defaultMessage = 'Ocorreu um erro inesperado') => {
    if (!err) {
      setError({ message: defaultMessage })
      return
    }

    if (err.name === 'NetworkError' || err.status === 0) {
      setError({ message: 'Erro de conexão. Verifique sua internet e tente novamente.', status: 0, name: 'NetworkError' })
    } else if (err.name === 'RateLimitError' || err.status === 429) {
      setError({
        message: err.message || 'Muitas tentativas. Aguarde um momento e tente novamente.',
        status: 429,
        name: 'RateLimitError',
        retryAfter: err.retryAfter,
      })
    } else if (err.name === 'ServerError' || (err.status && err.status >= 500)) {
      setError({ message: 'Erro no servidor. Tente novamente mais tarde.', status: err.status, name: 'ServerError' })
    } else if (err.status === 401) {
      setError({ message: 'Sua sessão expirou. Faça login novamente.', status: 401 })
    } else if (err.status === 403) {
      setError({ message: 'Você não tem permissão para realizar esta ação.', status: 403 })
    } else if (err.status === 404) {
      setError({ message: 'Recurso não encontrado.', status: 404 })
    } else if (err.status === 400 && err.response?.data) {
      // Validation errors from backend
      const data = err.response.data
      if (typeof data === 'string') {
        setError({ message: data, status: 400 })
      } else if (data.message) {
        setError({ message: data.message, status: 400 })
      } else if (data.errors) {
        // Spring validation errors format
        const messages = Object.values(data.errors).flat().join(', ')
        setError({ message: messages || 'Dados inválidos.', status: 400 })
      } else {
        setError({ message: 'Dados inválidos. Verifique os campos.', status: 400 })
      }
    } else {
      setError({ message: err.message || defaultMessage, status: err.status })
    }
  }, [])

  const clearError = useCallback(() => {
    setError(null)
  }, [])

  const retry = useCallback(async (action: () => Promise<void>) => {
    if (isRetrying) return
    setIsRetrying(true)
    clearError()
    try {
      await action()
    } catch (err) {
      handleError(err)
    } finally {
      setIsRetrying(false)
    }
  }, [clearError, handleError, isRetrying])

  return {
    error,
    isRetrying,
    handleError,
    clearError,
    retry,
    hasError: !!error,
  }
}