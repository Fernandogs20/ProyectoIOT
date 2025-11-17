package com.example.appventure.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.PropertyName;

import java.util.List;

/**
 * Modelo completo para documento de la colección "usuarios"
 * Compatible con Firestore y Authentication.
 */
public class Usuario {

    private String uid;
    private String nombre;
    private String apellido;
    private String correo;

    // 🔹 Puede venir como String o como Number desde Firestore
    private Object contacto;

    private String domicilio;
    private String estado;
    private String foto;
    private String rol;
    private String tipoDocumento;
    private Long numeroDocumento;
    private List<DocumentReference> tours;  // Referencia a la colección "tour"

    // Campos específicos para guías
    private Object fechaNacimiento;            // Puede ser String o Timestamp
    private String estadoVerificacion;         // "pendiente" | "aprobado" | "rechazado"
    private List<String> idiomas;              // e.g. ["Español", "Inglés"]

    // 🔹 Nuevos campos de registro
    private Timestamp creadoEn;                // Marca de tiempo de servidor
    private String fechaRegistro;              // Representación legible (Lima)

    // === Constructor vacío requerido por Firestore ===
    public Usuario() { }

    // === Constructor completo opcional ===
    public Usuario(String uid,
                   String nombre,
                   String apellido,
                   String correo,
                   Object contacto,                // 🔹 ahora Object (String o Number)
                   String domicilio,
                   String estado,
                   String foto,
                   String rol,
                   String tipoDocumento,
                   Long numeroDocumento,
                   List<DocumentReference> tours,
                   Object fechaNacimiento,
                   String estadoVerificacion,
                   List<String> idiomas,
                   Timestamp creadoEn,
                   String fechaRegistro) {

        this.uid = uid;
        this.nombre = nombre;
        this.apellido = apellido;
        this.correo = correo;
        this.contacto = contacto;
        this.domicilio = domicilio;
        this.estado = estado;
        this.foto = foto;
        this.rol = rol;
        this.tipoDocumento = tipoDocumento;
        this.numeroDocumento = numeroDocumento;
        this.tours = tours;
        this.fechaNacimiento = fechaNacimiento;
        this.estadoVerificacion = estadoVerificacion;
        this.idiomas = idiomas;
        this.creadoEn = creadoEn;
        this.fechaRegistro = fechaRegistro;
    }

    // === Getters y Setters ===
    @PropertyName("uid")
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    @PropertyName("nombre")
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    @PropertyName("apellido")
    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }

    @PropertyName("correo")
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    // 🔹 contacto como Object para aceptar String o Number
    @PropertyName("contacto")
    public Object getContacto() { return contacto; }
    public void setContacto(Object contacto) { this.contacto = contacto; }

    // 🔹 Helper para usarlo como texto sin preocuparte del tipo real
    public String getContactoComoString() {
        if (contacto == null) return null;
        if (contacto instanceof Number) {
            // Lo convertimos a long para evitar decimales raros
            return String.valueOf(((Number) contacto).longValue());
        }
        return contacto.toString();
    }

    @PropertyName("domicilio")
    public String getDomicilio() { return domicilio; }
    public void setDomicilio(String domicilio) { this.domicilio = domicilio; }

    @PropertyName("estado")
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    @PropertyName("foto")
    public String getFoto() { return foto; }
    public void setFoto(String foto) { this.foto = foto; }

    @PropertyName("rol")
    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }

    @PropertyName("tipoDocumento")
    public String getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(String tipoDocumento) { this.tipoDocumento = tipoDocumento; }

    @PropertyName("numeroDocumento")
    public Long getNumeroDocumento() { return numeroDocumento; }
    public void setNumeroDocumento(Long numeroDocumento) { this.numeroDocumento = numeroDocumento; }

    @PropertyName("tours")
    public List<DocumentReference> getTours() { return tours; }
    public void setTours(List<DocumentReference> tours) { this.tours = tours; }

    @PropertyName("fechaNacimiento")
    public Object getFechaNacimiento() { return fechaNacimiento; }
    public void setFechaNacimiento(Object fechaNacimiento) { this.fechaNacimiento = fechaNacimiento; }

    @PropertyName("estadoVerificacion")
    public String getEstadoVerificacion() { return estadoVerificacion; }
    public void setEstadoVerificacion(String estadoVerificacion) { this.estadoVerificacion = estadoVerificacion; }

    @PropertyName("idiomas")
    public List<String> getIdiomas() { return idiomas; }
    public void setIdiomas(List<String> idiomas) { this.idiomas = idiomas; }

    @PropertyName("creadoEn")
    public Timestamp getCreadoEn() { return creadoEn; }
    public void setCreadoEn(Timestamp creadoEn) { this.creadoEn = creadoEn; }

    @PropertyName("fechaRegistro")
    public String getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(String fechaRegistro) { this.fechaRegistro = fechaRegistro; }

    // ⚠️ No se guarda en Firestore
    public String getNombreCompleto() {
        return (nombre != null ? nombre : "") +
                (apellido != null && !apellido.isEmpty() ? " " + apellido : "");
    }
}
