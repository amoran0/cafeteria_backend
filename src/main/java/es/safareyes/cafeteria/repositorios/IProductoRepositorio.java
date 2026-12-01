package es.safareyes.cafeteria.repositorios;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import es.safareyes.cafeteria.dtos.response.ProducotsMasVendidos;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import es.safareyes.cafeteria.modelos.Producto;
import org.springframework.data.domain.Pageable;

@Repository
public interface IProductoRepositorio extends JpaRepository<Producto, UUID>, JpaSpecificationExecutor<Producto> {

    @Override
    @EntityGraph(attributePaths = {"categoria", "alergenos"})
    List<Producto> findAll();

    // Carta (Q7): sin alérgenos, porque con paginación Hibernate paginaría en memoria
    @Override
    @EntityGraph(attributePaths = {"categoria"})
    Page<Producto> findAll(Specification<Producto> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"categoria", "alergenos"})
    Optional<Producto> findById(UUID id);

    // RN-01: solo productos activos
    @EntityGraph(attributePaths = {"categoria", "alergenos"})
    Optional<Producto> findByIdProductoAndActivaTrue(UUID idProducto);

    // RF-03 (Q4): agota o repone todos los productos de una categoría
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Producto p SET p.disponible = :disponible WHERE p.categoria.idCategoria = :categoriaId")
    int cambiarDisponibilidadCategoria(@Param("categoriaId") UUID categoriaId,
                                       @Param("disponible") Boolean disponible);

    // RN-10 (Q3): productos más vendidos; alias entre comillas para respetar mayúsculas
    @Query(value = """
        SELECT pr.id_producto                       AS "productoId",
               pr.nombre                            AS "nombre",
               SUM(l.cantidad)                      AS "unidadesVendidas",
               SUM(l.cantidad * l.precio_unitario)  AS "totalVendido"
        FROM pedido_producto l
        JOIN pedido p    ON p.id_pedido = l.id_pedido
        JOIN producto pr ON pr.id_producto = l.id_producto
        WHERE p.estado = 'ENTREGADO'
          AND DATE_TRUNC('day', p.fecha) BETWEEN :desde AND :hasta
        GROUP BY pr.id_producto, pr.nombre
        ORDER BY SUM(l.cantidad) DESC, pr.nombre
        LIMIT :limite
    """, nativeQuery = true)
    List<ProducotsMasVendidos> obtenerProductosTop(@Param("desde") LocalDate desde,
                                                   @Param("hasta") LocalDate hasta,
                                                   @Param("limite") int limite);
}
