package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.*;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.NotificacaoTipo;
import pet_link.enums.UserRole;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.*;
import pet_link.repositories.*;
import pet_link.utils.Disponibilidade;
import pet_link.utils.Intervalo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository repository;
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final NotificacaoService notificacaoService;

    private static final Map<AppointmentStatus, Set<AppointmentStatus>> TRANSICOES = new EnumMap<>(AppointmentStatus.class);

    static {
        TRANSICOES.put(AppointmentStatus.AGENDADO, Set.of(AppointmentStatus.CONFIRMADO, AppointmentStatus.CANCELADO));
        TRANSICOES.put(AppointmentStatus.CONFIRMADO, Set.of(AppointmentStatus.FINALIZADO, AppointmentStatus.CANCELADO, AppointmentStatus.NAO_COMPARECEU));
        TRANSICOES.put(AppointmentStatus.FINALIZADO, Set.of());
        TRANSICOES.put(AppointmentStatus.CANCELADO, Set.of());
        TRANSICOES.put(AppointmentStatus.NAO_COMPARECEU, Set.of());
    }

    /** Duração do atendimento, salvo em serviço cobrado por hora, em que o tutor escolhe até DURACAO_MAXIMA_MINUTOS. */
    static final int DURACAO_ATENDIMENTO_MINUTOS = 30;
    static final int DURACAO_MAXIMA_MINUTOS = 8 * 60;
    private static final Long SEM_AGENDAMENTO = -1L;
    private static final List<AppointmentStatus> STATUS_QUE_OCUPAM_HORARIO =
            List.of(AppointmentStatus.AGENDADO, AppointmentStatus.CONFIRMADO);

    private void validarHorarioLivre(Users prestador, LocalDateTime dataHora, int duracaoMinutos, String servico, Long ignorarId) {
        // Sem a trava, duas requisições simultâneas passariam pela checagem antes de qualquer uma salvar.
        userRepository.travarPorId(prestador.getId());

        LocalDateTime inicio = dataHora;
        LocalDateTime fim = dataHora.plusMinutes(duracaoMinutos);
        boolean ocupado = porServico(prestador.getPrestador(), servico)
                ? repository.existeConflitoDoServico(prestador.getId(), STATUS_QUE_OCUPAM_HORARIO, inicio, fim, servico.trim(), ignorarId)
                : repository.existeConflito(prestador.getId(), STATUS_QUE_OCUPAM_HORARIO, inicio, fim, ignorarId);
        if (ocupado) {
            throw new BadRequestException("Este horário já está ocupado para o profissional. Escolha outro horário.");
        }
    }

    /**
     * O horário fica ocupado só para o mesmo serviço quando o profissional atende serviços diferentes juntos (uma
     * consulta e um banho e tosa às 10h). Sem serviço escolhido, ou com a opção desligada, um atendimento ocupa o
     * horário inteiro.
     */
    private static boolean porServico(PrestadorModel perfil, String servico) {
        return perfil != null && perfil.isAtendeServicosJuntos() && servico != null && !servico.isBlank();
    }

    /**
     * Serviço cobrado por hora: o tutor escolhe de 30 minutos a 8 horas, de meia em meia hora (a grade de horários). Os
     * outros serviços duram 30 minutos.
     */
    static int duracaoDoAgendamento(PrestadorModel perfil, String servico, Integer pedida) {
        if (pedida == null || pedida == DURACAO_ATENDIMENTO_MINUTOS) return DURACAO_ATENDIMENTO_MINUTOS;
        boolean porHora = servico != null && perfil.getPrecos().stream()
                .anyMatch(preco -> preco.isPorHora() && preco.getServico().equalsIgnoreCase(servico));
        if (!porHora) {
            throw new BadRequestException("Só serviços cobrados por hora permitem escolher a duração.");
        }
        if (pedida < DURACAO_ATENDIMENTO_MINUTOS || pedida > DURACAO_MAXIMA_MINUTOS || pedida % DURACAO_ATENDIMENTO_MINUTOS != 0) {
            throw new BadRequestException("Escolha uma duração de 30 minutos a 8 horas, de meia em meia hora.");
        }
        return pedida;
    }

    /**
     * Serviço na grafia do profissional ("consulta " vira "Consulta"), para o mesmo serviço não escapar da regra
     * de horário. Sem serviço escolhido fica nulo; profissional sem lista de serviços aceita o texto como veio.
     */
    private static String servicoDoAgendamento(PrestadorModel perfil, String servico) {
        if (servico == null || servico.isBlank()) return null;
        if (Disponibilidade.servicos(perfil).isEmpty()) return servico.trim();
        return Disponibilidade.servicoOferecido(perfil, servico)
                .orElseThrow(() -> new BadRequestException("Escolha um dos serviços oferecidos pelo profissional."));
    }

    /**
     * Horários (HH:mm) já ocupados do profissional em um dia, incluindo os que ele propôs e o tutor ainda não respondeu.
     * Não expõe dados de quem agendou.
     */
    public List<String> horariosOcupados(Long prestadorId, LocalDate dia) {
        return horariosOcupados(prestadorId, dia, null);
    }

    /** Igual, para um serviço: se o profissional atende serviços diferentes juntos, só contam os do mesmo serviço. */
    public List<String> horariosOcupados(Long prestadorId, LocalDate dia, String servico) {
        LocalDateTime inicio = dia.atStartOfDay();
        LocalDateTime fim = dia.plusDays(1).atStartOfDay();
        Stream<Intervalo> ocupados = filtraPorServico(prestadorId, servico)
                ? Stream.concat(
                        repository.horariosOcupadosDoServico(prestadorId, STATUS_QUE_OCUPAM_HORARIO, inicio, fim, servico.trim()).stream(),
                        repository.horariosPropostosDoServico(prestadorId, STATUS_QUE_OCUPAM_HORARIO, inicio, fim, servico.trim()).stream())
                : Stream.concat(
                        repository.horariosOcupados(prestadorId, STATUS_QUE_OCUPAM_HORARIO, inicio, fim).stream(),
                        repository.horariosPropostos(prestadorId, STATUS_QUE_OCUPAM_HORARIO, inicio, fim).stream());
        return horas(ocupados);
    }

    /**
     * Horários (HH:mm) já confirmados pelo profissional em um dia. A tela de agendamento nem mostra esses; os outros
     * ocupados (aguardando confirmação ou propostos) aparecem cinza. Não expõe dados de quem agendou.
     */
    public List<String> horariosConfirmados(Long prestadorId, LocalDate dia) {
        return horariosConfirmados(prestadorId, dia, null);
    }

    /** Igual, para um serviço (mesma regra de horariosOcupados). */
    public List<String> horariosConfirmados(Long prestadorId, LocalDate dia, String servico) {
        List<AppointmentStatus> confirmado = List.of(AppointmentStatus.CONFIRMADO);
        LocalDateTime inicio = dia.atStartOfDay();
        LocalDateTime fim = dia.plusDays(1).atStartOfDay();
        List<Intervalo> confirmados = filtraPorServico(prestadorId, servico)
                ? repository.horariosOcupadosDoServico(prestadorId, confirmado, inicio, fim, servico.trim())
                : repository.horariosOcupados(prestadorId, confirmado, inicio, fim);
        return horas(confirmados.stream());
    }

    /** Blocos de 30 minutos (HH:mm) dos períodos: um atendimento das 10h às 11h aparece como 10:00 e 10:30. */
    private static List<String> horas(Stream<Intervalo> periodos) {
        return periodos
                .flatMap(Intervalo::blocos)
                .distinct()
                .sorted()
                .map(dataHora -> dataHora.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")))
                .toList();
    }

    /** Só busca o profissional quando veio um serviço (a tela sem serviço escolhido não precisa). */
    private boolean filtraPorServico(Long prestadorId, String servico) {
        if (servico == null || servico.isBlank()) return false;
        return userRepository.findById(prestadorId).map(user -> porServico(user.getPrestador(), servico)).orElse(false);
    }

    private Users usuarioAtual(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private boolean temRole(Users user, UserRole role) {
        return user.getRoles().stream().anyMatch(r -> r.getAuthority().equals(role.name()));
    }

    @Transactional
    public AppointmentResponseDTO criar(AppointmentRequestDTO dto, String email) {
        log.info("Iniciando criação de agendamento");

        Users tutor = usuarioAtual(email);

        if (dto.getTutorId() != null && !dto.getTutorId().equals(tutor.getId())) {
            throw new ForbiddenException("Só é possível agendar para a sua própria conta.");
        }

        Users prestador = userRepository.findById(dto.getPrestadorId())
                .orElseThrow(() -> new ResourceNotFoundException("Profissional com ID " + dto.getPrestadorId() + " não encontrado."));

        if (!temRole(prestador, UserRole.ROLE_PROFISSIONAL) || prestador.getPrestador() == null) {
            throw new BadRequestException("O usuário informado não é um profissional cadastrado.");
        }

        PetModel pet = petRepository.findById(dto.getPetId())
                .orElseThrow(() -> new ResourceNotFoundException("Pet com ID " + dto.getPetId() + " não encontrado."));

        if (pet.getTutor() == null || !pet.getTutor().getId().equals(tutor.getId())) {
            throw new ForbiddenException("O pet informado não pertence à sua conta.");
        }

        if (dto.getDataHora() == null || !dto.getDataHora().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("A data do agendamento deve ser uma data futura.");
        }

        if (!prestador.getPrestador().recebeAtendimentos()) {
            throw new BadRequestException("Este profissional não está recebendo agendamentos no momento.");
        }
        String servico = servicoDoAgendamento(prestador.getPrestador(), dto.getServico());
        int duracao = duracaoDoAgendamento(prestador.getPrestador(), servico, dto.getDuracaoMinutos());
        int semanas = dto.getRepetirSemanas() == null ? 1 : dto.getRepetirSemanas();
        List<LocalDateTime> datas = Stream.iterate(dto.getDataHora(), d -> d.plusWeeks(1)).limit(semanas).toList();
        if (semanas == 1) {
            Disponibilidade.exigirAtendimento(prestador.getPrestador(), dto.getDataHora(), duracao, servico);
            validarHorarioLivre(prestador, dto.getDataHora(), duracao, servico, SEM_AGENDAMENTO);
        } else {
            // Tudo ou nada: se uma das semanas não dá, nenhuma é criada e o tutor vê quais datas falharam.
            List<String> falhas = new ArrayList<>();
            for (LocalDateTime data : datas) {
                try {
                    Disponibilidade.exigirAtendimento(prestador.getPrestador(), data, duracao, servico);
                    validarHorarioLivre(prestador, data, duracao, servico, SEM_AGENDAMENTO);
                } catch (BadRequestException e) {
                    falhas.add(quando(data) + ": " + e.getMessage());
                }
            }
            if (!falhas.isEmpty()) {
                throw new BadRequestException("Não deu para repetir em todas as semanas. " + String.join(" ", falhas));
            }
        }

        boolean domiciliar = Boolean.TRUE.equals(dto.getAtendimentoDomiciliar());
        String endereco = dto.getEnderecoAtendimento();
        if (domiciliar && (endereco == null || endereco.isBlank())) {
            throw new BadRequestException("Informe o endereço do atendimento a domicílio.");
        }

        String serie = semanas > 1 ? UUID.randomUUID().toString() : null;
        List<AppointmentModel> criados = new ArrayList<>();
        for (LocalDateTime data : datas) {
            AppointmentModel appointment = new AppointmentModel();
            appointment.setTutor(tutor);
            appointment.setPet(pet);
            appointment.setPrestador(prestador);
            appointment.setDataHora(data);
            appointment.setStatus(AppointmentStatus.AGENDADO);
            appointment.setServico(servico);
            appointment.setDuracaoMinutos(duracao);
            appointment.setAtendimentoDomiciliar(domiciliar);
            appointment.setEnderecoAtendimento(endereco);
            appointment.setSerie(serie);
            if (domiciliar) {
                appointment.setLatitudeAtendimento(dto.getLatitudeAtendimento());
                appointment.setLongitudeAtendimento(dto.getLongitudeAtendimento());
            }
            criados.add(repository.save(appointment));
        }

        AppointmentModel salvo = criados.get(0);
        log.info("Agendamento criado com sucesso. ID: {} ({} semana(s))", salvo.getId(), semanas);
        String repeticao = semanas > 1 ? ", toda semana por " + semanas + " semanas" : "";
        notificacaoService.notificar(prestador, NotificacaoTipo.PEDIDO,
                tutor.getNome() + " pediu um agendamento de " + servicoDe(salvo) + " para " + quando(salvo) + repeticao + ".", "/profissional/agenda");

        return converterParaDTO(salvo);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponseDTO> listarTodos(String email) {
        return listarTodos(email, null, null);
    }

    /**
     * @param de  primeiro dia do período (inclusive); null = sem limite inicial
     * @param ate último dia do período (inclusive); null = sem limite final
     */
    // Em transação: o pet vem pelo agendamento, e a ficha (vacinas) só carrega com a sessão aberta.
    @Transactional(readOnly = true)
    public List<AppointmentResponseDTO> listarTodos(String email, LocalDate de, LocalDate ate) {
        Users current = usuarioAtual(email);
        boolean semPeriodo = de == null && ate == null;
        LocalDateTime inicio = de != null ? de.atStartOfDay() : LocalDate.of(1970, 1, 1).atStartOfDay();
        LocalDateTime fim = ate != null ? ate.plusDays(1).atStartOfDay() : LocalDate.of(9999, 1, 1).atStartOfDay();

        List<AppointmentModel> appointments;
        if (temRole(current, UserRole.ROLE_ADMIN)) {
            appointments = semPeriodo ? repository.findAll()
                    : repository.findByDataHoraGreaterThanEqualAndDataHoraLessThan(inicio, fim);
        } else if (temRole(current, UserRole.ROLE_PROFISSIONAL)) {
            appointments = semPeriodo ? repository.findByPrestador_Id(current.getId())
                    : repository.findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(current.getId(), inicio, fim);
        } else if (temRole(current, UserRole.ROLE_TUTOR)) {
            appointments = semPeriodo ? repository.findByTutor_Id(current.getId())
                    : repository.findByTutor_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(current.getId(), inicio, fim);
        } else {
            throw new ForbiddenException("Usuário sem permissão para listar agendamentos.");
        }

        return appointments.stream()
                .map(this::converterParaDTO)
                .toList();
    }

    @Transactional
    public void deletar(Long id, String email) {
        Users current = usuarioAtual(email);
        AppointmentModel appointment = appointmentDoTutorOuAdmin(id, current);
        // Ativo se cancela (avisando o profissional); finalizado fica no histórico, nos relatórios e na avaliação.
        if (appointment.getStatus() != AppointmentStatus.CANCELADO) {
            throw new BadRequestException("Só é possível excluir agendamentos cancelados.");
        }
        repository.delete(appointment);
        log.info("Agendamento ID {} deletado com sucesso.", id);
    }

    @Transactional
    public AppointmentResponseDTO atualizar(Long id, AppointmentRequestDTO dto, String email) {
        log.info("Atualizando agendamento ID {}", id);

        Users current = usuarioAtual(email);
        AppointmentModel appointment = appointmentDoTutorOuAdmin(id, current);

        if (!STATUS_QUE_OCUPAM_HORARIO.contains(appointment.getStatus())) {
            throw new BadRequestException("Agendamentos concluídos ou cancelados não podem ser alterados.");
        }
        if (dto.getDataHora() != null && !dto.getDataHora().equals(appointment.getDataHora()) && !temRole(current, UserRole.ROLE_ADMIN)) {
            exigirPrazoDoTutor(appointment, "remarcar");
        }

        if (dto.getDataHora() != null) {
            if (!dto.getDataHora().isAfter(LocalDateTime.now())) {
                throw new BadRequestException("A nova data do agendamento deve ser uma data futura.");
            }
            // Horário novo escolhido pelo tutor, com ou sem proposta pendente: o profissional precisa confirmar de novo.
            if (!dto.getDataHora().equals(appointment.getDataHora())) {
                // Escolher exatamente o horário proposto equivale a aceitar a proposta: já fica confirmado.
                boolean escolheuOProposto = dto.getDataHora().equals(appointment.getDataHoraProposta());
                limparProposta(appointment);
                appointment.setStatus(escolheuOProposto ? AppointmentStatus.CONFIRMADO : AppointmentStatus.AGENDADO);
            }
            appointment.setDataHora(dto.getDataHora());
        }

        if (dto.getPetId() != null) {
            PetModel pet = petRepository.findById(dto.getPetId())
                    .orElseThrow(() -> new ResourceNotFoundException("Pet com ID " + dto.getPetId() + " não encontrado."));
            if (pet.getTutor() == null || !pet.getTutor().getId().equals(current.getId())) {
                throw new ForbiddenException("O pet informado não pertence à sua conta.");
            }
            appointment.setPet(pet);
        }

        // O profissional não muda na remarcação: um prestadorId no corpo é ignorado.
        if (dto.getDataHora() != null && appointment.getPrestador() != null) {
            if (appointment.getPrestador().getPrestador() != null) {
                Disponibilidade.exigirAtendimento(appointment.getPrestador().getPrestador(), appointment.getDataHora(), appointment.getDuracaoMinutos(), appointment.getServico());
            }
            validarHorarioLivre(appointment.getPrestador(), appointment.getDataHora(), appointment.getDuracaoMinutos(), appointment.getServico(), appointment.getId());
        }

        if (dto.getAtendimentoDomiciliar() != null) {
            boolean domiciliar = dto.getAtendimentoDomiciliar();
            String endereco = dto.getEnderecoAtendimento() != null ? dto.getEnderecoAtendimento() : appointment.getEnderecoAtendimento();
            if (domiciliar && (endereco == null || endereco.isBlank())) {
                throw new BadRequestException("Informe o endereço do atendimento a domicílio.");
            }
            appointment.setAtendimentoDomiciliar(domiciliar);
            appointment.setEnderecoAtendimento(endereco);
            if (!domiciliar) {
                appointment.setLatitudeAtendimento(null);
                appointment.setLongitudeAtendimento(null);
            } else if (dto.getLatitudeAtendimento() != null && dto.getLongitudeAtendimento() != null) {
                appointment.setLatitudeAtendimento(dto.getLatitudeAtendimento());
                appointment.setLongitudeAtendimento(dto.getLongitudeAtendimento());
            }
        } else if (dto.getEnderecoAtendimento() != null) {
            appointment.setEnderecoAtendimento(dto.getEnderecoAtendimento());
        }

        AppointmentModel salvo = repository.save(appointment);
        log.info("Agendamento ID {} atualizado com sucesso.", salvo.getId());
        if (dto.getDataHora() != null && salvo.getTutor() != null) {
            notificacaoService.notificar(salvo.getPrestador(), NotificacaoTipo.REMARCACAO,
                    salvo.getTutor().getNome() + " remarcou " + servicoDe(salvo) + " para " + quando(salvo) + ".", "/profissional/agenda");
        }

        return converterParaDTO(salvo);
    }

    @Transactional
    public AppointmentResponseDTO atualizarStatus(Long id, String status, String email) {
        return atualizarStatus(id, status, false, email);
    }

    /** Com {@code serie}, aplica também aos próximos agendamentos da mesma série que estão no mesmo status. */
    @Transactional
    public AppointmentResponseDTO atualizarStatus(Long id, String status, boolean serie, String email) {
        Users current = usuarioAtual(email);
        AppointmentModel appointment = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agendamento com ID " + id + " não encontrado."));

        AppointmentStatus novoStatus;
        try {
            novoStatus = AppointmentStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Status inválido: " + status + ". Use: AGENDADO, CONFIRMADO, FINALIZADO, CANCELADO ou NAO_COMPARECEU");
        }

        validarTransicao(appointment, novoStatus, current);

        List<AppointmentModel> alvos = new ArrayList<>(List.of(appointment));
        if (serie && appointment.getSerie() != null) {
            AppointmentStatus atual = appointment.getStatus();
            for (AppointmentModel proximo : repository.findBySerieAndDataHoraGreaterThanEqualOrderByDataHoraAsc(appointment.getSerie(), appointment.getDataHora())) {
                if (!proximo.getId().equals(appointment.getId()) && proximo.getStatus() == atual) {
                    validarTransicao(proximo, novoStatus, current);
                    alvos.add(proximo);
                }
            }
        }
        for (AppointmentModel alvo : alvos) {
            alvo.setStatus(novoStatus);
            // Confirmado no horário original, concluído ou cancelado: a proposta de outro horário deixa de valer.
            limparProposta(alvo);
        }
        AppointmentModel salvo = repository.save(appointment);
        repository.saveAll(alvos.subList(1, alvos.size()));
        log.info("Status do agendamento ID {} atualizado para {} ({} da série)", id, status, alvos.size());
        avisarMudancaDeStatus(salvo, novoStatus, current, alvos.size());

        return converterParaDTO(salvo);
    }

    /**
     * O profissional sugere outro horário (imprevisto, agenda mudou...). O horário atual continua valendo
     * e o sugerido fica reservado até o tutor aceitar, escolher outro ou cancelar.
     */
    @Transactional
    public AppointmentResponseDTO proporHorario(Long id, PropostaHorarioDTO dto, String email) {
        Users current = usuarioAtual(email);
        AppointmentModel appointment = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agendamento com ID " + id + " não encontrado."));

        if (!ehPrestadorDono(appointment, current)) {
            throw new ForbiddenException("Só o profissional do atendimento pode propor outro horário.");
        }
        if (!STATUS_QUE_OCUPAM_HORARIO.contains(appointment.getStatus())) {
            throw new BadRequestException("Agendamentos concluídos ou cancelados não podem ser alterados.");
        }

        LocalDateTime novoHorario = dto.getDataHora();
        if (novoHorario == null || !novoHorario.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("O novo horário deve ser uma data futura.");
        }
        if (novoHorario.equals(appointment.getDataHora())) {
            throw new BadRequestException("Escolha um horário diferente do atual.");
        }
        if (appointment.getPrestador().getPrestador() != null) {
            Disponibilidade.exigirAtendimento(appointment.getPrestador().getPrestador(), novoHorario, appointment.getDuracaoMinutos(), appointment.getServico());
        }
        validarHorarioLivre(appointment.getPrestador(), novoHorario, appointment.getDuracaoMinutos(), appointment.getServico(), appointment.getId());

        String motivo = dto.getMotivo() == null || dto.getMotivo().isBlank() ? null : dto.getMotivo().trim();
        appointment.setDataHoraProposta(novoHorario);
        appointment.setMotivoProposta(motivo);

        AppointmentModel salvo = repository.save(appointment);
        log.info("Novo horário proposto para o agendamento ID {}", id);
        if (salvo.getTutor() != null) {
            notificacaoService.notificar(salvo.getTutor(), NotificacaoTipo.REMARCACAO,
                    nomeDoPrestador(salvo.getPrestador()) + " propôs mudar " + servicoDe(salvo) + " de " + quando(salvo)
                            + " para " + quando(novoHorario) + ". Aceite ou escolha outro horário.", "/tutor/agendamentos");
        }

        return converterParaDTO(salvo);
    }

    /** O tutor aceita o horário proposto: o atendimento passa para o novo horário e já fica confirmado. */
    @Transactional
    public AppointmentResponseDTO aceitarProposta(Long id, String email) {
        Users current = usuarioAtual(email);
        AppointmentModel appointment = appointmentDoTutorOuAdmin(id, current);

        LocalDateTime proposta = appointment.getDataHoraProposta();
        if (proposta == null || !STATUS_QUE_OCUPAM_HORARIO.contains(appointment.getStatus())) {
            throw new BadRequestException("Este agendamento não tem um novo horário aguardando resposta.");
        }
        if (!proposta.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("O horário proposto já passou. Escolha outro horário.");
        }
        // Entre a proposta e o aceite o profissional pode ter mudado a agenda ou bloqueado a data.
        if (appointment.getPrestador().getPrestador() != null) {
            Disponibilidade.exigirAtendimento(appointment.getPrestador().getPrestador(), proposta, appointment.getDuracaoMinutos(), appointment.getServico());
        }
        validarHorarioLivre(appointment.getPrestador(), proposta, appointment.getDuracaoMinutos(), appointment.getServico(), appointment.getId());

        appointment.setDataHora(proposta);
        appointment.setStatus(AppointmentStatus.CONFIRMADO);
        limparProposta(appointment);

        AppointmentModel salvo = repository.save(appointment);
        log.info("Novo horário aceito no agendamento ID {}", id);
        if (salvo.getTutor() != null) {
            notificacaoService.notificar(salvo.getPrestador(), NotificacaoTipo.CONFIRMACAO,
                    salvo.getTutor().getNome() + " aceitou o novo horário: " + servicoDe(salvo) + " em " + quando(salvo) + ".", "/profissional/agenda");
        }

        return converterParaDTO(salvo);
    }

    private static void limparProposta(AppointmentModel agendamento) {
        agendamento.setDataHoraProposta(null);
        agendamento.setMotivoProposta(null);
    }

    /**
     * Exclusão da conta: os atendimentos ainda por vir são cancelados e a outra parte é avisada.
     * Os passados ficam como estão, no histórico e nos relatórios de quem continua no site.
     */
    @Transactional
    public void cancelarFuturosDe(Users usuario) {
        LocalDateTime agora = LocalDateTime.now();
        Stream.concat(repository.findByTutor_Id(usuario.getId()).stream(), repository.findByPrestador_Id(usuario.getId()).stream())
                .filter(agendamento -> STATUS_QUE_OCUPAM_HORARIO.contains(agendamento.getStatus()) && agendamento.getDataHora().isAfter(agora))
                .forEach(agendamento -> {
                    agendamento.setStatus(AppointmentStatus.CANCELADO);
                    limparProposta(agendamento);
                    avisarMudancaDeStatus(agendamento, AppointmentStatus.CANCELADO, usuario);
                });
    }

    /** Exclusão da conta do tutor: o endereço das visitas a domicílio sai de todos os agendamentos, inclusive dos passados. */
    @Transactional
    public void apagarEnderecosDe(Users tutor) {
        repository.findByTutor_Id(tutor.getId()).forEach(agendamento -> {
            agendamento.setEnderecoAtendimento(null);
            agendamento.setLatitudeAtendimento(null);
            agendamento.setLongitudeAtendimento(null);
        });
    }

    private boolean ehPrestadorDono(AppointmentModel appointment, Users current) {
        return temRole(current, UserRole.ROLE_PROFISSIONAL)
                && appointment.getPrestador() != null
                && appointment.getPrestador().getId().equals(current.getId());
    }

    private static String nomeDoPrestador(Users prestador) {
        return prestador.getPrestador() != null ? prestador.getPrestador().getNome() : prestador.getNome();
    }

    /** Avisa a outra parte: o tutor quando o profissional age, e o profissional quando o tutor cancela. */
    private void avisarMudancaDeStatus(AppointmentModel agendamento, AppointmentStatus status, Users autor) {
        avisarMudancaDeStatus(agendamento, status, autor, 1);
    }

    private void avisarMudancaDeStatus(AppointmentModel agendamento, AppointmentStatus status, Users autor, int quantos) {
        Users tutor = agendamento.getTutor();
        Users prestador = agendamento.getPrestador();
        if (tutor == null || prestador == null) return;
        String nomePrestador = nomeDoPrestador(prestador);
        String oQue = servicoDe(agendamento) + " de " + quando(agendamento) + (quantos > 1 ? " e os " + (quantos - 1) + " seguintes da série" : "");
        boolean foiOTutor = autor.getId().equals(tutor.getId());
        switch (status) {
            case CONFIRMADO -> notificacaoService.notificar(tutor, NotificacaoTipo.CONFIRMACAO, nomePrestador + " confirmou " + oQue + ".", "/tutor/agendamentos");
            case FINALIZADO -> notificacaoService.notificar(tutor, NotificacaoTipo.CONCLUSAO, nomePrestador + " concluiu " + oQue + ". Que tal avaliar o atendimento?", "/tutor/historico");
            case NAO_COMPARECEU -> notificacaoService.notificar(tutor, NotificacaoTipo.CANCELAMENTO,
                    nomePrestador + " registrou que o atendimento de " + oQue + " não aconteceu porque o pet não compareceu.", "/tutor/historico");
            case CANCELADO -> {
                if (foiOTutor) notificacaoService.notificar(prestador, NotificacaoTipo.CANCELAMENTO, tutor.getNome() + " cancelou " + oQue + ".", "/profissional/agenda");
                else notificacaoService.notificar(tutor, NotificacaoTipo.CANCELAMENTO, nomePrestador + " cancelou " + oQue + ".", "/tutor/agendamentos");
            }
            default -> { }
        }
    }

    private static String servicoDe(AppointmentModel agendamento) {
        return agendamento.getServico() == null || agendamento.getServico().isBlank() ? "atendimento" : agendamento.getServico();
    }

    private static String quando(AppointmentModel agendamento) {
        return quando(agendamento.getDataHora());
    }

    private static String quando(LocalDateTime dataHora) {
        return dataHora.format(DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm"));
    }

    private void validarTransicao(AppointmentModel appointment, AppointmentStatus novo, Users current) {
        AppointmentStatus atual = appointment.getStatus();

        if (atual.equals(novo)) {
            throw new BadRequestException("O agendamento já está como " + atual + ".");
        }

        if (!TRANSICOES.getOrDefault(atual, Set.of()).contains(novo)) {
            throw new BadRequestException("Transição de status inválida de " + atual + " para " + novo + ".");
        }

        // Sem isso o atendimento podia ser concluído (e avaliado pelo tutor) antes de acontecer.
        if (novo == AppointmentStatus.FINALIZADO && appointment.getDataHora().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Só é possível finalizar o atendimento a partir do horário marcado (" + quando(appointment) + ").");
        }
        if (novo == AppointmentStatus.NAO_COMPARECEU && appointment.getDataHora().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Só é possível registrar a falta depois do horário marcado (" + quando(appointment) + ").");
        }

        if (temRole(current, UserRole.ROLE_ADMIN)) {
            return;
        }

        // O profissional finaliza no dia do atendimento (no balcão, ao fim do dia). Depois do dia só dá para cancelar ou
        // propor outro horário; se alguém esqueceu de finalizar, a equipe (admin) corrige.
        if (novo == AppointmentStatus.FINALIZADO && !appointment.getDataHora().toLocalDate().equals(LocalDate.now())) {
            throw new BadRequestException("Só é possível finalizar no dia do atendimento (" + quando(appointment)
                    + "). Depois do dia, cancele ou proponha outro horário.");
        }

        boolean ehPrestadorDono = ehPrestadorDono(appointment, current);
        boolean ehTutorDono = temRole(current, UserRole.ROLE_TUTOR)
                && appointment.getTutor() != null
                && appointment.getTutor().getId().equals(current.getId());

        boolean pode = switch (novo) {
            case CONFIRMADO, FINALIZADO, NAO_COMPARECEU -> ehPrestadorDono;
            case CANCELADO -> ehPrestadorDono || ehTutorDono;
            default -> false;
        };

        if (!pode) {
            throw new ForbiddenException("Você não tem permissão para realizar esta ação neste agendamento.");
        }
        if (novo == AppointmentStatus.CANCELADO && !ehPrestadorDono) {
            exigirPrazoDoTutor(appointment, "cancelar");
        }
    }

    /**
     * Prazo de cancelamento do profissional: um atendimento já confirmado só é cancelado ou remarcado pelo tutor até X horas
     * antes. Pedido ainda não confirmado sai livre. Depois do prazo, o tutor combina pelo chat e o profissional cancela.
     */
    private static void exigirPrazoDoTutor(AppointmentModel appointment, String acao) {
        if (appointment.getStatus() != AppointmentStatus.CONFIRMADO || appointment.getPrestador() == null
                || appointment.getPrestador().getPrestador() == null) return;
        Integer horas = appointment.getPrestador().getPrestador().getAntecedenciaCancelamentoHoras();
        if (horas == null || horas <= 0) return;
        if (LocalDateTime.now().plusHours(horas).isAfter(appointment.getDataHora())) {
            throw new BadRequestException("Este profissional aceita " + acao + " pelo app até " + horas + (horas == 1 ? " hora" : " horas")
                    + " antes do atendimento. Fale com ele pelo chat.");
        }
    }

    private AppointmentModel appointmentDoTutorOuAdmin(Long id, Users current) {
        if (temRole(current, UserRole.ROLE_ADMIN)) {
            return repository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Agendamento com ID " + id + " não encontrado."));
        }
        return repository.findByIdAndTutor_Id(id, current.getId())
                .orElseThrow(() -> new ForbiddenException("Você não tem permissão para acessar este agendamento."));
    }

    private AppointmentResponseDTO converterParaDTO(AppointmentModel model) {
        AppointmentResponseDTO response = new AppointmentResponseDTO();
        response.setId(model.getId());
        response.setDataHora(model.getDataHora());
        response.setStatus(model.getStatus().name());
        response.setServico(model.getServico());
        response.setAtendimentoDomiciliar(Boolean.TRUE.equals(model.getAtendimentoDomiciliar()));
        response.setEnderecoAtendimento(model.getEnderecoAtendimento());
        response.setLatitudeAtendimento(model.getLatitudeAtendimento());
        response.setLongitudeAtendimento(model.getLongitudeAtendimento());
        response.setDataHoraProposta(model.getDataHoraProposta());
        response.setMotivoProposta(model.getMotivoProposta());
        response.setDuracaoMinutos(model.getDuracaoMinutos());
        response.setSerie(model.getSerie());

        if (model.getTutor() != null) {
            response.setTutor(new TutorResponseDTO(model.getTutor()));
        }
        if (model.getPet() != null) {
            response.setPet(new PetResponseDTO(model.getPet()));
        }
        if (model.getPrestador() != null) {
            response.setPrestador(PrestadorResumoDTO.de(model.getPrestador()));
        }

        return response;
    }
}