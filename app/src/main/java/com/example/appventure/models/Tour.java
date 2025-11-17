package com.example.appventure.models;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.PropertyName;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@IgnoreExtraProperties
public class Tour {

    private String uid;
    private String titulo;
    private String descripcion;
    private Double precio;
    private Double valoracion;
    private String estado;
    private List<String> categoria;
    private List<String> idiomas;
    private List<String> fotos;
    private List<String> serviciosIncluidos;
    private List<String> serviciosAdicionales;
    
    private DocumentReference guia;
    private DocumentReference empresa;
    
    private List<GeoPoint> ubicaciones;
    private List<DocumentReference> clientes;
    private List<DocumentReference> listaCheckIn;
    private List<DocumentReference> listaCheckOut;
    
    private Date fechaInicio;
    private Date fechaFin;
    
    private Double duracion;
    private Long capacidadMaxima;
    private Long capacidadActual;
    private Double pagoGuia;

    // 🔹 Constructor vacío (obligatorio para Firestore)
    public Tour() {}

    // 🔹 Constructor completo
    public Tour(String uid, String titulo, String descripcion, Double precio, Double valoracion,
                String estado, List<String> categoria, List<String> idiomas, List<String> fotos,
                List<String> serviciosIncluidos, List<String> serviciosAdicionales,
                DocumentReference guia, DocumentReference empresa, List<GeoPoint> ubicaciones,
                List<DocumentReference> clientes, List<DocumentReference> listaCheckIn,
                List<DocumentReference> listaCheckOut, Date fechaInicio, Date fechaFin,
                Double duracion, Long capacidadMaxima, Long capacidadActual, Double pagoGuia) {
        this.uid = uid;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.precio = precio;
        this.valoracion = valoracion;
        this.estado = estado;
        this.categoria = categoria;
        this.idiomas = idiomas;
        this.fotos = fotos;
        this.serviciosIncluidos = serviciosIncluidos;
        this.serviciosAdicionales = serviciosAdicionales;
        this.guia = guia;
        this.empresa = empresa;
        this.ubicaciones = ubicaciones;
        this.clientes = clientes;
        this.listaCheckIn = listaCheckIn;
        this.listaCheckOut = listaCheckOut;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.duracion = duracion;
        this.capacidadMaxima = capacidadMaxima;
        this.capacidadActual = capacidadActual;
        this.pagoGuia = pagoGuia;
    }

    // 🔹 Getters y Setters

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public double getPrecio() {
        return precio != null ? precio : 0.0;
    }

    public void setPrecio(Double precio) {
        this.precio = precio;
    }

    public double getValoracion() {
        return valoracion != null ? valoracion : 0.0;
    }

    public void setValoracion(Double valoracion) {
        this.valoracion = valoracion;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public List<String> getCategoria() {
        return categoria;
    }

    public void setCategoria(List<String> categoria) {
        this.categoria = categoria;
    }

    public List<String> getIdiomas() {
        return idiomas;
    }

    public void setIdiomas(List<String> idiomas) {
        this.idiomas = idiomas;
    }

    public List<String> getFotos() {
        return fotos;
    }

    public void setFotos(List<String> fotos) {
        this.fotos = fotos;
    }

    public List<String> getServiciosIncluidos() {
        return serviciosIncluidos;
    }

    public void setServiciosIncluidos(List<String> serviciosIncluidos) {
        this.serviciosIncluidos = serviciosIncluidos;
    }

    public List<String> getServiciosAdicionales() {
        return serviciosAdicionales;
    }

    public void setServiciosAdicionales(List<String> serviciosAdicionales) {
        this.serviciosAdicionales = serviciosAdicionales;
    }

    @PropertyName("guia")
    public DocumentReference getGuia() {
        return guia;
    }

    public void setGuia(Object guia) {
        if (guia == null) {
            this.guia = null;
        } else if (guia instanceof String) {
            // Firebase tiene "" en lugar de null o DocumentReference
            this.guia = null;
        } else if (guia instanceof DocumentReference) {
            this.guia = (DocumentReference) guia;
        }
    }

    @PropertyName("empresa")
    public DocumentReference getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Object empresa) {
        if (empresa == null) {
            this.empresa = null;
        } else if (empresa instanceof String) {
            // Firebase tiene "" en lugar de null o DocumentReference
            this.empresa = null;
        } else if (empresa instanceof DocumentReference) {
            this.empresa = (DocumentReference) empresa;
        }
    }

    public List<GeoPoint> getUbicaciones() {
        return ubicaciones;
    }

    public void setUbicaciones(List<GeoPoint> ubicaciones) {
        this.ubicaciones = ubicaciones;
    }

    public List<DocumentReference> getClientes() {
        return clientes;
    }

    public void setClientes(Object clientes) {
        if (clientes == null) {
            this.clientes = null;
        } else if (clientes instanceof String) {
            // Firebase tiene "" en lugar de lista vacía
            this.clientes = new ArrayList<>();
        } else if (clientes instanceof List) {
            this.clientes = (List<DocumentReference>) clientes;
        }
    }

    public List<DocumentReference> getListaCheckIn() {
        return listaCheckIn;
    }

    public void setListaCheckIn(Object listaCheckIn) {
        if (listaCheckIn == null) {
            this.listaCheckIn = null;
        } else if (listaCheckIn instanceof String) {
            // Firebase tiene "" en lugar de lista vacía
            this.listaCheckIn = new ArrayList<>();
        } else if (listaCheckIn instanceof List) {
            this.listaCheckIn = (List<DocumentReference>) listaCheckIn;
        }
    }

    public List<DocumentReference> getListaCheckOut() {
        return listaCheckOut;
    }

    public void setListaCheckOut(Object listaCheckOut) {
        if (listaCheckOut == null) {
            this.listaCheckOut = null;
        } else if (listaCheckOut instanceof String) {
            // Firebase tiene "" en lugar de lista vacía
            this.listaCheckOut = new ArrayList<>();
        } else if (listaCheckOut instanceof List) {
            this.listaCheckOut = (List<DocumentReference>) listaCheckOut;
        }
    }

    @PropertyName("fechaInicio")
    public Date getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(Object fecha) {
        if (fecha == null) {
            this.fechaInicio = null;
        } else if (fecha instanceof Timestamp) {
            this.fechaInicio = ((Timestamp) fecha).toDate();
        } else if (fecha instanceof Date) {
            this.fechaInicio = (Date) fecha;
        }
    }

    @PropertyName("fechaFin")
    public Date getFechaFin() {
        return fechaFin;
    }

    public void setFechaFin(Object fecha) {
        if (fecha == null) {
            this.fechaFin = null;
        } else if (fecha instanceof Timestamp) {
            this.fechaFin = ((Timestamp) fecha).toDate();
        } else if (fecha instanceof Date) {
            this.fechaFin = (Date) fecha;
        }
    }

    // ✅ GETTERS Y SETTERS PARA NUEVOS CAMPOS

    @PropertyName("duracion")
    public Double getDuracion() {
        return duracion;
    }

    public void setDuracion(Double duracion) {
        this.duracion = duracion;
    }

    @PropertyName("capacidadMaxima")
    public Long getCapacidadMaxima() {
        return capacidadMaxima;
    }

    public void setCapacidadMaxima(Long capacidadMaxima) {
        this.capacidadMaxima = capacidadMaxima;
    }

    @PropertyName("capacidadActual")
    public Long getCapacidadActual() {
        return capacidadActual;
    }

    public void setCapacidadActual(Long capacidadActual) {
        this.capacidadActual = capacidadActual;
    }

    @PropertyName("pagoGuia")
    public Double getPagoGuia() {
        return pagoGuia;
    }

    public void setPagoGuia(Double pagoGuia) {
        this.pagoGuia = pagoGuia;
    }
}
