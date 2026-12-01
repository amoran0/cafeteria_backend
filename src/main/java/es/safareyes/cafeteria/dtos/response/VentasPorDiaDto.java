package es.safareyes.cafeteria.dtos.response;

import java.math.BigDecimal;

/** Proyección de IPedidoRepositorio.obtenerVentasDia */
public interface VentasPorDiaDto {

    Long getNumeroPedidos();

    BigDecimal getTotal();

    BigDecimal getBase();

    BigDecimal getIva();
}
