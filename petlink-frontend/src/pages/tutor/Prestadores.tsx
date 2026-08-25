import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { MessageCircle, Building, Navigation, ChevronRight, Search, SlidersHorizontal } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState } from '../../components/ui/EmptyState'
import { API_URL } from '../../api/axiosInstance'
import { prestadorService } from '../../api/prestadorService'
import type { PrestadorResponseDto } from '../../types'
import { Card } from '../../components/ui/Card'
import { Button } from '../../components/ui/Button'
import { Input, Select } from '../../components/ui/Input'
import { Skeleton } from '../../components/ui/Skeleton'
import { CategoryChip } from '../../components/ui/CategoryChip'
import { HScroll } from '../../components/ui/HScroll'
import { RatingPill } from '../../components/ui/RatingPill'
import { SearchBar } from '../../components/ui/SearchBar'
import { useHover } from '../../components/ui/useHover'
import { useIsMobile } from '../../hooks/useMediaQuery'
import { colors, radius, shadow, transition } from '../../theme/tokens'

const whatsappLink = (tel: string) =>
  `https://api.whatsapp.com/send?phone=55${tel.replace(/\D/g, '')}&text=${encodeURIComponent('Olá! Vi seu perfil no PetLink e gostaria de agendar um serviço.')}`

const tipoLabel: Record<string, string> = {
  CLINICA_VETERINARIA: 'Clínica Veterinária',
  VETERINARIO: 'Veterinário',
  PETSHOP: 'Pet Shop',
  PASSEADOR: 'Passeador',
  CRECHE_PET: 'Creche Pet',
  BANHO_E_TOSA: 'Banho e Tosa',
  PET_SITTER: 'Pet Sitter',
}

const categorias = [
  { label: 'Todos', icon: <Search size={14} />, filtro: '' },
  { label: 'Veterinário', icon: <Building size={14} />, filtro: 'Veterinário' },
  { label: 'Clínica', icon: <Building size={14} />, filtro: 'Clínica' },
  { label: 'Banho e Tosa', icon: <Building size={14} />, filtro: 'Banho' },
  { label: 'Passeio', icon: <Building size={14} />, filtro: 'Passeio' },
  { label: 'Creche', icon: <Building size={14} />, filtro: 'Creche' },
]

function PrestadorRow({ prestador: p, onOpen }: { prestador: PrestadorResponseDto; onOpen: () => void }) {
  const { hovered, onMouseEnter, onMouseLeave } = useHover()
  const isMobile = useIsMobile()
  const foto = isMobile ? 76 : 92

  return (
    <div
      onClick={onOpen}
      onMouseEnter={onMouseEnter}
      onMouseLeave={onMouseLeave}
      role="button"
      tabIndex={0}
      onKeyDown={e => { if (e.key === 'Enter') onOpen() }}
      style={{
        display: 'flex',
        alignItems: 'center',
        flexWrap: 'wrap',
        gap: 16,
        backgroundColor: colors.white,
        borderRadius: radius.lg,
        border: `1px solid ${hovered ? colors.gray[300] : colors.border}`,
        boxShadow: hovered ? shadow.sm : 'none',
        transition,
        padding: isMobile ? 12 : 16,
        cursor: 'pointer',
      }}
    >
      {p.fotoUrl ? (
        <img src={`${API_URL}${p.fotoUrl}`} alt={p.nomePrestador}
          style={{ width: foto, height: foto, borderRadius: radius.md, objectFit: 'cover', flexShrink: 0 }}
        />
      ) : (
        <div style={{
          width: foto, height: foto, borderRadius: radius.md, backgroundColor: colors.brand[50],
          display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0,
        }}>
          <Building size={isMobile ? 26 : 32} color={colors.brand[600]} />
        </div>
      )}

      <div style={{ flex: 1, minWidth: isMobile ? 0 : 240 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 3 }}>
          <p style={{ fontSize: 15.5, fontWeight: 700, color: colors.gray[900], margin: 0 }}>{p.nomePrestador}</p>
          <RatingPill value={p.avaliacaoMedia} />
        </div>

        <p style={{ fontSize: 13, color: colors.gray[500], margin: '0 0 6px', display: 'flex', alignItems: 'center', gap: 5, flexWrap: 'wrap' }}>
          {p.type && <b style={{ color: colors.gray[700], fontWeight: 600 }}>{tipoLabel[p.type] ?? p.type}</b>}
          {(p.bairro || p.cidade) && <span>· {[p.bairro, p.cidade].filter(Boolean).join(', ')}</span>}
          {p.distanciaKm != null && (
            <span style={{ color: colors.brand[600], fontWeight: 600 }}>· {p.distanciaKm.toFixed(1).replace('.', ',')} km</span>
          )}
        </p>

        {p.descricao && (
          <p style={{
            fontSize: 13, color: colors.gray[500], lineHeight: 1.5, margin: '0 0 8px',
            display: '-webkit-box', WebkitLineClamp: 1, WebkitBoxOrient: 'vertical', overflow: 'hidden',
          }}>
            {p.descricao}
          </p>
        )}

        {p.servicos && (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {p.servicos.split(',').map(s => s.trim()).filter(Boolean).slice(0, 4).map(s => (
              <span key={s} style={{ fontSize: 11.5, backgroundColor: colors.gray[100], color: colors.gray[600], padding: '2px 8px', borderRadius: 6, fontWeight: 500 }}>
                {s}
              </span>
            ))}
          </div>
        )}
      </div>

      <div onClick={e => e.stopPropagation()} style={isMobile
        ? { display: 'flex', gap: 8, width: '100%' }
        : { display: 'flex', flexDirection: 'column', gap: 8, width: 148, flexShrink: 0 }}
      >
        <Button onClick={onOpen} size="sm" style={isMobile ? { flex: 1 } : undefined}>Ver perfil <ChevronRight size={14} /></Button>
        {p.telefone && (
          <a href={whatsappLink(p.telefone)} target="_blank" rel="noopener noreferrer" style={{ textDecoration: 'none', flex: isMobile ? 1 : undefined }}>
            <Button variant="secondary" size="sm" style={{ width: isMobile ? '100%' : undefined }}><MessageCircle size={13} /> WhatsApp</Button>
          </a>
        )}
      </div>
    </div>
  )
}

type Ordem = 'avaliacao' | 'distancia' | 'nome'

export default function Prestadores() {
  const [params] = useSearchParams()
  const [prestadores, setPrestadores] = useState<PrestadorResponseDto[]>([])
  const [loading, setLoading] = useState(true)
  const [busca, setBusca] = useState(params.get('q') ?? '')
  const [servicoFiltro, setServicoFiltro] = useState(params.get('servico') ?? '')
  const [cidadeFiltro, setCidadeFiltro] = useState('')
  const [bairroFiltro, setBairroFiltro] = useState('')
  const [mostrarAvancados, setMostrarAvancados] = useState(false)
  const [ordem, setOrdem] = useState<Ordem>('avaliacao')

  const navigate = useNavigate()
  const [userLocation, setUserLocation] = useState<{ lat: number; lng: number } | null>(null)
  const [raio, setRaio] = useState(50)
  const [usarLocalizacao, setUsarLocalizacao] = useState(false)
  const [locationLoading, setLocationLoading] = useState(false)
  const [locationError, setLocationError] = useState('')

  useEffect(() => {
    prestadorService.listar().then(setPrestadores).catch(() => {}).finally(() => setLoading(false))
  }, [])

  const handleUsarLocalizacao = () => {
    if (!navigator.geolocation) {
      setLocationError('Geolocalização não disponível neste navegador')
      return
    }
    setLocationLoading(true)
    setLocationError('')
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setUserLocation({ lat: pos.coords.latitude, lng: pos.coords.longitude })
        setUsarLocalizacao(true)
        setOrdem('distancia')
        setLocationLoading(false)
      },
      () => {
        setLocationError('Não foi possível obter sua localização')
        setLocationLoading(false)
      },
      { enableHighAccuracy: true, timeout: 10000 },
    )
  }

  useEffect(() => {
    if (usarLocalizacao && userLocation) {
      setLoading(true)
      prestadorService.listarProximos(userLocation.lat, userLocation.lng, raio)
        .then(setPrestadores)
        .catch(() => {})
        .finally(() => setLoading(false))
    }
  }, [usarLocalizacao, userLocation, raio])

  const filtrados = [...prestadores]
    .filter(p => {
      const matchBusca = !busca || p.nomePrestador.toLowerCase().includes(busca.toLowerCase())
      const matchServico = !servicoFiltro || (p.servicos && p.servicos.toLowerCase().includes(servicoFiltro.toLowerCase()))
      const matchCidade = !cidadeFiltro || (p.cidade && p.cidade.toLowerCase().includes(cidadeFiltro.toLowerCase()))
      const matchBairro = !bairroFiltro || (p.bairro && p.bairro.toLowerCase().includes(bairroFiltro.toLowerCase()))
      return matchBusca && matchServico && matchCidade && matchBairro
    })
    .sort((a, b) => {
      if (ordem === 'distancia') return (a.distanciaKm ?? Infinity) - (b.distanciaKm ?? Infinity)
      if (ordem === 'nome') return a.nomePrestador.localeCompare(b.nomePrestador)
      return (b.avaliacaoMedia ?? 0) - (a.avaliacaoMedia ?? 0)
    })

  const temFiltros = Boolean(busca || servicoFiltro || cidadeFiltro || bairroFiltro)

  return (
    <DashboardLayout>
      <h1 style={{ fontSize: 22, fontWeight: 700, color: colors.gray[900], margin: '0 0 14px' }}>Explorar prestadores</h1>

      <div style={{ marginBottom: 10 }}>
        <SearchBar
          value={busca}
          onChange={setBusca}
          placeholder="Buscar por nome do prestador..."
        />
      </div>

      <div style={{ marginBottom: 10 }}>
        <HScroll gap={8}>
          {categorias.map(c => (
            <CategoryChip
              key={c.label}
              icon={c.icon}
              label={c.label}
              active={(c.filtro === '' && !servicoFiltro) || (c.filtro !== '' && servicoFiltro.toLowerCase().includes(c.filtro.toLowerCase()))}
              onClick={() => setServicoFiltro(c.filtro)}
            />
          ))}
          <CategoryChip
            icon={<SlidersHorizontal size={14} />}
            label={mostrarAvancados ? 'Menos filtros' : 'Mais filtros'}
            active={mostrarAvancados || cidadeFiltro !== '' || bairroFiltro !== ''}
            onClick={() => setMostrarAvancados(o => !o)}
          />
        </HScroll>
      </div>

      {mostrarAvancados && (
        <Card padding={16} style={{ marginBottom: 10 }}>
          <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
            <Input noMargin value={cidadeFiltro} onChange={e => setCidadeFiltro(e.target.value)} placeholder="Cidade" style={{ minWidth: 150 }} />
            <Input noMargin value={bairroFiltro} onChange={e => setBairroFiltro(e.target.value)} placeholder="Bairro" style={{ minWidth: 150 }} />
            <Select noMargin value={ordem} onChange={e => setOrdem(e.target.value as Ordem)} style={{ width: 170 }}>
              <option value="avaliacao">Ordenar: avaliação</option>
              <option value="distancia">Ordenar: distância</option>
              <option value="nome">Ordenar: nome</option>
            </Select>
            {temFiltros && (
              <Button variant="secondary" onClick={() => { setBusca(''); setServicoFiltro(''); setCidadeFiltro(''); setBairroFiltro('') }}>
                Limpar
              </Button>
            )}
          </div>
        </Card>
      )}

      <div style={{ display: 'flex', gap: 10, marginBottom: 18, flexWrap: 'wrap', alignItems: 'center' }}>
        <Button variant={usarLocalizacao ? 'secondary' : 'ghost'} size="sm" onClick={handleUsarLocalizacao} disabled={locationLoading}>
          <Navigation size={14} />
          {locationLoading ? 'Localizando...' : usarLocalizacao ? `Raio: ${raio} km` : 'Usar minha localização'}
        </Button>
        {usarLocalizacao && (
          <Select noMargin value={raio} onChange={e => setRaio(Number(e.target.value))} style={{ width: 110 }}>
            <option value={5}>5 km</option>
            <option value={10}>10 km</option>
            <option value={25}>25 km</option>
            <option value={50}>50 km</option>
            <option value={100}>100 km</option>
          </Select>
        )}
        {locationError && <span style={{ fontSize: 13, color: colors.danger[600] }}>{locationError}</span>}
        {!locationError && <span style={{ fontSize: 13, color: colors.gray[400], marginLeft: 'auto' }}>{filtrados.length} resultado(s)</span>}
      </div>

      {loading ? (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          {Array.from({ length: 5 }).map((_, i) => (
            <Card key={i} padding={16}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
                <Skeleton width={92} height={92} style={{ flexShrink: 0 }} />
                <div style={{ flex: 1 }}>
                  <div style={{ display: 'flex', gap: 10, marginBottom: 10 }}>
                    <Skeleton width={160} height={17} />
                    <Skeleton width={44} height={20} />
                  </div>
                  <Skeleton width="55%" height={12} style={{ marginBottom: 8 }} />
                  <Skeleton width="40%" height={11} />
                </div>
                <Skeleton width={148} height={60} style={{ flexShrink: 0 }} />
              </div>
            </Card>
          ))}
        </div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          {filtrados.map(p => (
            <PrestadorRow key={p.id} prestador={p} onOpen={() => navigate(`/prestadores/${p.id}`)} />
          ))}
          {filtrados.length === 0 && (
            <EmptyState
              icon={<Search size={26} />}
              title="Nenhum prestador encontrado"
              description="Tente outro termo de busca ou limpe os filtros para ver todos."
            >
              <Button
                variant="secondary"
                size="sm"
                onClick={() => { setBusca(''); setServicoFiltro(''); setCidadeFiltro(''); setBairroFiltro('') }}
              >
                Limpar filtros
              </Button>
            </EmptyState>
          )}
        </div>
      )}
    </DashboardLayout>
  )
}
