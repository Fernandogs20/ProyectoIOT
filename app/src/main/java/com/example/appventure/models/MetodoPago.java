package com.example.appventure.models;

public class MetodoPago {
    private String id;          // id del doc en Firestore
    private String uidUsuario;  // dueño
    private String brand;       // VISA / MASTERCARD / AMEX / CARD
    private String last4;       // "5487"
    private String masked;      // "**** **** **** 5487"
    private String holder;      // Nombre del titular
    private String expMonth;    // "MM"
    private String expYear;     // "AA"
    private boolean isDefault;  // opcional

    public MetodoPago() {}

    // Getters & setters (solo los que usamos)
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUidUsuario() { return uidUsuario; }
    public void setUidUsuario(String uidUsuario) { this.uidUsuario = uidUsuario; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getLast4() { return last4; }
    public void setLast4(String last4) { this.last4 = last4; }

    public String getMasked() { return masked; }
    public void setMasked(String masked) { this.masked = masked; }

    public String getHolder() { return holder; }
    public void setHolder(String holder) { this.holder = holder; }

    public String getExpMonth() { return expMonth; }
    public void setExpMonth(String expMonth) { this.expMonth = expMonth; }

    public String getExpYear() { return expYear; }
    public void setExpYear(String expYear) { this.expYear = expYear; }

    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }
}
