package es.safareyes.cafeteria.controladores;

import es.safareyes.cafeteria.dtos.request.CuponRequestDto;
import es.safareyes.cafeteria.dtos.response.CuponResponseDto;
import es.safareyes.cafeteria.dtos.request.CuponValidacionRequestDto;
import es.safareyes.cafeteria.dtos.response.CuponValidacionResponseDto;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import es.safareyes.cafeteria.servicios.CuponService;

import java.net.URI;
import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("/api/v1/cupones")
public class CuponController {
    private CuponService cuponService;

    @PostMapping
    public ResponseEntity<CuponResponseDto> crear(@Valid @RequestBody CuponRequestDto dto) {
        CuponResponseDto creado = cuponService.crear(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @GetMapping
    public List<CuponResponseDto> listar() {
        return cuponService.listar();
    }

    @PostMapping("/validar")
    public CuponValidacionResponseDto validar(@Valid @RequestBody CuponValidacionRequestDto dto) {
        return cuponService.validar(dto.codigo(), dto.subtotal(), dto.email());
    }
}
