package es.safareyes.cafeteria.repositorios;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.safareyes.cafeteria.modelos.Cupon;
import es.safareyes.cafeteria.modelos.EstadoPedido;
import org.springframework.stereotype.Repository;

@Repository
public interface ICuponRepositorio extends JpaRepository<Cupon, UUID> {
    Optional<Cupon> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCase(String codigo);

    /** Cupones de un cliente: los personales (con su email) y los que ha usado en pedidos no cancelados (RN-06) */
    @Query("""
        SELECT c FROM Cupon c
        WHERE LOWER(c.email) = LOWER(:email)
           OR c IN (SELECT p.cupon FROM Pedido p
                    WHERE LOWER(p.cliente.usuario.mail) = LOWER(:email)
                      AND p.estado <> :cancelado)
    """)
    List<Cupon> buscarCuponesCliente(@Param("email") String email, @Param("cancelado") EstadoPedido cancelado);
}
