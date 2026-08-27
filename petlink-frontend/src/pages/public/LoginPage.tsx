import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Mail, Lock } from 'lucide-react'
import { useAuth } from '../../contexts/useAuth'
import { authService } from '../../api/authService'
import { BrandLogo } from '../../components/BrandLogo'
import { Button } from '../../components/ui/Button'
import { AuthField } from '../../components/auth/AuthField'
import { AuthBrandPanel } from '../../components/auth/AuthBrandPanel'
import { useMediaQuery } from '../../hooks/useMediaQuery'
import { colors, radius, fontWeight, letterSpacing, lineHeight } from '../../theme/tokens'
import { useFormValidation } from '../../hooks/useFormValidation'
import { validationRules } from '../../hooks/useFormValidation'

function LoginForm() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const [apiError, setApiError] = useState('')

  const { values, errors, touched, isSubmitting, handleChange, handleBlur, handleSubmit } = useFormValidation(
    { email: '', senha: '' },
    {
      email: [validationRules.required(), validationRules.email()],
      senha: [validationRules.required(), validationRules.minLength(6)],
    }
  )

  const handleSubmitForm = async (e: React.FormEvent) => {
    e.preventDefault()
    setApiError('')
    await handleSubmit(async (formValues) => {
      try {
        const res = await authService.login(formValues)
        signIn(res.token)
        navigate('/redirect')
      } catch {
        setApiError('Email ou senha incorretos.')
      }
    })
  }

  return (
    <div style={{ width: '100%', maxWidth: 400 }}>
      <p style={{ fontSize: 12, fontWeight: fontWeight.bold, letterSpacing: letterSpacing.wide, textTransform: 'uppercase', color: colors.brand[600], marginBottom: 12 }}>
        Acesso à plataforma
      </p>
      <h1 style={{ fontSize: 26, fontWeight: fontWeight.display, color: colors.gray[900], lineHeight: lineHeight.tight, marginBottom: 6 }}>
        Entre na sua conta
      </h1>
      <p style={{ fontSize: 14, color: colors.gray[500], lineHeight: lineHeight.normal, marginBottom: 28 }}>
        Acesse para gerenciar seus pets, agendamentos e avaliações.
      </p>

      <form onSubmit={handleSubmitForm}>
        <AuthField
          icon={<Mail size={17} />}
          type="email"
          placeholder="seu@email.com"
          value={values.email}
          onChange={(v) => handleChange('email', v)}
          onBlur={() => handleBlur('email')}
          autoComplete="email"
          error={touched.email ? errors.email : undefined}
          label="E-mail"
        />
        <AuthField
          icon={<Lock size={17} />}
          type="password"
          placeholder="Sua senha"
          value={values.senha}
          onChange={(v) => handleChange('senha', v)}
          onBlur={() => handleBlur('senha')}
          autoComplete="current-password"
          error={touched.senha ? errors.senha : undefined}
          label="Senha"
        />
        <Button type="submit" size="lg" loading={isSubmitting} style={{ width: '100%', height: 46, marginTop: 8 }}>
          {isSubmitting ? 'Entrando...' : 'Entrar'}
        </Button>
        {apiError && (
          <div style={{ backgroundColor: colors.danger[50], border: `1px solid ${colors.danger[100]}`, borderRadius: radius.md, padding: '10px 14px', marginTop: 16, fontSize: 13, color: colors.danger[600], textAlign: 'center' }}>
            {apiError}
          </div>
        )}
      </form>

      <p style={{ textAlign: 'center', fontSize: 14, color: colors.gray[500], marginTop: 24 }}>
        Ainda não tem conta?{' '}
        <Link to="/cadastro" style={{ color: colors.brand[600], fontWeight: fontWeight.semibold, textDecoration: 'none' }}>Cadastre-se grátis</Link>
      </p>

      <div style={{ marginTop: 24, padding: 14, backgroundColor: colors.bg, borderRadius: radius.md, border: `1px solid ${colors.border}` }}>
        <p style={{ fontSize: 12, color: colors.gray[400], marginBottom: 6, fontWeight: fontWeight.semibold }}>Credenciais de teste</p>
        <p style={{ fontSize: 12, color: colors.gray[500], margin: 0 }}>Tutor: bianca@email.com / 123456</p>
        <p style={{ fontSize: 12, color: colors.gray[500], margin: '2px 0 0' }}>Prestador: clinica@petfeliz.com / 123456</p>
      </div>
    </div>
  )
}

export default function LoginPage() {
  const isMobile = useMediaQuery('(max-width: 1023px)')

  return (
    <div style={{ minHeight: '100vh', backgroundColor: colors.bg }}>
      {isMobile ? (
        <div style={{ padding: '32px 20px 40px', maxWidth: 440, margin: '0 auto' }}>
          <Link to="/" style={{ textDecoration: 'none', display: 'inline-block', marginBottom: 32 }}>
            <BrandLogo size={28} colorText={colors.brand[900]} />
          </Link>
          <LoginForm />
        </div>
      ) : (
        <div style={{ display: 'flex', minHeight: '100vh' }}>
          <AuthBrandPanel />
          <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '40px 56px', backgroundColor: colors.bg }}>
            <LoginForm />
          </div>
        </div>
      )}
    </div>
  )
}