import { Link, useNavigate } from 'react-router-dom'
import { User, Mail, Lock } from 'lucide-react'
import { authService } from '../../api/authService'
import { BrandLogo } from '../../components/BrandLogo'
import { Button } from '../../components/ui/Button'
import { AuthField } from '../../components/auth/AuthField'
import { AuthBrandPanel } from '../../components/auth/AuthBrandPanel'
import { useMediaQuery } from '../../hooks/useMediaQuery'
import { colors, fontWeight, letterSpacing, lineHeight } from '../../theme/tokens'
import { useFormValidation } from '../../hooks/useFormValidation'
import { validationRules } from '../../hooks/useFormValidation'

function CadastroForm() {
  const navigate = useNavigate()

  const { values, errors, touched, isSubmitting, handleChange, handleBlur, handleSubmit } = useFormValidation(
    { nome: '', email: '', senha: '' },
    {
      nome: [validationRules.required(), validationRules.minLength(2), validationRules.maxLength(100)],
      email: [validationRules.required(), validationRules.email()],
      senha: [validationRules.required(), validationRules.minLength(6), validationRules.maxLength(100)],
    }
  )

  const handleSubmitForm = async (e: React.FormEvent) => {
    e.preventDefault()
await handleSubmit(async (formValues) => {
        try {
          await authService.register(formValues)
          navigate('/login')
        } catch {
          throw new Error('Erro ao cadastrar. Verifique os dados ou tente outro email.')
        }
      })
  }

  return (
    <div style={{ width: '100%', maxWidth: 400 }}>
      <p style={{ fontSize: 12, fontWeight: fontWeight.bold, letterSpacing: letterSpacing.wide, textTransform: 'uppercase', color: colors.brand[600], marginBottom: 12 }}>
        Crie sua conta
      </p>
      <h1 style={{ fontSize: 26, fontWeight: fontWeight.display, color: colors.gray[900], lineHeight: lineHeight.tight, marginBottom: 6 }}>
        Comece em menos de um minuto
      </h1>
      <p style={{ fontSize: 14, color: colors.gray[500], lineHeight: lineHeight.normal, marginBottom: 28 }}>
        Cadastre-se para encontrar profissionais e gerenciar seus pets.
      </p>

      <form onSubmit={handleSubmitForm}>
        <AuthField
          icon={<User size={17} />}
          type="text"
          placeholder="Seu nome"
          value={values.nome}
          onChange={(v) => handleChange('nome', v)}
          onBlur={() => handleBlur('nome')}
          autoComplete="name"
          error={touched.nome ? errors.nome : undefined}
          label="Nome completo"
        />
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
          placeholder="Sua senha (mín. 6 caracteres)"
          value={values.senha}
          onChange={(v) => handleChange('senha', v)}
          onBlur={() => handleBlur('senha')}
          autoComplete="new-password"
          error={touched.senha ? errors.senha : undefined}
          label="Senha"
        />
        <Button type="submit" size="lg" loading={isSubmitting} style={{ width: '100%', height: 46, marginTop: 8 }}>
          {isSubmitting ? 'Cadastrando...' : 'Cadastrar grátis'}
        </Button>
      </form>

      <p style={{ textAlign: 'center', fontSize: 14, color: colors.gray[500], marginTop: 24 }}>
        Já tem conta?{' '}
        <Link to="/login" style={{ color: colors.brand[600], fontWeight: fontWeight.semibold, textDecoration: 'none' }}>Entrar</Link>
      </p>
    </div>
  )
}

export default function CadastroPage() {
  const isMobile = useMediaQuery('(max-width: 1023px)')

  return (
    <div style={{ minHeight: '100vh', backgroundColor: colors.bg }}>
      {isMobile ? (
        <div style={{ padding: '32px 20px 40px', maxWidth: 440, margin: '0 auto' }}>
          <Link to="/" style={{ textDecoration: 'none', display: 'inline-block', marginBottom: 32 }}>
            <BrandLogo size={28} colorText={colors.brand[900]} />
          </Link>
          <CadastroForm />
        </div>
      ) : (
        <div style={{ display: 'flex', minHeight: '100vh' }}>
          <AuthBrandPanel />
          <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '40px 56px', backgroundColor: colors.bg }}>
            <CadastroForm />
          </div>
        </div>
      )}
    </div>
  )
}