package es.safareyes.cafeteria.excepciones;

/** Login fallido: el gestor de errores la convierte en un 401. `campo` indica qué dato es incorrecto (email o password) */
public class CredencialesIncorrectas extends RuntimeException {
    private final String campo;

    public CredencialesIncorrectas(String message) {
        this(message, null);
    }

    public CredencialesIncorrectas(String message, String campo) {
        super(message);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
