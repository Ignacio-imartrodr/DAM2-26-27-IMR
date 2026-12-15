package PSER.ud2.servidor_cliente.chat_local_online;

import java.io.Serializable;

public record MensajeProtocolo(
        Tipo tipo,
        String contenido,
        String nombreUsuario,
        String password,
        Usuario usuario) implements Serializable {

    public enum Tipo {
        LOGIN,
        LOGIN_ACCEPTED,
        LOGIN_REJECTED,
        ROOM_PROMPT,
        JOIN_ROOM,
        ROOM_JOINED,
        ROOM_REJECTED,
        CHAT_TEXT,
        CHAT_MESSAGE,
        MESSAGE_ACK,
        SERVER_NOTICE,
        SESSION_CLOSED,
        ERROR
    }

    public MensajeProtocolo {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de mensaje no puede ser null");
        }
    }

    public static MensajeProtocolo text(Tipo tipo, String contenido) {
        return new MensajeProtocolo(tipo, contenido, null, null, null);
    }
}
