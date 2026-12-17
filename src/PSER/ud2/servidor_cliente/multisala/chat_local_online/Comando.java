package PSER.ud2.servidor_cliente.multisala.chat_local_online;

import java.util.Locale;

public record Comando(String nombre, String firma) {
    public Comando {
        if (nombre == null || firma == null) {
            throw new IllegalArgumentException("Los valores no pueden ser null");
        }
        nombre = nombre.toUpperCase(Locale.ROOT);
    }
}
