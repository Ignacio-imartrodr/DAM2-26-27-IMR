package PSER.ud2.servidor_cliente.sesiado;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.util.HashSet;
import java.util.Set;

public class Servidor {
    private Config conf;
    private GestorConexiones gestConex;
    private boolean apagar = false;
    private ServerSocket serverSocket;
    private Set<String> administradores;

    public Servidor(Config conf, Set<String> administradores) throws IOException {
        this.conf = conf;
        this.serverSocket = new ServerSocket(conf.getPuerto());
        this.administradores = administradores;
    }

    public Servidor(Config conf, String... administradores) throws IOException {
        this(conf, new HashSet<>(Set.of(administradores)));
    }

    public Config getConfig(){
        return conf;
    }

    public boolean isClosed(){
        return serverSocket == null ? true : serverSocket.isClosed() || apagar;
    }

    
    public boolean shutdown(Usuario usuario) {
        if (validarAdministrador(usuario)) {
            apagar = true;
        }
        return apagar;
    }

    private boolean confirmarConexion(Usuario user) {
        return false;
    }

    private boolean validarAdministrador(Usuario user) {
        if (administradores.contains(user.getName())) {
            return true;
        }
        return false;
    }

    private void start(){
        Thread escuchador;
        while (!Servidor.this.apagar) {
            try {
                Socket socket = serverSocket.accept(); // Esperamos por un cliente
                //TODO get sesion del usuario
                if (!Servidor.this.isClosed()) {

                    escuchador = new ConexionServidor("", socket, Servidor.this);
                    escuchador.start();
                }
            } catch (IOException e) {
                System.out.println("Servidor abajo");
            }
        }
    }
    
    public static void main(String[] args) throws IOException {
        Servidor servidor = new Servidor(new Config(), "admin");
        servidor.start();
    }


    private final static class ConexionServidor extends Thread {
        Servidor servidor;
        Socket socket;
        
        public ConexionServidor(String name, Socket socket, Servidor servidor) {
            super(name);
            this.socket = socket;
            this.servidor = servidor;
        }

        @Override
        public void run() {
            run(getName(), socket, servidor);
        }

        public static void run(String nombre, Socket socket, Servidor servidor){
            SocketAddress clientAddress = socket.getRemoteSocketAddress();
            System.out.println("Ha conectado " + clientAddress);
            try (DataInputStream in = new DataInputStream(socket.getInputStream());
                DataOutputStream out = new DataOutputStream(socket.getOutputStream());) {
                boolean salir = false;
                while (!salir) {
                    String str = in.readUTF();
                    out.writeUTF(str);
                    if (str.equalsIgnoreCase(servidor.getConfig().getFin()))
                        salir = true;
                    else if (str.equalsIgnoreCase(servidor.getConfig().getApagar()) && !servidor.isClosed()) {
                    } else {
                        System.out.println("Para cliente: " + nombre);
                        System.out.println("Servidor retransmite: " + str);
                        System.out.println("****************************");
                    }
                }
                socket.close();
            } catch (Exception e) { }
        } 
    }

    private static class GestorConexiones {

    } 
}
