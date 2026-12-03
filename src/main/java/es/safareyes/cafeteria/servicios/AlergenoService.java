package es.safareyes.cafeteria.servicios;

import es.safareyes.cafeteria.dtos.response.AlergenoResponseDto;
import es.safareyes.cafeteria.excepciones.ElementoDuplicado;
import es.safareyes.cafeteria.excepciones.ElementoNoEncontrado;
import es.safareyes.cafeteria.modelos.Alergeno;
import es.safareyes.cafeteria.repositorios.IAlergenoRepositorio;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class AlergenoService {
    private IAlergenoRepositorio alergenoRepositorio;

    /** Lista para el filtro de la carta (RF-02 necesita el id del alérgeno a excluir) */
    public List<AlergenoResponseDto> listar() {
        return alergenoRepositorio.findAll(Sort.by("nombre")).stream()
                .map(AlergenoService::toDto)
                .toList();
    }

    public AlergenoResponseDto crear(String nombre) {
        String limpio = nombre.trim();
        if (alergenoRepositorio.existsByNombreIgnoreCase(limpio)) {
            throw new ElementoDuplicado("Ya existe un alérgeno llamado '" + limpio + "'");
        }
        Alergeno alergeno = new Alergeno();
        alergeno.setNombre(limpio);
        return toDto(alergenoRepositorio.save(alergeno));
    }

    public AlergenoResponseDto renombrar(UUID id, String nombre) {
        String limpio = nombre.trim();
        Alergeno alergeno = alergenoRepositorio.findById(id)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe ningún alérgeno con id " + id));
        if (alergenoRepositorio.existsByNombreIgnoreCaseAndIdAlergenoNot(limpio, id)) {
            throw new ElementoDuplicado("Ya existe un alérgeno llamado '" + limpio + "'");
        }
        alergeno.setNombre(limpio);
        return toDto(alergenoRepositorio.save(alergeno));
    }

    private static AlergenoResponseDto toDto(Alergeno alergeno) {
        return new AlergenoResponseDto(alergeno.getIdAlergeno(), alergeno.getNombre());
    }
}
