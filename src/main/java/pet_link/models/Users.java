package pet_link.models;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "users")
@Getter
@Setter
public class Users implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String senha;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    @Builder.Default
    private Set<RolesEntity> roles = new HashSet<>();

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL)
    private PrestadorModel prestador;

    /** Foto de perfil de tutores (profissionais usam a foto do PrestadorModel). */
    private String fotoUrl;

    /** Apresentação e cidade mostradas no perfil da comunidade; ambas opcionais. */
    @Column(length = 500)
    private String bio;

    @Column(length = 120)
    private String cidade;

    /** Nulo equivale a verdadeiro: os pets aparecem no perfil até o tutor ocultar. */
    private Boolean mostrarPets;

    /** Falso quando o admin desativou a conta: ela não entra mais no site. Nulo equivale a verdadeiro. */
    private Boolean ativo;

    /** Aceite dos termos de uso e da política de privacidade; nulo nas contas anteriores a eles. */
    private LocalDateTime termosAceitosEm;

    /** Falso nas contas criadas pelo login com Google, cuja senha é aleatória. Nulo equivale a verdadeiro. */
    private Boolean senhaDefinida;

    /** Preenchido quando o próprio titular excluiu a conta: os dados pessoais já foram apagados. */
    private LocalDateTime excluidoEm;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles;
    }

    @Override
    public String getPassword() {
        return senha;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return !Boolean.FALSE.equals(ativo);
    }
}