package es.prw.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuariolector")
public class User {

    public static final String DEFAULT_PROFILE_IMAGE = "images/perfil/chica1-02.png";
    public static final String DEFAULT_COVER_IMAGE = "/images/header/header3.jpg";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private int idUsuario;

    @Column(name = "nombre_usuario", unique = true, nullable = false)
    private String nombreUsuario;

    @Column(name = "email", unique = true, nullable = false)
    private String email;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "desafio_lectura")
    private Integer desafioLectura = 10;

    @Column(name = "enabled")
    private Boolean enabled = false;

    @Column(name = "activation_token", length = 100)
    private String activationToken;

    @Column(name = "activation_token_created_at")
    private LocalDateTime activationTokenCreatedAt;

    @Column(name = "quote_name_public")
    private Boolean quoteNamePublic = false;

    @Column(name = "profile_image", columnDefinition = "LONGTEXT")
    private String profileImage = DEFAULT_PROFILE_IMAGE;

    @Column(name = "cover_image", columnDefinition = "LONGTEXT")
    private String coverImage = DEFAULT_COVER_IMAGE;

    // Constructor vacío obligatorio para JPA
    public User() {}

    public User(String nombreUsuario, String email, String password) {
        this.nombreUsuario = nombreUsuario;
        this.email = email;
        this.password = password;
        this.enabled = false;
        this.profileImage = DEFAULT_PROFILE_IMAGE;
        this.coverImage = DEFAULT_COVER_IMAGE;
    }

    // Getters y Setters
    public int getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(int idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public void setNombreUsuario(String nombreUsuario) {
        this.nombreUsuario = nombreUsuario;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getDesafioLectura() {
        return desafioLectura != null ? desafioLectura : 10;
    }

    public void setDesafioLectura(Integer desafioLectura) {
        this.desafioLectura = desafioLectura;
    }

    public boolean isEnabled() {
        return enabled == null || Boolean.TRUE.equals(enabled);
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public String getActivationToken() {
        return activationToken;
    }

    public void setActivationToken(String activationToken) {
        this.activationToken = activationToken;
    }

    public LocalDateTime getActivationTokenCreatedAt() {
        return activationTokenCreatedAt;
    }

    public void setActivationTokenCreatedAt(LocalDateTime activationTokenCreatedAt) {
        this.activationTokenCreatedAt = activationTokenCreatedAt;
    }

    public boolean isQuoteNamePublic() {
        return Boolean.TRUE.equals(quoteNamePublic);
    }

    public void setQuoteNamePublic(Boolean quoteNamePublic) {
        this.quoteNamePublic = quoteNamePublic;
    }

    public String getProfileImage() {
        return profileImage;
    }

    public void setProfileImage(String profileImage) {
        this.profileImage = profileImage;
    }

    public String getCoverImage() {
        return coverImage;
    }

    public void setCoverImage(String coverImage) {
        this.coverImage = coverImage;
    }
}
