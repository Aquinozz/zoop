package pet_link.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.FavoritoModel;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.FavoritoRepository;
import pet_link.repositories.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FavoritoServiceTest {

    @Mock
    private FavoritoRepository repository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FavoritoService service;

    private final Users tutor = Users.builder().id(1L).nome("Bianca").email("b@x").senha("x").roles(Set.of(new RolesEntity("ROLE_TUTOR"))).build();

    private Users profissional(Long id, Boolean ativo) {
        Users user = Users.builder().id(id).nome("Clínica " + id).email(id + "@x").senha("x").ativo(ativo)
                .roles(Set.of(new RolesEntity("ROLE_PROFISSIONAL"))).build();
        PrestadorModel perfil = new PrestadorModel();
        perfil.setNome(user.getNome());
        perfil.setUser(user);
        user.setPrestador(perfil);
        return user;
    }

    private FavoritoModel favorito(Users prestador) {
        FavoritoModel favorito = new FavoritoModel();
        favorito.setTutor(tutor);
        favorito.setPrestador(prestador);
        return favorito;
    }

    @Test
    void favoritar_salvaUmaVezSo_eSoProfissional() {
        Users clinica = profissional(2L, true);
        when(userRepository.findByEmail("b@x")).thenReturn(Optional.of(tutor));
        when(userRepository.findById(2L)).thenReturn(Optional.of(clinica));
        when(userRepository.findById(1L)).thenReturn(Optional.of(tutor));

        service.favoritar(2L, "b@x");
        verify(repository).save(any(FavoritoModel.class));

        when(repository.findByTutor_IdAndPrestador_Id(1L, 2L)).thenReturn(Optional.of(favorito(clinica)));
        service.favoritar(2L, "b@x");
        verify(repository).save(any(FavoritoModel.class));

        assertThatThrownBy(() -> service.favoritar(1L, "b@x")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listar_escondeContaDesativada() {
        when(userRepository.findByEmail("b@x")).thenReturn(Optional.of(tutor));
        when(repository.findByTutor_IdOrderByCriadoEmDesc(1L))
                .thenReturn(List.of(favorito(profissional(2L, true)), favorito(profissional(3L, false))));

        assertThat(service.listar("b@x")).extracting("id").containsExactly(2L);
        verify(repository, never()).delete(any());
    }
}
