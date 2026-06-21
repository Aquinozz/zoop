package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.*;
import pet_link.enums.AppointmentStatus;
import pet_link.models.*;
import pet_link.repositories.*;
import pet_link.utils.DataUtils;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository repository;
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final PrestadorRepository prestadorRepository;

    @Transactional
    public AppointmentResponseDTO criar(AppointmentRequestDTO dto){

        log.info("Iniciando criação de agendamento");
        log.info("Tutor ID: {}", dto.getTutorId());
        log.info("Pet ID: {}", dto.getPetId());
        log.info("Prestador ID: {}", dto.getPrestadorId());
        log.info("Data/Hora: {}", dto.getDataHora());

        Users tutor = userRepository.findById(dto.getTutorId())
                .orElseThrow(() -> {
                    log.error("Tutor {} não encontrado", dto.getTutorId());
                    return new RuntimeException("Tutor não encontrado");
                });

        log.info("Tutor encontrado: {}", tutor.getId());

        PetModel pet = petRepository.findById(dto.getPetId())
                .orElseThrow(() -> {
                    log.error("Pet {} não encontrado", dto.getPetId());
                    return new RuntimeException("Pet não encontrado");
                });

        log.info("Pet encontrado: {}", pet.getId());

        PrestadorModel prestador = prestadorRepository.findById(dto.getPrestadorId())
                .orElseThrow(() -> {
                    log.error("Prestador {} não encontrado", dto.getPrestadorId());
                    return new RuntimeException("Prestador não encontrado");
                });

        log.info("Prestador encontrado: {}", prestador.getId());

        if (!DataUtils.isFuture(dto.getDataHora())) {
            log.error("Data inválida: {}", dto.getDataHora());
            throw new RuntimeException("A data do agendamento deve ser futura");
        }

        AppointmentModel appointment = new AppointmentModel();
        appointment.setTutor(tutor);
        appointment.setPet(pet);
        appointment.setPrestador(prestador);
        appointment.setDataHora(dto.getDataHora());
        appointment.setStatus(AppointmentStatus.AGENDADO);

        log.info("Salvando agendamento");

        AppointmentModel salvo = repository.save(appointment);

        log.info("Agendamento salvo com ID {}", salvo.getId());

        AppointmentResponseDTO response = new AppointmentResponseDTO();
        response.setId(salvo.getId());
        response.setDataHora(salvo.getDataHora());
        response.setStatus(salvo.getStatus().name());

        if (salvo.getTutor() != null) {
            response.setTutor(new TutorResponseDTO(salvo.getTutor()));
        }
        if (salvo.getPet() != null) {
            response.setPet(new PetResponseDTO(salvo.getPet()));
        }
        if (salvo.getPrestador() != null) {
            response.setPrestador(new PrestadorResponseDTO(salvo.getPrestador()));
        }

        return response;
    }

    public List<AppointmentModel> listarTodos (){
        return repository.findAll();
    }

    public void deletar(Long id){
        AppointmentModel appointment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Appoint not found"));

        repository.delete(appointment);
    }

    @Transactional
    public AppointmentModel atualizar(Long id, AppointmentModel dadosAtualizados){

        AppointmentModel appointment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Appoint not found"));

        if (dadosAtualizados.getDataHora() != null) {
            appointment.setDataHora(dadosAtualizados.getDataHora());
        }
        if (dadosAtualizados.getTutor() != null){
            appointment.setTutor(dadosAtualizados.getTutor());
        }
        if (dadosAtualizados.getPet() != null){
            appointment.setPet(dadosAtualizados.getPet());
        }
        if (dadosAtualizados.getPrestador() != null){
            appointment.setPrestador(dadosAtualizados.getPrestador());
        }

        return repository.save(appointment);
    }
}