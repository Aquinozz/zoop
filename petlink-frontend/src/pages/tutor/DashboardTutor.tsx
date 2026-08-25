import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Calendar, ChevronRight, Clock, Dog, HeartHandshake, PawPrint, Scissors, Stethoscope, Store } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { useAuth } from '../../contexts/useAuth'
import { petService } from '../../api/petService'
import { agendamentoService } from '../../api/agendamentoService'
import { prestadorService } from '../../api/prestadorService'
import type { PetResponseDto, AgendamentoResponseDto, PrestadorResponseDto } from '../../types'
import { Card } from '../../components/ui/Card'
import { Button } from '../../components/ui/Button'
import { SectionHeader } from '../../components/ui/SectionHeader'
import { TextLink } from '../../components/ui/TextLink'
import { EspecieIcon } from '../../components/ui/EspecieIcon'
import { Skeleton } from '../../components/ui/Skeleton'
import { EmptyState } from '../../components/ui/EmptyState'
import { StatusBadge } from '../../components/ui/StatusBadge'
import { SearchBar } from '../../components/ui/SearchBar'
import { CategoryChip } from '../../components/ui/CategoryChip'
import { HScroll } from '../../components/ui/HScroll'
import { RatingPill } from '../../components/ui/RatingPill'
import { API_URL } from '../../api/axiosInstance'
import { colors, radius, shadow, transition } from '../../theme/tokens'

const formatData = (dt: string) => {
  try { return new Date(dt).toLocaleString('pt-BR', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }) } catch { return dt }
}

const tipoCurto = (t?: string) => {
  const map: Record<string, string> = {
    CLINICA_VETERINARIA: 'Clínica',
    VETERINARIO: 'Veterinário',
    PETSHOP: 'Pet shop',
    PASSEADOR: 'Passeador',
    CRECHE_PET: 'Creche',
    BANHO_E_TOSA: 'Banho e Tosa',
    PET_SITTER: 'Pet sitter',
  }
  return t ? map[t] ?? t : ''
}

const categorias = [
  { label: 'Veterinário', icon: <Stethoscope size={14} />, filtro: 'Veterinário' },
  { label: 'Clínica', icon: <HeartHandshake size={14} />, filtro: 'Clínica' },
  { label: 'Banho e Tosa', icon: <Scissors size={14} />, filtro: 'Banho' },
  { label: 'Passeio', icon: <Dog size={14} />, filtro: 'Passeio' },
  { label: 'Creche', icon: <PawPrint size={14} />, filtro: 'Creche' },
  { label: 'Pet shop', icon: <Store size={14} />, filtro: 'PetShop' },
]

function LojaCard({ p }: { p: PrestadorResponseDto }) {
  return (
    <Link to={`/prestadores/${p.id}`} style={{ textDecoration: 'none', flexShrink: 0, width: 172 }}>
      <div style={{
        backgroundColor: colors.white,
        border: `1px solid ${colors.border}`,
        borderRadius: radius.lg,
        padding: 12,
        cursor: 'pointer',
        transition,
        height: '100%',
      }}
      onMouseEnter={e => { (e.currentTarget as HTMLElement).style.borderColor = colors.brand[400]; (e.currentTarget as HTMLElement).style.boxShadow = shadow.sm }}
      onMouseLeave={e => { (e.currentTarget as HTMLElement).style.borderColor = colors.border; (e.currentTarget as HTMLElement).style.boxShadow = 'none' }}
      >
        {p.fotoUrl ? (
          <img src={`${API_URL}${p.fotoUrl}`} alt={p.nomePrestador}
            style={{ width: 56, height: 56, borderRadius: radius.md, objectFit: 'cover', display: 'block', marginBottom: 10 }} />
        ) : (
          <div style={{ width: 56, height: 56, borderRadius: radius.md, backgroundColor: colors.brand[50], display: 'flex', alignItems: 'center', justifyContent: 'center', color: colors.brand[600], marginBottom: 10 }}>
            <Store size={24} />
          </div>
        )}
        <p style={{ fontSize: 13.5, fontWeight: 700, color: colors.gray[900], margin: '0 0 6px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
          {p.nomePrestador}
        </p>
        <RatingPill value={p.avaliacaoMedia} />
        <p style={{ fontSize: 12, color: colors.gray[500], margin: '8px 0 0', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
          {[tipoCurto(p.type), p.distanciaKm != null ? `${p.distanciaKm.toFixed(1).replace('.', ',')} km` : null].filter(Boolean).join(' · ') || '\u00A0'}
        </p>
      </div>
    </Link>
  )
}

export default function DashboardTutor() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [pets, setPets] = useState<PetResponseDto[]>([])
  const [agendamentos, setAgendamentos] = useState<AgendamentoResponseDto[]>([])
  const [prestadores, setPrestadores] = useState<PrestadorResponseDto[]>([])
  const [loading, setLoading] = useState(true)
  const [busca, setBusca] = useState('')

  useEffect(() => {
    const email = user?.email
    Promise.all([
      petService.listar(),
      agendamentoService.listar(),
      prestadorService.listar(),
    ]).then(([petsData, agsData, prsData]) => {
      setPets(petsData.filter(p => p.tutor?.email === email))
      setAgendamentos(agsData.filter(a => a.tutor?.email === email))
      setPrestadores(prsData)
    }).catch(() => {}).finally(() => setLoading(false))
  }, [user?.email])

  const proximos = [...agendamentos]
    .sort((a, b) => new Date(a.dataHora).getTime() - new Date(b.dataHora).getTime())
    .slice(0, 3)

  const porDistancia = [...prestadores]
    .sort((a, b) => (a.distanciaKm ?? Infinity) - (b.distanciaKm ?? Infinity))
    .slice(0, 10)

  const bemAvaliados = [...prestadores]
    .sort((a, b) => (b.avaliacaoMedia ?? 0) - (a.avaliacaoMedia ?? 0))
    .slice(0, 10)

  const buscarEm = (params: Record<string, string>) => {
    const qs = new URLSearchParams(params).toString()
    navigate(qs ? `/tutor/prestadores?${qs}` : '/tutor/prestadores')
  }

  return (
    <DashboardLayout>
      <div style={{ marginBottom: 20 }}>
        <h1 style={{ fontSize: 22, fontWeight: 700, color: colors.gray[900], margin: '0 0 2px' }}>Olá, {user?.email?.split('@')[0]}</h1>
        <p style={{ fontSize: 14, color: colors.gray[500], margin: 0 }}>O que o seu pet precisa hoje?</p>
      </div>

      <div style={{ marginBottom: 16 }}>
        <SearchBar
          value={busca}
          onChange={setBusca}
          onSubmit={() => buscarEm(busca.trim() ? { q: busca.trim() } : {})}
          placeholder="Buscar veterinário, banho e tosa, passeador..."
        />
      </div>

      <div style={{ marginBottom: 28 }}>
        <HScroll gap={8}>
          {categorias.map(c => (
            <CategoryChip key={c.label} icon={c.icon} label={c.label} onClick={() => buscarEm({ servico: c.filtro })} />
          ))}
        </HScroll>
      </div>

      {loading ? (
        <Card padding={20} style={{ marginBottom: 24 }}>
          <Skeleton height={22} width={140} style={{ marginBottom: 16 }} />
          <HScroll gap={12}>
            {Array.from({ length: 5 }).map((_, i) => <Skeleton key={i} width={172} height={150} style={{ borderRadius: radius.lg, flexShrink: 0 }} />)}
          </HScroll>
        </Card>
      ) : (
        <>
          {porDistancia.length > 0 && (
            <div style={{ marginBottom: 24 }}>
              <SectionHeader title="Perto de você" action={<TextLink to="/tutor/prestadores">Ver todos</TextLink>} />
              <HScroll gap={12}>
                {porDistancia.map(p => <LojaCard key={p.id} p={p} />)}
              </HScroll>
            </div>
          )}

          {bemAvaliados.length > 0 && (
            <div style={{ marginBottom: 24 }}>
              <SectionHeader title="Bem avaliados" action={<TextLink to="/tutor/prestadores">Ver todos</TextLink>} />
              <HScroll gap={12}>
                {bemAvaliados.map(p => <LojaCard key={p.id} p={p} />)}
              </HScroll>
            </div>
          )}
        </>
      )}

      <div style={{ display: 'grid', gridTemplateColumns: '1fr', gap: 24, alignItems: 'start' }}>
        <Card padding={20}>
          <SectionHeader
            title="Próximos compromissos"
            action={agendamentos.length > 0 ? <TextLink to="/tutor/agendamentos">Ver todos</TextLink> : undefined}
          />
          {loading ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              {Array.from({ length: 2 }).map((_, i) => <Skeleton key={i} height={44} />)}
            </div>
          ) : proximos.length === 0 ? (
            <EmptyState
              icon={<Calendar size={24} />}
              title="Nenhum compromisso por aqui"
              description="Encontre um prestador e agende o próximo cuidado do seu pet."
            >
              <Link to="/tutor/prestadores" style={{ textDecoration: 'none' }}>
                <Button size="sm">Explorar prestadores</Button>
              </Link>
            </EmptyState>
          ) : (
            <div>
              {proximos.map(a => (
                <Link key={a.id} to="/tutor/agendamentos" style={{
                  textDecoration: 'none', display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12,
                  padding: '12px 12px', borderRadius: radius.md, marginBottom: 4, transition, cursor: 'pointer',
                }}
                onMouseEnter={e => { (e.currentTarget as HTMLElement).style.backgroundColor = colors.gray[50] }}
                onMouseLeave={e => { (e.currentTarget as HTMLElement).style.backgroundColor = 'transparent' }}
                >
                  <div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 3 }}>
                      <p style={{ fontSize: 14, fontWeight: 600, color: colors.gray[900], margin: 0 }}>{a.prestador?.nomePrestador}</p>
                      <StatusBadge status={a.status} />
                    </div>
                    <p style={{ fontSize: 12.5, color: colors.gray[500], margin: 0, display: 'flex', alignItems: 'center', gap: 5 }}>
                      <Clock size={12} /> {formatData(a.dataHora)} · {a.pet?.nome}
                    </p>
                  </div>
                  <ChevronRight size={16} color={colors.gray[300]} />
                </Link>
              ))}
            </div>
          )}
        </Card>

        {pets.length > 0 && (
          <Card padding={20}>
            <SectionHeader title="Seus pets" action={<TextLink to="/tutor/pets">Gerenciar</TextLink>} />
            <HScroll gap={10}>
              {pets.map(p => (
                <Link key={p.id} to="/tutor/pets" style={{ textDecoration: 'none', flexShrink: 0 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '8px 14px 8px 8px', borderRadius: radius.xl, border: `1px solid ${colors.border}`, backgroundColor: colors.white }}>
                    <div style={{ width: 32, height: 32, borderRadius: '50%', backgroundColor: colors.brand[50], display: 'flex', alignItems: 'center', justifyContent: 'center', color: colors.brand[600] }}>
                      <EspecieIcon especie={p.especie} size={17} />
                    </div>
                    <span style={{ fontSize: 13, fontWeight: 600, color: colors.gray[700] }}>{p.nome}</span>
                  </div>
                </Link>
              ))}
            </HScroll>
          </Card>
        )}
      </div>
    </DashboardLayout>
  )
}
