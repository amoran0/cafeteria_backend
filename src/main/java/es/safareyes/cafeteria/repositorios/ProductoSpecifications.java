package es.safareyes.cafeteria.repositorios;

import es.safareyes.cafeteria.modelos.Producto;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.UUID;

/** RF-02 (Q7): un filtro a null no se aplica */
public class ProductoSpecifications {

    public static Specification<Producto> carta(List<UUID> categoriaId, String nombre, BigDecimal precioMaximo,
                                                Boolean disponible, List<UUID> sinAlergenoId) {
        return activa()
                .and(deCategoria(categoriaId))
                .and(nombreContiene(nombre))
                .and(precioHasta(precioMaximo))
                .and(disponible(disponible))
                .and(sinAlergeno(sinAlergenoId));
    }

    /** RN-01: los productos dados de baja nunca salen en la carta */
    private static Specification<Producto> activa() {
        return (root, query, cb) -> cb.isTrue(root.get("activa"));
    }

    /** Una o varias categorías (IN) */
    private static Specification<Producto> deCategoria(List<UUID> categoriaIds) {
        return (root, query, cb) -> categoriaIds == null || categoriaIds.isEmpty() ? null
                : root.get("categoria").get("idCategoria").in(categoriaIds);
    }

    private static final String CON_TILDE = "áàäâéèëêíìïîóòöôúùüûñç";
    private static final String SIN_TILDE = "aaaaeeeeiiiioooouuuunc";

    /** Sin distinguir mayúsculas ni tildes: «cafe» encuentra «Café» y «CAFÉ» */
    private static Specification<Producto> nombreContiene(String nombre) {
        return (root, query, cb) -> {
            if (nombre == null || nombre.isBlank()) {
                return null;
            }
            var nombreSinTildes = cb.function("translate", String.class,
                    cb.lower(root.get("nombre")), cb.literal(CON_TILDE), cb.literal(SIN_TILDE));
            return cb.like(nombreSinTildes, "%" + escaparLike(sinTildes(nombre)) + "%", '\\');
        };
    }

    private static String sinTildes(String texto) {
        return Normalizer.normalize(texto.trim().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Un % o un _ escrito por el cliente se busca tal cual, no como comodín */
    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static Specification<Producto> precioHasta(BigDecimal precioMaximo) {
        return (root, query, cb) -> precioMaximo == null ? null
                : cb.lessThanOrEqualTo(root.get("precioVenta"), precioMaximo);
    }

    private static Specification<Producto> disponible(Boolean disponible) {
        return (root, query, cb) -> disponible == null ? null
                : cb.equal(root.get("disponible"), disponible);
    }

    /** NOT EXISTS (SELECT 1 FROM alérgenos de ESTE producto WHERE id IN sinAlergenoId) */
    private static Specification<Producto> sinAlergeno(List<UUID> alergenoIds) {
        return (root, query, cb) -> {
            if (alergenoIds == null || alergenoIds.isEmpty()) {
                return null;
            }
            Subquery<Integer> conAlergeno = query.subquery(Integer.class);
            var alergeno = conAlergeno.correlate(root).join("alergenos");
            conAlergeno.select(cb.literal(1)).where(alergeno.get("idAlergeno").in(alergenoIds));
            return cb.not(cb.exists(conAlergeno));
        };
    }
}
