package es.safareyes.cafeteria.controladores;

import es.safareyes.cafeteria.dtos.request.LoginDto;
import es.safareyes.cafeteria.dtos.response.LoginResponse;
import es.safareyes.cafeteria.dtos.request.UsuarioDTO;
import es.safareyes.cafeteria.servicios.UsuarioService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@AllArgsConstructor
@RequestMapping("/api/v1/auth")
public class UsuarioController {

    private UsuarioService service;

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse registrarUsuario(@Valid @RequestBody UsuarioDTO dto) {
        return service.guardarUsuario(dto);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginDto dto) {
        return service.login(dto);
    }
}
