package es.safareyes.cafeteria.dtos.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Alta o cambio de nombre de una categoría o un alérgeno */
public record NombreRequestDto(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 60, message = "El nombre no puede superar los 60 caracteres") String nombre
) {
}
