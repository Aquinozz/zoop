import { useCallback, useRef, useState } from 'react'

export interface ValidationRule<T> {
  validate: (value: T) => string | null
  message?: string
}

export interface FieldValidation {
  [field: string]: ValidationRule<any>[]
}

export function useFormValidation<T extends Record<string, any>>(
  initialValues: T,
  validationRules: FieldValidation
) {
  const [values, setValues] = useState<T>(initialValues)
  const [errors, setErrors] = useState<Partial<Record<keyof T, string>>>({})
  const [touched, setTouched] = useState<Partial<Record<keyof T, boolean>>>({})
  const [isSubmitting, setIsSubmitting] = useState(false)
  const submitPromiseRef = useRef<Promise<any> | null>(null)

  const validateField = useCallback((name: string, value: any) => {
    const rules = validationRules[name]
    if (!rules) return null

    for (const rule of rules) {
      const error = rule.validate(value)
      if (error) return rule.message || error
    }
    return null
  }, [validationRules])

  const validateAll = useCallback(() => {
    const newErrors: Partial<Record<keyof T, string>> = {}
    let hasErrors = false

    for (const field of Object.keys(values)) {
      const error = validateField(field, values[field])
      if (error) {
        newErrors[field as keyof T] = error
        hasErrors = true
      }
    }

    setErrors(newErrors)
    return !hasErrors
  }, [values, validateField])

  const handleChange = useCallback((name: string, value: any) => {
    setValues(prev => ({ ...prev, [name]: value }))
    // Clear error on change
    if (errors[name]) {
      setErrors(prev => ({ ...prev, [name]: undefined }))
    }
  }, [errors])

  const handleBlur = useCallback((name: string) => {
    setTouched(prev => ({ ...prev, [name]: true }))
    const error = validateField(name, values[name])
    setErrors(prev => ({ ...prev, [name]: error || undefined }))
  }, [values, validateField])

  const handleSubmit = useCallback(async (onSubmit: (values: T) => Promise<void>) => {
    // Prevent double submission
    if (isSubmitting || submitPromiseRef.current) {
      return
    }

    const isValid = validateAll()
    if (!isValid) return

    setIsSubmitting(true)
    setTouched(Object.keys(values).reduce((acc, k) => ({ ...acc, [k]: true }), {} as any))

    const promise = onSubmit(values)
    submitPromiseRef.current = promise

    try {
      await promise
    } finally {
      setIsSubmitting(false)
      submitPromiseRef.current = null
    }
  }, [isSubmitting, validateAll, values])

  const reset = useCallback(() => {
    setValues(initialValues)
    setErrors({})
    setTouched({})
    setIsSubmitting(false)
    submitPromiseRef.current = null
  }, [initialValues])

  const setFieldError = useCallback((name: keyof T, error: string) => {
    setErrors(prev => ({ ...prev, [name]: error }))
  }, [])

  return {
    values,
    errors,
    touched,
    isSubmitting,
    handleChange,
    handleBlur,
    handleSubmit,
    reset,
    setFieldError,
    setValues,
  }
}

// Common validation rules
export const validationRules = {
  required: (message = 'Este campo é obrigatório'): ValidationRule<any> => ({
    validate: (value) => {
      if (value === undefined || value === null || value === '') return message
      if (typeof value === 'string' && value.trim() === '') return message
      return null
    },
  }),

  email: (message = 'E-mail inválido'): ValidationRule<string> => ({
    validate: (value) => {
      if (!value) return null
      const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
      return emailRegex.test(value) ? null : message
    },
  }),

  minLength: (min: number, message?: string): ValidationRule<string> => ({
    validate: (value) => {
      if (!value) return null
      return value.length >= min ? null : message || `Mínimo ${min} caracteres`
    },
  }),

  maxLength: (max: number, message?: string): ValidationRule<string> => ({
    validate: (value) => {
      if (!value) return null
      return value.length <= max ? null : message || `Máximo ${max} caracteres`
    },
  }),

  pattern: (regex: RegExp, message: string): ValidationRule<string> => ({
    validate: (value) => {
      if (!value) return null
      return regex.test(value) ? null : message
    },
  }),

  phone: (message = 'Telefone inválido'): ValidationRule<string> => ({
    validate: (value) => {
      if (!value) return null
      const phoneRegex = /^\(?\d{2}\)?\s?\d{4,5}-?\d{4}$/
      return phoneRegex.test(value.replace(/\s/g, '')) ? null : message
    },
  }),

  futureDate: (message = 'A data deve ser futura'): ValidationRule<string> => ({
    validate: (value) => {
      if (!value) return null
      const date = new Date(value)
      return date > new Date() ? null : message
    },
  }),
}