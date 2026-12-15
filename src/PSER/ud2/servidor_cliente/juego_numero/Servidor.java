package PSER.ud2.servidor_cliente.juego_numero;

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

public class Servidor {
    private String id;
    private Config conf;
    private GestorConexiones gestConex;
    private boolean off = false;
    private ServerSocket serverSocket;

    public Servidor(Config conf, String id, Set<Usuario> administradores) throws IOException {
        this.conf = conf;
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

    public Config getConfig(){
        return conf;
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
        Servidor servidor;
        Socket socket;
        
        public ConexionServidor(int idUsuario, Socket socket, Servidor servidor) {
            super(String.valueOf(idUsuario));
            this.socket = socket;
            this.servidor = servidor;
        }

        @Override
        public void run() {
            //TODO implementar MensajeProtocolo y Comandos
            SocketAddress clientAddress = socket.getRemoteSocketAddress();
            System.out.println("Se ha conectado " + clientAddress);
            try (ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());) {
                boolean salir;
                // Obtenemos el usuario y lo validamos
                us = (Usuario) in.readObject();
                salir = !servidor.confirmarConexion(us);
                out.writeUTF(salir ? ("0:Conexion rechazada, usuario \"" + us.getName() + "\"ya está conectado") : "1:Conexion establecida");
                out.flush();
                if (!salir) {
                    us.addInicio(servidor.getId());
                }
                while (!salir) {
                    String str = in.readUTF();
                    out.writeUTF(str);
                    out.flush();
                    if (str.equalsIgnoreCase(servidor.getConfig().getFin()))
                        salir = true;
                    else if (str.equalsIgnoreCase(servidor.getConfig().getApagar()) && !servidor.isOff()) {
                    } else {
                        System.out.println("Para cliente: " + us.getName());
                        System.out.println("Servidor retransmite: " + str);
                        System.out.println("****************************");
                    }
                }
                out.writeObject(us);
                
                out.flush();
            } catch (ClassNotFoundException | ClassCastException e) {
                System.err.println("Objeto no reconocido, se esperaba el Usuario del cliente");
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                try {
                    socket.close();
                    System.out.println("Se ha desconectado " + clientAddress);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private static class GestorConexiones {
        private Set<Usuario> administradores;
        private Map<Usuario, Boolean> usuarios;

        public GestorConexiones(Set<Usuario> administradores) {
            this.administradores = administradores == null ? new HashSet<>() : new HashSet<>(administradores);
            this.usuarios = new HashMap<>(administradores.size());
            for (Usuario usuario : administradores) {
                usuarios.put(usuario, false);
            }
        }
        
        public synchronized boolean confirmarConexion(Usuario user) {
            if (usuarios.getOrDefault(user, false).equals(false)) {
                usuarios.put(user, true);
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
    } 
}
