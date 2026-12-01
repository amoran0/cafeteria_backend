package es.safareyes.cafeteria.dtos.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductoResponseDto(
        UUID id,
        UUID categoriaId,
        String nombre,
        String descripcion,
        BigDecimal precioBase,
        BigDecimal precioVenta,
        Boolean disponible,
        Boolean activa,
        BigDecimal iva,
        String imagenUrl,
        List<AlergenoDto> alergenos
) {
    public record AlergenoDto(UUID id, String nombre) {
    }
}
