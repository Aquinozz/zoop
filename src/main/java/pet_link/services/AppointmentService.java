package pet_link.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pet_link.dtos.AppointmentRequestDTO;
import pet_link.enums.AppointmentStatus;
import pet_link.models.*;
import pet_link.repositories.*;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentService {

   private final AppointmentRepository repository;
   private final UserRepository userRepository;
   private final PetRepository petRepository;
   private final PrestadorRepository prestadorRepository;
   private final ServiceRepository serviceRepository;

   public AppointmentModel criar (AppointmentRequestDTO dto){

       UserModel tutor = userRepository.findById(dto.getTutorId())
               .orElseThrow(() -> new RuntimeException("Tutor não encontrado"));

       PetModel pet = petRepository.findById(dto.getPetId())
               .orElseThrow(() -> new RuntimeException("Pet não encontrado"));

       PrestadorModel prestador = prestadorRepository.findById(dto.getPrestadorId())
               .orElseThrow(() -> new RuntimeException("Prestador não encontrado"));

       ServiceModel servico = serviceRepository.findById(dto.getServicoId())
               .orElseThrow(() -> new RuntimeException("Serviço não encontrado"));

       AppointmentModel appointment = new AppointmentModel();

       appointment.setPet(pet);
       appointment.setServico(servico);
       appointment.setTutor(tutor);
       appointment.setPrestador(prestador);
       appointment.setDataHora(dto.getDataHora());
       appointment.setStatus(AppointmentStatus.AGENDADO);

       return repository.save(appointment);
   }

   public List<AppointmentModel> listarTodos (){ return repository.findAll();}

    public void deletar(Long id){
       AppointmentModel appointment = repository.findById(id)
        .orElseThrow(() -> new RuntimeException("Appoint not found"));

       repository.delete(appointment);
    }

    public AppointmentModel atualizar(Long id, AppointmentModel dadosAtualizados){

        AppointmentModel appointment = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Appoint not found"));

        if ( dadosAtualizados.getDataHora() != null) {
            appointment.setDataHora(dadosAtualizados.getDataHora());
        }
        if (dadosAtualizados.getTutor() != null){
            appointment.setTutor(dadosAtualizados.getTutor());
        }
        if (dadosAtualizados.getPet() != null){
            appointment.setPet(dadosAtualizados.getPet());
        }
        if (dadosAtualizados.getServico() != null){
            appointment.setServico(dadosAtualizados.getServico());

        }
        if (dadosAtualizados.getPrestador() != null){
            appointment.setPrestador(dadosAtualizados.getPrestador());
        }

        return repository.save(appointment);
   }

}
