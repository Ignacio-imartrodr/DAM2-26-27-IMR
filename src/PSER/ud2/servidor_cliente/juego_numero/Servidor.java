package PSER.ud2.servidor_cliente.juego_numero;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
    private final AdivinaNum juegoNum;
    private int ronda;

    public Servidor(Config conf, String id, Set<Usuario> administradores) throws IOException {
        this.conf = Objects.requireNonNull(conf, "La configuración no puede ser null");
        this.id = id == null ? Objects.toIdentityString(this) : id;
        this.gestConex = new GestorConexiones(administradores, conf);
        this.juegoNum = new AdivinaNum();
        this.ronda = 1;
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
        System.out.println("Servidor encendido en el puerto " + conf.getPuerto());
        while (!off && !juegoNum.isIniciado()) {
            try {
                if (!juegoNum.isIniciado()) {
                    Socket socket = serverSocket.accept();
                    ConexionServidor conexion;
                    synchronized (this) {
                        if (off) {
                            socket.close();
                            continue;
                        }
                        conexion = new ConexionServidor(++siguienteConexion, socket, this);
                        gestConex.registrarConexion(conexion);
                    }
                    conexion.start();
                    if (gestConex.conexionesActivas().size() == AdivinaNum.getMinJugadores()) {
                        gestConex.avisar(gestConex.conexionesActivas(), "Ya hay suficientes jugadores, envía un número para empezar!");
                    }
                }
            } catch (IOException e) {
                if (!off) {
                    System.err.println("Error aceptando una conexión: " + e.getMessage());
                    apagar();
                }
            }
        }
        System.out.println("Servidor apagado.");
    }

    private boolean apagar(ConexionServidor solicitante) {
        if (solicitante == null || !gestConex.validarAdministrador(solicitante.getUserName(), solicitante.getUserPassword())) {
            return false;
        }
        apagar();
        return true;
    }

    private synchronized ResultadoLogin iniciarSesion(ConexionServidor conexion, String nombre, String password) {
        if (off) {
            return ResultadoLogin.fallo("El servidor está apagado.");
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

        String aviso = "El servidor se ha apagado. Conexión cerrada.";
        for (ConexionServidor conexion : gestConex.conexionesActivas()) {
            conexion.desconectarPorApagado(aviso);
        }
    }

    public static void main(String[] args) throws IOException {
        Usuario admin = new Usuario("admin", "qwertY");
        Servidor servidor = new Servidor(new Config(5000, "localhost"), admin);
        servidor.turnOn(admin);
    }

    private record ResultadoLogin(
            String error,
            String nombreUsuario,
            Usuario usuario,
            int totalConectados,
            List<ConexionServidor> otros) {
        private static ResultadoLogin fallo(String error) {
            return new ResultadoLogin(error, null, null, 0, List.of());
        }
    }

    private record ResultadoCierreSesion(
            Usuario perfil,
            String nombreUsuario,
            List<ConexionServidor> restantes) {
    }

    private static final class ConexionServidor extends Thread {
        private final Socket socket;
        private final Servidor servidor;
        private final AtomicBoolean cerrada = new AtomicBoolean();
        private volatile ObjectOutputStream out;
        private volatile ObjectInputStream in;
        private volatile Usuario usuario;
        private volatile String claveIdUsuario;
        private int intentos;

        private ConexionServidor(int idConexion, Socket socket, Servidor servidor) {
            super(String.valueOf(idConexion));
            this.socket = socket;
            this.servidor = servidor;
            intentos = 0;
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

                    ResultadoLogin resultado = servidor.iniciarSesion(
                            this, login.nombreUsuario(), login.password());
                    if (resultado.error() != null) {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.LOGIN_REJECTED, resultado.error()));
                        continue;
                    }

                    enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.LOGIN_ACCEPTED,
                            "Bienvenido a Adivina el nº!\nUsuarios conectados: " + resultado.totalConectados(),
                            null, null, resultado.usuario()));
                    servidor.gestConex.avisar(resultado.otros(),
                            resultado.nombreUsuario() + " ha entrado. Usuarios conectados: "
                                    + resultado.totalConectados());

                    if (atenderChat()) {
                        return;
                    }
                }
            } catch (EOFException e) {
                System.out.println("El cliente cerró la conexión.");
                notificarDesconexionInesperada();
            } catch (ClassNotFoundException | ClassCastException e) {
                System.err.println("El cliente envió un objeto no reconocido.");
                notificarDesconexionInesperada();
            } catch (IOException e) {
                if (!cerrada.get()) {
                    System.err.println("Error en la conexión con " + direccionCliente + ": " + e.getMessage());
                    notificarDesconexionInesperada();
                }
            } finally {
                cerrada.set(true);
                servidor.gestConex.cerrarSesion(this);
                servidor.gestConex.eliminarConexion(this);
                try {
                    socket.close();
                } catch (IOException e) {
                    System.err.println("No se pudo cerrar la conexión: " + e.getMessage());
                }
                System.out.println("Se ha desconectado " + direccionCliente);
            }
        }

        private boolean atenderChat() throws IOException, ClassNotFoundException {
            while (!cerrada.get()) {
                MensajeProtocolo mensaje = MensajeProtocolo.leer(in);
                
                //Que el mensaje sea con el formato esperado
                if (mensaje.tipo() != MensajeProtocolo.Tipo.CLIENT_TEXT || mensaje.contenido() == null) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                            "Se esperaba un mensaje de chat."));
                    continue;
                }

                //Validar y ejecutar si es un comando
                String texto = mensaje.contenido().trim();
                if (servidor.conf.isSavedComand(texto)) {
                    if (texto.equals(servidor.conf.getComand("FIN"))) {
                        ResultadoCierreSesion cierre = servidor.gestConex.cerrarSesion(this);
                        if (cierre.nombreUsuario() != null) {
                            servidor.gestConex.avisar(cierre.restantes(),
                                    cierre.nombreUsuario() + " salió del servidor. Usuarios conectados: "
                                            + cierre.restantes().size());
                        }
                        if (servidor.isOff()) {
                            enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.SERVER_SHUTDOWN,
                                    "Sesión cerrada; el servidor está apagado.",
                                    null, null, cierre.perfil()));
                            cerrada.set(true);
                            return true;
                        }
                        enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.SESSION_CLOSED,
                                "Sesión cerrada. Puedes iniciar sesión con otra cuenta.",
                                null, null, cierre.perfil()));
                        return false;
                    } else if (texto.equals(servidor.conf.getComand("APAGAR"))) {
                        if (servidor.apagar(this) || cerrada.get()) {
                            return true;
                        }
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "Solo un administrador puede apagar el servidor."));
                        continue;
                    } else {
                        enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "El comando es correcto y valido paro no se le a implementado ninguna función."));
                        continue;
                    }
                }
                
                //Verifica si hay jugadores suficientes para empezar la primera vez
                if (!servidor.juegoNum.isIniciado() && servidor.gestConex.conexionesActivas().size() < AdivinaNum.getMinJugadores()) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "Aún no hay suficientes jugadores para empezar, tu intento no será tenido en cuenta"));
                    continue;
                }

                //Solo puede intentar cuando lleve menos intentos que el nº de ronda (se aumenta cuando todos lleven intentos = nº ronda)
                if (intentos >= servidor.ronda) {
                    //TODO aumentar ronda cuando todos tengan intentos = nº ronda y enviar cuando cambie ronda
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "Aún faltan jugadores por hacer su intento, tu intento no será tenido en cuenta"));//TODO añadir jugadores restantes
                    continue;
                }

                Integer num = null;
                try {
                    num = Integer.valueOf(texto);
                } catch (NumberFormatException e) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "Envíe unicamente un número para jugar"));
                }
                if (num != null && num < 0 || num > AdivinaNum.getNumMax()) {

                    String respuesta;
                    Boolean valoracion = servidor.juegoNum.valorarNum(num);

                    if (valoracion == null) {
                        respuesta = "Felicidades, acerstaste!\nGracias por jugar";
                        //TODO que el resto se les informe de que perdieron, quien ganó y echarlos
                        List<ConexionServidor> resto = new ArrayList<>(servidor.gestConex.conexionesActivas());
                        resto.remove(this);
                        servidor.gestConex.avisar(resto, usuario.getName() + " acertó el número! Era: " + servidor.juegoNum.getNumGanador() + "\nGracias por jugar");
                    } else if (valoracion) {
                        respuesta = "El número correcto es menor";
                    } else {
                        respuesta = "El número correcto es mayor";
                    }
                    enviar(MensajeProtocolo.valoracion(valoracion, respuesta));
                    if (valoracion == null) {
                        servidor.apagar();
                    }
                } else if (num != null) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.ERROR,
                                "El número es del 0 al " + AdivinaNum.getNumMax() + " incluidos"));
                }

                //El resto de usuarios no necesitan saber el núm enviado por otros
                /* if (!servidor.gestConex.difundir(this, texto)) {
                    enviar(MensajeProtocolo.text(MensajeProtocolo.Tipo.MESSAGE_ACK,
                            "No se pudo entregar el mensaje a todos los participantes."));
                } */
            }
            return true;
        }

        private void notificarDesconexionInesperada() {
            if (cerrada.get()) {
                return;
            }
            ResultadoCierreSesion cierre = servidor.gestConex.cerrarSesion(this);
            if (cierre.nombreUsuario() != null) {
                servidor.gestConex.avisar(cierre.restantes(),
                        cierre.nombreUsuario() + " perdió la conexión. Usuarios conectados: "
                                + cierre.restantes().size());
            }
        }

        private void enviar(MensajeProtocolo mensaje) throws IOException {
            MensajeProtocolo.enviar(out, mensaje);
        }

        private String getUserName() {
            Usuario actual = usuario;
            return actual == null ? null : actual.getName();
        }

        private String getUserPassword() {
            Usuario actual = usuario;
            return actual == null ? null : actual.getPassword();
        }

        private void desconectarPorApagado(String aviso) {
            if (!cerrada.compareAndSet(false, true)) {
                return;
            }
            ResultadoCierreSesion cierre = servidor.gestConex.cerrarSesion(this);
            servidor.gestConex.eliminarConexion(this);
            try {
                enviar(new MensajeProtocolo(MensajeProtocolo.Tipo.SERVER_SHUTDOWN,
                        aviso, null, null, cierre.perfil()));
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
                servidor.gestConex.eliminarConexion(this);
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

        private synchronized void registrarConexion(ConexionServidor conexion) {
            if (conexion != null) {
                conexiones.add(conexion);
            }
        }

        private synchronized void eliminarConexion(ConexionServidor conexion) {
            if (conexion != null) {
                conexiones.remove(conexion);
            }
        }

        private synchronized List<ConexionServidor> conexionesActivas() {
            return new ArrayList<>(conexiones);
        }

        private synchronized ResultadoLogin iniciarSesion(ConexionServidor conexion, String nombre, String password) {
            if (nombre == null || nombre.isBlank()) {
                return ResultadoLogin.fallo("El nombre de usuario no puede estar vacío.");
            }
            nombre = nombre.trim();
            Usuario usuario = usuarios.get(nombre);
            if (usuario == null) {
                usuario = new Usuario(nombre, password, conf);
                usuarios.put(nombre, usuario);
            } else if (!Objects.equals(usuario.getPassword(), password)) {
                return ResultadoLogin.fallo("La contraseña no es correcta.");
            }
            if (sesionesActivas.containsKey(nombre)) {
                return ResultadoLogin.fallo("Ese usuario ya tiene una sesión activa.");
            }

            List<ConexionServidor> otros = new ArrayList<>(sesionesActivas.values());
            conexion.claveIdUsuario = nombre;
            conexion.usuario = usuario;
            sesionesActivas.put(nombre, conexion);
            usuario.addInicio(nombreServidor());
            return new ResultadoLogin(null, nombre, usuario, sesionesActivas.size(), otros);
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

        /* private boolean difundir(ConexionServidor emisor, String texto) {
            List<ConexionServidor> destinatarios;
            String nombreEmisor;
            synchronized (this) {
                if (emisor.claveUsuario == null || sesionesActivas.get(emisor.claveUsuario) != emisor) {
                    return false;
                }
                nombreEmisor = emisor.getUserName();
                destinatarios = new ArrayList<>(sesionesActivas.values());
            }

            MensajeProtocolo mensaje = MensajeProtocolo.text(
                    MensajeProtocolo.Tipo.CHAT_MESSAGE, nombreEmisor + ": " + texto);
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
        } */

        private void avisar(List<ConexionServidor> destinatarios, String aviso) {
            if (destinatarios.isEmpty()) {
                return;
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

        private synchronized ResultadoCierreSesion cerrarSesion(ConexionServidor conexion) {
            if (conexion == null || conexion.claveIdUsuario == null) {
                return new ResultadoCierreSesion(null, null, List.of());
            }
            String nombre = conexion.claveIdUsuario;
            boolean eliminada = sesionesActivas.remove(nombre, conexion);
            conexion.claveIdUsuario = null;
            conexion.usuario = null;
            Usuario perfil = usuarios.get(nombre);
            List<ConexionServidor> restantes = eliminada
                    ? new ArrayList<>(sesionesActivas.values())
                    : List.of();
            return new ResultadoCierreSesion(perfil, nombre, restantes);
        }
    }
}