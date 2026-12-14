package PSER.ud2.servidor_cliente.chat;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;

public class Servidor {
    private static int cantServidores = 0;
    private String id;
    private Config conf;
    private GestorConexiones gestConex;
    private boolean off = false;
    private ServerSocket serverSocket;

    public Servidor(Config conf, String id, Set<Usuario> administradores) throws IOException {
        this.conf = conf;
        conf.setPuerto(conf.getPuerto() + cantServidores++);
        this.gestConex = new GestorConexiones(administradores);
        this.serverSocket = null;
        if (id == null) {
            this.id = Objects.toIdentityString(this);
        } else {
            this.id = id;
        }
    }

    public Servidor(Config conf, Usuario... administradores) throws IOException {
        this(conf, null, Set.of(administradores));
    }

    public String getId(){
        return id;
    }

    public boolean isOff(){
        return serverSocket == null ? true : serverSocket.isClosed() || off;
    }

    private boolean confirmarConexion(Usuario user) {
        return gestConex.confirmarConexion(user);
    }

    public boolean enterChat(ConexionServidor conexionServidor, String chat){
        if (conexionServidor == null || chat == null || chat.equals(conf.getComand("FIN")) || chat.equals(conf.getComand("APAGAR"))) {
            return false;
        }
        return gestConex.enterChat(conexionServidor, chat);
    }

    public boolean salirChat(ConexionServidor conexionServidor, String chat){
        if (conexionServidor == null || chat == null || chat.equals(conf.getComand("FIN")) || chat.equals(conf.getComand("APAGAR"))) {
            return false;
        }
        return gestConex.leaveChatIfPresent(conexionServidor, chat);
    }

    public boolean cerrarSesion(ConexionServidor conexionServidor) {
        return gestConex.cerrarSesion(conexionServidor);
    } 

    public boolean mandarMensajeChat(String chat, String msj, ConexionServidor conexionServidor) throws IOException {
        return gestConex.mandarMensajeChat(chat, msj, conexionServidor);
    }
    
    public boolean shutdown(Usuario usuario) {
        if (gestConex.validarAdministrador(usuario)) {
            off = true;
            try {
                serverSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return off;
    }

    public void turnOn(Usuario usuario) throws IOException {
        if (!gestConex.validarAdministrador(usuario)) {
            throw new IllegalAccessError(usuario.getName() + " no tiene permisos para encender el servidor");
        }

        if (serverSocket == null || serverSocket.isClosed()) {
            serverSocket = new ServerSocket(conf.getPuerto());
        }

        off = false;
        funcionamiento();
    }

    private void funcionamiento(){
        Thread escuchador;
        int idUsuario = 0;
        System.out.println("Servidor encendido");
        while (!off) {
            try {
                Socket socket = serverSocket.accept(); // Esperamos por un cliente
                if (!off) {
                    escuchador = new ConexionServidor(++idUsuario, socket, this);
                    escuchador.start();
                }
            } catch (IOException e) {
                //Se apagó el servidor
            }
        }
        System.out.println("Servidor apagado");
    }
    
    public static void main(String[] args) throws IOException {
        Usuario admin = new Usuario("admin", "qwertY");
        Servidor servidor = new Servidor(new Config(), admin);
        servidor.turnOn(admin);
    }


    private final static class ConexionServidor extends Thread {
        Usuario us;
        String chat;
        Servidor servidor;
        Socket socket;
        final ObjectOutputStream out;
        final ObjectInputStream in;
        String comandApagar = "APAGAR";
        String comandFin = "FIN";
        
        public ConexionServidor(int idUsuario, Socket socket, Servidor servidor) throws IOException {
            super(String.valueOf(idUsuario));
            this.socket = socket;
            this.servidor = servidor;
            this.out = new ObjectOutputStream(socket.getOutputStream());
            this.in = new ObjectInputStream(socket.getInputStream());
        }

        public String getUserName(){
            String name = us == null ? null : us.getName();
            return name;
        }
        
        public Usuario getUser(){
            return us;
        }

        @Override
        public void run() {
            SocketAddress clientAddress = socket.getRemoteSocketAddress();
            System.out.println("Se ha conectado " + clientAddress);
            try {
                us = (Usuario) in.readObject();
                boolean salirChat, cerrarSesion = salirChat = !validarUsuario();
                comandApagar = us.getConfig().getComand(comandApagar);
                comandFin = us.getConfig().getComand(comandFin);

                // Obtenemos el usuario y lo validamos
                out.writeUTF( !cerrarSesion ? "1:Conexion establecida" : ("0:Conexion rechazada, usuario \"" + getUserName() + "\" ya está conectado"));
                out.flush();
                if (!cerrarSesion) {
                    us.addInicio(servidor.getId());
                }

                String str;
                while (!cerrarSesion) {
                    if (!servidor.isOff()) {
                        cerrarSesion = salirChat = !pedirChat();
                    }
                    while (!salirChat) {
                        str = in.readUTF();
                        servidor.mandarMensajeChat(chat, str, this);
                        if (str.equals(comandFin)) {
                            salirChat = true;
                            servidor.salirChat(this, chat);
                        } else if (str.equalsIgnoreCase(comandApagar) && !servidor.isOff()) {
                            out.writeUTF(servidor.shutdown(us) ? "Servidor apagado" : "No tienes permiso para apagarlo");
                            out.flush();
                        } else {
                            System.out.println("De usuario: " + us.getName() + "; A chat: " + chat);
                            System.out.println("****************************");
                        }
                    }
                }
                servidor.cerrarSesion(this);
                out.writeObject(us);
                out.flush();
            } catch (ClassNotFoundException | ClassCastException e) {
                System.err.println("Objeto no reconocido, se esperaba el Usuario del cliente");
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                try {
                    in.close();
                    out.close();
                    socket.close();
                    System.out.println("Se ha desconectado " + clientAddress);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }

        private boolean pedirChat() throws IOException, ClassNotFoundException, ClassCastException {

            //Preguntamos a que chat quiere unirse
            out.writeUTF("A que chat quieres unirte?");
            out.flush();
            chat = in.readUTF();
            boolean chatInvalido = !servidor.enterChat(this, chat);

            //La conexión nunca va a ser repetida en un chat si el usuario ya se validó que no estaba conectado al servidor.
            

            while (chatInvalido && (chat == null || !chat.equals(comandFin) || !chat.equals(comandApagar))) {
                //Pedir otro chat hasta que elija uno valido o elija salir
                out.writeUTF( chatInvalido ? ("0:Conexion rechazada, chat \"" + chat + "\" no válido") : "1:Entrada a \"" + chat + "\" establecida");
                out.flush();
                chat = in.readUTF();
                if (chat.equals(comandFin) || chat.equals(comandApagar))
                    chatInvalido = true;
                else {
                    chatInvalido = !servidor.enterChat(this, chat);
                }
            }
            return !chatInvalido;
        }

        private boolean validarUsuario() {
            return servidor.confirmarConexion(us);
        }
        

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + ((us == null) ? 0 : us.hashCode());
            result = prime * result + ((servidor == null) ? 0 : servidor.hashCode());
            result = prime * result + ((socket == null) ? 0 : socket.hashCode());
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj)
                return true;
            if (obj == null)
                return false;
            if (getClass() != obj.getClass())
                return false;
            ConexionServidor other = (ConexionServidor) obj;
            if (us == null) {
                if (other.us != null)
                    return false;
            } else if (!us.equals(other.us))
                return false;
            if (servidor == null) {
                if (other.servidor != null)
                    return false;
            } else if (!servidor.equals(other.servidor))
                return false;
            if (socket == null) {
                if (other.socket != null)
                    return false;
            } else if (!socket.equals(other.socket))
                return false;
            return true;
        }

        public void mandarMsj(String msj) throws IOException{
            out.writeUTF(msj);
            out.flush();
        }
    }

    private static class GestorConexiones {
        private Set<Usuario> administradores;
        private Map<Usuario, Boolean> usuarios;
        private Map<String, Set<ConexionServidor>> chats;


        public GestorConexiones(Set<Usuario> administradores) {
            this.administradores = administradores == null ? new HashSet<>() : new HashSet<>(administradores);
            this.usuarios = new HashMap<>(administradores.size());
            for (Usuario usuario : administradores) {
                usuarios.put(usuario, false);
            }
            chats = new HashMap<>();
        }
        
        public boolean mandarMensajeChat(String chat, String msj, ConexionServidor conexionServidor) throws IOException {
            if(chat == null || msj == null || conexionServidor == null) {
                return false;
            }
            Set<ConexionServidor> grupo = chats.get(chat);
            if (grupo == null || !grupo.contains(conexionServidor)) {
                return false;
            }
            for (ConexionServidor conex : grupo) {
                if (!conex.equals(conexionServidor)) {
                    //TODO mandar el mensaje al resto
                    conex.mandarMsj(conexionServidor.getUserName() + ": " + msj);
                }
            }

            return false;
        }

        public synchronized boolean confirmarConexion(Usuario user) {
            if (user != null && user.getConfig() != null && usuarios.getOrDefault(user, false).equals(false)) {
                usuarios.put(user, true);
                return true;
            }
            return false;
        }

        public synchronized boolean leaveChatIfPresent(ConexionServidor conexion, String chat){
            if (chat != null && conexion != null && chats.get(chat).remove(conexion)) {
                return true;
            }
            return false;
        }

        private synchronized boolean validarAdministrador(Usuario user) {
            if (administradores.contains(user)) {
                return true;
            }
            return false;
        }

        public synchronized boolean enterChat(ConexionServidor conexion, String chat){
            if (chat == null || conexion == null) {
                return false;
            }
            for (Entry<String, Set<Servidor.ConexionServidor>> entry : chats.entrySet()) {
                if (entry.getValue().contains(conexion)) {
                    return false;
                }
            }
            return chats.computeIfAbsent(chat, k -> new HashSet<>()).add(conexion);
        }

        public boolean cerrarSesion(ConexionServidor conexion) {
            if (conexion == null || conexion.getUser() == null) {
                return false;
            }

            for (Set<ConexionServidor> conexiones : chats.values()) {
                if (conexiones.contains(conexion)) {
                    return false;
                }
            }
            
            return usuarios.replace(conexion.getUser(), false) != null;
        }
    }
}
