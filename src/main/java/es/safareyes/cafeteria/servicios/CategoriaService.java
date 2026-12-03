package es.safareyes.cafeteria.servicios;

import es.safareyes.cafeteria.conversores.CategoriaMapper;
import es.safareyes.cafeteria.dtos.response.CategoriaResponseDto;
import es.safareyes.cafeteria.dtos.response.CategoriasActivos;
import es.safareyes.cafeteria.excepciones.ElementoDuplicado;
import es.safareyes.cafeteria.excepciones.ElementoNoEncontrado;
import lombok.AllArgsConstructor;
import es.safareyes.cafeteria.modelos.Categoria;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import es.safareyes.cafeteria.repositorios.ICategoriaRepositorio;
import es.safareyes.cafeteria.repositorios.IProductoRepositorio;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class CategoriaService {

    private ICategoriaRepositorio categoriaRepositorio;
    private IProductoRepositorio productoRepositorio;
    private CategoriaMapper mapper;

    public List<CategoriasActivos> listarCategorias() {
        return categoriaRepositorio.buscarCategoriasProductosActivos();
    }

    public CategoriaResponseDto crear(String nombre) {
        String limpio = nombre.trim();
        if (categoriaRepositorio.existsByNombreIgnoreCase(limpio)) {
            throw new ElementoDuplicado("Ya existe una categoría llamada '" + limpio + "'");
        }
        Categoria categoria = new Categoria();
        categoria.setNombre(limpio);
        return mapper.toDto(categoriaRepositorio.save(categoria));
    }

    public CategoriaResponseDto renombrar(UUID id, String nombre) {
        String limpio = nombre.trim();
        Categoria categoria = buscar(id);
        if (categoriaRepositorio.existsByNombreIgnoreCaseAndIdCategoriaNot(limpio, id)) {
            throw new ElementoDuplicado("Ya existe una categoría llamada '" + limpio + "'");
        }
        categoria.setNombre(limpio);
        return mapper.toDto(categoriaRepositorio.save(categoria));
    }

    /** RF-03: agota o repone la categoría y todos sus productos en una sola operación (UPDATE masivo, Q4) */
    @Transactional
    public CategoriaResponseDto cambiarDisponibilidad(UUID id, Boolean disponible) {
        Categoria categoria = buscar(id);
        categoria.setDisponible(disponible);
        productoRepositorio.cambiarDisponibilidadCategoria(id, disponible);
        return mapper.toDto(categoria);
    }

    private Categoria buscar(UUID id) {
        return categoriaRepositorio.findById(id)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe ninguna categoría con id " + id));
    }
}
