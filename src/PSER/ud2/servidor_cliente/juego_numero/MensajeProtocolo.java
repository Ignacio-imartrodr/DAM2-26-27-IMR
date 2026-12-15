package PSER.ud2.servidor_cliente.juego_numero;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

public record MensajeProtocolo(
        Tipo tipo,
        String contenido,
        Usuario usuario) implements Serializable {

    public enum Tipo {
        LOGIN,
        LOGIN_ACCEPTED,
        LOGIN_REJECTED,
        SESSION_CLOSED,
        ROOM_PROMPT,
        MESSAGE,
        MESSAGE_ACK,
        ERROR
    }

    public MensajeProtocolo {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de mensaje no puede ser null");
        }

        if ((tipo == Tipo.SESSION_CLOSED || tipo == Tipo.LOGIN) && usuario == null){
            throw new IllegalArgumentException("Los mensajes de tipo SESION_CLOSED o LOGIN deben contener un usuario");
        }
    }

    public static MensajeProtocolo text(Tipo tipo, String contenido) {
        return new MensajeProtocolo(tipo, contenido, null);
    }

    public static MensajeProtocolo leer(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Object recibido = in.readObject();
        if (!(recibido instanceof MensajeProtocolo mensaje)) {
            throw new IOException("Tipo de mensaje de protocolo no válido.");
        }
        return mensaje;
    }

    public static void enviar(ObjectOutputStream out, MensajeProtocolo mensaje) throws IOException {
        out.writeObject(mensaje);
        out.flush();
        out.reset();
    }
}
