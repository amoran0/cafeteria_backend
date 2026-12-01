package es.safareyes.cafeteria.dtos.response;

import java.math.BigDecimal;
import java.util.UUID;

public interface ProducotsMasVendidos {

    UUID getProductoId();

    String getNombre();

    Long getUnidadesVendidas();

    BigDecimal getTotalVendido();
}
