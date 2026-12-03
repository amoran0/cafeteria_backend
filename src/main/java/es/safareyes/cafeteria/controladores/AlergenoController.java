package es.safareyes.cafeteria.controladores;

import es.safareyes.cafeteria.dtos.request.NombreRequestDto;
import es.safareyes.cafeteria.dtos.response.AlergenoResponseDto;
import es.safareyes.cafeteria.servicios.AlergenoService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@AllArgsConstructor
@RequestMapping("/api/v1/alergenos")
public class AlergenoController {
    private AlergenoService alergenoService;

    @GetMapping
    public List<AlergenoResponseDto> listar() {
        return alergenoService.listar();
    }

    @PostMapping
    public ResponseEntity<AlergenoResponseDto> crear(@Valid @RequestBody NombreRequestDto dto) {
        AlergenoResponseDto creado = alergenoService.crear(dto.nombre());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @PutMapping("/{id}")
    public AlergenoResponseDto renombrar(@PathVariable UUID id, @Valid @RequestBody NombreRequestDto dto) {
        return alergenoService.renombrar(id, dto.nombre());
    }
}
