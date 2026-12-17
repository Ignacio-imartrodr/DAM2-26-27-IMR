package PSER.ud2.servidor_cliente.multisala.chat_local_online;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class Servidor {
    private final String id;
    private final Config conf;
    private final GestorConexiones gestConex;
    private volatile boolean off = true;
    private volatile ServerSocket serverSocket;
    private int siguienteConexion;

    public Servidor(Config conf, String id, Set<Usuario> administradores) throws IOException {
        this.conf = Objects.requireNonNull(conf, "La configuración no puede ser null");
        this.id = id == null ? Objects.toIdentityString(this) : id;
        this.gestConex = new GestorConexiones(administradores, conf);
    }

    public Servidor(Config conf, Usuario... administradores) throws IOException {
        this(conf, null, Set.of(administradores));
    }

    public String getId() {
        return id;
    }

    public boolean isOff() {
        return off;
    }

    public boolean shutdown(Usuario usuario) {
        if (usuario == null || !gestConex.validarAdministrador(usuario.getName(), usuario.getPassword())) {
            return false;
        }
        apagar();
        return true;
    }

    public void turnOn(Usuario usuario) throws IOException {
        if (usuario == null || !gestConex.validarAdministrador(usuario.getName(), usuario.getPassword())) {
            throw new IllegalAccessError("El usuario no tiene permisos para encender el servidor");
        }
        if (!off) {
            throw new IllegalStateException("El servidor ya está encendido");
        }

        serverSocket = new ServerSocket(conf.getPuerto());
        off = false;
        funcionamiento();
    }

    private void funcionamiento() {
        System.out.println("Servidor escuchando en todas las interfaces, puerto " + conf.getPuerto());
        mostrarDireccionesLocales();
        while (!off) {
            try {
                Socket socket = serverSocket.accept();
                if (off) {
                    socket.close();
                    continue;
                }
                ConexionServidor conexion;
                synchronized (this) {
                    conexion = new ConexionServidor(++siguienteConexion, socket, this);
                }
                conexion.start();
            } catch (IOException e) {
                if (!off) {
                    System.err.println("Error aceptando una conexión: " + e.getMessage());
                    apagar();
                }
            }
        }
        System.out.println("Servidor apagado; las sesiones activas pueden terminar.");
    }

    private void mostrarDireccionesLocales() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (!networkInterface.isUp() || networkInterface.isLoopback()) {
                    continue;
                }
                for (Enumeration<InetAddress> addresses = networkInterface.getInetAddresses();
                        addresses.hasMoreElements();) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address) {
                        System.out.println("IP LAN (" + networkInterface.getDisplayName() + "): "
                                + address.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            System.err.println("No se pudieron consultar las IP locales: " + e.getMessage());
        }
    }

    private boolean apagar(ConexionServidor solicitante) {
        if (solicitante == null || !gestConex.validarAdministrador(solicitante.getUserName(), solicitante.getUserPassword())) {
            return false;
        }
        apagar();
        return true;
    }

    private synchronized String iniciarSesion(ConexionServidor conexion, String nombre, String password) {
        if (off) {
            return "El servidor está dejando de aceptar conexiones.";
        }
        return gestConex.iniciarSesion(conexion, nombre, password);
    }

    private void apagar() {
        synchronized (this) {
            if (off) {
                return;
            }
            off = true;
            ServerSocket socket = serverSocket;
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("No se pudo cerrar el socket del servidor: " + e.getMessage());
                }
            }
        }

        String aviso = "El servidor dejará de aceptar conexiones. Termina tu sesión con "
                + conf.getComand("FIN") + ".";
        gestConex.avisarChats(aviso);
        for (ConexionServidor conexion : gestConex.conexionesFueraDeChat()) {
            conexion.desconectarPorApagado(aviso);
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 1) {
            throw new IllegalArgumentException("Uso: Servidor [puerto]");
        }
        int puerto = args.length == 0 ? 5000 : Integer.parseInt(args[0]);
        Usuario admin = new Usuario("admin", "qwertY");
        Servidor servidor = new Servidor(new Config(puerto, "localhost"), admin);
        servidor.turnOn(admin);
    }

    private static final class ConexionServidor extends Thread {
        private final Socket socket;
        private final Servidor servidor;
        private final AtomicBoolean cerrada = new AtomicBoolean();
        private volatile ObjectOutputStream out;
        private volatile ObjectInputStream in;
        private volatile Usuario usuario;
        private volatile String claveUsuario;
        private volatile String chatKey;

        private ConexionServidor(int idConexion, Socket socket, Servidor servidor) {
            super(String.valueOf(idConexion));
            this.socket = socket;
            this.servidor = servidor;
        }

        @Override
        public void run() {
            SocketAddress direccionCliente = socket.getRemoteSocketAddress();
            System.out.println("Se ha conectado " + direccionCliente);
            try (Socket socketCerrable = socket) {
                out = new ObjectOutputStream(socketCerrable.getOutputStream());
                out.flush();
                in = new ObjectInputStream(socketCerrable.getInputStream());

                while (!cerrada.get()) {
                    if (servidor.isOff()) {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.SERVER_SHUTDOWN,
                                "El servidor está apagado."));
                        return;
                    }

                    MensajeProtocolo login = MensajeProtocolo.leer(in);
                    if (login.tipo() != MensajeProtocolo.Tipo.LOGIN) {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.LOGIN_REJECTED,
                                "Se esperaba un mensaje de inicio de sesión."));
                        continue;
                    }

                    String errorLogin = servidor.iniciarSesion(
                            this, login.nombreUsuario(), login.password());
                    if (errorLogin != null) {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.LOGIN_REJECTED, errorLogin));
                        continue;
                    }

                    enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.LOGIN_ACCEPTED,
                            "Conexión establecida.", null, null, usuario));
                    if (atenderCliente()) {
                        return;
                    }
                }
            } catch (EOFException e) {
                System.out.println("El cliente cerró la conexión.");
            } catch (ClassNotFoundException | ClassCastException e) {
                System.err.println("El cliente envió un objeto no reconocido.");
            } catch (IOException e) {
                if (!cerrada.get()) {
                    System.err.println("Error en la conexión con " + direccionCliente + ": " + e.getMessage());
                }
                for (ConexionServidor miembro : servidor.gestConex.salirChat(this)) {
                    try {
                        miembro.enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.SERVER_NOTICE,
                                getUserName() + " perdió la conexión."));
                    } catch (IOException io) {
                        miembro.abortar();
                    }
                }
            } finally {
                cerrada.set(true);
                servidor.gestConex.cerrarSesion(this);
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("No se pudo cerrar la conexión: " + e.getMessage());
                }
                System.out.println("Se ha desconectado " + direccionCliente);
            }
        }

        private boolean atenderCliente() throws IOException, ClassNotFoundException {
            while (!cerrada.get()) {
                List<String> chatsDisponibles = servidor.gestConex.chatsDisponibles();
                StringBuilder pregunta = new StringBuilder("Chats disponibles:\n");
                if (chatsDisponibles.isEmpty()) {
                    pregunta.append("  (ninguno todavía)\n");
                } else {
                    for (String chatDisponible : chatsDisponibles) {
                        pregunta.append("  - ").append(chatDisponible).append('\n');
                    }
                }
                if (servidor.isOff()) {
                    pregunta.append("El servidor está apagado. Escribe ")
                            .append(servidor.conf.getComand("FIN"))
                            .append(" para cerrar sesión.");
                } else {
                    pregunta.append("Escribe el nombre de un chat para entrar, /crear <nombre> "
                            + "para crear uno nuevo o ")
                            .append(servidor.conf.getComand("FIN"))
                            .append(" para cerrar sesión.");
                }
                enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_PROMPT, pregunta.toString()));
                MensajeProtocolo seleccion = MensajeProtocolo.leer(in);
                if (seleccion.tipo() != MensajeProtocolo.Tipo.JOIN_ROOM
                        && seleccion.tipo() != MensajeProtocolo.Tipo.CREATE_ROOM) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                            "Se esperaba entrar en un chat o crear uno."));
                    continue;
                }

                String chat = seleccion.contenido() == null ? "" : seleccion.contenido().trim();
                if (chat.isEmpty() || chat.contains("\n") || chat.contains("\r")) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_REJECTED,
                            "El nombre del chat no puede estar vacío ni contener saltos de línea."));
                    continue;
                }
                boolean crearChat = seleccion.tipo() == MensajeProtocolo.Tipo.CREATE_ROOM;
                if (!crearChat && chat.equals(servidor.conf.getComand("FIN"))) {
                    Usuario perfil = servidor.gestConex.cerrarSesion(this);
                    usuario = null;
                    if (servidor.isOff()) {
                        enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.SERVER_SHUTDOWN,
                                "Sesión cerrada; el servidor está apagado.", null, null, perfil));
                        cerrada.set(true);
                        return true;
                    }
                    enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.SESSION_CLOSED,
                            "Sesión cerrada. Puedes iniciar sesión con otra cuenta.",
                            null, null, perfil));
                    return false;
                }
                if (!crearChat && chat.equals(servidor.conf.getComand("APAGAR"))) {
                    if (servidor.apagar(this)) {
                        continue;
                    }
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_REJECTED,
                            "Solo un administrador puede apagar el servidor."));
                    continue;
                }
                if (chat.equals(servidor.conf.getComand("FIN"))
                        || chat.equals(servidor.conf.getComand("APAGAR"))) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_REJECTED,
                            "Ese nombre está reservado para un comando."));
                    continue;
                }
                if (servidor.off || !servidor.gestConex.entrarChat(this, chat, crearChat)) {
                    String motivo = crearChat
                            ? "Ese chat ya existe. Escribe su nombre para entrar."
                            : "Ese chat no existe. Usa /crear <nombre> para crearlo.";
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_REJECTED,
                            servidor.off ? "El servidor está apagado." : motivo));
                    continue;
                }

                enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_JOINED,
                        "Has entrado en \"" + chat + "\", " + servidor.conf.getComand("FIN") + " para salir"));
                atenderChat();
            }
            return true;
        }

        private void atenderChat() throws IOException, ClassNotFoundException {
            while (!cerrada.get()) {
                MensajeProtocolo mensaje = MensajeProtocolo.leer(in);
                if (mensaje.tipo() != MensajeProtocolo.Tipo.CHAT_TEXT || mensaje.contenido() == null) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                            "Se esperaba un mensaje de chat."));
                    continue;
                }

                String texto = mensaje.contenido();
                if (texto.equals(servidor.conf.getComand("FIN"))) {
                    for (ConexionServidor miembro : servidor.gestConex.salirChat(this)) {
                        try {
                            miembro.enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.SERVER_NOTICE,
                                    getUserName() + " salió del chat."));
                        } catch (IOException e) {
                            miembro.abortar();
                        }
                    }
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ROOM_LEFT,
                            "Has salido del chat."));
                    return;
                }
                if (texto.equals(servidor.conf.getComand("APAGAR"))) {
                    if (servidor.apagar(this)) {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.SERVER_NOTICE,
                                "Servidor apagado; puedes terminar tu sesión."));
                    } else {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "Solo un administrador puede apagar el servidor."));
                    }
                    continue;
                }

                if (!servidor.gestConex.difundir(this, texto)) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.MESSAGE_ACK,
                            "No se pudo entregar el mensaje a todos los participantes."));
                }
            }
        }

        private void enviar(MensajeProtocolo mensaje) throws IOException {
            MensajeProtocolo.enviar(out, mensaje);
        }

        private String getUserName() {
            return usuario == null ? null : usuario.getName();
        }

        private String getUserPassword() {
            return usuario == null ? null : usuario.getPassword();
        }

        private void desconectarPorApagado(String aviso) {
            if (!cerrada.compareAndSet(false, true)) {
                return;
            }
            Usuario perfil = servidor.gestConex.cerrarSesion(this);
            try {
                enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.SERVER_NOTICE, aviso));
                enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.SERVER_SHUTDOWN,
                        "Sesión cerrada porque el servidor se está apagando.",
                        null, null, perfil));
            } catch (IOException e) {
                System.err.println("No se pudo avisar al cliente antes de desconectarlo: " + e.getMessage());
            } finally {
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("No se pudo cerrar la conexión: " + e.getMessage());
                }
            }
        }

        private void abortar() {
            if (cerrada.compareAndSet(false, true)) {
                servidor.gestConex.cerrarSesion(this);
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("No se pudo cerrar la conexión: " + e.getMessage());
                }
            }
        }
    }

    private static final class GestorConexiones {
        private final Map<String, Usuario> usuarios = new HashMap<>();
        private final Map<String, ConexionServidor> sesionesActivas = new HashMap<>();
        private final Map<String, Set<ConexionServidor>> chats = new HashMap<>();
        private final Map<String, String> nombresChats = new HashMap<>();
        private final Set<String> administradores = new HashSet<>();
        private final Set<ConexionServidor> conexiones = new HashSet<>();
        private final Config conf;

        private GestorConexiones(Set<Usuario> administradores, Config conf) {
            this.conf = conf;
            if (administradores == null) {
                return;
            }
            for (Usuario admin : administradores) {
                if (admin == null || admin.getName() == null || admin.getName().isBlank()) {
                    throw new IllegalArgumentException("Los administradores deben tener nombre.");
                }
                String nombre = admin.getName().trim();
                this.administradores.add(nombre);
                usuarios.put(nombre, new Usuario(nombre, admin.getPassword(), conf));
            }
        }

        private synchronized String iniciarSesion(ConexionServidor conexion, String nombre, String password) {
            if (nombre == null || nombre.isBlank()) {
                return "El nombre de usuario no puede estar vacío.";
            }
            nombre = nombre.trim();
            Usuario usuario = usuarios.get(nombre);
            if (usuario == null) {
                usuario = new Usuario(nombre, password, conf);
                usuarios.put(nombre, usuario);
            } else if (!Objects.equals(usuario.getPassword(), password)) {
                return "La contraseña no es correcta.";
            }
            if (sesionesActivas.containsKey(nombre)) {
                return "Ese usuario ya tiene una sesión activa.";
            }

            conexion.claveUsuario = nombre;
            conexion.usuario = usuario;
            sesionesActivas.put(nombre, conexion);
            conexiones.add(conexion);
            usuario.addInicio(nombreServidor());
            return null;
        }

        private String nombreServidor() {
            return conf.getDirecServer() + ":" + conf.getPuerto();
        }

        private synchronized boolean validarAdministrador(String nombre, String password) {
            if (nombre == null) {
                return false;
            }
            String clave = nombre.trim();
            if (!administradores.contains(clave)) {
                return false;
            }
            Usuario usuario = usuarios.get(clave);
            return usuario != null && Objects.equals(usuario.getPassword(), password);
        }

        private synchronized boolean entrarChat(ConexionServidor conexion, String nombreChat, boolean crear) {
            if (conexion == null || nombreChat == null || conexion.claveUsuario == null
                    || sesionesActivas.get(conexion.claveUsuario) != conexion || conexion.chatKey != null) {
                return false;
            }
            String clave = nombreChat.trim().toLowerCase(Locale.ROOT);
            if (clave.isEmpty()) {
                return false;
            }
            Set<ConexionServidor> miembros = chats.get(clave);
            if (crear) {
                if (miembros != null) {
                    return false;
                }
                miembros = new HashSet<>();
                chats.put(clave, miembros);
                nombresChats.put(clave, nombreChat.trim());
            } else if (miembros == null) {
                return false;
            }
            miembros.add(conexion);
            conexion.chatKey = clave;
            return true;
        }

        private synchronized List<String> chatsDisponibles() {
            List<String> disponibles = new ArrayList<>(nombresChats.values());
            Collections.sort(disponibles, String.CASE_INSENSITIVE_ORDER);
            return disponibles;
        }

        private List<ConexionServidor> salirChat(ConexionServidor conexion) {
            synchronized (this) {
                if (conexion == null || conexion.chatKey == null) {
                    return List.of();
                }
                Set<ConexionServidor> miembros = chats.get(conexion.chatKey);
                if (miembros == null || !miembros.remove(conexion)) {
                    conexion.chatKey = null;
                    return List.of();
                }
                List<ConexionServidor> restantes = new ArrayList<>(miembros);
                conexion.chatKey = null;
                return restantes;
            }
        }

        private boolean difundir(ConexionServidor emisor, String texto) {
            List<ConexionServidor> destinatarios;
            String sala;
            synchronized (this) {
                sala = emisor.chatKey;
                Set<ConexionServidor> miembros = sala == null ? null : chats.get(sala);
                if (miembros == null || !miembros.contains(emisor)) {
                    return false;
                }
                destinatarios = new ArrayList<>(miembros);
            }

            MensajeProtocolo mensaje = MensajeProtocolo.text(
                    MensajeProtocolo.Tipo.CHAT_MESSAGE, emisor.getUserName() + ": " + texto);
            boolean enviadoATodos = true;
            for (ConexionServidor destinatario : destinatarios) {
                if (destinatario != emisor) {
                    try {
                        destinatario.enviar(mensaje);
                    } catch (IOException e) {
                        enviadoATodos = false;
                        destinatario.abortar();
                    }
                }
            }
            return enviadoATodos;
        }

        private void avisarChats(String aviso) {
            List<ConexionServidor> destinatarios;
            synchronized (this) {
                Set<ConexionServidor> miembros = new HashSet<>();
                for (Set<ConexionServidor> chat : chats.values()) {
                    miembros.addAll(chat);
                }
                destinatarios = new ArrayList<>(miembros);
            }
            MensajeProtocolo mensaje = MensajeProtocolo.text(MensajeProtocolo.Tipo.SERVER_NOTICE, aviso);
            for (ConexionServidor destinatario : destinatarios) {
                try {
                    destinatario.enviar(mensaje);
                } catch (IOException e) {
                    destinatario.abortar();
                }
            }
        }

        private synchronized List<ConexionServidor> conexionesFueraDeChat() {
            List<ConexionServidor> resultado = new ArrayList<>();
            for (ConexionServidor conexion : conexiones) {
                if (conexion.chatKey == null) {
                    resultado.add(conexion);
                }
            }
            return resultado;
        }

        private synchronized Usuario cerrarSesion(ConexionServidor conexion) {
            if (conexion == null || conexion.claveUsuario == null) {
                return null;
            }
            String nombre = conexion.claveUsuario;
            sesionesActivas.remove(nombre, conexion);
            conexiones.remove(conexion);
            if (conexion.chatKey != null) {
                Set<ConexionServidor> miembros = chats.get(conexion.chatKey);
                if (miembros != null) {
                    miembros.remove(conexion);
                }
                conexion.chatKey = null;
            }
            return usuarios.get(nombre);
        }
    }
}