package es.safareyes.cafeteria.validaciones;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** 8 números y la letra en la posición (número % 23) de LETRAS */
public class DniValidator implements ConstraintValidator<DniValido, String> {

    private static final String LETRAS = "TRWAGMYFPDXBNJZSQVHLCKE";

    @Override
    public boolean isValid(String dni, ConstraintValidatorContext context) {
        if (dni == null || dni.isBlank()) {
            return true;
        }
        String valor = dni.trim().toUpperCase();
        if (!valor.matches("\\d{8}[A-Z]")) {
            return false;
        }
        int numero = Integer.parseInt(valor.substring(0, 8));
        return valor.charAt(8) == LETRAS.charAt(numero % 23);
    }
}
