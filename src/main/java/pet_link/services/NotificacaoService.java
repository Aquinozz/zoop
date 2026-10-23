package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import pet_link.dtos.NotificacaoDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.enums.NotificacaoTipo;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.NotificacaoModel;
import pet_link.models.Users;
import pet_link.repositories.NotificacaoRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.List;

/** Avisos dentro do site. Os outros serviços chamam `notificar` quando algo acontece com alguém. */
@Service
@RequiredArgsConstructor
public class NotificacaoService {

    private static final int MAX_TEXTO = 300;
    private static final int MAX_PAGINA = 50;

    private final NotificacaoRepository repository;
    private final UserRepository userRepository;

    /** Aviso que não é de atendimento (senha, comunidade, assinatura, avaliação): tipo OUTRO. */
    @Transactional
    public void notificar(Users destinatario, String texto, String link) {
        notificar(destinatario, NotificacaoTipo.OUTRO, texto, link);
    }

    /** Participa da transação de quem chama: se a ação for desfeita, o aviso também é. */
    @Transactional
    public void notificar(Users destinatario, NotificacaoTipo tipo, String texto, String link) {
        if (destinatario == null) return;
        NotificacaoModel notificacao = new NotificacaoModel();
        notificacao.setDestinatario(destinatario);
        notificacao.setTipo(tipo == null ? NotificacaoTipo.OUTRO : tipo);
        notificacao.setTexto(texto.length() > MAX_TEXTO ? texto.substring(0, MAX_TEXTO - 1) + "…" : texto);
        notificacao.setLink(link);
        notificacao.setCriadaEm(LocalDateTime.now());
        repository.save(notificacao);
    }

    @Transactional(readOnly = true)
    public List<NotificacaoDTO> listar(String email) {
        return repository.findTop30ByDestinatario_IdOrderByCriadaEmDesc(usuario(email).getId()).stream().map(NotificacaoDTO::new).toList();
    }

    /** Histórico completo, da mais nova para a mais antiga. */
    @Transactional(readOnly = true)
    public PaginaDTO<NotificacaoDTO> todas(String email, int page, int size) {
        return PaginaDTO.de(repository.findByDestinatario_Id(usuario(email).getId(),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGINA), Sort.by(Sort.Direction.DESC, "criadaEm"))), NotificacaoDTO::new);
    }

    /** Só apaga notificações do próprio usuário. */
    @Transactional
    public void apagar(String email, Long id) {
        if (repository.deleteByIdAndDestinatario_Id(id, usuario(email).getId()) == 0) {
            throw new ResourceNotFoundException("Notificação não encontrada.");
        }
    }

    @Transactional
    public void apagarTodas(String email) {
        repository.apagarTodas(usuario(email).getId());
    }

    @Transactional(readOnly = true)
    public long naoLidas(String email) {
        return repository.countByDestinatario_IdAndLidaEmIsNull(usuario(email).getId());
    }

    @Transactional
    public void marcarTodasLidas(String email) {
        repository.marcarTodasLidas(usuario(email).getId(), LocalDateTime.now());
    }

    private Users usuario(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }
}
