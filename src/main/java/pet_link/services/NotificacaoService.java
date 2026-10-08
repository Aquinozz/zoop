package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.NotificacaoDTO;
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

    private final NotificacaoRepository repository;
    private final UserRepository userRepository;

    /** Participa da transação de quem chama: se a ação for desfeita, o aviso também é. */
    @Transactional
    public void notificar(Users destinatario, String texto, String link) {
        if (destinatario == null) return;
        NotificacaoModel notificacao = new NotificacaoModel();
        notificacao.setDestinatario(destinatario);
        notificacao.setTexto(texto.length() > MAX_TEXTO ? texto.substring(0, MAX_TEXTO - 1) + "…" : texto);
        notificacao.setLink(link);
        notificacao.setCriadaEm(LocalDateTime.now());
        repository.save(notificacao);
    }

    @Transactional(readOnly = true)
    public List<NotificacaoDTO> listar(String email) {
        return repository.findTop30ByDestinatario_IdOrderByCriadaEmDesc(usuario(email).getId()).stream().map(NotificacaoDTO::new).toList();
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
