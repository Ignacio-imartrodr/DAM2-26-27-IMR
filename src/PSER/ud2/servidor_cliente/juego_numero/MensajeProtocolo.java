package PSER.ud2.servidor_cliente.juego_numero;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;

public record MensajeProtocolo(
        Tipo tipo,
        String contenido,
        String nombreUsuario,
        String password,
        Usuario usuario,
        Boolean varacion) implements Serializable {

    public enum Tipo {
        LOGIN,
        LOGIN_ACCEPTED,
        LOGIN_REJECTED,
        CLIENT_TEXT,
        CHAT_MESSAGE,
        MESSAGE_ACK,
        SERVER_NOTICE,
        SERVER_SHUTDOWN,
        SESSION_CLOSED,
        ERROR
    }

    public MensajeProtocolo {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de mensaje no puede ser null");
        }
    }
    public MensajeProtocolo(Tipo tipo, String contenido, String nombreUsuario, String password, Usuario usuario) {
        this(tipo, contenido, nombreUsuario, password, usuario, false);
    }

    public static MensajeProtocolo text(Tipo tipo, String contenido) {
        return new MensajeProtocolo(tipo, contenido, null, null, null);
    }
    
    public static MensajeProtocolo valoracion(Boolean valoracion, String contenido) {
        return new MensajeProtocolo(Tipo.MESSAGE_ACK, contenido, null, null, null, valoracion);
    }
    
    public static MensajeProtocolo leer(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Object recibido = in.readObject();
        if (!(recibido instanceof MensajeProtocolo mensaje)) {
            throw new IOException("Tipo de mensaje de protocolo no válido.");
        }
        return mensaje;
    }

    public static void enviar(ObjectOutputStream out, MensajeProtocolo mensaje) throws IOException {
        if (out == null) {
            throw new IOException("La conexión todavía no tiene un flujo de salida.");
        }
        synchronized (out) {
            out.writeObject(mensaje);
            out.flush();
            out.reset();
        }
    }
}