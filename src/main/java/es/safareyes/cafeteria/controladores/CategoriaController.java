package es.safareyes.cafeteria.controladores;

import es.safareyes.cafeteria.dtos.response.CategoriaResponseDto;
import es.safareyes.cafeteria.dtos.response.CategoriasActivos;
import es.safareyes.cafeteria.dtos.request.DisponibilidadRequestDto;
import es.safareyes.cafeteria.dtos.request.NombreRequestDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.*;
import es.safareyes.cafeteria.servicios.CategoriaService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@AllArgsConstructor
@RequestMapping("/api/v1/categorias")
public class CategoriaController {

    private CategoriaService categoriaService;

    @GetMapping
    public List<CategoriasActivos> listar() {
        return categoriaService.listarCategorias();
    }

    @PostMapping
    public ResponseEntity<CategoriaResponseDto> crear(@Valid @RequestBody NombreRequestDto dto) {
        CategoriaResponseDto creada = categoriaService.crear(dto.nombre());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @PutMapping("/{id}")
    public CategoriaResponseDto renombrar(@PathVariable UUID id, @Valid @RequestBody NombreRequestDto dto) {
        return categoriaService.renombrar(id, dto.nombre());
    }

    @PatchMapping("/{id}/disponibilidad")
    public CategoriaResponseDto disponibilidad(@PathVariable UUID id,
                                               @Valid @RequestBody DisponibilidadRequestDto dto) {
        return categoriaService.cambiarDisponibilidad(id, dto.disponible());
    }
}
