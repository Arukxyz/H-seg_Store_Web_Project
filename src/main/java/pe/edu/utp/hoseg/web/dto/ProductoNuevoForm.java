package pe.edu.utp.hoseg.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Alta de un producto desde Logística → Inventario (modal "Nuevo producto").
 * Hereda las reglas de la edición (nombre, categoría, precio, stock mínimo...) y
 * suma lo que solo se fija al crear: el código, que es la clave (producto.codigo
 * VARCHAR(30)), y el stock inicial.
 */
public class ProductoNuevoForm extends ProductoEdicionForm {

    @NotBlank(message = "El código del producto es obligatorio.")
    @Size(max = 30, message = "El código admite como máximo 30 caracteres.")
    @Pattern(regexp = "^[A-Za-z0-9-]*$", message = "El código solo admite letras, números y guiones (ej. HSG-CAS-010).")
    private String codigo;

    @NotNull(message = "El stock inicial es obligatorio.")
    @Min(value = 0, message = "El stock inicial no puede ser negativo.")
    @Max(value = 10000, message = "El stock inicial es demasiado alto.")
    private Integer stockInicial = 0;

    /** Mismo stock mínimo por defecto que propone el modal. */
    public ProductoNuevoForm() {
        setStockMinimo(3);
    }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo == null ? null : codigo.trim(); }

    public Integer getStockInicial() { return stockInicial; }
    public void setStockInicial(Integer stockInicial) { this.stockInicial = stockInicial; }
}
