package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.ChatDTO;
import pet_link.dtos.ComunidadeDTO;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.ArquivoModel;
import pet_link.models.ConversaModel;
import pet_link.models.MensagemModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.ConversaRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int MAX_TEXTO = 2000;
    private static final int MAX_PREVIA = 120;
    /** Pasta das fotos do chat; fica fora do acesso público de /uploads. */
    private static final String PASTA = "chat";
    /** Só nomes gerados aqui (UUID + extensão), o que também impede caminhos como "../". */
    private static final Pattern ARQUIVO = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png|webp)");

    private final ConversaRepository conversaRepository;
    private final MensagemRepository mensagemRepository;
    private final UserRepository userRepository;
    private final ArquivoService arquivoService;
    private final AppointmentRepository appointmentRepository;


    @Transactional(readOnly = true)
    public List<ChatDTO.Conversa> conversas(String email) {
        Users eu = usuario(email);
        Map<Long, Long> naoLidas = naoLidasPorConversa(eu);
        return conversaRepository.findDoUsuario(eu.getId()).stream()
                .map(conversa -> paraDTO(conversa, eu, naoLidas.getOrDefault(conversa.getId(), 0L)))
                .toList();
    }

    /**
     * O tutor abre conversa com qualquer profissional disponível; o profissional, só com tutores que têm
     * agendamento com ele. Abrir de novo devolve a conversa que já existe.
     */
    @Transactional
    public ChatDTO.Conversa iniciar(String email, Long prestadorId, Long tutorId) {
        Users eu = usuario(email);
        Users tutor, prestador;
        if (eu.getPrestador() != null) {
            if (tutorId == null) throw new BadRequestException("Informe o tutor da conversa.");
            if (!appointmentRepository.existsByTutor_IdAndPrestador_Id(tutorId, eu.getId())) {
                throw new ForbiddenException("Você só pode iniciar conversa com tutores que têm agendamento com você.");
            }
            tutor = userRepository.findById(tutorId).orElseThrow(() -> new ResourceNotFoundException("Tutor não encontrado."));
            prestador = eu;
        } else {
            if (prestadorId == null) throw new BadRequestException("Informe o profissional da conversa.");
            tutor = eu;
            prestador = userRepository.findById(prestadorId)
                    .filter(user -> user.getPrestador() != null)
                    .orElseThrow(() -> new ResourceNotFoundException("Profissional não encontrado."));
            if (!prestador.getPrestador().recebeAtendimentos()) {
                throw new BadRequestException("Este profissional não está recebendo mensagens no momento.");
            }
        }

        ConversaModel conversa = conversaRepository.findByTutor_IdAndPrestador_Id(tutor.getId(), prestador.getId()).orElseGet(() -> {
            LocalDateTime agora = LocalDateTime.now();
            ConversaModel nova = new ConversaModel();
            nova.setTutor(tutor);
            nova.setPrestador(prestador);
            nova.setCriadaEm(agora);
            nova.setAtualizadaEm(agora);
            nova.setTutorLeuEm(agora);
            nova.setPrestadorLeuEm(agora);
            return conversaRepository.save(nova);
        });
        return paraDTO(conversa, eu, 0);
    }

    /** Bloqueia a conversa para os dois lados, ou desbloqueia (só quem bloqueou). */
    @Transactional
    public ChatDTO.Conversa definirBloqueio(String email, Long conversaId, boolean bloquear) {
        Users eu = usuario(email);
        ConversaModel conversa = conversaDe(conversaId, eu);
        if (bloquear) {
            if (conversa.getBloqueadaPor() == null) conversa.setBloqueadaPor(eu);
        } else if (conversa.getBloqueadaPor() != null) {
            if (!conversa.getBloqueadaPor().getId().equals(eu.getId())) {
                throw new ForbiddenException("Só quem bloqueou a conversa pode desbloquear.");
            }
            conversa.setBloqueadaPor(null);
        }
        return paraDTO(conversa, eu, 0);
    }

    /**
     * Mensagens depois de `depoisDe`, ou as mais recentes quando ele é nulo; ler marca a conversa como lida.
     */
    @Transactional
    public List<ChatDTO.Mensagem> mensagens(String email, Long conversaId, Long depoisDe) {
        Users eu = usuario(email);
        ConversaModel conversa = conversaDe(conversaId, eu);
        // ponytail: a primeira carga traz só as 100 últimas; paginar para trás quando alguma conversa passar disso.
        List<MensagemModel> lista = depoisDe != null
                ? mensagemRepository.findByConversa_IdAndIdGreaterThanOrderByIdAsc(conversaId, depoisDe)
                : mensagemRepository.findTop100ByConversa_IdOrderByIdDesc(conversaId).reversed();
        marcarLida(conversa, eu);
        return lista.stream().map(mensagem -> paraDTO(mensagem, eu)).toList();
    }

    @Transactional
    public ChatDTO.Mensagem enviar(String email, Long conversaId, String texto, MultipartFile foto) {
        Users eu = usuario(email);
        ConversaModel conversa = conversaDe(conversaId, eu);
        if (conversa.getBloqueadaPor() != null) throw new ForbiddenException("Esta conversa está bloqueada e não aceita novas mensagens.");
        String limpo = texto == null ? "" : texto.trim();
        boolean temFoto = foto != null && !foto.isEmpty();
        if (limpo.isEmpty() && !temFoto) throw new BadRequestException("Escreva uma mensagem ou envie uma foto.");
        if (limpo.length() > MAX_TEXTO) throw new BadRequestException("A mensagem pode ter até " + MAX_TEXTO + " caracteres.");

        MensagemModel mensagem = new MensagemModel();
        mensagem.setConversa(conversa);
        mensagem.setAutor(eu);
        mensagem.setTexto(limpo.isEmpty() ? null : limpo);
        mensagem.setCriadaEm(LocalDateTime.now());
        if (temFoto) {
            String nome = UUID.randomUUID() + ImagemUpload.validarEExtensao(foto);
            arquivoService.salvar(PASTA, nome, foto);
            mensagem.setFoto(nome);
        }

        conversa.setAtualizadaEm(mensagem.getCriadaEm());
        conversa.setPrevia(limpo.isEmpty() ? "Foto" : limpo.substring(0, Math.min(limpo.length(), MAX_PREVIA)));
        marcarLida(conversa, eu);
        return paraDTO(mensagemRepository.save(mensagem), eu);
    }

    @Transactional(readOnly = true)
    public long naoLidas(String email) {
        return naoLidasPorConversa(usuario(email)).values().stream().mapToLong(Long::longValue).sum();
    }

    /** A foto só sai para quem participa da conversa em que ela foi enviada. */
    @Transactional
    public ArquivoModel midia(String email, String arquivo) {
        if (!ARQUIVO.matcher(arquivo).matches()) throw new ResourceNotFoundException("Arquivo não encontrado.");
        MensagemModel mensagem = mensagemRepository.findByFoto(arquivo).orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
        conversaDe(mensagem.getConversa().getId(), usuario(email));
        return arquivoService.ler(PASTA + "/" + arquivo).orElseThrow(() -> new ResourceNotFoundException("Arquivo não encontrado."));
    }

    private Users usuario(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private ConversaModel conversaDe(Long id, Users eu) {
        ConversaModel conversa = conversaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Conversa não encontrada."));
        if (!conversa.getTutor().getId().equals(eu.getId()) && !conversa.getPrestador().getId().equals(eu.getId())) {
            throw new ForbiddenException("Você não participa desta conversa.");
        }
        return conversa;
    }

    private static void marcarLida(ConversaModel conversa, Users eu) {
        if (conversa.getTutor().getId().equals(eu.getId())) conversa.setTutorLeuEm(LocalDateTime.now());
        else conversa.setPrestadorLeuEm(LocalDateTime.now());
    }

    private Map<Long, Long> naoLidasPorConversa(Users eu) {
        Map<Long, Long> porConversa = new HashMap<>();
        mensagemRepository.contarNaoLidas(eu.getId()).forEach(linha -> porConversa.put((Long) linha[0], (Long) linha[1]));
        return porConversa;
    }

    private ChatDTO.Conversa paraDTO(ConversaModel conversa, Users eu, long naoLidas) {
        Users outro = conversa.getTutor().getId().equals(eu.getId()) ? conversa.getPrestador() : conversa.getTutor();
        Users bloqueou = conversa.getBloqueadaPor();
        return new ChatDTO.Conversa(conversa.getId(), ComunidadeDTO.Autor.de(outro), conversa.getPrevia(), conversa.getAtualizadaEm(), naoLidas,
                bloqueou != null, bloqueou != null && bloqueou.getId().equals(eu.getId()));
    }

    private ChatDTO.Mensagem paraDTO(MensagemModel mensagem, Users eu) {
        return new ChatDTO.Mensagem(mensagem.getId(), mensagem.getTexto(), mensagem.getFoto(), mensagem.getCriadaEm(),
                mensagem.getAutor().getId().equals(eu.getId()));
    }
}
