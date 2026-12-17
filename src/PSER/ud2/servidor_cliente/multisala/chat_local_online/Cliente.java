package PSER.ud2.servidor_cliente.multisala.chat_local_online;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ConnectException;
import java.net.Socket;
import java.util.Scanner;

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

    private void conectar(Scanner consola) throws IOException {
        Config conf = getConfig();
        try (Socket socket = new Socket(conf.getDirecServer(), conf.getPuerto());
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            enviarLogin(out);

            EstadoCliente estado = new EstadoCliente();
            Thread lector = new Thread(
                    () -> escucharServidor(socket, out, in, consola, conf, estado),
                    "lector-chat-offline");
            lector.setDaemon(true);
            lector.start();
            
            System.out.print("Mensaje (" + conf.getComand("FIN") + " para salir del chat): ");

            while (true) {
                synchronized (estado) {
                    while (!estado.enChat && !estado.finalizado) {
                        try {
                            estado.wait();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Se interrumpió la espera de mensajes.", e);
                        }
                    }
                    if (estado.finalizado) {
                        return;
                    }
                }
                
                if (!consola.hasNextLine()) {
                    socket.close();
                    return;
                }

                String texto = consola.nextLine();
                if (texto.equals(conf.getComand("FIN"))) {
                    synchronized (estado) {
                        estado.enChat = false;
                    }
                }
                enviar(out, MensajeProtocolo.text(MensajeProtocolo.Tipo.CHAT_TEXT, texto));
            }
        } catch (ConnectException e) {
            throw new IOException("No se pudo conectar con " + conf.getDirecServer() + ":"
                    + conf.getPuerto() + ". Comprueba la IP, el puerto y el firewall del servidor.", e);
        }
    }

    private void escucharServidor(Socket socket, ObjectOutputStream out, ObjectInputStream in,
            Scanner consola, Config conf, EstadoCliente estado) {
        try {
            while (true) {
                MensajeProtocolo mensaje = MensajeProtocolo.leer(in);
                switch (mensaje.tipo()) {
                    case LOGIN_ACCEPTED:
                        actualizarUsuario(mensaje, conf);
                        System.out.println(mensaje.contenido());
                        break;
                    case LOGIN_REJECTED:
                        System.out.println(mensaje.contenido());
                        if (!solicitarLogin(consola, out, conf)) {
                            socket.close();
                            finalizar(estado);
                            return;
                        }
                        break;
                    case ROOM_PROMPT:
                        System.out.println(mensaje.contenido());
                        if (!consola.hasNextLine()) {
                            socket.close();
                            finalizar(estado);
                            return;
                        }
                        String seleccion = consola.nextLine().trim();
                        if (seleccion.startsWith(conf.getComand("CREAR") + " ")) {
                            enviar(out, MensajeProtocolo.text(
                                    MensajeProtocolo.Tipo.CREATE_ROOM, seleccion.substring(conf.getComand("CREAR").length() + 1).trim()));
                        } else if (seleccion.equals(conf.getComand("CREAR"))) {
                            enviar(out, MensajeProtocolo.text(MensajeProtocolo.Tipo.CREATE_ROOM, ""));
                        } else {
                            enviar(out, MensajeProtocolo.text(
                                    MensajeProtocolo.Tipo.JOIN_ROOM, seleccion));
                        }
                        break;
                    case ROOM_REJECTED:
                    case SERVER_NOTICE:
                    case ERROR:
                    case CHAT_MESSAGE:
                    case MESSAGE_ACK:
                        System.out.println(mensaje.contenido());
                        break;
                    case ROOM_JOINED:
                        System.out.println(mensaje.contenido());
                        cambiarEstado(estado, true);
                        break;
                    case ROOM_LEFT:
                        System.out.println(mensaje.contenido());
                        cambiarEstado(estado, false);
                        break;
                    case SESSION_CLOSED:
                        actualizarUsuario(mensaje, conf);
                        System.out.println(mensaje.contenido());
                        if (!solicitarLogin(consola, out, conf)) {
                            socket.close();
                            finalizar(estado);
                            return;
                        }
                        break;
                    case SERVER_SHUTDOWN:
                        actualizarUsuario(mensaje, conf);
                        System.out.println(mensaje.contenido());
                        finalizar(estado);
                        return;
                    default:
                        throw new IOException("Tipo de mensaje inesperado: " + mensaje.tipo());
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            synchronized (estado) {
                if (!estado.finalizado) {
                    System.err.println("Se perdió la conexión con el servidor: " + e.getMessage());
                    estado.finalizado = true;
                    estado.notifyAll();
                }
            }
        }
    }

    private boolean solicitarLogin(Scanner consola, ObjectOutputStream out, Config conf) throws IOException {
        while (true) {
            System.out.print("Nombre de usuario?: ");
            if (!consola.hasNextLine()) {
                return false;
            }
            String nombre = consola.nextLine();

            System.out.print("Contraseña?: ");
            if (!consola.hasNextLine()) {
                return false;
            }
            String password = consola.nextLine();
            if (password.isEmpty()) {
                password = null;
            }

            us = new Usuario(nombre, password, conf);
            enviarLogin(out);
            return true;
        }
    }

    private void enviarLogin(ObjectOutputStream out) throws IOException {
        enviar(out, new MensajeProtocolo(MensajeProtocolo.Tipo.LOGIN, null,
                us.getName(), us.getPassword(), null));
    }

    private void actualizarUsuario(MensajeProtocolo mensaje, Config configCliente) {
        if (mensaje.usuario() != null) {
            us = mensaje.usuario();
            us.setConfig(configCliente);
        }
    }

    private static void enviar(ObjectOutputStream out, MensajeProtocolo mensaje) throws IOException {
        MensajeProtocolo.enviar(out, mensaje);
    }

    private static void cambiarEstado(EstadoCliente estado, boolean enChat) {
        synchronized (estado) {
            estado.enChat = enChat;
            estado.notifyAll();
        }
    }

    private static void finalizar(EstadoCliente estado) {
        synchronized (estado) {
            estado.finalizado = true;
            estado.enChat = false;
            estado.notifyAll();
        }
    }

    private static final class EstadoCliente {
        private boolean enChat;
        private boolean finalizado;
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 2) {
            throw new IllegalArgumentException("Uso: Cliente [ip-servidor] [puerto]");
        }
        Scanner consola = new Scanner(System.in);
        String direccionServidor;
        if (args.length > 0) {
            direccionServidor = args[0];
        } else {
            System.out.print("IP o nombre del servidor [localhost]: ");
            direccionServidor = consola.nextLine().trim();
            if (direccionServidor.isEmpty()) {
                direccionServidor = "localhost";
            }
        }
        int puerto = args.length > 1 ? Integer.parseInt(args[1]) : 5000;
        if (direccionServidor.isBlank()) {
            throw new IllegalArgumentException("La IP o el nombre del servidor no puede estar vacío.");
        }
        if (puerto < 1 || puerto > 65535) {
            throw new IllegalArgumentException("El puerto debe estar entre 1 y 65535.");
        }

        System.out.print("Nombre de usuario?: ");
        String nombre = consola.nextLine();

        System.out.print("Contraseña?: ");
        String password = consola.nextLine();
        if (password.isEmpty()) {
            password = null;
        }

        Config conf = new Config(puerto, direccionServidor);
        Cliente cliente = new Cliente(new Usuario(nombre, password, conf));
        cliente.conectar(consola);
    }
}
