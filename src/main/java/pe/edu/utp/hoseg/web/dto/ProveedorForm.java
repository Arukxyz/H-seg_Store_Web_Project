package pe.edu.utp.hoseg.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Registro de un taller aliado desde Logística → Proveedores. Los límites siguen
 * las columnas de la tabla proveedor (nombre_taller 150, ruc 11, contacto 100,
 * telefono 20).
 */
public class ProveedorForm {

    @NotBlank(message = "Ingresa el nombre del taller o proveedor.")
    @Size(max = 150, message = "El nombre del taller admite como máximo 150 caracteres.")
    private String nombreTaller;

    /** Opcional; si se escribe, son 11 dígitos. */
    @Pattern(regexp = "^$|^\\d{11}$", message = "El RUC debe tener exactamente 11 dígitos.")
    private String ruc;

    @Size(max = 100, message = "El contacto admite como máximo 100 caracteres.")
    private String contacto;

    /** Opcional; dígitos, espacios, +, - y paréntesis. */
    @Pattern(regexp = "^$|^[0-9 +()-]{6,20}$", message = "El teléfono debe tener entre 6 y 20 dígitos.")
    private String telefono;

    public String getNombreTaller() { return nombreTaller; }
    public void setNombreTaller(String nombreTaller) { this.nombreTaller = nombreTaller; }

    public String getRuc() { return ruc; }
    public void setRuc(String ruc) { this.ruc = ruc == null ? null : ruc.trim(); }

    public String getContacto() { return contacto; }
    public void setContacto(String contacto) { this.contacto = contacto; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono == null ? null : telefono.trim(); }
}
