package PSER.ud2.servidor_cliente.sesiado;

import java.io.Serializable;

public record MensajeProtocolo(
        Tipo tipo,
        String contenido,
        String password,
        Usuario usuario) implements Serializable {

    public enum Tipo {
        LOGIN,
        LOGIN_ACCEPTED,
        LOGIN_REJECTED,
        ROOM_PROMPT,
        MESSAGE,
        MESSAGE_ACK,
        SESSION_CLOSED,
        ERROR
    }

    public MensajeProtocolo {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de mensaje no puede ser null");
        }
    }

    public static MensajeProtocolo text(Tipo tipo, String contenido) {
        return new MensajeProtocolo(tipo, contenido, null, null);
    }
}
