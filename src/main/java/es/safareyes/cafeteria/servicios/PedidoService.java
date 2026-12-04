package es.safareyes.cafeteria.servicios;

import es.safareyes.cafeteria.dtos.request.PedidoRequestDto;
import es.safareyes.cafeteria.dtos.response.PedidoResponseDto;
import es.safareyes.cafeteria.excepciones.ElementoNoEncontrado;
import es.safareyes.cafeteria.excepciones.ReglaNegocioException;
import es.safareyes.cafeteria.integracion.FitZoneClient;
import lombok.AllArgsConstructor;
import es.safareyes.cafeteria.conversores.PedidoMapper;
import es.safareyes.cafeteria.modelos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import es.safareyes.cafeteria.repositorios.IClienteRepositorio;
import es.safareyes.cafeteria.repositorios.IPedidoRepositorio;
import es.safareyes.cafeteria.repositorios.IProductoRepositorio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@AllArgsConstructor
public class PedidoService {
    private static final BigDecimal DESCUENTO_SOCIO = new BigDecimal("0.10");
    private static final BigDecimal DIVISOR_IVA = new BigDecimal("1.10");

    private IPedidoRepositorio pedidoRepositorio;
    private IClienteRepositorio clienteRepositorio;
    private IProductoRepositorio productoRepositorio;
    private CuponService cuponService;
    private FitZoneClient fitZoneClient;
    private PedidoMapper mapper;

    @Transactional
    public PedidoResponseDto crear(PedidoRequestDto dto, Usuario usuario) {
        Cliente cliente = clienteDelPedido(dto.clienteId(), usuario);

        // RN-04: se comprueba antes de agrupar para que un 0 o un negativo no se compense con otra línea
        for (int i = 0; i < dto.lineas().size(); i++) {
            int cantidad = dto.lineas().get(i).cantidad();
            if (cantidad < 1 || cantidad > 20) {
                throw new ReglaNegocioException("Cada producto admite entre 1 y 20 unidades");
            }
        }

        // RN-04: agrupar líneas del mismo producto
        Map<UUID, Integer> cantidades = new LinkedHashMap<>();
        dto.lineas().forEach(l -> cantidades.merge(l.productoId(), l.cantidad(), Integer::sum));
        if (cantidades.size() > 15) {
            throw new ReglaNegocioException("Un pedido admite como máximo 15 productos distintos");
        }

        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setFecha(LocalDateTime.now());

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<UUID, Integer> entrada : cantidades.entrySet()) {
            int cantidad = entrada.getValue();
            Producto producto = productoRepositorio.findById(entrada.getKey())
                    .orElseThrow(() -> new ElementoNoEncontrado("Uno de los productos del pedido no existe"));
            if (cantidad > 20) {   // al sumar líneas repetidas
                throw new ReglaNegocioException("No se pueden pedir más de 20 unidades de " + producto.getNombre());
            }
            comprobarSePuedePedir(producto);
            LineaPedido linea = new LineaPedido();
            linea.setPedido(pedido);
            linea.setProducto(producto);
            linea.setCantidad(cantidad);
            linea.setPrecioUnitario(producto.getPrecioVenta()); // RN-03
            pedido.getLineas().add(linea);
            subtotal = subtotal.add(producto.getPrecioVenta().multiply(BigDecimal.valueOf(cantidad)));
        }

        // RN-07: cupón o socio FitZone, se aplica el mayor (no se acumulan)
        BigDecimal descuento = BigDecimal.ZERO;
        Cupon cupon = null;
        if (dto.codigoCupon() != null && !dto.codigoCupon().isBlank()) {
            cupon = cuponService.buscarValido(dto.codigoCupon(), subtotal, cliente == null ? null : cliente.getMail());
            descuento = cuponService.calcularDescuento(cupon, subtotal);
        }
        if (dto.dniSocio() != null && !dto.dniSocio().isBlank() && fitZoneClient.esSocioActivo(dto.dniSocio())) {
            BigDecimal descuentoSocio = subtotal.multiply(DESCUENTO_SOCIO).setScale(2, RoundingMode.HALF_UP);
            if (descuentoSocio.compareTo(descuento) > 0) {
                descuento = descuentoSocio;
                cupon = null;
            }
        }
        pedido.setCupon(cupon);

        // RN-05: base = total / 1,10; todo a 2 decimales
        descuento = descuento.setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.subtract(descuento).setScale(2, RoundingMode.HALF_UP);
        BigDecimal base = total.divide(DIVISOR_IVA, 2, RoundingMode.HALF_UP);
        pedido.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        pedido.setDescuento(descuento);
        pedido.setTotal(total);
        pedido.setBaseImponible(base);
        pedido.setCuotaIva(total.subtract(base));

        // RN-09: número de pedidos creados hoy más uno
        LocalDateTime inicioDia = pedido.getFecha().toLocalDate().atStartOfDay();
        pedido.setNumeroTurno((int) pedidoRepositorio.countByFechaGreaterThanEqual(inicioDia) + 1);

        return mapper.toDto(pedidoRepositorio.save(pedido));
    }

    /** Un CLIENTE solo puede ver sus propios pedidos */
    @Transactional(readOnly = true)
    public PedidoResponseDto obtener(UUID id, Usuario usuario) {
        Pedido pedido = buscar(id);
        UUID propio = clientePropio(usuario);
        if (propio != null && (pedido.getCliente() == null || !propio.equals(pedido.getCliente().getIdCliente()))) {
            throw new AccessDeniedException("Este pedido no es tuyo");
        }
        return mapper.toDto(pedido);
    }

    @Transactional(readOnly = true)
    public Page<PedidoResponseDto> listar(UUID clienteId, EstadoPedido estado, LocalDateTime desde,
                                          LocalDateTime hasta, Pageable pageable, Usuario usuario) {
        // hasta ya llega como el inicio del día siguiente
        if (desde != null && hasta != null && !hasta.isAfter(desde)) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial");
        }
        UUID propio = clientePropio(usuario);
        if (propio != null) {
            if (clienteId != null && !clienteId.equals(propio)) {
                throw new AccessDeniedException("Solo puedes consultar tus propios pedidos");
            }
            clienteId = propio;
        }
        List<EstadoPedido> estados = estado == null ? List.of(EstadoPedido.values()) : List.of(estado);
        LocalDateTime inicio = desde == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : desde;
        LocalDateTime fin = hasta == null ? LocalDateTime.of(3000, 1, 1, 0, 0) : hasta;
        Page<Pedido> pedidos = clienteId != null
                ? pedidoRepositorio.buscarPedidosCliente(clienteId, estados, inicio, fin, pageable)
                : pedidoRepositorio.buscarPedidos(estados, inicio, fin, pageable);
        return pedidos.map(mapper::toDto);
    }

    /** RN-08 */
    @Transactional
    public PedidoResponseDto cambiarEstado(UUID id, EstadoPedido nuevo) {
        Pedido pedido = buscar(id);
        if (!pedido.getEstado().puedeCambiarA(nuevo)) {
            throw new ReglaNegocioException("Un pedido " + pedido.getEstado() + " no puede pasar a " + nuevo);
        }
        pedido.setEstado(nuevo);
        return mapper.toDto(pedido);
    }

    /** Un CLIENTE pide para sí mismo; el personal puede indicar un cliente o ninguno (pedido de barra) */
    private Cliente clienteDelPedido(UUID clienteId, Usuario usuario) {
        UUID propio = clientePropio(usuario);
        if (propio != null && clienteId != null && !clienteId.equals(propio)) {
            throw new AccessDeniedException("Solo puedes hacer pedidos a tu nombre");
        }
        UUID id = propio != null ? propio : clienteId;
        if (id == null) {
            return null;   // pedido de barra sin cliente
        }
        return clienteRepositorio.findById(id)
                .orElseThrow(() -> new ElementoNoEncontrado("El cliente no existe"));
    }

    /** Id de la ficha de cliente si el usuario es CLIENTE; null si es ADMIN o BARISTA */
    private UUID clientePropio(Usuario usuario) {
        if (usuario.getRol() != RolUsuario.CLIENTE) {
            return null;
        }
        return clienteRepositorio.findByUsuario_IdUsuario(usuario.getIdUsuario())
                .map(Cliente::getIdCliente)
                .orElseThrow(() -> new ReglaNegocioException("Tu cuenta no tiene ficha de cliente"));
    }

    /** RN-01 y RN-02: solo se pueden pedir productos activos, disponibles y de una categoría disponible */
    private void comprobarSePuedePedir(Producto producto) {
        if (!Boolean.TRUE.equals(producto.getActiva())) {
            throw new ReglaNegocioException(producto.getNombre() + " ya no está en la carta");
        }
        if (!Boolean.TRUE.equals(producto.getCategoria().getDisponible()) || !Boolean.TRUE.equals(producto.getDisponible())) {
            throw new ReglaNegocioException(producto.getNombre() + " está agotado");
        }
    }

    private Pedido buscar(UUID id) {
        return pedidoRepositorio.findById(id)
                .orElseThrow(() -> new ElementoNoEncontrado("El pedido no existe"));
    }
}
