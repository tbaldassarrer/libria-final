package es.prw.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "citasfavoritas")
public class FavoriteQuote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idCita")
    private Integer idCita;

    @Column(name = "idUsuario", nullable = false)
    private Integer idUsuario;

    @Column(name = "texto", nullable = false, length = 1200)
    private String texto;

    @Column(name = "obra", nullable = false, length = 255)
    private String obra;

    @Column(name = "ordenVisual", nullable = false)
    private Integer ordenVisual = 0;

    @Column(name = "public_in_libria_today", nullable = false, columnDefinition = "BIT DEFAULT 1")
    private Boolean publicInLibriaToday = false;

    @Column(name = "publish_name", nullable = false, columnDefinition = "BIT DEFAULT 0")
    private Boolean publishName = false;

    public FavoriteQuote() {
    }

    public FavoriteQuote(Integer idUsuario, String texto, String obra, Integer ordenVisual) {
        this(idUsuario, texto, obra, ordenVisual, false, false);
    }

    public FavoriteQuote(Integer idUsuario, String texto, String obra, Integer ordenVisual,
            Boolean publicInLibriaToday, Boolean publishName) {
        this.idUsuario = idUsuario;
        this.texto = texto;
        this.obra = obra;
        this.ordenVisual = ordenVisual;
        this.publicInLibriaToday = publicInLibriaToday;
        this.publishName = publishName;
    }

    public Integer getIdCita() {
        return idCita;
    }

    public void setIdCita(Integer idCita) {
        this.idCita = idCita;
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Integer idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String texto) {
        this.texto = texto;
    }

    public String getObra() {
        return obra;
    }

    public void setObra(String obra) {
        this.obra = obra;
    }

    public Integer getOrdenVisual() {
        return ordenVisual;
    }

    public void setOrdenVisual(Integer ordenVisual) {
        this.ordenVisual = ordenVisual;
    }

    public boolean isPublicInLibriaToday() {
        return Boolean.TRUE.equals(publicInLibriaToday);
    }

    public void setPublicInLibriaToday(Boolean publicInLibriaToday) {
        this.publicInLibriaToday = publicInLibriaToday;
    }

    public boolean isPublishName() {
        return Boolean.TRUE.equals(publishName);
    }

    public void setPublishName(Boolean publishName) {
        this.publishName = publishName;
    }
}
