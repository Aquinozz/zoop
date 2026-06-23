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

    @Transactional
    public AppointmentResponseDTO criar(AppointmentRequestDTO dto){

        Users tutor = userRepository.findById(dto.getTutorId())
                .orElseThrow(() -> new RuntimeException("Tutor não encontrado"));

        PetModel pet = petRepository.findById(dto.getPetId())
                .orElseThrow(() -> new RuntimeException("Pet não encontrado"));

        Users prestador = userRepository.findById(dto.getPrestadorId())
                .orElseThrow(() -> new RuntimeException("Profissional não encontrado"));

        if (!DataUtils.isFuture(dto.getDataHora())) {
            throw new RuntimeException("A data do agendamento deve ser futura");
        }

        AppointmentModel appointment = new AppointmentModel();
        appointment.setTutor(tutor);
        appointment.setPet(pet);
        appointment.setPrestador(prestador);
        appointment.setDataHora(dto.getDataHora());
        appointment.setStatus(AppointmentStatus.AGENDADO);

        AppointmentModel salvo = repository.save(appointment);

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
                .orElseThrow(() -> new RuntimeException("Agendamento não encontrado"));

        repository.delete(appointment);
    }

    @Transactional
    public AppointmentResponseDTO atualizar(Long id, AppointmentRequestDTO dto){

        AppointmentModel appointment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Agendamento não encontrado"));

        if (dto.getDataHora() != null) {
            if (!DataUtils.isFuture(dto.getDataHora())) {
                throw new RuntimeException("A data do agendamento deve ser futura");
            }
            appointment.setDataHora(dto.getDataHora());
        }

        if (dto.getTutorId() != null) {
            Users tutor = userRepository.findById(dto.getTutorId())
                    .orElseThrow(() -> new RuntimeException("Tutor não encontrado"));
            appointment.setTutor(tutor);
        }

        if (dto.getPetId() != null) {
            PetModel pet = petRepository.findById(dto.getPetId())
                    .orElseThrow(() -> new RuntimeException("Pet não encontrado"));
            appointment.setPet(pet);
        }

        if (dto.getPrestadorId() != null) {
            Users prestador = userRepository.findById(dto.getPrestadorId())
                    .orElseThrow(() -> new RuntimeException("Profissional não encontrado"));
            appointment.setPrestador(prestador);
        }

        AppointmentModel salvo = repository.save(appointment);

        AppointmentResponseDTO response = new AppointmentResponseDTO();
        response.setId(salvo.getId());
        response.setDataHora(salvo.getDataHora());
        response.setStatus(salvo.getStatus().name());

        if (salvo.getTutor() != null) response.setTutor(new TutorResponseDTO(salvo.getTutor()));
        if (salvo.getPet() != null) response.setPet(new PetResponseDTO(salvo.getPet()));
        if (salvo.getPrestador() != null) response.setPrestador(new PrestadorResponseDTO(salvo.getPrestador()));

        return response;
    }
}