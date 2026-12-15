package PSER.ud2.servidor_cliente.chat_local_online;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class Cliente {
    private volatile Usuario us;

    public Cliente(Usuario us) {
        if (us == null || us.getConfig() == null) {
            throw new IllegalArgumentException("El usuario y su configuración no pueden ser null");
        }
        this.us = us;
    }

    public Usuario getUs() {
        return us;
    }

    public Config getConfig() {
        return us.getConfig();
    }

    public void setConfig(Config conf) {
        us.setConfig(conf);
    }

    public void conectar() throws IOException {
        conectar(new Scanner(System.in));
    }

    private void conectar(Scanner sc) throws IOException {
        Config conf = getConfig();
        try (Socket socket = new Socket(conf.getDirecServer(), conf.getPuerto());
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = crearEntrada(socket)) {
            enviar(out, new MensajeProtocolo(MensajeProtocolo.Tipo.LOGIN, null,
                    us.getName(), us.getPassword(), null));

            MensajeProtocolo respuesta = leer(in);
            if (respuesta.tipo() == MensajeProtocolo.Tipo.LOGIN_REJECTED) {
                System.out.println(respuesta.contenido());
                return;
            }
            if (respuesta.tipo() != MensajeProtocolo.Tipo.LOGIN_ACCEPTED) {
                throw new IOException("Respuesta de inicio de sesión inesperada.");
            }
            System.out.println(respuesta.contenido());

            boolean unido = false;
            while (!unido) {
                respuesta = leer(in);
                switch (respuesta.tipo()) {
                    case ROOM_PROMPT:
                        System.out.println(respuesta.contenido());
                        if (!sc.hasNextLine()) {
                            return;
                        }
                        enviar(out, MensajeProtocolo.text(
                                MensajeProtocolo.Tipo.JOIN_ROOM, sc.nextLine()));
                        break;
                    case ROOM_REJECTED:
                    case SERVER_NOTICE:
                    case ERROR:
                        System.err.println(respuesta.contenido());
                        break;
                    case ROOM_JOINED:
                        System.out.println(respuesta.contenido());
                        unido = true;
                        break;
                    case SESSION_CLOSED:
                        actualizarUsuario(respuesta, conf);
                        System.out.println(respuesta.contenido());
                        return;
                    default:
                        throw new IOException("Mensaje inesperado antes de entrar al chat: " + respuesta.tipo());
                }
            }

            escucharChat(socket, out, in, sc, conf);
        } catch (ClassNotFoundException e) {
            throw new IOException("El servidor envió un objeto no reconocido.", e);
        }
    }

    private ObjectInputStream crearEntrada(Socket socket) throws IOException {
        return new ObjectInputStream(socket.getInputStream());
    }

    private void escucharChat(Socket socket, ObjectOutputStream out, ObjectInputStream in,
            Scanner consola, Config conf) throws IOException, ClassNotFoundException {
        CountDownLatch sesionCerrada = new CountDownLatch(1);
        AtomicBoolean lectorTerminado = new AtomicBoolean();

        Thread lector = new Thread(() -> {
            try {
                while (true) {
                    MensajeProtocolo mensaje = leer(in);
                    switch (mensaje.tipo()) {
                        case CHAT_MESSAGE:
                        case MESSAGE_ACK:
                        case SERVER_NOTICE:
                        case ERROR:
                            System.out.println(mensaje.contenido());
                            break;
                        case SESSION_CLOSED:
                            actualizarUsuario(mensaje, conf);
                            System.out.println(mensaje.contenido());
                            sesionCerrada.countDown();
                            return;
                        default:
                            System.out.println("Mensaje de protocolo inesperado: " + mensaje.tipo());
                    }
                }
            } catch (IOException | ClassNotFoundException e) {
                if (!lectorTerminado.get()) {
                    System.err.println("Se perdió la conexión con el servidor: " + e.getMessage());
                }
            } finally {
                sesionCerrada.countDown();
            }
        }, "lector-chat");
        lector.setDaemon(true);
        lector.start();

        while (sesionCerrada.getCount() > 0) {
            System.out.print("Mensaje ("
                    + conf.getComand("FIN") + " para salir): ");
            if (!consola.hasNextLine()) {
                lectorTerminado.set(true);
                socket.close();
                return;
            }
            String texto = consola.nextLine();
            enviar(out, MensajeProtocolo.text(MensajeProtocolo.Tipo.CHAT_TEXT, texto));
            if (texto.equals(conf.getComand("FIN"))) {
                try {
                    sesionCerrada.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Se interrumpió la espera de cierre de sesión.", e);
                }
            }
        }
    }

    private void actualizarUsuario(MensajeProtocolo mensaje, Config configCliente) {
        if (mensaje.usuario() != null) {
            us = mensaje.usuario();
            us.setConfig(configCliente);
        }
    }

    private static MensajeProtocolo leer(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Object recibido = in.readObject();
        if (!(recibido instanceof MensajeProtocolo mensaje)) {
            throw new IOException("Tipo de mensaje de protocolo no válido.");
        }
        return mensaje;
    }

    private static void enviar(ObjectOutputStream out, MensajeProtocolo mensaje) throws IOException {
        synchronized (out) {
            out.writeObject(mensaje);
            out.flush();
            out.reset();
        }
    }

    public static void main(String[] args) throws IOException {
        Scanner consola = new Scanner(System.in);
        System.out.print("Nombre de usuario?: ");
        String nombre = consola.nextLine();

        System.out.print("Contraseña?: ");
        String password = consola.nextLine();
        if (password.isEmpty()) {
            password = null;
        }

        Cliente cliente = new Cliente(new Usuario(nombre, password, new Config("192.168.56.1")));
        cliente.conectar(consola);
    }
}
