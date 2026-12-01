package es.safareyes.cafeteria.dtos.response;

import java.math.BigDecimal;
import java.util.UUID;

/** Q5: proyección por interfaz de la carta */
public interface ProductoCartaVista {

    UUID getIdProducto();

    String getNombre();

    String getDescripcion();

    BigDecimal getPrecioVenta();

    Boolean getDisponible();

    String getImagenUrl();

    CategoriaView getCategoria();

    interface CategoriaView {
        UUID getIdCategoria();

        String getNombre();
    }
}
